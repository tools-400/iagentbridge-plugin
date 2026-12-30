/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.List;

/**
 * The texts for a name, that several launch configurations or several running
 * launches have, without Eclipse types. start_launch, stop_launch and the UI
 * tools reject such a name instead of taking the first one, which may belong to
 * another version of RDi or to another session.
 */
public final class LaunchNames {

    /** Place of a local launch configuration, which has no file in a project */
    public static final String LOCAL = "local"; //$NON-NLS-1$

    private LaunchNames() {
    }

    /**
     * Returns the text for a name, that several launch configurations have.
     *
     * @param aName - the name
     * @param aPlaces - the places of the configurations: the path of the
     *        .launch file in the workspace, e.g. '/iAgentBridge Launches (RDi
     *        9.6)/iAgentBridge (de).launch', or {@link #LOCAL}
     * @return text
     */
    public static String severalConfigurations(String aName, List<String> aPlaces) {
        return aPlaces.size() + " launch configurations are named \"" + aName + "\": " + String.join(", ", aPlaces) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + ". It is not clear, which one is meant. " //$NON-NLS-1$
            + Hints.askDeveloper("close the projects of the ones, that are not needed, or to rename one"); //$NON-NLS-1$
    }

    /**
     * Returns the text for a name, that several running launches have.
     *
     * @param aName - the name
     * @param aCount - the number of the running launches of that name
     * @return text
     */
    public static String severalRunning(String aName, int aCount) {
        return aCount + " launches \"" + aName + "\" run, so it is not clear, which one is meant. " //$NON-NLS-1$ //$NON-NLS-2$
            + Hints.askDeveloper("end the ones, that are not needed, in the view Debug"); //$NON-NLS-1$
    }
}
