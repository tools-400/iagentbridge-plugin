/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

/**
 * Result of the tools open_projects and close_projects: for each project,
 * whether it has been opened or closed, was already in that state or could not
 * be changed.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
public final class ProjectStateReport extends ProjectReport {

    private static final String OPENED = "opened"; //$NON-NLS-1$
    private static final String ALREADY_OPEN = "alreadyOpen"; //$NON-NLS-1$
    private static final String CLOSED = "closed"; //$NON-NLS-1$
    private static final String ALREADY_CLOSED = "alreadyClosed"; //$NON-NLS-1$

    private ProjectStateReport(String... aResults) {
        super(aResults);
    }

    /**
     * Creates an empty report of the tool open_projects.
     *
     * @return report, that counts 'opened', 'alreadyOpen' and 'failed'
     */
    public static ProjectStateReport forOpen() {
        return new ProjectStateReport(OPENED, ALREADY_OPEN, FAILED);
    }

    /**
     * Creates an empty report of the tool close_projects.
     *
     * @return report, that counts 'closed', 'alreadyClosed' and 'failed'
     */
    public static ProjectStateReport forClose() {
        return new ProjectStateReport(CLOSED, ALREADY_CLOSED, FAILED);
    }

    /**
     * Adds a project, that has been opened.
     *
     * @param aProject - name of the project
     * @param aLocation - location of the project
     * @param aReferencingProject - name of the project, that references it and
     *        because of which it has been opened, or <code>null</code>, if the
     *        client named it
     */
    public void addOpened(String aProject, String aLocation, String aReferencingProject) {
        String message = aReferencingProject == null ? null : "Referenced by project '" + aReferencingProject + "'."; //$NON-NLS-1$ //$NON-NLS-2$
        add(OPENED, aProject, aLocation, message);
    }

    /**
     * Adds a project, that was already open.
     *
     * @param aProject - name of the project
     * @param aLocation - location of the project
     */
    public void addAlreadyOpen(String aProject, String aLocation) {
        add(ALREADY_OPEN, aProject, aLocation, null);
    }

    /**
     * Adds a project, that has been closed.
     *
     * @param aProject - name of the project
     * @param aLocation - location of the project
     */
    public void addClosed(String aProject, String aLocation) {
        add(CLOSED, aProject, aLocation, null);
    }

    /**
     * Adds a project, that was already closed.
     *
     * @param aProject - name of the project
     * @param aLocation - location of the project
     */
    public void addAlreadyClosed(String aProject, String aLocation) {
        add(ALREADY_CLOSED, aProject, aLocation, null);
    }

    /**
     * Adds a project, that could not be opened or closed.
     *
     * @param aProject - name of the project
     * @param aLocation - location of the project or <code>null</code>, if the
     *        workspace has no project of that name
     * @param aMessage - reason
     */
    public void addFailed(String aProject, String aLocation, String aMessage) {
        add(FAILED, aProject, aLocation, aMessage);
    }
}
