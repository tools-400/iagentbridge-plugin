/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ProjectScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.ui.JavaUI;
import org.osgi.service.prefs.BackingStoreException;

/**
 * Tells, which formatter profile applies to a project: the one of the project
 * settings or the one of the workspace.
 */
final class FormatterProfiles {

    /** Key of the active profile in the preferences of 'org.eclipse.jdt.ui' */
    private static final String KEY_PROFILE = "formatter_profile"; //$NON-NLS-1$

    /** Prefix of the keys of the formatter options of 'org.eclipse.jdt.core' */
    private static final String FORMATTER_OPTION_PREFIX = "org.eclipse.jdt.core.formatter."; //$NON-NLS-1$

    private FormatterProfiles() {
    }

    /**
     * Describes the formatter profile, that applies to a project.
     *
     * @param aProject - Java project
     * @return name of the profile and where it is set, e.g. 'iSphere Formatter
     *         (project settings)'
     */
    static String describe(IProject aProject) {

        ProjectScope projectScope = new ProjectScope(aProject);
        String projectProfileId = projectScope.getNode(JavaUI.ID_PLUGIN).get(KEY_PROFILE, null);
        boolean projectOptions = hasFormatterOptions(projectScope.getNode(JavaCore.PLUGIN_ID));
        String workspaceProfileId = InstanceScope.INSTANCE.getNode(JavaUI.ID_PLUGIN).get(KEY_PROFILE, null);

        return FormatterProfileNames.describe(projectProfileId, projectOptions, workspaceProfileId);
    }

    /**
     * Tells, whether the settings have formatter options: then the formatter
     * takes them instead of those of the workspace.
     */
    private static boolean hasFormatterOptions(IEclipsePreferences aSettings) {

        try {
            for (String key : aSettings.keys()) {
                if (key.startsWith(FORMATTER_OPTION_PREFIX)) {
                    return true;
                }
            }
        } catch (BackingStoreException e) {
            // The settings cannot be read: the formatter cannot take them.
        }

        return false;
    }
}
