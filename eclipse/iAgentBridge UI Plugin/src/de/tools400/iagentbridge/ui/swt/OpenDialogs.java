/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;

import de.tools400.iagentbridge.ui.model.ClosedDialogs;

/**
 * Closes open dialogs like Cancel: for ui_close all of them, before the
 * workbench closes - IWorkbench.close() waits in an event loop for the
 * operation of a dialog, e.g. the connect of RSE with its progress dialog,
 * which waits for the sign-on, so the test instance would not end -, and for
 * ui_replay those, that a script opened, after it failed or stopped, so that
 * the next script begins in a clean state.
 */
public final class OpenDialogs {

    /**
     * Styles of a modal shell; only a modal dialog runs an event loop of its
     * own
     */
    private static final int MODAL = SWT.APPLICATION_MODAL | SWT.PRIMARY_MODAL | SWT.SYSTEM_MODAL;

    /**
     * Pause between two looks for a question, that a dialog asks, while it
     * closes
     */
    private static final int QUESTION_POLL_MILLIS = 100;

    /** Looks for questions while one dialog closes: 5 s */
    private static final int MAX_QUESTION_POLLS = 50;

    private OpenDialogs() {
    }

    /**
     * Notes the visible shells and an open native dialog before an action. Runs
     * in the UI thread, like the returned check.
     *
     * @param aDisplay - the display
     * @return the check, whether a dialog is open, that was not open before: a
     *         modal shell or one with a title bar - not a popup, e.g. of
     *         content assist -, or a native dialog, which it also describes
     */
    public static Check watch(Display aDisplay) {

        List<Shell> before = ShellPicker.visibleShells(aDisplay);
        Dialog nativeBefore = NativeDialogs.find(aDisplay);
        return new Check() {

            @Override
            public boolean getAsBoolean() {
                if (findNewNativeDialog() != null) {
                    return true;
                }
                for (Shell shell : ShellPicker.visibleShells(aDisplay)) {
                    if (!before.contains(shell) && (shell.getStyle() & (MODAL | SWT.TITLE)) != 0) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public String describeNativeDialog() {
                Dialog nativeDialog = findNewNativeDialog();
                return nativeDialog == null ? null : NativeDialogs.describe(nativeDialog);
            }

            private Dialog findNewNativeDialog() {
                Dialog nativeDialog = NativeDialogs.find(aDisplay);
                return nativeDialog == nativeBefore ? null : nativeDialog;
            }
        };
    }

    /**
     * Closes the modal shells of a display like the close button of their title
     * bar, the children before their parent: a JFace dialog answers the event
     * Close with Cancel, but it returns OK, if its shell is only disposed
     * together with its parent. Shells, that are not modal, e.g. the hidden
     * shells of the workbench, stay. Runs in the UI thread.
     *
     * @param aDisplay - the display
     */
    public static void close(Display aDisplay) {

        if (aDisplay.isDisposed()) {
            return;
        }

        for (Shell shell : aDisplay.getShells()) {
            if (!shell.isDisposed() && shell.getParent() == null) {
                close(shell);
            }
        }
    }

    /**
     * Closes the modal shells, that were opened after a moment, like
     * {@link #close(Display)}: e.g. the dialogs of a script of ui_replay, that
     * failed. A question, that a dialog asks, while it closes, e.g. a wizard in
     * its performCancel(), is closed like ESC, so it answers No or Cancel: the
     * event loop of the question would wait for the user else. It looks for
     * questions for 5 s after the start of the closing of each dialog; a later
     * question waits for the user. A dialog, whose closing throws an exception,
     * e.g. a listener of the plug-in under test or a question, that it asks,
     * counts as still open, and the closing goes on with the other dialogs.
     * Runs in the UI thread.
     *
     * @param aDisplay - the display
     * @param aBefore - the shells of the display at that moment
     * @return the titles of the closed shells, questions included, and of
     *         those, that refused the event Close and stayed open, e.g. a
     *         wizard, whose performCancel() returns false, and the dialogs,
     *         whose closing threw an exception, with it
     */
    public static ClosedDialogs closeOpenedSince(Display aDisplay, Collection<Shell> aBefore) {

        List<Shell> shells = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        // Shell does not override equals(): the keys are compared by identity.
        Map<Shell, ClosedDialogs.Failure> failures = new LinkedHashMap<>();
        if (!aDisplay.isDisposed()) {
            for (Shell shell : aDisplay.getShells()) {
                if (!shell.isDisposed() && shell.getParent() == null) {
                    closeOpenedSince(shell, aBefore, shells, titles, failures);
                }
            }
        }

        // Checked after all shells: a child, that refused the event Close, is
        // disposed together with its parent.
        List<String> closed = new ArrayList<>();
        List<String> stillOpen = new ArrayList<>();
        for (int i = 0; i < shells.size(); i++) {
            if (shells.get(i).isDisposed() && !failures.containsKey(shells.get(i))) {
                closed.add(titles.get(i));
            } else {
                stillOpen.add(titles.get(i));
            }
        }

        return new ClosedDialogs(closed, stillOpen, new ArrayList<>(failures.values()));
    }

    private static void closeOpenedSince(Shell aShell, Collection<Shell> aBefore, List<Shell> aShells, List<String> aTitles,
        Map<Shell, ClosedDialogs.Failure> aFailures) {

        for (Shell child : aShell.getShells()) {
            if (!child.isDisposed() && child.getParent() == aShell) {
                closeOpenedSince(child, aBefore, aShells, aTitles, aFailures);
            }
        }

        if (!aShell.isDisposed() && isModal(aShell) && !aBefore.contains(aShell)) {
            // The title is read before: a disposed shell has none.
            String title = aShell.getText();
            aShells.add(aShell);
            aTitles.add(title);
            QuestionCloser questions = new QuestionCloser(aShell.getDisplay(), aShells, aTitles);
            questions.start();
            try {
                aShell.close();
            } catch (RuntimeException | LinkageError e) {
                // E.g. performCancel() of a wizard of the plug-in under test:
                // the other dialogs are closed all the same.
                aFailures.put(aShell, new ClosedDialogs.Failure(title, e));
            } finally {
                questions.stop();
            }
        }
    }

    private static boolean isModal(Shell aShell) {
        return (aShell.getStyle() & MODAL) != 0;
    }

    private static void close(Shell aShell) {

        // getShells() returns all descendants: visit the direct children only.
        for (Shell child : aShell.getShells()) {
            if (!child.isDisposed() && child.getParent() == aShell) {
                close(child);
            }
        }

        if (!aShell.isDisposed() && isModal(aShell)) {
            aShell.close();
        }
    }

    /**
     * The check after an action, whether it opened a dialog. Runs in the UI
     * thread.
     */
    @FunctionalInterface
    public interface Check extends BooleanSupplier {

        /**
         * Returns whether a dialog is open, that was not open before the
         * action.
         *
         * @return <code>true</code>, if one is open
         */
        @Override
        boolean getAsBoolean();

        /**
         * Describes the native dialog, that is open and was not before the
         * action, e.g. a message box with its text: as
         * {@link NativeDialogs#describe}. By default none.
         *
         * @return the description, or <code>null</code>, if no new native
         *         dialog is open or it has no title
         */
        default String describeNativeDialog() {
            return null;
        }
    }

    /**
     * Closes the modal shells, that open, while a dialog closes, like ESC: the
     * questions, that the dialog asks in an event loop of their own. It looks
     * with a timer, which runs only in such an event loop, and closes each
     * shell once.
     */
    private static final class QuestionCloser implements Runnable {

        private final Display display;
        private final List<Shell> shells;
        private final List<String> titles;
        private final Set<Shell> known = Collections.newSetFromMap(new IdentityHashMap<Shell, Boolean>());
        private boolean active;
        private int polls;

        QuestionCloser(Display aDisplay, List<Shell> aShells, List<String> aTitles) {
            display = aDisplay;
            shells = aShells;
            titles = aTitles;
        }

        /**
         * Notes the shells before the dialog closes and starts to look.
         */
        void start() {
            known.addAll(Arrays.asList(display.getShells()));
            active = true;
            display.timerExec(QUESTION_POLL_MILLIS, this);
        }

        /**
         * Stops to look, after the dialog has closed or refused it.
         */
        void stop() {
            active = false;
            if (!display.isDisposed()) {
                display.timerExec(-1, this);
            }
        }

        @Override
        public void run() {

            if (!active || display.isDisposed()) {
                return;
            }

            // Again first: a question may ask a question in its turn.
            polls++;
            if (polls < MAX_QUESTION_POLLS) {
                display.timerExec(QUESTION_POLL_MILLIS, this);
            }

            for (Shell shell : display.getShells()) {
                if (!shell.isDisposed() && isModal(shell) && known.add(shell)) {
                    shells.add(shell);
                    titles.add(shell.getText());
                    shell.close();
                }
            }
        }
    }
}
