/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.SubMonitor;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.Messages;
import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;

/**
 * Closes projects of the RDi workspace, like 'Project > Close Project': first
 * the editors of their files, then the projects. Unlike the menu it does not
 * ask to save unsaved changes: it leaves such a project open.
 */
public class CloseProjectsTool implements IMcpTool {

    private static final String ARGUMENT_PROJECTS = "projects"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Closes open projects of the RDi (Eclipse) workspace, like Project > Close Project, " //$NON-NLS-1$
        + "e.g. projects, that you do not need, so that RDi does not build them. workspace_info lists the projects. Like the " //$NON-NLS-1$
        + "menu it closes the editors of the files of a project first. A project with a file, that has unsaved changes in an " //$NON-NLS-1$
        + "RDi editor, stays open with all its editors. Returns for each project 'closed', " //$NON-NLS-1$
        + "'alreadyClosed' or 'failed' with the reason. The tool fails, if a project could not be closed, and returns the " //$NON-NLS-1$
        + "other projects all the same. The user can cancel the tool in RDi."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"projects\":{\"type\":\"array\",\"items\":{\"type\":\"string\"},\"description\":\"Names of projects of the RDi " //$NON-NLS-1$
        + "workspace.\"}},\"required\":[\"projects\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return "close_projects"; //$NON-NLS-1$
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public JsonObject getInputSchema() {
        return JsonTexts.parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    public McpToolResult execute(JsonObject anArguments) throws InterruptedException {

        List<String> names = ToolArguments.getStringList(anArguments, ARGUMENT_PROJECTS);

        ProjectStateReport report = ProjectStateReport.forClose();
        List<IProject> projects = ProjectStates.findProjects(ResourcesPlugin.getWorkspace().getRoot(), names, report);

        Set<IProject> openProjects = new LinkedHashSet<>();
        for (IProject project : projects) {
            if (project.isOpen()) {
                openProjects.add(project);
            } else {
                report.addAlreadyClosed(project.getName(), WorkspaceFiles.getPath(project));
            }
        }

        // Before the job, because the job holds the rule of the workspace
        // root, for which the UI thread may wait.
        Map<IProject, Set<String>> unsaved = ProjectEditors.closeUnlessUnsaved(openProjects);
        Set<IProject> closable = new LinkedHashSet<>();
        for (IProject project : openProjects) {
            if (unsaved.containsKey(project)) {
                addUnsaved(project, unsaved.get(project), report);
            } else {
                closable.add(project);
            }
        }

        IStatus result = WorkspaceJobs.runAndWait(Messages.Task_Closing_projects, monitor -> close(closable, report, monitor));
        ProjectStates.setJobResult(report, "Closing the projects failed: ", result); //$NON-NLS-1$

        return report.toToolResult();
    }

    private static void close(Set<IProject> aProjects, ProjectStateReport aReport, IProgressMonitor aMonitor) {

        SubMonitor progress = SubMonitor.convert(aMonitor, aProjects.size());
        // Read again: a file may have been opened and changed in an editor
        // meanwhile. While the job holds the rule of the workspace root, no
        // editor can save a file.
        List<IFile> unsavedFiles = WorkspaceFiles.getFilesWithUnsavedChanges();
        for (IProject project : aProjects) {
            close(project, unsavedFiles, aReport, progress.split(1));
        }
    }

    private static void close(IProject aProject, List<IFile> anUnsavedFiles, ProjectStateReport aReport, IProgressMonitor aMonitor) {

        Set<String> unsaved = new LinkedHashSet<>();
        for (IFile file : anUnsavedFiles) {
            if (aProject.equals(file.getProject())) {
                unsaved.add(WorkspaceFiles.getPath(file));
            }
        }
        if (!unsaved.isEmpty()) {
            addUnsaved(aProject, unsaved, aReport);
            return;
        }

        String location = WorkspaceFiles.getPath(aProject);
        try {
            aProject.close(aMonitor);
            aReport.addClosed(aProject.getName(), location);
        } catch (CoreException e) {
            aReport.addFailed(aProject.getName(), location, StatusMessages.getMessages(e.getStatus()));
        }
    }

    /**
     * Adds a project with unsaved changes to the report as 'failed'.
     *
     * @param aProject - project
     * @param aPaths - paths of the files with unsaved changes
     * @param aReport - report of the tool
     */
    private static void addUnsaved(IProject aProject, Set<String> aPaths, ProjectStateReport aReport) {

        StringBuilder paths = new StringBuilder();
        for (String path : aPaths) {
            if (paths.length() > 0) {
                paths.append(", "); //$NON-NLS-1$
            }
            paths.append(path);
        }

        aReport.addFailed(aProject.getName(), WorkspaceFiles.getPath(aProject), "The project stays open, because these files have " //$NON-NLS-1$
            + "unsaved changes in an RDi editor: " + paths + ". Save or discard the changes in RDi first."); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
