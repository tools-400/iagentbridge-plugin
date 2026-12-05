/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
 * Opens projects of the RDi workspace, like 'Project > Open Project', and the
 * closed projects, that they reference, like the answer 'Yes' to the question
 * of RDi, whether to open them, too.
 */
public class OpenProjectsTool implements IMcpTool {

    private static final String ARGUMENT_PROJECTS = "projects"; //$NON-NLS-1$
    private static final String ARGUMENT_REFERENCED_PROJECTS = "referencedProjects"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Opens closed projects of the RDi (Eclipse) workspace, like Project > Open Project. " //$NON-NLS-1$
        + "workspace_info lists the closed projects. By default the tool also opens the closed projects, that the opened ones " //$NON-NLS-1$
        + "reference directly or indirectly, e.g. the projects on their Java build path, like the answer 'Yes' to the question " //$NON-NLS-1$
        + "of RDi. Returns for each project 'opened' (with the referencing project, if it was opened because of a reference), " //$NON-NLS-1$
        + "'alreadyOpen' or 'failed' with the reason, e.g. because the workspace has no project of that name. The tool fails, " //$NON-NLS-1$
        + "if a project could not be opened, and returns the other projects all the same. Afterwards RDi builds the opened " //$NON-NLS-1$
        + "projects, if 'Build Automatically' is on; call get_problems to build them and get their problems. The user can " //$NON-NLS-1$
        + "cancel the tool in RDi."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"projects\":{\"type\":\"array\",\"items\":{\"type\":\"string\"},\"description\":\"Names of projects of the RDi " //$NON-NLS-1$
        + "workspace.\"}," //$NON-NLS-1$
        + "\"referencedProjects\":{\"type\":\"boolean\",\"description\":\"Also open the closed projects, that the projects " //$NON-NLS-1$
        + "reference directly or indirectly. Default: true.\"}},\"required\":[\"projects\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return "open_projects"; //$NON-NLS-1$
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
        boolean referencedProjects = ToolArguments.getBoolean(anArguments, ARGUMENT_REFERENCED_PROJECTS, true);

        ProjectStateReport report = ProjectStateReport.forOpen();
        List<IProject> projects = ProjectStates.findProjects(ResourcesPlugin.getWorkspace().getRoot(), names, report);

        IStatus result = WorkspaceJobs.runAndWait(Messages.Task_Opening_projects, monitor -> open(projects, referencedProjects, report, monitor));
        ProjectStates.setJobResult(report, "Opening the projects failed: ", result); //$NON-NLS-1$

        return report.toToolResult();
    }

    /**
     * Opens the projects and, if wanted, the closed projects, that they
     * reference. A closed project does not know its references; they are read
     * after it has been opened.
     *
     * @throws CoreException if the references of an open project cannot be
     *         read; the job ends with this error, the projects handled before
     *         stay in the report
     */
    private static void open(List<IProject> aProjects, boolean aReferencedProjects, ProjectStateReport aReport, IProgressMonitor aMonitor)
        throws CoreException {

        SubMonitor progress = SubMonitor.convert(aMonitor, aProjects.size());
        Set<IProject> handled = new HashSet<>(aProjects);
        List<IProject> pending = new ArrayList<>();
        for (IProject project : aProjects) {
            if (open(project, null, aReport, progress.split(1))) {
                pending.add(project);
            }
        }

        if (!aReferencedProjects) {
            return;
        }

        // The projects of the client are searched, also if they were open
        // before, but no referenced project, that was open before: its
        // references are up to the user.
        while (!pending.isEmpty()) {
            IProject project = pending.remove(0);
            // The project is open, and the job holds the rule of the workspace
            // root, so that nobody can close it meanwhile.
            for (IProject referenced : project.getReferencedProjects()) {
                if (referenced.exists() && !referenced.isOpen() && handled.add(referenced)) {
                    progress.setWorkRemaining(pending.size() + 1);
                    if (open(referenced, project.getName(), aReport, progress.split(1))) {
                        pending.add(referenced);
                    }
                }
            }
        }
    }

    /**
     * Opens a project.
     *
     * @param aReferencingProject - name of the project, that references it, or
     *        <code>null</code>, if the client named it
     * @return <code>true</code>, if the project has been opened, also if it was
     *         open already and the client named it
     */
    private static boolean open(IProject aProject, String aReferencingProject, ProjectStateReport aReport, IProgressMonitor aMonitor) {

        String location = WorkspaceFiles.getPath(aProject);
        if (aProject.isOpen()) {
            aReport.addAlreadyOpen(aProject.getName(), location);
            return true;
        }

        try {
            // Unlike the menu without BACKGROUND_REFRESH: the next tool finds
            // all files of the project.
            aProject.open(aMonitor);
            aReport.addOpened(aProject.getName(), location, aReferencingProject);
            return true;
        } catch (CoreException e) {
            aReport.addFailed(aProject.getName(), location, StatusMessages.getMessages(e.getStatus()));
            return false;
        }
    }
}
