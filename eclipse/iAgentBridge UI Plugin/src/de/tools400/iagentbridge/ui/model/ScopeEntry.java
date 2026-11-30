/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

/**
 * A widget of a scope - a shell, a view or an editor - as SWTBot's finder sees
 * it, without SWT types: the entries of a scope are in the order, in which the
 * finder visits the widgets, and contain only the widgets, that it sees.
 * {@link LocatorBuilder} sets the label and the locator of the targets and the
 * locator of the labels and the groups.
 */
public final class ScopeEntry {

    /** What a widget is for the locators */
    public enum Kind {
        /** A Label or CLabel: SWTBot's '...WithLabel' finds fields after it */
        LABEL,
        /**
         * A composite, that is no target, e.g. a tab folder or a group, which
         * has a locator for a mark
         */
        CONTAINER,
        /** A widget, that has a locator, e.g. a button or a text field */
        TARGET,
        /** Anything else, e.g. a progress bar or a separator */
        OTHER
    }

    private final Kind kind;
    private final String family;
    private final String text;
    private final String tooltip;
    private final String id;
    private String label;
    private String locator;

    private ScopeEntry(Kind aKind, String aFamily, String aText, String aTooltip, String anId) {
        kind = aKind;
        family = aFamily;
        text = aText;
        tooltip = aTooltip;
        id = anId;
    }

    /**
     * Creates the entry of a Label or a CLabel, that has a locator of its own,
     * e.g. for a mark of an image.
     *
     * @param aFamily - {@link LocatorBuilder#LABEL} or
     *        {@link LocatorBuilder#CLABEL}
     * @param aText - text of the label as the widget returns it, with its
     *        mnemonic
     * @param anId - value of the data key of SWTBot or <code>null</code>
     * @return entry
     */
    public static ScopeEntry label(String aFamily, String aText, String anId) {
        return new ScopeEntry(Kind.LABEL, aFamily, aText, null, anId);
    }

    /**
     * Creates the entry of a composite, that is no target.
     *
     * @param anId - value of the data key of SWTBot or <code>null</code>
     * @return entry
     */
    public static ScopeEntry container(String anId) {
        return new ScopeEntry(Kind.CONTAINER, null, null, null, anId);
    }

    /**
     * Creates the entry of a composite with a text, that has a locator of its
     * own, e.g. a group for a mark of an image.
     *
     * @param aFamily - {@link LocatorBuilder#GROUP}
     * @param aText - text of the composite with its mnemonic
     * @param anId - value of the data key of SWTBot or <code>null</code>
     * @return entry
     */
    public static ScopeEntry container(String aFamily, String aText, String anId) {
        return new ScopeEntry(Kind.CONTAINER, aFamily, aText, null, anId);
    }

    /**
     * Creates the entry of a widget, that has no locator.
     *
     * @param anId - value of the data key of SWTBot or <code>null</code>
     * @return entry
     */
    public static ScopeEntry other(String anId) {
        return new ScopeEntry(Kind.OTHER, null, null, null, anId);
    }

    /**
     * Creates the entry of a target.
     *
     * @param aFamily - the family of the widget, one of the constants of
     *        {@link LocatorBuilder}, e.g. {@link LocatorBuilder#BUTTON}
     * @param aText - text of the widget as the widget returns it, with its
     *        mnemonic, e.g. of a button, a link, a tab or a tool item, or
     *        <code>null</code>
     * @param aTooltip - tooltip of a tool item or <code>null</code>
     * @param anId - value of the data key of SWTBot or <code>null</code>
     * @return entry
     */
    public static ScopeEntry target(String aFamily, String aText, String aTooltip, String anId) {
        return new ScopeEntry(Kind.TARGET, aFamily, aText, aTooltip, anId);
    }

    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the family of a target, e.g. {@link LocatorBuilder#TEXT}, or of a
     * label or a group with a locator.
     *
     * @return family or <code>null</code>, if the entry has no locator of a
     *         family
     */
    public String getFamily() {
        return family;
    }

    /**
     * Returns the text of the widget with its mnemonic.
     *
     * @return text or <code>null</code>
     */
    public String getText() {
        return text;
    }

    public String getTooltip() {
        return tooltip;
    }

    public String getId() {
        return id;
    }

    /**
     * Returns the text of the label, that the locator of a target uses.
     *
     * @return label without mnemonic or <code>null</code>
     */
    public String getLabel() {
        return label;
    }

    void setLabel(String aLabel) {
        label = aLabel;
    }

    /**
     * Returns the locator of a target, a label or a group, e.g.
     * <code>button("OK", 1)</code>.
     *
     * @return locator or <code>null</code>, if the widget has none
     */
    public String getLocator() {
        return locator;
    }

    void setLocator(String aLocator) {
        locator = aLocator;
    }
}
