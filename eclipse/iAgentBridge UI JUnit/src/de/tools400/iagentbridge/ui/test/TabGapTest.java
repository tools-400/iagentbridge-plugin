/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.SizeFindings;
import de.tools400.iagentbridge.ui.model.TabGap;

/**
 * The space after the last tab (plan of the size of dialogs for images): the
 * width, that gives it, the smallest space of several folders, a hidden tab,
 * and the widths, that the probe layout tries, with a shell, whose folder grows
 * with it, not quite with it, that hides more when narrower, or that cannot be
 * narrower.
 */
public class TabGapTest {

    private static final String FOLDER = "ctabfolder [w12]"; //$NON-NLS-1$

    @Test
    public void testRange() {
        assertEquals(80, TabGap.DEFAULT);
        assertFalse(TabGap.isValid(0));
        assertTrue(TabGap.isValid(1));
        assertTrue(TabGap.isValid(300));
        assertFalse(TabGap.isValid(301));
    }

    @Test
    public void testProposedWidth() {
        assertEquals("narrower", 1062, TabGap.proposedWidth(1300, 318, 80)); //$NON-NLS-1$
        assertEquals("wider", 1050, TabGap.proposedWidth(1000, 30, 80)); //$NON-NLS-1$
        assertEquals("a hidden tab counts as 0", 880, TabGap.proposedWidth(800, 0, 80)); //$NON-NLS-1$
        assertEquals("never below 1", 1, TabGap.proposedWidth(100, 500, 80)); //$NON-NLS-1$
    }

    @Test
    public void testSmallestGapOfSeveralFolders() {
        SizeFindings findings = new SizeFindings.Builder().addGap(200, "a").addGap(120, "b").addGap(150, "c").build(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(Integer.valueOf(120), findings.getGap());
        assertEquals("b", findings.getFolder()); //$NON-NLS-1$
        assertNull(new SizeFindings.Builder().build().getGap());
    }

    @Test
    public void testNoFolderOrRightGap() {
        assertNull(TabGap.check(1000, new SizeFindings.Builder().build(), 80, aWidth -> {
            throw new AssertionError("no probe"); //$NON-NLS-1$
        }));
        assertNull(TabGap.check(1000, gap(80), 80, aWidth -> {
            throw new AssertionError("no probe"); //$NON-NLS-1$
        }));
    }

    /**
     * The folder grows with the shell: one probe, that gives the space.
     */
    @Test
    public void testProbeHits() {
        Shell shell = new Shell(1300, 318, 1);
        assertEquals("The last tab of " + FOLDER + " ends 318 px before the edge of its folder instead of 80: width 1062 gives 80 (checked).", //$NON-NLS-1$ //$NON-NLS-2$
            TabGap.check(1300, shell.apply(1300), 80, shell));
        assertEquals("[1062]", shell.probes.toString()); //$NON-NLS-1$
    }

    /**
     * The folder grows only half as much as the shell: a second probe with the
     * corrected width comes nearer.
     */
    @Test
    public void testSecondProbe() {
        Shell shell = new Shell(1000, 180, 2);
        String hint = TabGap.check(1000, shell.apply(1000), 80, shell);
        assertEquals("[900, 850]", shell.probes.toString()); //$NON-NLS-1$
        assertEquals("The last tab of " + FOLDER + " ends 180 px before the edge of its folder instead of 80: width 850 gives 105 (checked).", //$NON-NLS-1$ //$NON-NLS-2$
            hint);
    }

    /**
     * A tab is hidden: the space counts as 0, the shell must be wider.
     */
    @Test
    public void testHiddenTab() {
        SizeFindings hidden = new SizeFindings.Builder().add("hidden", "w13", SizeFindings.hiddenTab("Prototype", FOLDER)).addGap(0, FOLDER) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            .build();
        List<Integer> probes = new ArrayList<>();
        String hint = TabGap.check(800, hidden, 80, aWidth -> {
            probes.add(Integer.valueOf(aWidth));
            return gap(80);
        });
        assertEquals("[880]", probes.toString()); //$NON-NLS-1$
        assertEquals("The last tab of " + FOLDER + " ends 0 px before the edge of its folder instead of 80: width 880 gives 80 (checked).", hint); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * The probe hides more: the smallest width in steps of 10 pixels, that
     * hides nothing more, with the reason.
     */
    @Test
    public void testProbeHidesMore() {
        String tree = "tree [w20]"; //$NON-NLS-1$
        IntFunction<SizeFindings> probe = aWidth -> {
            int gap = 180 - (1120 - aWidth);
            if (aWidth < 1120) {
                return new SizeFindings.Builder().add("vertical", "w20", SizeFindings.scrolled(tree, false, 90)).addGap(gap, FOLDER).build(); //$NON-NLS-1$ //$NON-NLS-2$
            }
            return gap(gap);
        };
        assertEquals(
            "The last tab of " + FOLDER + " ends 190 px before the edge of its folder instead of 80: width 1120 (180 px after the last tab) " //$NON-NLS-1$ //$NON-NLS-2$
                + "is the smallest without more findings; at 1110: tree [w20] must be scrolled horizontally: it shows 90 % of its content.", //$NON-NLS-1$
            TabGap.check(1130, gap(190), 80, probe));
    }

    /**
     * The findings, that the width of the image has, do not count against a
     * probe; another number in their text does not make them new.
     */
    @Test
    public void testOldFindingsDoNotCount() {
        String text = "text [w31]"; //$NON-NLS-1$
        SizeFindings base = new SizeFindings.Builder().add("vertical", "w31", SizeFindings.scrolled(text, true, 60)).addGap(150, FOLDER).build(); //$NON-NLS-1$ //$NON-NLS-2$
        String hint = TabGap.check(1000, base, 80,
            aWidth -> new SizeFindings.Builder().add("vertical", "w31", SizeFindings.scrolled(text, true, 50)).addGap(80, FOLDER).build()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("The last tab of " + FOLDER + " ends 150 px before the edge of its folder instead of 80: width 930 gives 80 (checked).", hint); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * The shell cannot be as narrow as the probe: the smallest width, that it
     * takes.
     */
    @Test
    public void testMinimumSize() {
        IntFunction<SizeFindings> probe = aWidth -> aWidth < 1020 ? SizeFindings.refused(aWidth, 1020) : gap(180 - (1100 - aWidth));
        assertEquals(
            "The last tab of " + FOLDER + " ends 180 px before the edge of its folder instead of 80: width 1020 (100 px after the last tab) " //$NON-NLS-1$ //$NON-NLS-2$
                + "is the smallest without more findings; at 1010: The shell cannot be narrower than 1020 px.", //$NON-NLS-1$
            TabGap.check(1100, gap(180), 80, probe));
    }

    /**
     * Every width between the probe and the width of the image hides more: at
     * most 30 widths are tried.
     */
    @Test
    public void testEveryWidthHidesMore() {
        List<Integer> probes = new ArrayList<>();
        IntFunction<SizeFindings> probe = aWidth -> {
            probes.add(Integer.valueOf(aWidth));
            return new SizeFindings.Builder().add("cut", "w50", SizeFindings.cutOff("label [w50]", 140, 120)).addGap(80, FOLDER).build(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        };
        String hint = TabGap.check(2000, gap(1000), 80, probe);
        // From 1080 in steps of 31 pixels: 920 pixels in at most 30 steps.
        assertTrue(hint, hint.endsWith("every smaller width hides more; at 1979: The text of label [w50] is cut off: it needs 140 px, it has 120.")); //$NON-NLS-1$
        assertTrue(probes.toString(), probes.size() <= TabGap.MAX_STEPS + 1);
    }

    /**
     * Review 1.1: a maximized shell gets no probe, only the space.
     */
    @Test
    public void testUnchecked() {
        assertEquals("The last tab of " + FOLDER + " ends 150 px before the edge of its folder instead of 80: the shell is maximized, minimized " //$NON-NLS-1$ //$NON-NLS-2$
            + "or full screen, so no width is tried; give 'width' and 'height' to get one.", TabGap.unchecked(gap(150), 80)); //$NON-NLS-1$
        assertNull(TabGap.unchecked(gap(80), 80));
        assertNull(TabGap.unchecked(new SizeFindings.Builder().build(), 80));
    }

    private static SizeFindings gap(int aGap) {
        return new SizeFindings.Builder().addGap(aGap, FOLDER).build();
    }

    /**
     * A shell, whose folder grows by 1 pixel per given pixels of the shell, and
     * the widths, that were tried.
     */
    private static final class Shell implements IntFunction<SizeFindings> {

        private final int width;
        private final int gap;
        private final int divisor;
        private final List<Integer> probes = new ArrayList<>();

        Shell(int aWidth, int aGap, int aDivisor) {
            width = aWidth;
            gap = aGap;
            divisor = aDivisor;
        }

        @Override
        public SizeFindings apply(int aWidth) {
            if (aWidth != width) {
                probes.add(Integer.valueOf(aWidth));
            }
            return gap(gap - (width - aWidth) / divisor);
        }
    }
}
