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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * The dialogs, that ui_replay closed like Cancel after a script, and those,
 * that stayed open, e.g. because a listener of the event Close or a wizard
 * refused Cancel or because the closing threw an exception: the next script
 * starts with them.
 */
public final class ClosedDialogs {

    private final List<String> closed;
    private final List<String> stillOpen;
    private final List<Failure> failures;
    private final String nativeMenu;
    private final boolean nativeMenuClosed;

    /**
     * Creates the result of a closing without failures.
     *
     * @param aClosed - titles of the closed dialogs
     * @param aStillOpen - titles of the dialogs, that stayed open
     */
    public ClosedDialogs(List<String> aClosed, List<String> aStillOpen) {
        this(aClosed, aStillOpen, Collections.<Failure> emptyList());
    }

    /**
     * Creates the result.
     *
     * @param aClosed - titles of the closed dialogs
     * @param aStillOpen - titles of the dialogs, that stayed open, those, whose
     *        closing failed, included
     * @param aFailures - the dialogs, whose closing threw an exception
     */
    public ClosedDialogs(List<String> aClosed, List<String> aStillOpen, List<Failure> aFailures) {
        this(aClosed, aStillOpen, aFailures, null, false);
    }

    private ClosedDialogs(List<String> aClosed, List<String> aStillOpen, List<Failure> aFailures, String aNativeMenu, boolean aNativeMenuClosed) {
        closed = Collections.unmodifiableList(new ArrayList<>(aClosed));
        stillOpen = Collections.unmodifiableList(new ArrayList<>(aStillOpen));
        failures = Collections.unmodifiableList(new ArrayList<>(aFailures));
        nativeMenu = aNativeMenu;
        nativeMenuClosed = aNativeMenuClosed;
    }

    /**
     * Returns the titles of the dialogs, that are closed.
     *
     * @return titles, children before their parent; a question, that a dialog
     *         asked, while it closed, after the dialog
     */
    public List<String> getClosed() {
        return closed;
    }

    /**
     * Returns the titles of the dialogs, that stayed open.
     *
     * @return titles, children before their parent; a question, that a dialog
     *         asked, while it closed, after the dialog
     */
    public List<String> getStillOpen() {
        return stillOpen;
    }

    /**
     * Returns the dialogs, whose closing threw an exception, e.g. a listener of
     * the plug-in under test: they count as still open.
     *
     * @return the failures in the order of the closing
     */
    public List<Failure> getFailures() {
        return failures;
    }

    /**
     * Returns a copy with the native menu, that was open before the dialogs:
     * ui_replay closes it first, because every action is refused, while it is
     * open.
     *
     * @param anItems - the texts of the items of the menu, or
     *        <code>null</code>, if no native menu was open
     * @param aClosed - <code>true</code>, if the menu is closed now
     * @return the copy
     */
    public ClosedDialogs withNativeMenu(String anItems, boolean aClosed) {
        return new ClosedDialogs(closed, stillOpen, failures, anItems, aClosed);
    }

    /**
     * Returns the items of the native menu, that was open before the dialogs.
     *
     * @return the texts of its items or <code>null</code>, if no native menu
     *         was open
     */
    public String getNativeMenu() {
        return nativeMenu;
    }

    /**
     * Returns whether the native menu, that was open, is closed now.
     *
     * @return <code>true</code>, if it is closed
     */
    public boolean isNativeMenuClosed() {
        return nativeMenuClosed;
    }

    /**
     * A dialog, whose closing threw an exception.
     */
    public static final class Failure {

        private final String title;
        private final Throwable exception;

        /**
         * Creates the failure.
         *
         * @param aTitle - title of the dialog
         * @param anException - the exception of the closing
         */
        public Failure(String aTitle, Throwable anException) {
            title = aTitle;
            exception = anException;
        }

        public String getTitle() {
            return title;
        }

        public Throwable getException() {
            return exception;
        }

        /**
         * Describes the exception like the result of a tool, that fails with
         * it: its class and its message, then each cause in a line "Caused by:
         * ...".
         *
         * @return the description
         */
        public String describe() {

            StringBuilder text = new StringBuilder(String.valueOf(exception));
            // A cause may name an earlier exception of the chain again.
            Set<Throwable> described = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
            described.add(exception);
            for (Throwable cause = exception.getCause(); cause != null && described.add(cause); cause = cause.getCause()) {
                text.append("\nCaused by: ").append(cause); //$NON-NLS-1$
            }

            return text.toString();
        }
    }
}
