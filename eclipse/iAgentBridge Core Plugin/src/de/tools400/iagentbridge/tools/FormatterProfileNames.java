/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Describes the formatter profile, that applies to a project, like the property
 * page 'Java Code Style > Formatter': a project with the key
 * 'formatter_profile' or with formatter options of its own has settings of its
 * own - without the key JDT calls them 'Unmanaged profile' -, every other
 * project uses the profile of the workspace and without that the built-in
 * profile 'Eclipse [built-in]'. The formatter takes the options of the Java
 * project, the profile only names them.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
public final class FormatterProfileNames {

    /** ID of the built-in profile 'Eclipse [built-in]', the default */
    public static final String ECLIPSE_PROFILE_ID = "org.eclipse.jdt.ui.default.eclipse_profile"; //$NON-NLS-1$

    /** ID of the built-in profile 'Java Conventions [built-in]' */
    public static final String JAVA_CONVENTIONS_PROFILE_ID = "org.eclipse.jdt.ui.default.sun_profile"; //$NON-NLS-1$

    /** ID of the built-in profile 'Eclipse 2.1 [built-in]' */
    public static final String ECLIPSE_21_PROFILE_ID = "org.eclipse.jdt.ui.default_profile"; //$NON-NLS-1$

    private static final String ECLIPSE_PROFILE_NAME = "Eclipse [built-in]"; //$NON-NLS-1$

    private static final String UNMANAGED_PROFILE_NAME = "Unmanaged profile"; //$NON-NLS-1$

    private static final Map<String, String> BUILT_IN_NAMES;

    static {
        Map<String, String> names = new HashMap<>();
        names.put(ECLIPSE_PROFILE_ID, ECLIPSE_PROFILE_NAME);
        names.put(JAVA_CONVENTIONS_PROFILE_ID, "Java Conventions [built-in]"); //$NON-NLS-1$
        names.put(ECLIPSE_21_PROFILE_ID, "Eclipse 2.1 [built-in]"); //$NON-NLS-1$
        BUILT_IN_NAMES = Collections.unmodifiableMap(names);
    }

    private FormatterProfileNames() {
    }

    /**
     * Describes the formatter profile, that applies to a project.
     *
     * @param aProjectProfileId - value of 'formatter_profile' in the project
     *        settings or <code>null</code>
     * @param aProjectOptions - <code>true</code>, if the project settings have
     *        formatter options
     * @param aWorkspaceProfileId - value of 'formatter_profile' in the
     *        workspace settings or <code>null</code>
     * @return name of the profile and where it is set, e.g. 'iSphere Formatter
     *         (project settings)'
     */
    public static String describe(String aProjectProfileId, boolean aProjectOptions, String aWorkspaceProfileId) {

        if (aProjectProfileId == null && aProjectOptions) {
            return ProfileNames.describe(UNMANAGED_PROFILE_NAME, aWorkspaceProfileId, BUILT_IN_NAMES, ECLIPSE_PROFILE_NAME);
        }

        return ProfileNames.describe(aProjectProfileId, aWorkspaceProfileId, BUILT_IN_NAMES, ECLIPSE_PROFILE_NAME);
    }
}
