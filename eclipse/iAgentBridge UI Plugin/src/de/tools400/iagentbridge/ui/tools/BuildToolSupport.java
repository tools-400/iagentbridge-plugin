/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.ant.core.AntRunner;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.ui.model.Hints;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;

/**
 * Arguments and checks, that run_ant and build_site share.
 */
final class BuildToolSupport {

    /** Schema of the argument 'timeoutSeconds' */
    static final String TIMEOUT_SCHEMA = "\"timeoutSeconds\":{\"type\":\"integer\",\"description\":\"Time for the build, 1 to 1800 seconds. " //$NON-NLS-1$
        + "Default: 600.\"}"; //$NON-NLS-1$

    /** What still happens after a build was cancelled */
    static final String TASK_GOES_ON = "Its current task goes on until its end; until then RDi runs no other Ant build and rejects run_ant " //$NON-NLS-1$
        + "and build_site."; //$NON-NLS-1$

    private static final int DEFAULT_TIMEOUT_SECONDS = 600;
    private static final int MAX_TIMEOUT_SECONDS = 1800;

    private BuildToolSupport() {
    }

    /**
     * Returns the argument 'timeoutSeconds'.
     *
     * @param anArguments - arguments of the tool
     * @return 1 to 1800
     * @throws IllegalArgumentException if the argument is no integer or out of
     *         range
     */
    static int timeoutSeconds(JsonObject anArguments) {
        return LaunchToolSupport.timeoutSeconds(anArguments, DEFAULT_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS);
    }

    /**
     * Checks, what would stop a build or open a dialog of RDi.
     *
     * @param aToolName - name of the tool
     * @return the reason, why the build may not start, or <code>null</code>
     * @throws Exception if the editors cannot be read
     */
    static String check(String aToolName) throws Exception {

        if (AntRunner.isBuildRunning()) {
            return "An Ant build runs in this RDi, and RDi runs only one at a time. It may be a task, that goes on after its build was " //$NON-NLS-1$
                + "cancelled. Try again, when it has ended; the view Console of RDi shows it."; //$NON-NLS-1$
        }

        List<String> editors;
        try {
            editors = UiThread.read(PlatformUI.getWorkbench().getDisplay(), AbstractUiTool.UI_TIMEOUT_SECONDS, BuildToolSupport::dirtyEditors);
        } catch (UiThreadBusyException e) {
            return "The UI thread of this RDi is busy, so " + aToolName //$NON-NLS-1$
                + " cannot check the editors with unsaved changes. Try again later."; //$NON-NLS-1$
        }

        return editors.isEmpty() ? null : unsavedEditors(editors);
    }

    /**
     * Returns the text for editors with unsaved changes. All of them count, not
     * only those of the project: the build reads files of other projects, too.
     *
     * @param anEditors - names of the files
     * @return text
     */
    static String unsavedEditors(List<String> anEditors) {
        return "Editors of RDi have unsaved changes, which the build would not see and about which RDi may ask in a dialog: " //$NON-NLS-1$
            + String.join(", ", anEditors) + ". " + Hints.askDeveloper("save or close them"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the names of the editors with unsaved changes. Runs in the UI
     * thread.
     */
    private static List<String> dirtyEditors() {

        List<String> names = new ArrayList<>();
        for (IWorkbenchWindow window : PlatformUI.getWorkbench().getWorkbenchWindows()) {
            for (IWorkbenchPage page : window.getPages()) {
                for (IEditorPart editor : page.getDirtyEditors()) {
                    String path = editor.getEditorInput().getToolTipText();
                    names.add(path == null || path.isEmpty() ? editor.getTitle() : path);
                }
            }
        }

        return names;
    }
}
