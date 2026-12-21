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
import java.util.List;

/**
 * The target of an action in the journal: its type and text, the shell, in
 * which it lies, and for a widget the scope and the locator, that find it
 * again, and the texts of an item and its parents. Each part has a method of
 * its own, so that two texts cannot change places unnoticed, e.g.
 * <code>JournalTarget.of("button", "OK").inShell("Preferences").inScope(scope).withLocator(locator)</code>.
 */
public final class JournalTarget {

    /**
     * Type of the target of ui_menu and ui_key with 'nativeMenu': the open
     * native menu, without locator
     */
    public static final String TYPE_NATIVE_MENU = "nativeMenu"; //$NON-NLS-1$

    private final String type;
    private final String text;
    private final String shell;
    private final String scope;
    private final String locator;
    private final List<String> path;

    private JournalTarget(String aType, String aText, String aShell, String aScope, String aLocator, List<String> aPath) {
        type = aType;
        text = aText;
        shell = aShell;
        scope = aScope;
        locator = aLocator;
        path = aPath;
    }

    /**
     * Returns a target without shell, scope, locator and path.
     *
     * @param aType - type of the target, as the snapshot names it, e.g.
     *        'button', 'item' or 'command'
     * @param aText - text of the target, e.g. the text of a button or the ID of
     *        a command, or <code>null</code>
     * @return the target
     */
    public static JournalTarget of(String aType, String aText) {
        return new JournalTarget(aType, aText, null, null, null, Collections.<String> emptyList());
    }

    /**
     * Returns a copy with the shell of the target.
     *
     * @param aShell - title of the shell, or <code>null</code>
     * @return the copy
     */
    public JournalTarget inShell(String aShell) {
        return new JournalTarget(type, text, aShell, scope, locator, path);
    }

    /**
     * Returns a copy with the scope of the locator.
     *
     * @param aScope - scope, e.g. <code>shell("Preferences").bot()</code>, or
     *        <code>null</code>
     * @return the copy
     */
    public JournalTarget inScope(String aScope) {
        return new JournalTarget(type, text, shell, aScope, locator, path);
    }

    /**
     * Returns a copy with the locator of the target or of the control of an
     * item.
     *
     * @param aLocator - locator, e.g. <code>button("OK")</code>, or
     *        <code>null</code>
     * @return the copy
     */
    public JournalTarget withLocator(String aLocator) {
        return new JournalTarget(type, text, shell, scope, aLocator, path);
    }

    /**
     * Returns a copy with the texts of an item and its parents.
     *
     * @param aPath - texts, for a tree item from the root, or <code>null</code>
     * @return the copy
     */
    public JournalTarget withPath(List<String> aPath) {
        return new JournalTarget(type, text, shell, scope, locator,
            aPath == null ? Collections.<String> emptyList() : Collections.unmodifiableList(new ArrayList<>(aPath)));
    }

    public String getType() {
        return type;
    }

    /**
     * Returns the text of the target.
     *
     * @return text or <code>null</code>
     */
    public String getText() {
        return text;
    }

    /**
     * Returns the title of the shell of the target.
     *
     * @return title or <code>null</code>
     */
    public String getShell() {
        return shell;
    }

    /**
     * Returns the scope of the locator.
     *
     * @return scope or <code>null</code>
     */
    public String getScope() {
        return scope;
    }

    /**
     * Returns the locator of the target or of the control of an item.
     *
     * @return locator or <code>null</code>
     */
    public String getLocator() {
        return locator;
    }

    /**
     * Returns the texts of an item and its parents.
     *
     * @return path, empty for a widget
     */
    public List<String> getPath() {
        return path;
    }
}
