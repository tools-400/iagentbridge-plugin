/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.launches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import de.tools400.iagentbridge.ui.launches.CheckedLaunch.Selection;

/**
 * How check_launch reads the selection of the plug-ins of a launch
 * configuration. The test lies in the package of the class, because the method
 * is package visible.
 */
public class LaunchFactsTest {

    /**
     * A configuration, that an agent wrote as a file, may lack 'default' and
     * 'automaticAdd': PDE reads both with the default true.
     */
    @Test
    public void testDefaultsOfPde() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(LaunchConfigurationRules.TARGET_PLUGINS, "a@default:default"); //$NON-NLS-1$
        CheckedLaunch launch = launch();
        LaunchFacts.readSelection(launch, attributes, false);
        assertEquals(Selection.ALL, launch.getSelection());
        assertTrue(launch.isAutomaticAdd());

        attributes.put("default", Boolean.FALSE); //$NON-NLS-1$
        attributes.put("automaticAdd", Boolean.FALSE); //$NON-NLS-1$
        launch = launch();
        LaunchFacts.readSelection(launch, attributes, false);
        assertEquals(Selection.BUNDLES, launch.getSelection());
        assertFalse(launch.isAutomaticAdd());
        assertEquals("[a@default:default]", launch.getList(LaunchConfigurationRules.TARGET_PLUGINS).toString()); //$NON-NLS-1$
    }

    /**
     * PDE reads 'default' before 'useCustomFeatures' and does not read
     * 'usefeatures' at the start (executed in the review with
     * BundleLauncherHelper of RDi 9.6, 9.8 and 9.9).
     */
    @Test
    public void testFeatures() {
        assertEquals(Selection.ALL, selection("useCustomFeatures", null)); //$NON-NLS-1$
        assertEquals(Selection.ALL, selection("useCustomFeatures", Boolean.TRUE)); //$NON-NLS-1$
        assertEquals(Selection.FEATURES, selection("useCustomFeatures", Boolean.FALSE)); //$NON-NLS-1$
        assertEquals(Selection.ALL, selection("usefeatures", null)); //$NON-NLS-1$
        assertEquals(Selection.BUNDLES, selection("usefeatures", Boolean.FALSE)); //$NON-NLS-1$
    }

    private static Selection selection(String aFeatures, Boolean aDefault) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(aFeatures, Boolean.TRUE);
        if (aDefault != null) {
            attributes.put("default", aDefault); //$NON-NLS-1$
        }
        CheckedLaunch launch = launch();
        LaunchFacts.readSelection(launch, attributes, false);
        return launch.getSelection();
    }

    /**
     * Only PDE of RDi 9.9 knows 'automaticIncludeRequirements'.
     */
    @Test
    public void testIncludeRequirements() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("default", Boolean.FALSE); //$NON-NLS-1$
        attributes.put("automaticIncludeRequirements", Boolean.TRUE); //$NON-NLS-1$

        CheckedLaunch known = launch();
        LaunchFacts.readSelection(known, attributes, true);
        assertTrue(known.includesRequirements());
        assertFalse(known.isIncludeRequirementsIgnored());

        CheckedLaunch ignored = launch();
        LaunchFacts.readSelection(ignored, attributes, false);
        assertFalse(ignored.includesRequirements());
        assertTrue(ignored.isIncludeRequirementsIgnored());
    }

    private static CheckedLaunch launch() {
        return new CheckedLaunch(new LaunchInfo("a", LaunchInfo.TYPE_ECLIPSE_APPLICATION, "p", "", "", null, false, true), "/p/a.launch"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    }
}
