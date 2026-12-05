/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.test;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import de.tools400.iagentbridge.tools.FormatterProfileNames;

public class FormatterProfileNamesTest {

    private static final String ISPHERE_PROFILE = "_iSphere Formatter";

    @Test
    public void testDescribe_projectSettings() {
        assertEquals("iSphere Formatter (project settings)", FormatterProfileNames.describe(ISPHERE_PROFILE, false, ISPHERE_PROFILE));
        assertEquals("Other (project settings)", FormatterProfileNames.describe("_Other", false, ISPHERE_PROFILE));
    }

    @Test
    public void testDescribe_workspaceSettings() {
        assertEquals("iSphere Formatter (workspace settings)", FormatterProfileNames.describe(null, false, ISPHERE_PROFILE));
    }

    @Test
    public void testDescribe_builtInProfiles() {
        assertEquals("Eclipse [built-in] (workspace settings)",
            FormatterProfileNames.describe(null, false, "org.eclipse.jdt.ui.default.eclipse_profile"));
        assertEquals("Java Conventions [built-in] (project settings)",
            FormatterProfileNames.describe("org.eclipse.jdt.ui.default.sun_profile", false, null));
        assertEquals("Eclipse 2.1 [built-in] (workspace settings)",
            FormatterProfileNames.describe(null, false, "org.eclipse.jdt.ui.default_profile"));
    }

    @Test
    public void testDescribe_projectOptionsWithoutProfile() {
        assertEquals("Unmanaged profile (project settings)", FormatterProfileNames.describe(null, true, ISPHERE_PROFILE));
        assertEquals("Unmanaged profile (project settings)", FormatterProfileNames.describe(null, true, null));
    }

    @Test
    public void testDescribe_projectProfileWithOptions() {
        assertEquals("iSphere Formatter (project settings)", FormatterProfileNames.describe(ISPHERE_PROFILE, true, null));
    }

    @Test
    public void testDescribe_default() {
        assertEquals("Eclipse [built-in] (default)", FormatterProfileNames.describe(null, false, null));
    }

    @Test
    public void testDescribe_unknownProfileId() {
        assertEquals("some.profile (workspace settings)", FormatterProfileNames.describe(null, false, "some.profile"));
    }
}
