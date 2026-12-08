/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.function.IntFunction;

/**
 * The space after the last tab of a folder in an image of the documentation
 * (plan of the size of dialogs for images): the rule wants n pixels between the
 * last tab and the edge of its folder, the setting 'Space after the last tab'
 * of the page 'UI tools', or 'tabGap' of ui_screenshot. With several folders
 * the smallest space counts. The width, that gives n, is tried out by a probe
 * layout: SizeCheck sets the shell to it, measures again and sets the size of
 * the image back; this class decides, which widths are tried and what the hint
 * says, without SWT.
 */
public final class TabGap {

    /**
     * The default space after the last tab: about the mean width of a tab of
     * 'Run Configurations' (developer 02.12.2026)
     */
    public static final int DEFAULT = 80;

    /** The smallest space, that can be set */
    public static final int MIN = 1;

    /** The largest space, that can be set */
    public static final int MAX = 300;

    /** The step of the widths, that are tried, when a probe hides more */
    public static final int STEP = 10;

    /** The most widths, that are tried between the probe and the width asked */
    public static final int MAX_STEPS = 30;

    private TabGap() {
    }

    /**
     * Returns whether a space is within the range, that can be set.
     *
     * @param aTabGap - the space
     * @return <code>true</code>, if it lies from {@link #MIN} to {@link #MAX}
     */
    public static boolean isValid(int aTabGap) {
        return aTabGap >= MIN && aTabGap <= MAX;
    }

    /**
     * Returns the width of the shell, that gives the space asked: the width
     * less the difference of the spaces.
     *
     * @param aWidth - the width of the shell
     * @param aGap - the space after the last tab at that width
     * @param aTabGap - the space asked
     * @return width, at least 1
     */
    public static int proposedWidth(int aWidth, int aGap, int aTabGap) {
        return Math.max(1, aWidth - (aGap - aTabGap));
    }

    /**
     * Returns the hint about the space after the last tab of a shell, that is
     * maximized, minimized or full screen: no width is tried, because a new
     * size would end that state (review 1.1).
     *
     * @param aFindings - the findings at the size of the shell
     * @param aTabGap - the space asked
     * @return text or <code>null</code>, if the shell shows no folder or the
     *         space is the one asked
     */
    public static String unchecked(SizeFindings aFindings, int aTabGap) {

        Integer gap = aFindings.getGap();
        if (gap == null || gap.intValue() == aTabGap) {
            return null;
        }

        return start(aFindings, aTabGap)
            + "the shell is maximized, minimized or full screen, so no width is tried; give 'width' and 'height' to get one."; //$NON-NLS-1$
    }

    /**
     * Returns the hint about the space after the last tab, after the widths,
     * that it names, were tried out: the width, that gives the space asked, or
     * the smallest one, that hides nothing more than the width asked.
     *
     * @param aWidth - the width of the shell, that the image gets
     * @param aFindings - the findings at that width
     * @param aTabGap - the space asked
     * @param aProbe - sets the shell to a width and returns its findings
     * @return text or <code>null</code>, if the shell shows no folder or the
     *         space is the one asked
     */
    public static String check(int aWidth, SizeFindings aFindings, int aTabGap, IntFunction<SizeFindings> aProbe) {

        Integer gap = aFindings.getGap();
        if (gap == null || gap.intValue() == aTabGap) {
            return null;
        }

        String start = start(aFindings, aTabGap);
        int first = proposedWidth(aWidth, gap.intValue(), aTabGap);
        SizeFindings probe = aProbe.apply(first);
        SizeFindings.Finding added = probe.firstNewFinding(aFindings);
        if (added == null && probe.getGap() != null) {
            int bestWidth = first;
            int bestGap = probe.getGap().intValue();
            if (bestGap != aTabGap) {
                // The folder did not grow as much as the shell: once more with
                // the width corrected.
                int second = proposedWidth(first, bestGap, aTabGap);
                if (second != first && second != aWidth) {
                    SizeFindings again = aProbe.apply(second);
                    if (again.firstNewFinding(aFindings) == null && again.getGap() != null
                        && Math.abs(again.getGap().intValue() - aTabGap) < Math.abs(bestGap - aTabGap)) {
                        bestWidth = second;
                        bestGap = again.getGap().intValue();
                    }
                }
            }
            return start + "width " + bestWidth + " gives " + bestGap + " (checked)."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
        if (added == null) {
            return start + "at width " + first + " no folder shows its tabs."; //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (first > aWidth) {
            return start + "width " + first + " would give it, but at " + first + ": " + added.getText(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        // The probe hides more: the smallest width between it and the width
        // asked, that hides nothing more.
        int step = Math.max(STEP, (aWidth - first + MAX_STEPS - 1) / MAX_STEPS);
        int lastWidth = first;
        SizeFindings.Finding lastAdded = added;
        for (int width = first + step; width < aWidth; width += step) {
            SizeFindings findings = aProbe.apply(width);
            SizeFindings.Finding more = findings.firstNewFinding(aFindings);
            if (more == null) {
                return start + "width " + width + (findings.getGap() == null ? "" : " (" + findings.getGap() + " px after the last tab)") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                    + " is the smallest without more findings; at " + lastWidth + ": " + lastAdded.getText(); //$NON-NLS-1$ //$NON-NLS-2$
            }
            lastWidth = width;
            lastAdded = more;
        }

        return start + "every smaller width hides more; at " + lastWidth + ": " + lastAdded.getText(); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String start(SizeFindings aFindings, int aTabGap) {
        return "The last tab of " + aFindings.getFolder() + " ends " + aFindings.getGap() + " px before the edge of its folder instead of " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + aTabGap + ": "; //$NON-NLS-1$
    }
}
