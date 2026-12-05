/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

/**
 * Result of the tool import_projects: for each project, whether it has been
 * imported, was already in the workspace or could not be imported.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
public final class ImportReport extends ProjectReport {

    private static final String IMPORTED = "imported"; //$NON-NLS-1$
    private static final String EXISTING = "existing"; //$NON-NLS-1$

    /**
     * Creates an empty report.
     */
    public ImportReport() {
        super(IMPORTED, EXISTING, FAILED);
    }

    /**
     * Adds a project, that has been imported.
     *
     * @param aProject - name of the project
     * @param aLocation - location of the project
     */
    public void addImported(String aProject, String aLocation) {
        add(IMPORTED, aProject, aLocation, null);
    }

    /**
     * Adds a project, that was already in the workspace at the same location.
     *
     * @param aProject - name of the project in the workspace
     * @param aLocation - location of the project
     * @param aMessage - note, e.g. that the project is closed, or
     *        <code>null</code>
     */
    public void addExisting(String aProject, String aLocation, String aMessage) {
        add(EXISTING, aProject, aLocation, aMessage);
    }

    /**
     * Adds a directory, that could not be imported.
     *
     * @param aProject - name of the project or <code>null</code>, if it is not
     *        known
     * @param aLocation - directory of the project or directory, that has been
     *        searched
     * @param aMessage - reason
     */
    public void addFailed(String aProject, String aLocation, String aMessage) {
        add(FAILED, aProject, aLocation, aMessage);
    }
}
