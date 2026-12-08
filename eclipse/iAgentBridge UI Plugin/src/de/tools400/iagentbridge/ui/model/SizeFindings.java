/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the size of a shell for an image of the documentation hides (plan of the
 * size of dialogs for images): a tab, that its folder hides, a control, that
 * must be scrolled, a control, that its parent shows only partly, a text, that
 * is cut off; and the smallest space after the last tab of its folders. The
 * texts are English, for the agent; SizeCheck collects the findings with SWT.
 */
public final class SizeFindings {

    /** The findings of a size, in the order, in which they were found */
    private final List<Finding> findings;

    /** The smallest space after the last tab, or <code>null</code> */
    private final Integer gap;

    /** The folder with the smallest space, for the text */
    private final String folder;

    private SizeFindings(List<Finding> aFindings, Integer aGap, String aFolder) {
        findings = aFindings;
        gap = aGap;
        folder = aFolder;
    }

    /**
     * Returns the findings of a size, that a shell could not get: it is not
     * measured.
     *
     * @param aWidth - the width, that was asked
     * @param aShellWidth - the width, that the shell got instead
     * @return the findings with this one only
     */
    public static SizeFindings refused(int aWidth, int aShellWidth) {
        String text = aShellWidth > aWidth ? "The shell cannot be narrower than " + aShellWidth + " px." //$NON-NLS-1$ //$NON-NLS-2$
            : "The screen limits the width of the shell to " + aShellWidth + " px."; //$NON-NLS-1$ //$NON-NLS-2$
        return new Builder().add("refused", "", text).build(); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the findings.
     *
     * @return the findings, empty, if the size hides nothing
     */
    public List<Finding> getFindings() {
        return findings;
    }

    /**
     * Returns the smallest space after the last tab of the folders of the
     * shell: 0, if a folder hides a tab.
     *
     * @return pixels or <code>null</code>, if the shell shows no folder
     */
    public Integer getGap() {
        return gap;
    }

    /**
     * Returns the folder with the smallest space after its last tab.
     *
     * @return description of the folder or <code>null</code> without a folder
     */
    public String getFolder() {
        return folder;
    }

    /**
     * Returns the first finding, that the other findings do not have: one, that
     * this size adds to those of the other size. Findings are compared by their
     * kind and their widget, not by the numbers of their texts.
     *
     * @param anOther - the findings of the other size
     * @return the finding or <code>null</code>, if this size adds none
     */
    public Finding firstNewFinding(SizeFindings anOther) {

        Set<String> keys = new HashSet<>();
        for (Finding finding : anOther.findings) {
            keys.add(finding.getKey());
        }
        for (Finding finding : findings) {
            if (!keys.contains(finding.getKey())) {
                return finding;
            }
        }

        return null;
    }

    /**
     * Returns the text, that nothing is hidden: with the space after the last
     * tab, if the shell shows a folder.
     *
     * @param aGap - the space after the last tab or <code>null</code>
     * @return text
     */
    public static String nothingHidden(Integer aGap) {
        return "Size: nothing must be scrolled or is cut off" + (aGap == null ? "." : "; " + aGap + " px after the last tab."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * Returns the text of a tab, that its folder hides.
     *
     * @param aTab - the text of the tab
     * @param aFolder - description of the folder
     * @return text
     */
    public static String hiddenTab(String aTab, String aFolder) {
        return "Tab '" + aTab + "' of " + aFolder + " is hidden: the shell must be wider."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the text of a control, that must be scrolled.
     *
     * @param aControl - description of the control
     * @param aVertical - <code>true</code> for the vertical scroll bar
     * @param aPercent - the visible part of its content in percent
     * @return text
     */
    public static String scrolled(String aControl, boolean aVertical, int aPercent) {
        return aControl + " must be scrolled " + (aVertical ? "vertically" : "horizontally") + ": it shows " + aPercent //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + " % of its content."; //$NON-NLS-1$
    }

    /**
     * Returns the text of a control, that its parent shows only partly.
     *
     * @param aControl - description of the control
     * @return text
     */
    public static String partlyVisible(String aControl) {
        return aControl + " is only partly visible in its parent."; //$NON-NLS-1$
    }

    /**
     * Returns the text of a control, that lies outside of its parent.
     *
     * @param aControl - description of the control
     * @return text
     */
    public static String outside(String aControl) {
        return aControl + " lies outside of its parent."; //$NON-NLS-1$
    }

    /**
     * Returns the text of a text, that is cut off.
     *
     * @param aControl - description of the control
     * @param aNeeded - the width, that the text needs
     * @param aHas - the width, that the control has
     * @return text
     */
    public static String cutOff(String aControl, int aNeeded, int aHas) {
        return "The text of " + aControl + " is cut off: it needs " + aNeeded + " px, it has " + aHas + "."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * Collects the findings of a size.
     */
    public static final class Builder {

        private final List<Finding> findings = new ArrayList<>();
        private Integer gap;
        private String folder;

        /**
         * Adds a finding.
         *
         * @param aKind - the kind, e.g. 'scrolled', to compare it with the
         *        findings of another size
         * @param aWidget - the widget, e.g. its reference
         * @param aText - the text for the agent
         * @return this builder
         */
        public Builder add(String aKind, String aWidget, String aText) {
            findings.add(new Finding(aKind + ":" + aWidget, aText)); //$NON-NLS-1$
            return this;
        }

        /**
         * Adds the space after the last tab of a folder: the smallest one
         * counts.
         *
         * @param aGap - pixels, 0, if the folder hides a tab
         * @param aFolder - description of the folder
         * @return this builder
         */
        public Builder addGap(int aGap, String aFolder) {
            if (gap == null || aGap < gap.intValue()) {
                gap = Integer.valueOf(aGap);
                folder = aFolder;
            }
            return this;
        }

        public SizeFindings build() {
            return new SizeFindings(Collections.unmodifiableList(new ArrayList<>(findings)), gap, folder);
        }
    }

    /**
     * A finding: its key - kind and widget - and its text.
     */
    public static final class Finding {

        private final String key;
        private final String text;

        private Finding(String aKey, String aText) {
            key = aKey;
            text = aText;
        }

        String getKey() {
            return key;
        }

        public String getText() {
            return text;
        }

        @Override
        public String toString() {
            return text;
        }
    }
}
