/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.Deadline;
import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;
import de.tools400.iagentbridge.ui.model.Scope;
import de.tools400.iagentbridge.ui.preferences.UiPreferences;
import de.tools400.iagentbridge.ui.swt.ActionRejectedException;
import de.tools400.iagentbridge.ui.swt.ActionTarget;
import de.tools400.iagentbridge.ui.swt.ForegroundGuard;
import de.tools400.iagentbridge.ui.swt.ListenerFailedException;
import de.tools400.iagentbridge.ui.swt.ListenerFailures;
import de.tools400.iagentbridge.ui.swt.NativeMenus;
import de.tools400.iagentbridge.ui.swt.OpenDialogs;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThread.Outcome;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;
import de.tools400.iagentbridge.ui.swt.WorkbenchScopeFinder;

/**
 * A UI tool, that acts in the test instance: it checks its target, records the
 * action in the journal and sends the events in one runnable of the UI thread,
 * and then returns the snapshot of the active shell.
 * <ol>
 * <li>{@link #prepare(JsonObject)} checks the arguments outside of the UI
 * thread.</li>
 * <li>The action runs with {@link UiThread#act}: it may open a modal dialog and
 * not return, while the UI thread answers.</li>
 * <li>A snapshot of the active shell follows, unless the argument 'snapshot' is
 * false. It runs after all code, that the action passed to the UI thread with
 * asyncExec.</li>
 * </ol>
 * All work of a call in the UI thread shares one deadline, so that the
 * forwarding never gives up before the test instance.
 */
public abstract class AbstractActionTool extends AbstractUiTool {

    /** Time, that an action has for all its work in the UI thread */
    protected static final int ACTION_DEADLINE_SECONDS = 20;

    /** End of the description of every action */
    protected static final String ACTION_SUFFIX = " Returns the snapshot of the active shell afterwards, unless 'snapshot' is false. " //$NON-NLS-1$
        + "The events are sent like SWTBot does it, without the mouse and the keyboard of the operating system." //$NON-NLS-1$
        + DESCRIPTION_SUFFIX;

    /** Schema of the argument 'snapshot', a property of every action */
    protected static final String SNAPSHOT_PROPERTY = "\"snapshot\":{\"type\":\"boolean\",\"description\":" //$NON-NLS-1$
        + "\"Return the snapshot of the active shell after the action. Default: true.\"}"; //$NON-NLS-1$

    private static final long ACTION_WAIT_MILLIS = 1000;

    /**
     * Text for ui_menu and ui_key with 'nativeMenu', if no native menu is open
     */
    protected static final String NO_NATIVE_MENU = "No native menu is open. Take a snapshot."; //$NON-NLS-1$

    /**
     * Result of the entry of an action, that opened a dialog, whose prepared
     * answer did not fit
     */
    static final String DIALOG_DID_NOT_FIT = "The action opened a dialog, that did not fit the answer of ui_file_dialog."; //$NON-NLS-1$

    /**
     * Result of the entry of an action, that opened a message box, whose
     * prepared answer did not fit
     */
    static final String MESSAGE_BOX_DID_NOT_FIT = "The action opened a message box, that did not fit the answer of ui_message_box."; //$NON-NLS-1$

    /** The two ways to operate an open native menu */
    private static final String NATIVE_MENU_WAYS = "Select an item with ui_menu and 'nativeMenu': true, or close it with ui_key ESC and " //$NON-NLS-1$
        + "'nativeMenu': true."; //$NON-NLS-1$

    @Override
    protected final McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {

        Display display = getDisplay();
        return execute(anArguments, display, UiThread.executor(display), () -> startGuard(display), () -> NativeMenus.describe(display),
            () -> OpenDialogs.watch(display));
    }

    /**
     * Starts the guard for the foreground. Runs in the UI thread.
     *
     * @return the code, that stops the guard in the UI thread, or
     *         <code>null</code>, if the guard is not needed
     */
    private static Runnable startGuard(Display aDisplay) {
        ForegroundGuard guard = ForegroundGuard.start(aDisplay);
        return guard.isActive() ? guard::stop : null;
    }

    /**
     * Runs the tool without the query of an open native menu, as in a unit test
     * without a display. An action, that does not return, counts as one, that
     * opened a dialog.
     *
     * @param anArguments - arguments of the tool
     * @param aDisplay - display of the test instance
     * @param anUi - passes code to the UI thread
     * @param aGuard - starts the guard for the foreground in the UI thread, if
     *        the dialogs of actions are kept behind the other windows, and
     *        returns the code, that stops it, or <code>null</code>
     * @return result of the tool
     * @throws Exception if an action, that is not recorded, fails unexpectedly,
     *         or the thread is interrupted; a recorded one, that fails
     *         otherwise, returns an error with the number of its entry
     */
    McpToolResult execute(JsonObject anArguments, Display aDisplay, Executor anUi, Supplier<Runnable> aGuard) throws Exception {
        return execute(anArguments, aDisplay, anUi, aGuard, () -> null);
    }

    /**
     * Runs the tool like
     * {@link #execute(JsonObject, Display, Executor, Supplier)}, with the query
     * of an open native menu: while one is open, the actions are refused,
     * except those for the menu; after the action the result names a native
     * menu, that is open. An action, that does not return, counts as one, that
     * opened a dialog.
     *
     * @param anArguments - arguments of the tool
     * @param aDisplay - display of the test instance
     * @param anUi - passes code to the UI thread
     * @param aGuard - starts the guard for the foreground in the UI thread, if
     *        the dialogs of actions are kept behind the other windows, and
     *        returns the code, that stops it, or <code>null</code>
     * @param aNativeMenu - returns in the UI thread the items of the native
     *        menu, that is open on the screen, or <code>null</code>, if none is
     *        open
     * @return result of the tool
     * @throws Exception if an action, that is not recorded, fails unexpectedly,
     *         or the thread is interrupted; a recorded one, that fails
     *         otherwise, returns an error with the number of its entry
     */
    McpToolResult execute(JsonObject anArguments, Display aDisplay, Executor anUi, Supplier<Runnable> aGuard, Supplier<String> aNativeMenu)
        throws Exception {
        return execute(anArguments, aDisplay, anUi, aGuard, aNativeMenu, () -> () -> true);
    }

    /**
     * Runs the tool like
     * {@link #execute(JsonObject, Display, Executor, Supplier, Supplier)}, with
     * the check, whether an action, that does not return, opened a dialog.
     *
     * @param anArguments - arguments of the tool
     * @param aDisplay - display of the test instance
     * @param anUi - passes code to the UI thread
     * @param aGuard - starts the guard for the foreground in the UI thread
     * @param aNativeMenu - returns in the UI thread the items of the native
     *        menu, that is open on the screen, or <code>null</code>
     * @param aDialogs - notes in the UI thread the open dialogs before the
     *        action and returns the check, that tells in the UI thread, whether
     *        another one is open, and describes a new native dialog
     * @return result of the tool
     * @throws Exception if an action, that is not recorded, fails unexpectedly,
     *         or the thread is interrupted
     */
    McpToolResult execute(JsonObject anArguments, Display aDisplay, Executor anUi, Supplier<Runnable> aGuard, Supplier<String> aNativeMenu,
        Supplier<OpenDialogs.Check> aDialogs) throws Exception {

        Action action;
        boolean snapshot;
        boolean keepDialogsBehind;
        try {
            action = prepare(anArguments);
            snapshot = UiArguments.getBoolean(anArguments, UiArguments.ARGUMENT_SNAPSHOT, isSnapshotDefault());
            keepDialogsBehind = isKeepDialogsBehind(anArguments);
        } catch (IllegalArgumentException e) {
            return error(e.getMessage());
        }

        ActionEnvironment environment = new ActionEnvironment(aDisplay, anUi, Deadline.inSeconds(getDeadlineSeconds(anArguments)),
            keepDialogsBehind ? aGuard : () -> null, aNativeMenu, aDialogs);
        try {
            action.prelude(environment);
        } catch (ActionRejectedException | IllegalArgumentException | ListenerFailedException e) {
            return error(e.getMessage());
        } catch (UiThreadBusyException e) {
            return error("Not executed - " + e.getMessage() + ". The action will not run; repeat it, when the test instance answers again."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        GuardSlot guard = new GuardSlot(anUi);
        try {
            return act(action, new ActionContext(getName(), UiArguments.forJournal(anArguments), !UiArguments.isReplay(anArguments)), guard, snapshot,
                environment);
        } finally {
            guard.end();
        }
    }

    /**
     * Returns whether the dialogs of actions are kept behind the other windows:
     * as the RDi, that forwards the call, says, or else as the preferences of
     * the test instance say.
     */
    private static boolean isKeepDialogsBehind(JsonObject anArguments) {

        JsonElement forwarded = anArguments.get(UiArguments.ARGUMENT_KEEP_DIALOGS_BEHIND);
        if (forwarded == null || forwarded.isJsonNull()) {
            return UiPreferences.isKeepDialogsBehind();
        }

        return UiArguments.getBoolean(anArguments, UiArguments.ARGUMENT_KEEP_DIALOGS_BEHIND, false);
    }

    /**
     * Runs the action and returns its result with the snapshot. If the dialogs
     * of actions are kept behind the other windows, the guard starts in the
     * runnable of the action; the caller stops it. An unexpected exception of a
     * recorded action is an error with the number of its entry; that of an
     * action, that was not recorded, ends the call. The failures of earlier
     * actions are taken only for a result, so that they stay for the next tool,
     * if this one ends with an exception, and before the snapshot, so that the
     * failure of this action, that ends during the snapshot, is reported by the
     * next tool, not as an earlier one by this tool. While a native menu is
     * open, an action, that is not for the menu, is refused, before it does
     * anything; a native menu, that is open after the action, is named in the
     * result and marks the entry of the action. The result names the file and
     * directory dialogs and the message boxes, that took a prepared answer, and
     * without a snapshot the answers, that are still prepared; a dialog or a
     * message box, that the action opened and whose answer did not fit, fails
     * it.
     */
    private static McpToolResult act(Action anAction, ActionContext aContext, GuardSlot aGuard, boolean aSnapshot, ActionEnvironment anEnvironment)
        throws Exception {

        Display display = anEnvironment.getDisplay();
        Executor ui = anEnvironment.getUi();
        Deadline deadline = anEnvironment.getDeadline();
        ActionWatch watch = new ActionWatch();
        DialogAnswers dialogs = getDialogAnswers();
        MessageBoxAnswers messageBoxes = getMessageBoxAnswers();
        int mismatches = dialogs.getMismatches();
        int messageBoxMismatches = messageBoxes.getMismatches();
        Outcome<String> outcome;
        try {
            outcome = UiThread.act(ui, deadline, ACTION_WAIT_MILLIS, () -> watch.run(anEnvironment, () -> {
                aGuard.start(anEnvironment);
                if (!anAction.isForNativeMenu()) {
                    refuseWhileNativeMenuIsOpen(anEnvironment);
                }
                return ListenerFailures.run(display, () -> anAction.perform(aContext));
            }), aContext::lateEnd);
        } catch (ListenerFailedException e) {
            aContext.failed(e.getCause());
            StringBuilder snapshot = new StringBuilder();
            String nativeMenu = readAfterAction(snapshot, aSnapshot, anEnvironment, watch);
            return error(aContext, resultText(anAction, aContext, e.getMessage(), nativeMenu, watch) + snapshot);
        } catch (ActionRejectedException | IllegalArgumentException e) {
            // Thrown before the action is recorded: nothing was done. Thrown
            // after it - ESC, that did not close its shell, a missing item of a
            // context menu, a command, that is not enabled - the journal shows
            // the error.
            aContext.failed(e);
            return error(aContext, e.getMessage());
        } catch (InterruptedException e) {
            // The server stops: the exception ends the call.
            aContext.failed(e);
            throw e;
        } catch (Exception | LinkageError e) {
            if (aContext.getEntry() == null) {
                // Not recorded: the server reports and logs the exception.
                throw e;
            }
            return failedAfterRecord(aContext.getTool(), aContext.getEntry(), e);
        }

        String returned;
        switch (outcome.getKind()) {
        case DONE:
            aContext.done();
            returned = String.valueOf(outcome.getValue());
            break;
        case NOT_RETURNED:
            returned = null;
            break;
        case STILL_RUNNING:
            return error(aContext,
                "UI thread busy for " + outcome.getSeconds() + " s - the action is still running. Do not repeat it; take a snapshot later."); //$NON-NLS-1$ //$NON-NLS-2$
        default:
            return error(aContext, "Not executed - UI thread busy for " + outcome.getSeconds() //$NON-NLS-1$
                + " s. The action will not run; repeat it, when the test instance answers again."); //$NON-NLS-1$
        }

        String pending = takePendingFailures();
        // After the failures: the function counts an answer, that did not fit,
        // before it adds the failure.
        boolean dialogDidNotFit = returned != null && dialogs.getMismatches() != mismatches;
        boolean messageBoxDidNotFit = returned != null && messageBoxes.getMismatches() != messageBoxMismatches;
        StringBuilder snapshot = new StringBuilder();
        String nativeMenu = readAfterAction(snapshot, aSnapshot, anEnvironment, watch);
        String prepared = aSnapshot ? "" : DialogAnswers.describe(dialogs.getPrepared()) + MessageBoxAnswers.describe(messageBoxes.getPrepared()); //$NON-NLS-1$
        String text = aContext.journalLine() + pending + resultText(anAction, aContext, returned, nativeMenu, watch)
            + dialogLines(dialogs.takeReports() + messageBoxes.takeReports() + prepared) + snapshot;

        if (dialogDidNotFit || messageBoxDidNotFit) {
            String reason = dialogDidNotFit ? DIALOG_DID_NOT_FIT : MESSAGE_BOX_DID_NOT_FIT;
            if (dialogDidNotFit && messageBoxDidNotFit) {
                reason += " " + MESSAGE_BOX_DID_NOT_FIT; //$NON-NLS-1$
            }
            aContext.failed(new IllegalStateException(reason));
            return McpToolResult.error(text);
        }

        return McpToolResult.success(text);
    }

    /**
     * Returns the lines about the dialogs for the result of an action.
     *
     * @param aLines - the reports of the dialogs and the prepared answers, each
     *        line ending with a line feed, or an empty text
     * @return the lines, each after a line feed, or an empty text
     */
    static String dialogLines(String aLines) {
        return aLines.isEmpty() ? "" : "\n" + aLines.substring(0, aLines.length() - 1); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the text of the result of an action without the snapshot, and
     * marks the entry of an action, that is not for the native menu, if a
     * native menu is open after it.
     *
     * @param anAction - the action
     * @param aContext - the context, that recorded it
     * @param aReturned - what the action returned or the text of its failure,
     *        or <code>null</code>, if it has not returned yet
     * @param aNativeMenu - the items of the native menu, that is open after the
     *        action, or <code>null</code>
     * @param aWatch - the watch of the action
     * @return text
     */
    private static String resultText(Action anAction, ActionContext aContext, String aReturned, String aNativeMenu, ActionWatch aWatch) {

        if (aNativeMenu != null && !anAction.isForNativeMenu()) {
            aContext.openedNativeMenu();
        }

        if (aReturned != null) {
            return aNativeMenu == null ? aReturned : aReturned + '\n' + openedNativeMenu(aNativeMenu);
        }
        if (aNativeMenu != null) {
            return "The action has not returned yet - a native menu is open: " + aNativeMenu + ". " + NATIVE_MENU_WAYS; //$NON-NLS-1$ //$NON-NLS-2$
        }

        return aWatch.describeAction();
    }

    /**
     * Refuses an action or a step, while a native menu is open: the events of
     * the UI tools do not reach it. Runs in the UI thread.
     *
     * @throws ActionRejectedException if a native menu is open
     */
    private static void refuseWhileNativeMenuIsOpen(ActionEnvironment anEnvironment) throws ActionRejectedException {
        String nativeMenu = anEnvironment.getNativeMenu();
        if (nativeMenu != null) {
            throw new ActionRejectedException(nativeMenuIsOpen(nativeMenu));
        }
    }

    /**
     * Returns the text for an action, that is refused, while a native menu is
     * open.
     *
     * @param anItems - the texts of the items of the menu
     * @return text
     */
    static String nativeMenuIsOpen(String anItems) {
        return "A native menu is open: " + anItems + ". " + NATIVE_MENU_WAYS; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the text for an action, after which a native menu is open.
     *
     * @param anItems - the texts of the items of the menu
     * @return text
     */
    static String openedNativeMenu(String anItems) {
        return "The action opened a native menu: " + anItems + ". " + NATIVE_MENU_WAYS; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns an action for the open native menu: it runs, while the menu is
     * open, and a native menu, that is open after it, does not mark its entry.
     *
     * @param anAction - the action, that operates the menu
     * @return the action for the native menu
     */
    protected static Action forNativeMenu(Action anAction) {
        return new Action() {

            @Override
            public String perform(ActionContext aContext) throws Exception {
                return anAction.perform(aContext);
            }

            @Override
            public boolean isForNativeMenu() {
                return true;
            }
        };
    }

    /**
     * Returns an error with the failures of earlier actions in front.
     */
    private static McpToolResult error(String aText) {
        return McpToolResult.error(takePendingFailures() + aText);
    }

    /**
     * Returns an error of an action with its number in the journal, if it was
     * recorded, and the failures of earlier actions in front.
     */
    private static McpToolResult error(ActionContext aContext, String aText) {
        return McpToolResult.error(aContext.journalLine() + takePendingFailures() + aText);
    }

    /**
     * Runs a step of the prelude of an action in the UI thread, like the action
     * itself, with a guard for the foreground, if the dialogs are kept behind
     * the other windows. A step, that does not end within the wait, ends the
     * action; while a native menu is open, the step is refused.
     *
     * @param anEnvironment - the environment of the action
     * @param aDescription - the step, for messages, e.g. "Expanding 'General'"
     * @param aStep - the step, that runs in the UI thread
     * @return result of the step
     * @throws ActionRejectedException if the step did not end within the wait,
     *         e.g. because it opened a dialog, or a native menu is open
     * @throws Exception exception of the step
     */
    protected static <T> T step(ActionEnvironment anEnvironment, String aDescription, Callable<T> aStep) throws Exception {

        Display display = anEnvironment.getDisplay();
        GuardSlot guard = new GuardSlot(anEnvironment.getUi());
        ActionWatch watch = new ActionWatch();
        try {
            Outcome<T> outcome = UiThread.act(anEnvironment.getUi(), anEnvironment.getDeadline(), ACTION_WAIT_MILLIS,
                () -> watch.run(anEnvironment, () -> {
                    guard.start(anEnvironment);
                    refuseWhileNativeMenuIsOpen(anEnvironment);
                    return ListenerFailures.run(display, aStep);
                }), aFailure -> {
                    if (aFailure != null) {
                        getPendingFailures().add(aDescription, unwrap(aFailure));
                    }
                });
            switch (outcome.getKind()) {
            case DONE:
                return outcome.getValue();
            case NOT_RETURNED:
                watch.lookForDialog(anEnvironment);
                throw new ActionRejectedException(watch.describeStep(aDescription));
            case STILL_RUNNING:
                throw new ActionRejectedException(aDescription + ": UI thread busy for " + outcome.getSeconds() //$NON-NLS-1$
                    + " s - it is still running. Take a snapshot later."); //$NON-NLS-1$
            default:
                throw new ActionRejectedException(aDescription + " not executed - UI thread busy for " + outcome.getSeconds() //$NON-NLS-1$
                    + " s. The action will not run; repeat it, when the test instance answers again."); //$NON-NLS-1$
            }
        } finally {
            guard.end();
        }
    }

    /**
     * Checks the arguments outside of the UI thread and returns the action.
     *
     * @param anArguments - arguments of the tool
     * @return the action, that runs in the UI thread
     * @throws IllegalArgumentException if an argument is wrong
     */
    protected abstract Action prepare(JsonObject anArguments);

    /**
     * Returns whether the tool returns the snapshot of the active shell, if the
     * argument 'snapshot' is missing.
     *
     * @return <code>true</code> by default
     */
    protected boolean isSnapshotDefault() {
        return true;
    }

    /**
     * Returns the deadline of a call.
     *
     * @param anArguments - arguments of the tool
     * @return seconds, that all work of the call in the UI thread may take
     */
    protected int getDeadlineSeconds(JsonObject anArguments) {
        return ACTION_DEADLINE_SECONDS;
    }

    /**
     * Returns the failure of a listener, that ListenerFailures caught, or the
     * failure itself.
     */
    private static Throwable unwrap(Throwable aFailure) {
        return aFailure instanceof ListenerFailedException && aFailure.getCause() != null ? aFailure.getCause() : aFailure;
    }

    /**
     * Reads after the action in one runnable of the UI thread the items of an
     * open native menu and, if it is asked for, the snapshot, which it appends.
     * Without a snapshot the read lets the code run, that the action passed
     * with asyncExec. The watch of the action looks for a dialog in the same
     * runnable.
     *
     * @return the items of the native menu, that is open, or <code>null</code>
     */
    private static String readAfterAction(StringBuilder aText, boolean aSnapshot, ActionEnvironment anEnvironment, ActionWatch aWatch)
        throws Exception {

        AtomicReference<String> nativeMenu = new AtomicReference<>();
        try {
            Snapshots.Snapshot model = UiThread.read(anEnvironment.getUi(), anEnvironment.getDeadline(), () -> {
                nativeMenu.set(anEnvironment.getNativeMenu());
                aWatch.lookForDialog();
                return aSnapshot ? Snapshots.take(anEnvironment.getDisplay(), null, null) : null;
            });
            if (model != null) {
                aText.append('\n').append(model.write(Snapshots.DEFAULT_MAX_NODES, false));
            }
        } catch (UiThreadBusyException e) {
            aText.append('\n').append(snapshotBusy(e.getMessage()));
        } catch (RejectedExecutionException e) {
            aText.append('\n').append(WORKBENCH_ENDED);
        } catch (Exception e) {
            // The action ran: its result counts, not the snapshot.
            aText.append('\n').append(snapshotFailed(e));
        }

        return nativeMenu.get();
    }

    /**
     * Watches an action or a step of its prelude, that may not return, while
     * the UI thread answers: then an event loop runs within it. As a rule it is
     * that of a dialog, that the action opened; if there is none, the stack of
     * the UI thread shows, what the action waits for.
     */
    private static final class ActionWatch {

        private volatile Thread thread;
        private volatile OpenDialogs.Check dialogs;
        private volatile boolean ended;
        /** <code>null</code>, as long as nobody looked for a dialog */
        private volatile Boolean dialogOpen;
        /** The description of the native dialog, that the action opened */
        private volatile String nativeDialog;

        /**
         * Runs the action. Runs in the UI thread.
         */
        <T> T run(ActionEnvironment anEnvironment, Callable<T> anAction) throws Exception {
            thread = Thread.currentThread();
            dialogs = anEnvironment.watchDialogs();
            try {
                return anAction.call();
            } finally {
                ended = true;
            }
        }

        /**
         * Looks for a dialog, that the action opened, if it has not returned,
         * and describes a native one, e.g. a message box with its text: the
         * objects of SWT are read in the UI thread only. Runs in the UI thread.
         */
        void lookForDialog() {
            if (!ended && dialogs != null) {
                boolean open = dialogs.getAsBoolean();
                nativeDialog = open ? dialogs.describeNativeDialog() : null;
                dialogOpen = Boolean.valueOf(open);
            }
        }

        /**
         * Looks for a dialog like {@link #lookForDialog()}, called in the
         * thread of the server. If the UI thread does not answer, nobody
         * looked.
         */
        void lookForDialog(ActionEnvironment anEnvironment) throws Exception {
            try {
                UiThread.read(anEnvironment.getUi(), anEnvironment.getDeadline(), () -> {
                    lookForDialog();
                    return null;
                });
            } catch (UiThreadBusyException | RejectedExecutionException e) {
                // The text does not mention a dialog.
            }
        }

        /**
         * Describes, why the action has not returned.
         *
         * @return text, without a dialog with the stack of the UI thread
         */
        String describeAction() {
            return describe("The action", //$NON-NLS-1$
                "Operate or close the dialog; the next UI tool reports a later failure of the action.", //$NON-NLS-1$
                "Take a snapshot; the next UI tool reports a failure of it.", //$NON-NLS-1$
                "do not repeat it, take a snapshot later. The next UI tool reports a later failure of it."); //$NON-NLS-1$
        }

        /**
         * Describes, why a step of the prelude has not returned. It ends the
         * tool, so the action itself does not run.
         *
         * @param aStep - the step, e.g. "Expanding 'General'"
         * @return text, without a dialog with the stack of the UI thread
         */
        String describeStep(String aStep) {
            return describe(aStep, "The action itself will not run. Take a snapshot.", //$NON-NLS-1$
                "The action itself will not run; take a snapshot and repeat it. The next UI tool reports a failure of the step.", //$NON-NLS-1$
                "take a snapshot later. The action itself will not run; repeat it, when the step has returned."); //$NON-NLS-1$
        }

        /**
         * Describes, why the action or the step has not returned. Called in the
         * thread of the server, after the look for a dialog.
         *
         * @param aSubject - the action or the step, e.g. "The action"
         * @param aDialogHint - what to do, if a dialog is open
         * @param anEndedHint - what to do, if it has returned meanwhile
         * @param aWaitHint - what to do, if it still runs without a dialog
         * @return text, without a dialog with the stack of the UI thread
         */
        private String describe(String aSubject, String aDialogHint, String anEndedHint, String aWaitHint) {

            if (Boolean.TRUE.equals(dialogOpen)) {
                String description = nativeDialog;
                return aSubject + " has not returned yet - " + (description == null ? "a dialog" : "the native dialog " + description) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                    + " is open. " + aDialogHint; //$NON-NLS-1$
            }

            // First the stack, then the end: an action, that has not ended
            // after it, is in the stack.
            String stack = UiThread.describeStack(thread.getStackTrace());
            if (ended) {
                return aSubject + " took longer and has returned meanwhile. " + anEndedHint; //$NON-NLS-1$
            }

            return aSubject + " has not returned yet" + (dialogOpen == null ? "" : " - no dialog found, that it opened") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + ". It may wait for a long operation or hang: " + aWaitHint + " Stack of the UI thread:" + stack; //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * The guard for the foreground of a call or a step. The action starts it in
     * the UI thread, the call stops it at its end. If the call has ended
     * before, because the action began only shortly before the deadline, the
     * action stops it at once, so that no guard stays.
     */
    private static final class GuardSlot {

        private static final Runnable ENDED = () -> {
            // The call has ended.
        };

        private final Executor ui;
        private final AtomicReference<Runnable> stop = new AtomicReference<>();

        GuardSlot(Executor anUi) {
            ui = anUi;
        }

        /**
         * Starts the guard, if the environment asks for it. Runs in the UI
         * thread.
         */
        void start(ActionEnvironment anEnvironment) {
            Runnable started = anEnvironment.startGuard();
            if (started != null && !stop.compareAndSet(null, started)) {
                started.run();
            }
        }

        /**
         * Stops the guard in the UI thread at the end of the call.
         */
        void end() {
            Runnable started = stop.getAndSet(ENDED);
            if (started != null && started != ENDED) {
                try {
                    ui.execute(started);
                } catch (RejectedExecutionException e) {
                    // The display has ended, and the guard with it.
                }
            }
        }
    }

    /**
     * An action, that runs in the UI thread.
     */
    @FunctionalInterface
    protected interface Action {

        /**
         * Checks the target, records the action and sends the events. Runs in
         * the UI thread.
         *
         * @param aContext - the context, that records the action
         * @return a short text about what was done, the first line of the
         *         result
         * @throws ActionRejectedException if the target cannot be operated.
         *         Thrown before the action is recorded, nothing was done.
         *         Thrown after it, e.g. by ui_menu for a missing item of a
         *         context menu or by ui_command for a command, that is not
         *         enabled, the journal shows the error, and what the action did
         *         before stays, e.g. the selection or the active part.
         * @throws Exception if the action fails
         */
        String perform(ActionContext aContext) throws Exception;

        /**
         * Prepares the action in steps of their own, before it runs, e.g.
         * expands the levels of a path in a tree, whose children a viewer
         * creates later, when the UI thread is free. Runs in the thread of the
         * server; each step uses the UI thread with
         * {@link AbstractActionTool#step}. By default nothing.
         *
         * @param anEnvironment - the environment of the action
         * @throws ActionRejectedException if a step is not possible
         * @throws UiThreadBusyException if the UI thread does not answer
         * @throws Exception if a step fails
         */
        default void prelude(ActionEnvironment anEnvironment) throws Exception {
            // No prelude.
        }

        /**
         * Returns whether the action operates the native menu, that is open on
         * the screen: ui_menu and ui_key with 'nativeMenu'. While a native menu
         * is open, the other actions are refused. By default
         * <code>false</code>.
         *
         * @return <code>true</code> for an action for the native menu
         */
        default boolean isForNativeMenu() {
            return false;
        }
    }

    /**
     * What an action and the steps of its prelude work with: the display, the
     * UI thread, the deadline of the call and whether the dialogs of actions
     * are kept behind the other windows.
     */
    protected static final class ActionEnvironment {

        private final Display display;
        private final Executor ui;
        private final Deadline deadline;
        private final Supplier<Runnable> guard;
        private final Supplier<String> nativeMenu;
        private final Supplier<OpenDialogs.Check> dialogs;

        ActionEnvironment(Display aDisplay, Executor anUi, Deadline aDeadline, Supplier<Runnable> aGuard, Supplier<String> aNativeMenu,
            Supplier<OpenDialogs.Check> aDialogs) {
            display = aDisplay;
            ui = anUi;
            deadline = aDeadline;
            guard = aGuard;
            nativeMenu = aNativeMenu;
            dialogs = aDialogs;
        }

        public Display getDisplay() {
            return display;
        }

        /**
         * Returns the executor, that passes code to the UI thread.
         *
         * @return executor
         */
        public Executor getUi() {
            return ui;
        }

        public Deadline getDeadline() {
            return deadline;
        }

        /**
         * Starts a guard for the foreground, if the dialogs of actions are kept
         * behind the other windows. Runs in the UI thread.
         *
         * @return the code, that stops the guard in the UI thread, or
         *         <code>null</code>
         */
        Runnable startGuard() {
            return guard.get();
        }

        /**
         * Returns the items of the native menu, that is open on the screen.
         * Runs in the UI thread.
         *
         * @return the texts of its items or <code>null</code>, if no native
         *         menu is open
         */
        String getNativeMenu() {
            return nativeMenu.get();
        }

        /**
         * Notes the open dialogs before an action. Runs in the UI thread.
         *
         * @return the check, that tells in the UI thread, whether another
         *         dialog is open, and describes a new native dialog
         */
        OpenDialogs.Check watchDialogs() {
            return dialogs.get();
        }
    }

    /**
     * Records an action in the journal and keeps track of its end.
     */
    protected static final class ActionContext {

        private final String tool;
        private final String arguments;
        private final boolean recorded;
        private volatile JournalEntry entry;
        private volatile String description;

        ActionContext(String aTool, String anArguments, boolean aRecorded) {
            tool = aTool;
            arguments = anArguments;
            recorded = aRecorded;
            description = aTool;
        }

        /**
         * Records the action on a widget in the journal and activates the view
         * or editor of the widget, like a click into it. Called in the UI
         * thread, after the checks and before the events.
         *
         * @param aTarget - the target
         */
        public void record(ActionTarget aTarget) {
            record(aTarget, arguments);
        }

        /**
         * Records the action on a widget in the journal with other arguments
         * than those of the call, e.g. the weights, that ui_resize sets, in
         * place of a movement in pixels, and activates the view or editor of
         * the widget. Called in the UI thread, after the checks and before the
         * events.
         *
         * @param aTarget - the target
         * @param anArguments - the arguments for the journal
         */
        public void record(ActionTarget aTarget, String anArguments) {
            if (recorded) {
                entry = aTarget.record(getJournal(), new WorkbenchScopeFinder(), tool, anArguments);
            }
            description = tool + " " + aTarget.describe(); //$NON-NLS-1$
            aTarget.activatePart();
        }

        /**
         * Records an action without a widget, e.g. a command, in the journal.
         *
         * @param aShell - the shell, in which the action runs: a window of the
         *        workbench for a command, the shell of a menu bar
         * @param aType - type of the target, e.g. 'command'
         * @param aText - text of the target, e.g. the ID of the command
         */
        public void record(Shell aShell, String aType, String aText) {
            Scope scope = new WorkbenchScopeFinder().scopeOf(aShell);
            record(JournalTarget.of(aType, aText).inShell(aShell.getText()).inScope(scope == null ? null : scope.getText()));
        }

        /**
         * Records an action without a widget in the journal.
         *
         * @param aTarget - the target, e.g. a command with the shell and the
         *        scope, in which it runs
         */
        void record(JournalTarget aTarget) {
            if (recorded) {
                entry = getJournal().add(tool, arguments, aTarget);
            }
            description = tool + " " + aTarget.getText(); //$NON-NLS-1$
        }

        /**
         * Returns the first line of the result of a recorded action: its number
         * in the journal, from which ui_journal can start.
         *
         * @return line with a line feed, or an empty text, if the action was
         *         not recorded
         */
        String journalLine() {
            return AbstractUiTool.journalLine(entry);
        }

        /**
         * Returns the entry of the action in the journal.
         *
         * @return entry or <code>null</code>, if the action was not recorded
         */
        JournalEntry getEntry() {
            return entry;
        }

        /**
         * Returns the name of the tool of the action.
         *
         * @return name, e.g. 'ui_click'
         */
        String getTool() {
            return tool;
        }

        void done() {
            setResult(JournalEntry.OK);
        }

        /**
         * Marks the entry of the action: a native menu was open after it.
         */
        void openedNativeMenu() {
            if (entry != null) {
                entry.markOpenedNativeMenu();
            }
        }

        void failed(Throwable aFailure) {
            setResult(aFailure.toString());
        }

        /**
         * The action ended after its tool had returned.
         */
        void lateEnd(Throwable aFailure) {
            if (aFailure == null) {
                setResult(JournalEntry.OK);
            } else {
                Throwable failure = unwrap(aFailure);
                setResult(failure.toString());
                getPendingFailures().add(description, failure);
            }
        }

        private void setResult(String aResult) {
            AbstractUiTool.setResult(entry, aResult);
        }
    }
}
