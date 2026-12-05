/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.runtime.IStatus;

/**
 * What the tools open_projects and close_projects share: the projects of the
 * client and the result of the job.
 */
final class ProjectStates {

    private ProjectStates() {
    }

    /**
     * Returns the projects of the given names, open or closed. A name, that no
     * project of the workspace has, is added to the report as 'failed'.
     *
     * @param aRoot - root of the workspace
     * @param aNames - names of the projects
     * @param aReport - report of the tool
     * @return projects in the order of the names, without duplicates
     */
    static List<IProject> findProjects(IWorkspaceRoot aRoot, List<String> aNames, ProjectStateReport aReport) {

        List<IProject> projects = new ArrayList<>();
        for (String name : new LinkedHashSet<>(aNames)) {
            IProject project = WorkspaceProjects.findProject(aRoot, name);
            if (project == null) {
                aReport.addFailed(name, null, "The RDi workspace " + aRoot.getLocation().toOSString() + " has no project of that name."); //$NON-NLS-1$ //$NON-NLS-2$
            } else {
                projects.add(project);
            }
        }

        return projects;
    }

    /**
     * Tells the report, that the job has been cancelled or has ended with an
     * error.
     *
     * @param aReport - report of the tool
     * @param aErrorText - start of the error, e.g. 'Opening the projects
     *        failed: '
     * @param aResult - result of the job
     */
    static void setJobResult(ProjectReport aReport, String aErrorText, IStatus aResult) {

        if (aResult.getSeverity() == IStatus.CANCEL) {
            aReport.setCanceled();
        } else if (aResult.matches(IStatus.ERROR)) {
            aReport.setError(aErrorText + StatusMessages.getMessages(aResult));
        }
    }
}
