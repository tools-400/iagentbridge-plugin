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
import java.util.Set;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.tools.ProblemReport.Severity;

/**
 * Cleans projects, like 'Project > Clean' with 'Start a build immediately' for
 * the selected projects, and returns the problems, that RDi shows in the view
 * Problems afterwards, like get_problems.
 */
public class CleanProjectsTool implements IMcpTool {

    private static final String ARGUMENT_PROJECTS = "projects"; //$NON-NLS-1$
    private static final String ARGUMENT_MIN_SEVERITY = "minSeverity"; //$NON-NLS-1$
    private static final String ARGUMENT_MAX_PROBLEMS = "maxProblems"; //$NON-NLS-1$

    private static final String BUILD_CLEAN = "clean"; //$NON-NLS-1$

    private static final int DEFAULT_MAX_PROBLEMS = 200;

    private static final String CANCELED = "The refresh, the clean or the build was cancelled in RDi."; //$NON-NLS-1$

    private static final String DESCRIPTION = "Runs Project > Clean of RDi (Eclipse) for open projects of the RDi workspace and " //$NON-NLS-1$
        + "builds them, like the menu with 'Start a build immediately' for the selected projects: every builder of the projects " //$NON-NLS-1$
        + "discards its state, its problems and the files it created, e.g. the class files, and the build creates them again. " //$NON-NLS-1$
        + "get_problems with build 'full' rebuilds, too, but leaves it to each builder, what it discards; for Java and plug-in " //$NON-NLS-1$
        + "projects the result is the same. Use it, when the problems of get_problems seem out of date or the output of the " //$NON-NLS-1$
        + "build is not complete, e.g. after a builder failed. Before the clean the tool " //$NON-NLS-1$
        + "reads the projects and the projects they depend on from disk. It cleans only the given projects, but builds the " //$NON-NLS-1$
        + "projects they depend on, too. Returns the problems of the projects afterwards like get_problems: the number of " //$NON-NLS-1$
        + "problems per severity and the problems sorted by severity, file and line. 'warnings' names files with unsaved " //$NON-NLS-1$
        + "changes in an RDi editor, whose problems are those of the file on disk, and errors of the jobs. The user can cancel " //$NON-NLS-1$
        + "the tool in RDi; then it fails."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"projects\":{\"type\":\"array\",\"items\":{\"type\":\"string\"},\"description\":\"Names of open projects " //$NON-NLS-1$
        + "of the RDi workspace.\"}," //$NON-NLS-1$
        + "\"minSeverity\":{\"type\":\"string\",\"enum\":[\"error\",\"warning\",\"info\"],\"description\":\"Lowest " //$NON-NLS-1$
        + "severity of the problems returned. Default: warning.\"}," //$NON-NLS-1$
        + "\"maxProblems\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"Maximum number of problems returned. " //$NON-NLS-1$
        + "If there are more, truncated is true. Default: 200.\"}},\"required\":[\"projects\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return "clean_projects"; //$NON-NLS-1$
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
    public McpToolResult execute(JsonObject anArguments) throws CoreException, InterruptedException {

        List<String> names = ToolArguments.getStringList(anArguments, ARGUMENT_PROJECTS);
        Severity minSeverity = Severity.fromLabel(ToolArguments.getChoice(anArguments, ARGUMENT_MIN_SEVERITY, Severity.WARNING.getLabel(),
            Severity.ERROR.getLabel(), Severity.WARNING.getLabel(), Severity.INFO.getLabel()));
        int maxProblems = ToolArguments.getInt(anArguments, ARGUMENT_MAX_PROBLEMS, DEFAULT_MAX_PROBLEMS, 1);

        Set<IProject> projects = findProjects(ResourcesPlugin.getWorkspace().getRoot(), names);

        // Three jobs like the menu: the clean job and then the build job. The
        // refresh runs before, in a job of its own, like in get_problems.
        ProblemReport report = new ProblemReport(BUILD_CLEAN, minSeverity, maxProblems);
        IStatus refreshResult = ProjectProblems.refresh(projects);
        if (refreshResult.getSeverity() == IStatus.CANCEL) {
            return McpToolResult.error(CANCELED);
        }
        IStatus cleanResult = ProjectProblems.clean(projects);
        if (cleanResult.getSeverity() == IStatus.CANCEL) {
            return McpToolResult.error(CANCELED);
        }
        IStatus buildResult = ProjectProblems.build(projects, IncrementalProjectBuilder.INCREMENTAL_BUILD);
        if (buildResult.getSeverity() == IStatus.CANCEL) {
            return McpToolResult.error(CANCELED);
        }
        ProjectProblems.addJobError(report, "Reading the projects from disk failed", refreshResult); //$NON-NLS-1$
        ProjectProblems.addJobError(report, "The clean failed", cleanResult); //$NON-NLS-1$
        ProjectProblems.addJobError(report, "The build failed", buildResult); //$NON-NLS-1$

        ProjectProblems.joinAutoBuild();

        for (IProject project : projects) {
            ProjectProblems.addProblems(report, project, IResource.DEPTH_INFINITE);
        }

        ProjectProblems.addUnsavedFiles(report, file -> projects.contains(file.getProject()));

        return report.toToolResult();
    }

    /**
     * Returns the open projects of the given names.
     */
    private static Set<IProject> findProjects(IWorkspaceRoot aRoot, List<String> aNames) {

        Set<IProject> projects = new LinkedHashSet<>();
        for (String name : aNames) {
            IProject project = WorkspaceProjects.findProject(aRoot, name);
            if (project == null) {
                throw new IllegalArgumentException("The RDi workspace " + aRoot.getLocation().toOSString() + " has no project '" + name //$NON-NLS-1$ //$NON-NLS-2$
                    + "'."); //$NON-NLS-1$
            }
            if (!project.isOpen()) {
                throw new IllegalArgumentException("Project '" + name + "' is closed. Open it with open_projects first."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            projects.add(project);
        }

        return projects;
    }
}
