/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.Map;

/**
 * Describes a profile of JDT, e.g. a clean-up or a formatter profile, that
 * applies to a project: the one of the project settings, else the one of the
 * workspace settings, else the default profile.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
final class ProfileNames {

    /** Prefix of the IDs of profiles created by the user */
    private static final String USER_PROFILE_PREFIX = "_"; //$NON-NLS-1$

    private ProfileNames() {
    }

    /**
     * Describes the profile, that applies to a project.
     *
     * @param aProjectProfileId - ID of the profile in the project settings or
     *        <code>null</code>
     * @param aWorkspaceProfileId - ID of the profile in the workspace settings
     *        or <code>null</code>
     * @param aBuiltInNames - names of the built-in profiles by their IDs
     * @param aDefaultName - name of the profile, that applies without settings
     * @return name of the profile and where it is set, e.g. 'iSphere Clean Up
     *         Profile (Helios) (project settings)'
     */
    static String describe(String aProjectProfileId, String aWorkspaceProfileId, Map<String, String> aBuiltInNames, String aDefaultName) {

        if (aProjectProfileId != null) {
            return toName(aProjectProfileId, aBuiltInNames) + " (project settings)"; //$NON-NLS-1$
        }

        if (aWorkspaceProfileId != null) {
            return toName(aWorkspaceProfileId, aBuiltInNames) + " (workspace settings)"; //$NON-NLS-1$
        }

        return aDefaultName + " (default)"; //$NON-NLS-1$
    }

    private static String toName(String aProfileId, Map<String, String> aBuiltInNames) {

        String builtInName = aBuiltInNames.get(aProfileId);
        if (builtInName != null) {
            return builtInName;
        }

        if (aProfileId.startsWith(USER_PROFILE_PREFIX)) {
            return aProfileId.substring(USER_PROFILE_PREFIX.length());
        }

        return aProfileId;
    }
}
