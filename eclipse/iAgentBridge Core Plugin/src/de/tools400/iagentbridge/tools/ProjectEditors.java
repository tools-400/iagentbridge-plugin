/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.ui.IEditorReference;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;

/**
 * Closes the editors of the files of projects, before the projects are closed,
 * like 'Project > Close Project' does it. Otherwise the editors are closed only
 * after their files have gone, and jobs of other plug-ins, that an editor
 * starts when it closes, fail, e.g. the scanner of the task tags of iSphere.
 */
final class ProjectEditors {

    private ProjectEditors() {
    }

    /**
     * Finds the projects with unsaved changes and closes the editors of the
     * files of the other projects without saving them. Both happen in one step
     * in the UI thread, so that no change can be typed between the check and
     * the closing. Never call it in the UI thread: it waits for it.
     *
     * @param aProjects - open projects
     * @return the projects with unsaved changes and the paths of their files
     *         with unsaved changes; their editors stay open
     */
    static Map<IProject, Set<String>> closeUnlessUnsaved(Set<IProject> aProjects) {

        Map<IProject, Set<String>> unsaved = new LinkedHashMap<>();
        if (aProjects.isEmpty()) {
            return unsaved;
        }

        if (!PlatformUI.isWorkbenchRunning()) {
            addUnsavedFileBuffers(aProjects, unsaved);
            return unsaved;
        }

        PlatformUI.getWorkbench().getDisplay().syncExec(() -> closeInUiThread(aProjects, unsaved));

        return unsaved;
    }

    private static void closeInUiThread(Set<IProject> aProjects, Map<IProject, Set<String>> anUnsaved) {

        addUnsavedFileBuffers(aProjects, anUnsaved);

        // An editor, that is dirty, also keeps its project open, in case it
        // does not use a file buffer.
        Map<IWorkbenchPage, Map<IEditorReference, IFile>> editors = new LinkedHashMap<>();
        for (IWorkbenchWindow window : PlatformUI.getWorkbench().getWorkbenchWindows()) {
            for (IWorkbenchPage page : window.getPages()) {
                Map<IEditorReference, IFile> pageEditors = new LinkedHashMap<>();
                for (IEditorReference editor : page.getEditorReferences()) {
                    IFile file = getFile(editor);
                    if (file != null && aProjects.contains(file.getProject())) {
                        pageEditors.put(editor, file);
                        if (editor.isDirty()) {
                            addUnsaved(anUnsaved, file);
                        }
                    }
                }
                editors.put(page, pageEditors);
            }
        }

        for (Map.Entry<IWorkbenchPage, Map<IEditorReference, IFile>> pageEditors : editors.entrySet()) {
            List<IEditorReference> closable = new ArrayList<>();
            for (Map.Entry<IEditorReference, IFile> editor : pageEditors.getValue().entrySet()) {
                if (!anUnsaved.containsKey(editor.getValue().getProject())) {
                    closable.add(editor.getKey());
                }
            }
            if (!closable.isEmpty()) {
                pageEditors.getKey().closeEditors(closable.toArray(new IEditorReference[closable.size()]), false);
            }
        }
    }

    private static void addUnsavedFileBuffers(Set<IProject> aProjects, Map<IProject, Set<String>> anUnsaved) {

        for (IFile file : WorkspaceFiles.getFilesWithUnsavedChanges()) {
            if (aProjects.contains(file.getProject())) {
                addUnsaved(anUnsaved, file);
            }
        }
    }

    private static void addUnsaved(Map<IProject, Set<String>> anUnsaved, IFile aFile) {

        Set<String> paths = anUnsaved.get(aFile.getProject());
        if (paths == null) {
            paths = new LinkedHashSet<>();
            anUnsaved.put(aFile.getProject(), paths);
        }
        paths.add(WorkspaceFiles.getPath(aFile));
    }

    private static IFile getFile(IEditorReference anEditor) {

        try {
            Object file = anEditor.getEditorInput().getAdapter(IFile.class);
            if (file instanceof IFile) {
                return (IFile)file;
            }
        } catch (PartInitException e) {
            // The input of the editor cannot be restored: it shows no file.
        }

        return null;
    }
}
