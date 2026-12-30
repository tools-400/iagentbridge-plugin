/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.BundleStates;
import de.tools400.iagentbridge.ui.model.BundleStates.Bundle;
import de.tools400.iagentbridge.ui.model.BundleStates.Reason;
import de.tools400.iagentbridge.ui.model.BundleStates.Unresolved;

/**
 * The report of ui_bundles: which bundles of a test instance did not resolve,
 * and why, causes first.
 */
public class BundleStatesTest {

    private static final String JAVA_11 = "(&(osgi.ee=JavaSE)(version=11))"; //$NON-NLS-1$

    @Test
    public void testAllResolved() {
        BundleStates states = new BundleStates(Arrays.asList(resolved("a"), resolved("b"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("All 2 bundles of the test instance are resolved.", states.report("1.8")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(BundleStates.findNotResolvedReport(states.report("1.8"))); //$NON-NLS-1$
    }

    /**
     * The case of 28.12.2026: CMOne without iSphere. The bundles, that require
     * biz.isphere.base themselves, get the cause; the ones, that only require
     * one of them, come last.
     */
    @Test
    public void testMissingBundleAndChain() {
        BundleStates states = new BundleStates(Arrays.asList(resolved("org.eclipse.ui"), //$NON-NLS-1$
            installed("de.tools400.rpgunit.cmone", "de.taskforce.cmoneng"), //$NON-NLS-1$ //$NON-NLS-2$
            installed("de.taskforce.cmoneng", "org.eclipse.ui", "biz.isphere.base"), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            installed("biz.isphere.core", "biz.isphere.base"))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("3 bundles of the test instance did not resolve, so their plug-ins are missing in it:\n" //$NON-NLS-1$
            + "  biz.isphere.core 1.0.0: requires biz.isphere.base, which the launch configuration lacks\n" //$NON-NLS-1$
            + "  de.taskforce.cmoneng 1.0.0: requires biz.isphere.base, which the launch configuration lacks\n" //$NON-NLS-1$
            + "  de.tools400.rpgunit.cmone 1.0.0: requires de.taskforce.cmoneng, which did not resolve\n", states.report("1.8")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(states.report("1.8"), BundleStates.findNotResolvedReport(states.report("1.8"))); //$NON-NLS-1$
    }

    /**
     * A required bundle counts as resolved, if one of its versions resolved,
     * e.g. Gson 2.2.4 and 2.8.2.
     */
    @Test
    public void testOneVersionResolved() {
        BundleStates states = new BundleStates(Arrays.asList(new Bundle("gson", "2.2.4", BundleStates.INSTALLED, none(), null), //$NON-NLS-1$ //$NON-NLS-2$
            new Bundle("gson", "2.8.2", "RESOLVED", none(), null), installed("user", "gson"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$

        List<Unresolved> unresolved = states.unresolved();
        assertEquals(2, unresolved.size());
        assertEquals("gson", unresolved.get(0).getBundle().getName()); //$NON-NLS-1$
        assertEquals(Reason.OTHER, unresolved.get(0).getReason());
        assertEquals("user", unresolved.get(1).getBundle().getName()); //$NON-NLS-1$
        assertEquals(Reason.OTHER, unresolved.get(1).getReason());
    }

    @Test
    public void testJavaTooOld() {
        BundleStates states = new BundleStates(
            Arrays.asList(new Bundle("org.eclipse.jface.text", "3.20.0", BundleStates.INSTALLED, none(), JAVA_11))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("1 bundle of the test instance did not resolve, so its plug-in is missing in it:\n" //$NON-NLS-1$
            + "  org.eclipse.jface.text 3.20.0: requires JavaSE-11, but the test instance runs with Java 1.8\n", states.report("1.8")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testOtherRequirement() {
        BundleStates states = new BundleStates(Arrays.asList(installed("a"))); //$NON-NLS-1$

        assertEquals(
            "1 bundle of the test instance did not resolve, so its plug-in is missing in it:\n" //$NON-NLS-1$
                + "  a 1.0.0: another requirement is missing, e.g. Import-Package; ui_error_log shows the reason, if Equinox wrote one\n", //$NON-NLS-1$
            states.report("1.8")); //$NON-NLS-1$
    }

    /**
     * The causes come first: a missing bundle, then Java, then other
     * requirements, then the ones, that only require an unresolved bundle.
     */
    @Test
    public void testOrder() {
        BundleStates states = new BundleStates(Arrays.asList(installed("a", "z"), //$NON-NLS-1$ //$NON-NLS-2$
            new Bundle("b", "1.0.0", BundleStates.INSTALLED, none(), JAVA_11), installed("c"), installed("d", "gone"), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
            installed("e", "c"))); //$NON-NLS-1$ //$NON-NLS-2$
        // 'z' and 'gone' are not installed; 'e' only requires 'c', that did not
        // resolve.

        List<Reason> reasons = new ArrayList<>();
        for (Unresolved unresolved : states.unresolved()) {
            reasons.add(unresolved.getReason());
        }
        assertEquals(Arrays.asList(Reason.MISSING, Reason.MISSING, Reason.JAVA, Reason.OTHER, Reason.REQUIRES_UNRESOLVED), reasons);
    }

    /**
     * The system bundle is always there, also under its alias.
     */
    @Test
    public void testSystemBundle() {
        BundleStates states = new BundleStates(Arrays.asList(installed("fragment", "system.bundle"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Reason.OTHER, states.unresolved().get(0).getReason());
    }

    @Test
    public void testStatesOfAName() {
        BundleStates states = new BundleStates(Arrays.asList(new Bundle("de.tools400.a", "1.0.0", "ACTIVE", none(), null), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            installed("de.tools400.b", "missing"), resolved("other"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        assertEquals("de.tools400.a 1.0.0: ACTIVE\n" //$NON-NLS-1$
            + "de.tools400.b 1.0.0: requires missing, which the launch configuration lacks\n", states.states("de.tools400*", "1.8")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("de.tools400.a 1.0.0: ACTIVE\n", states.states("de.tools400.a", "1.8")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("No bundle of the test instance matches 'de.tools400.c': its launch configuration does not contain it.", //$NON-NLS-1$
            states.states("de.tools400.c", "1.8")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testDescribeJava() {
        assertEquals("JavaSE-11", BundleStates.describeJava(JAVA_11)); //$NON-NLS-1$
        assertEquals("JavaSE-11 or JavaSE-1.8", //$NON-NLS-1$
            BundleStates.describeJava("(|(&(osgi.ee=JavaSE)(version=11))(&(osgi.ee=JavaSE)(version=1.8)))")); //$NON-NLS-1$
        assertEquals("JavaSE-17", BundleStates.describeJava("(&(osgi.ee=JavaSE)(version>=17))")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("(foo=bar)", BundleStates.describeJava("(foo=bar)")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static Bundle resolved(String aName) {
        return new Bundle(aName, "1.0.0", "RESOLVED", none(), null); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static Bundle installed(String aName, String... aRequired) {
        return new Bundle(aName, "1.0.0", BundleStates.INSTALLED, Arrays.asList(aRequired), null); //$NON-NLS-1$
    }

    private static List<String> none() {
        return Collections.emptyList();
    }
}
