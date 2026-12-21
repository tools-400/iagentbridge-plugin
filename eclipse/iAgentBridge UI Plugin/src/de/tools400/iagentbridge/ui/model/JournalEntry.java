/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.List;

/**
 * An action in the journal: what was done to which widget, with its locator in
 * the style of SWTBot, and how it ended.
 */
public final class JournalEntry {

    /** Result of an action, that ended without an error */
    public static final String OK = "ok"; //$NON-NLS-1$

    /** Result of an action, that had not returned, when its tool returned */
    public static final String PENDING = "pending"; //$NON-NLS-1$

    private final int number;
    private final long time;
    private final String tool;
    private final String arguments;
    private final JournalTarget target;
    private String result;
    private boolean openedNativeMenu;

    JournalEntry(int aNumber, long aTime, String aTool, String anArguments, JournalTarget aTarget) {
        number = aNumber;
        time = aTime;
        tool = aTool;
        arguments = anArguments;
        target = aTarget;
        result = PENDING;
    }

    public int getNumber() {
        return number;
    }

    /**
     * Returns the time of the action.
     *
     * @return milliseconds since 1970
     */
    public long getTime() {
        return time;
    }

    public String getTool() {
        return tool;
    }

    /**
     * Returns the arguments of the tool as JSON, without the arguments, that do
     * not describe the action.
     *
     * @return arguments
     */
    public String getArguments() {
        return arguments;
    }

    /**
     * Returns the title of the shell of the target.
     *
     * @return title or <code>null</code>
     */
    public String getShell() {
        return target.getShell();
    }

    /**
     * Returns the scope of the locator, e.g.
     * <code>shell("Preferences").bot()</code>.
     *
     * @return scope or <code>null</code>
     */
    public String getScope() {
        return target.getScope();
    }

    public String getTargetType() {
        return target.getType();
    }

    /**
     * Returns the text of the target.
     *
     * @return text or <code>null</code>
     */
    public String getTargetText() {
        return target.getText();
    }

    /**
     * Returns the locator of the target or of the control of an item.
     *
     * @return locator or <code>null</code>
     */
    public String getLocator() {
        return target.getLocator();
    }

    /**
     * Returns the texts of an item and its parents, e.g. of a tree item.
     *
     * @return path, empty for a widget
     */
    public List<String> getPath() {
        return target.getPath();
    }

    /**
     * Returns how the action ended: {@link #OK}, {@link #PENDING} or the text
     * of its error.
     *
     * @return result
     */
    public synchronized String getResult() {
        return result;
    }

    /**
     * Sets how the action ended.
     *
     * @param aResult - {@link #OK}, {@link #PENDING} or the text of an error
     */
    public synchronized void setResult(String aResult) {
        result = aResult;
    }

    /**
     * Marks the action as one, after which a native menu was open, e.g. a
     * command, that shows the menu of a tab. The mark is not part of a script;
     * the SWTBot code has a comment for the action, because SWTBot cannot
     * operate the menu.
     */
    public synchronized void markOpenedNativeMenu() {
        openedNativeMenu = true;
    }

    /**
     * Returns whether a native menu was open after the action.
     *
     * @return <code>true</code>, if the action is marked
     */
    public synchronized boolean hasOpenedNativeMenu() {
        return openedNativeMenu;
    }
}
