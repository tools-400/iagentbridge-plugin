/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.eclipse.core.resources.IBuildConfiguration;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.SubMonitor;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jdt.core.IJavaModelMarker;

import de.tools400.iagentbridge.Messages;
import de.tools400.iagentbridge.tools.ProblemReport.Problem;
import de.tools400.iagentbridge.tools.ProblemReport.Severity;

/**
 * What the tools get_problems and clean_projects share: the jobs, that read the
 * projects from disk, clean and build them, and the problems, that RDi shows in
 * the view Problems.
 */
final class ProjectProblems {

    private ProjectProblems() {
    }

    /**
     * Reads the projects and the projects they depend on from disk in a job,
     * because the client changes files outside of RDi, and waits for its end.
     *
     * @param aProjects - open projects
     * @return result of the job
     * @throws InterruptedException if the waiting thread has been interrupted
     */
    static IStatus refresh(Set<IProject> aProjects) throws InterruptedException {
        return WorkspaceJobs.runAndWait(Messages.Task_Refreshing_projects, monitor -> refresh(aProjects, monitor));
    }

    /**
     * Cleans the projects in a job, like 'Project > Clean', and waits for its
     * end. Like the menu it cleans each project alone, not the projects, that
     * it references.
     *
     * @param aProjects - open projects
     * @return result of the job
     * @throws InterruptedException if the waiting thread has been interrupted
     */
    static IStatus clean(Set<IProject> aProjects) throws InterruptedException {
        return WorkspaceJobs.runAndWait(Messages.Task_Cleaning_projects, monitor -> clean(aProjects, monitor));
    }

    /**
     * Builds the projects and the projects they depend on in a job and waits
     * for its end.
     *
     * @param aProjects - open projects
     * @param aKind - kind of the build, e.g.
     *        {@link IncrementalProjectBuilder#INCREMENTAL_BUILD}
     * @return result of the job
     * @throws InterruptedException if the waiting thread has been interrupted
     */
    static IStatus build(Set<IProject> aProjects, int aKind) throws InterruptedException {
        IWorkspace workspace = ResourcesPlugin.getWorkspace();
        return WorkspaceJobs.runAndWait(Messages.Task_Building_projects, monitor -> build(workspace, aProjects, aKind, monitor));
    }

    /**
     * Waits for the automatic build, that may still be running or that the
     * refresh has started: without it some markers would be missing.
     *
     * @throws InterruptedException if the waiting thread has been interrupted
     */
    static void joinAutoBuild() throws InterruptedException {
        Job.getJobManager().join(ResourcesPlugin.FAMILY_AUTO_BUILD, new NullProgressMonitor());
    }

    /**
     * Names the error of a job in the warnings. The problems are still useful:
     * after an error, e.g. of a builder, the build goes on with the other
     * builders and projects.
     *
     * @param aReport - report of the tool
     * @param aText - what failed, e.g. 'The build failed'
     * @param aResult - result of the job
     */
    static void addJobError(ProblemReport aReport, String aText, IStatus aResult) {

        if (aResult.matches(IStatus.ERROR)) {
            aReport.addWarning(aText + ", the problems may be incomplete: " + StatusMessages.getMessages(aResult)); //$NON-NLS-1$
        }
    }

    /**
     * Adds the problems of a resource to the report.
     *
     * @param aReport - report of the tool
     * @param aResource - project or file
     * @param aDepth - depth, e.g. {@link IResource#DEPTH_INFINITE} for all
     *        problems of a project
     * @throws CoreException if the markers cannot be read
     */
    static void addProblems(ProblemReport aReport, IResource aResource, int aDepth) throws CoreException {

        for (IMarker marker : aResource.findMarkers(IMarker.PROBLEM, true, aDepth)) {
            try {
                IResource resource = marker.getResource();
                Severity severity = toSeverity(marker.getAttribute(IMarker.SEVERITY, IMarker.SEVERITY_INFO));
                String file = WorkspaceFiles.getPath(resource);
                String project = resource.getProject().getName();
                int line = marker.getAttribute(IMarker.LINE_NUMBER, -1);
                String message = marker.getAttribute(IMarker.MESSAGE, ""); //$NON-NLS-1$
                String type = marker.getType();
                Integer id = getJavaProblemId(marker);
                aReport.add(new Problem(severity, file, project, line, message, type, id));
            } catch (CoreException e) {
                // The marker has been deleted in the meantime.
            }
        }
    }

    /**
     * Names the files with unsaved changes in an editor of RDi in the warnings:
     * their problems are those of the files on disk.
     *
     * @param aReport - report of the tool
     * @param aFilter - the files, whose problems the report contains
     */
    static void addUnsavedFiles(ProblemReport aReport, Predicate<IFile> aFilter) {

        for (IFile file : WorkspaceFiles.getFilesWithUnsavedChanges()) {
            if (aFilter.test(file)) {
                aReport
                    .addWarning(WorkspaceFiles.getPath(file) + " has unsaved changes in an RDi editor. Its problems are those of the file on disk."); //$NON-NLS-1$
            }
        }
    }

    private static void refresh(Set<IProject> aProjects, IProgressMonitor aMonitor) throws CoreException {

        Set<IProject> projects = WorkspaceProjects.withReferencedProjects(aProjects);
        SubMonitor progress = SubMonitor.convert(aMonitor, projects.size());
        for (IProject project : projects) {
            project.refreshLocal(IResource.DEPTH_INFINITE, progress.split(1));
        }
    }

    private static void clean(Set<IProject> aProjects, IProgressMonitor aMonitor) throws CoreException {

        SubMonitor progress = SubMonitor.convert(aMonitor, aProjects.size());
        for (IProject project : aProjects) {
            project.build(IncrementalProjectBuilder.CLEAN_BUILD, progress.split(1));
        }
    }

    private static void build(IWorkspace aWorkspace, Set<IProject> aProjects, int aKind, IProgressMonitor aMonitor) throws CoreException {

        List<IBuildConfiguration> configurations = new ArrayList<>();
        for (IProject project : aProjects) {
            configurations.add(project.getActiveBuildConfig());
        }

        aWorkspace.build(configurations.toArray(new IBuildConfiguration[configurations.size()]), aKind, true, aMonitor);
    }

    private static Severity toSeverity(int aMarkerSeverity) {

        switch (aMarkerSeverity) {
        case IMarker.SEVERITY_ERROR:
            return Severity.ERROR;
        case IMarker.SEVERITY_WARNING:
            return Severity.WARNING;
        default:
            return Severity.INFO;
        }
    }

    private static Integer getJavaProblemId(IMarker aMarker) throws CoreException {

        if (!aMarker.isSubtypeOf(IJavaModelMarker.JAVA_MODEL_PROBLEM_MARKER)) {
            return null;
        }

        Object id = aMarker.getAttribute(IJavaModelMarker.ID);
        if (id instanceof Integer) {
            return (Integer)id;
        }

        return null;
    }
}
