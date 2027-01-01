/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.junit.Before;
import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;
import de.tools400.iagentbridge.ui.swt.ActionRejectedException;
import de.tools400.iagentbridge.ui.swt.ListenerFailedException;
import de.tools400.iagentbridge.ui.swt.OpenDialogs;

/**
 * The flow of an action without RDi: failures of earlier actions, a failing
 * snapshot and the guard for the foreground. The test lies in the package of
 * the tools, because it calls their package visible method execute(). The
 * actions run without a display.
 */
public class AbstractActionToolTest {

    private static final String EARLIER = "The earlier action ui_click w17 failed: java.lang.IllegalStateException: listener failed. The action may " //$NON-NLS-1$
        + "have run in part: check its result in a snapshot before you repeat it.\n"; //$NON-NLS-1$

    /**
     * The late failure of a file dialog "Import", that got an answer for a
     * directory
     */
    private static final String MISMATCH = "ui_file_dialog prepared the answer 'directory C:\\x' for a directory dialog, but file dialog " //$NON-NLS-1$
        + "\"Import\" (OPEN) came. The dialog was cancelled, and the answer is used up. Check the result of the action, that opened the dialog, " //$NON-NLS-1$
        + "in a snapshot, and prepare an answer, that fits the dialog, before you repeat that action."; //$NON-NLS-1$

    /** A message box with the buttons YES and NO */
    private static final MessageBoxAnswers.Request YES_NO = new MessageBoxAnswers.Request("Perspektive anpassen", //$NON-NLS-1$
        "Die Aktionsgruppe ist nicht verfuegbar.", "ICON_WARNING", Arrays.asList("YES", "NO")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

    /** A snapshot of a wait, without regular expression characters */
    private static final String SNAPSHOT = "shell Preferences w1 modal active"; //$NON-NLS-1$

    /** The hint after the end of the workbench or the display */
    private static final String INSTANCE_RUNS = "list_launches shows, whether the test instance runs; start_launch starts it again."; //$NON-NLS-1$

    /**
     * The items of an open native menu, as the query of the tools returns them
     */
    private static final String MENU = "'Close', 'Close Others' (disabled), 'Size >'"; //$NON-NLS-1$

    /** The two ways to operate an open native menu */
    private static final String MENU_WAYS = "Select an item with ui_menu and 'nativeMenu': true, or close it with ui_key ESC and " //$NON-NLS-1$
        + "'nativeMenu': true."; //$NON-NLS-1$

    @Before
    public void setUp() {
        AbstractUiTool.takePendingFailures();
        AbstractUiTool.getDialogAnswers().clear();
        AbstractUiTool.getDialogAnswers().takeReports();
        AbstractUiTool.getMessageBoxAnswers().clear();
        AbstractUiTool.getMessageBoxAnswers().takeReports();
    }

    /**
     * The result of an action names the dialog, that took a prepared answer,
     * and without a snapshot the answers, that are still prepared.
     */
    @Test
    public void testAnsweredDialog() throws Exception {

        DialogAnswers answers = AbstractUiTool.getDialogAnswers();
        answers.add(DialogAnswers.Answer.of(DialogAnswers.Kind.FILE, Arrays.asList("C:\\x\\a.dmp"))); //$NON-NLS-1$
        answers.add(DialogAnswers.Answer.cancel(DialogAnswers.Kind.DIRECTORY));
        TestTool tool = new TestTool(aContext -> {
            openDialog(DialogAnswers.Request.file("Import", false, false, "C:\\y", null, new String[] { "*.dmp" }, false)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            return "Clicked button \"Browse...\" [w20]."; //$NON-NLS-1$
        });
        McpToolResult result = tool.execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        assertFalse(result.getText(), result.isError());
        assertEquals("Clicked button \"Browse...\" [w20].\n" //$NON-NLS-1$
            + "File dialog \"Import\" (OPEN, filters *.dmp, path C:\\y) answered with C:\\x\\a.dmp - warning: C:\\x\\a.dmp does not exist\n" //$NON-NLS-1$
            + "prepared dialog answer: cancel the directory dialog", result.getText()); //$NON-NLS-1$
    }

    /**
     * A dialog of the other kind, that the action opened, is cancelled and
     * fails the action, so that a step of a script fails; the late failure,
     * that the function adds, says why, without calling the action an earlier
     * one. A dialog, that opens after its action, the next action reports at
     * the top of its result, but it does not fail.
     */
    @Test
    public void testDialogOfTheOtherKindFailsTheAction() throws Exception {

        AbstractUiTool.getDialogAnswers().add(DialogAnswers.Answer.of(DialogAnswers.Kind.DIRECTORY, Arrays.asList("C:\\x"))); //$NON-NLS-1$
        TestTool tool = new TestTool(aContext -> {
            openDialog(DialogAnswers.Request.file("Import", false, false, null, null, null, false)); //$NON-NLS-1$
            return "Clicked button \"Browse...\" [w20]."; //$NON-NLS-1$
        });
        McpToolResult result = tool.execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        assertTrue(result.getText(), result.isError());
        assertEquals(MISMATCH + "\n" //$NON-NLS-1$
            + "Clicked button \"Browse...\" [w20].\n" //$NON-NLS-1$
            + "File dialog \"Import\" (OPEN) cancelled: the prepared answer 'directory C:\\x' does not fit", result.getText()); //$NON-NLS-1$
        assertTrue(AbstractUiTool.getDialogAnswers().getPrepared().isEmpty());

        // The next action, that opens no dialog, passes.
        result = new TestTool(aContext -> "Clicked").execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, //$NON-NLS-1$ //$NON-NLS-2$
            () -> null);
        assertFalse(result.getText(), result.isError());
        assertEquals("Clicked", result.getText()); //$NON-NLS-1$

        // A dialog, that an earlier action opened after its end.
        AbstractUiTool.getDialogAnswers().add(DialogAnswers.Answer.of(DialogAnswers.Kind.DIRECTORY, Arrays.asList("C:\\x"))); //$NON-NLS-1$
        openDialog(DialogAnswers.Request.file("Import", false, false, null, null, null, false)); //$NON-NLS-1$
        result = new TestTool(aContext -> "Clicked").execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, //$NON-NLS-1$ //$NON-NLS-2$
            () -> null);
        assertFalse(result.getText(), result.isError());
        assertEquals(MISMATCH + "\nClicked\n" //$NON-NLS-1$
            + "File dialog \"Import\" (OPEN) cancelled: the prepared answer 'directory C:\\x' does not fit", result.getText()); //$NON-NLS-1$
    }

    /**
     * The result of an action names the file dialog and the message box, that
     * took a prepared answer, each from its own queue, and without a snapshot
     * the answers of both, that are still prepared.
     */
    @Test
    public void testAnsweredMessageBox() throws Exception {

        AbstractUiTool.getDialogAnswers().add(DialogAnswers.Answer.cancel(DialogAnswers.Kind.FILE));
        AbstractUiTool.getDialogAnswers().add(DialogAnswers.Answer.cancel(DialogAnswers.Kind.DIRECTORY));
        MessageBoxAnswers boxes = AbstractUiTool.getMessageBoxAnswers();
        boxes.add(MessageBoxAnswers.Answer.of("NO", "Aktion")); //$NON-NLS-1$ //$NON-NLS-2$
        boxes.add(MessageBoxAnswers.Answer.of("OK", null)); //$NON-NLS-1$
        TestTool tool = new TestTool(aContext -> {
            openMessageBox(YES_NO);
            openDialog(DialogAnswers.Request.file("Import", false, false, null, null, null, false)); //$NON-NLS-1$
            return "Clicked"; //$NON-NLS-1$
        });
        McpToolResult result = tool.execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        assertFalse(result.getText(), result.isError());
        assertEquals("Clicked\n" //$NON-NLS-1$
            + "File dialog \"Import\" (OPEN) cancelled\n" //$NON-NLS-1$
            + "Message box \"Perspektive anpassen\" (ICON_WARNING; YES, NO): \"Die Aktionsgruppe ist nicht verfuegbar.\" answered with NO\n" //$NON-NLS-1$
            + "prepared dialog answer: cancel the directory dialog\n" //$NON-NLS-1$
            + "prepared message box answer: OK", result.getText()); //$NON-NLS-1$
    }

    /**
     * A message box, that the action opened and whose answer does not fit,
     * returns the button, that does nothing, and fails the action; the entry of
     * the action in the journal says why. The answers of ui_file_dialog stay.
     */
    @Test
    public void testMessageBoxThatDoesNotFitFailsTheAction() throws Exception {

        AbstractUiTool.getDialogAnswers().add(DialogAnswers.Answer.cancel(DialogAnswers.Kind.FILE));
        AbstractUiTool.getMessageBoxAnswers().add(MessageBoxAnswers.Answer.of("OK", null)); //$NON-NLS-1$
        TestTool tool = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("button", "Apply")); //$NON-NLS-1$ //$NON-NLS-2$
            openMessageBox(YES_NO);
            return "Clicked"; //$NON-NLS-1$
        });
        McpToolResult result = tool.execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        assertTrue(result.getText(), result.isError());
        assertTrue(result.getText(),
            result.getText()
                .matches("journal #\\d+\n" //$NON-NLS-1$
                    + "ui_message_box prepared the answer 'OK' for the next message box, but message box \"Perspektive anpassen\" .* came, which has " //$NON-NLS-1$
                    + "no button OK\\. The box returned NO, .*\n" //$NON-NLS-1$
                    + "Clicked\n" //$NON-NLS-1$
                    + "Message box \"Perspektive anpassen\" .* returned NO: the prepared answer 'OK' does not fit\n" //$NON-NLS-1$
                    + "prepared dialog answer: cancel the file dialog")); //$NON-NLS-1$
        assertEquals("java.lang.IllegalStateException: " + AbstractActionTool.MESSAGE_BOX_DID_NOT_FIT, lastEntry().getResult()); //$NON-NLS-1$
        assertEquals(1, AbstractUiTool.getDialogAnswers().getPrepared().size());
    }

    /**
     * An action, that opened a file dialog and a message box, whose answers
     * both do not fit, names both in its entry of the journal.
     */
    @Test
    public void testDialogAndMessageBoxThatDoNotFit() throws Exception {

        AbstractUiTool.getDialogAnswers().add(DialogAnswers.Answer.of(DialogAnswers.Kind.DIRECTORY, Arrays.asList("C:\\x"))); //$NON-NLS-1$
        AbstractUiTool.getMessageBoxAnswers().add(MessageBoxAnswers.Answer.of("OK", null)); //$NON-NLS-1$
        TestTool tool = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("button", "Apply")); //$NON-NLS-1$ //$NON-NLS-2$
            openDialog(DialogAnswers.Request.file("Import", false, false, null, null, null, false)); //$NON-NLS-1$
            openMessageBox(YES_NO);
            return "Clicked"; //$NON-NLS-1$
        });
        McpToolResult result = tool.execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        assertTrue(result.getText(), result.isError());
        String entry = lastEntry().getResult();
        assertTrue(entry, entry.contains(AbstractActionTool.DIALOG_DID_NOT_FIT));
        assertTrue(entry, entry.contains(AbstractActionTool.MESSAGE_BOX_DID_NOT_FIT));
    }

    /**
     * An action, that opened a native message box and does not return: the
     * result names the box with its text, as the check in the UI thread
     * describes it.
     */
    @Test
    public void testNotReturnedNamesTheNativeDialog() throws Exception {

        CountDownLatch end = new CountDownLatch(1);
        Executor threads = aRunnable -> new Thread(aRunnable).start();
        OpenDialogs.Check box = new OpenDialogs.Check() {

            @Override
            public boolean getAsBoolean() {
                return true;
            }

            @Override
            public String describeNativeDialog() {
                return "message box \"E\" (ICON_ERROR; OK): \"x\""; //$NON-NLS-1$
            }
        };
        McpToolResult result;
        try {
            result = new TestTool(aContext -> {
                await(end);
                return "Clicked"; //$NON-NLS-1$
            }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, threads, () -> null, () -> null, () -> box); //$NON-NLS-1$
        } finally {
            end.countDown();
        }

        assertEquals("The action has not returned yet - the native dialog message box \"E\" (ICON_ERROR; OK): \"x\" is open. Operate or close " //$NON-NLS-1$
            + "the dialog; the next UI tool reports a later failure of the action.", result.getText()); //$NON-NLS-1$
    }

    /**
     * Opens a message box in an action like the woven open() and the function:
     * the answer is taken, an answer, that does not fit, becomes a late
     * failure.
     */
    private static void openMessageBox(MessageBoxAnswers.Request aRequest) {
        MessageBoxAnswers.Outcome outcome = AbstractUiTool.getMessageBoxAnswers().answer(aRequest);
        if (outcome != null && outcome.getFailure() != null) {
            AbstractUiTool.getPendingFailures().addText(outcome.getFailure());
        }
    }

    /**
     * Opens a dialog in an action like the woven open() and the function: the
     * answer is taken, an answer, that does not fit, becomes a late failure.
     */
    private static void openDialog(DialogAnswers.Request aRequest) {
        DialogAnswers.Outcome outcome = AbstractUiTool.getDialogAnswers().answer(aRequest, aPath -> false);
        if (outcome != null && outcome.getFailure() != null) {
            AbstractUiTool.getPendingFailures().addText(outcome.getFailure());
        }
    }

    @Test
    public void testWrongArgumentReportsEarlierFailures() throws Exception {

        addEarlierFailure();
        McpToolResult result = new TestTool(aContext -> "Clicked").execute(arguments("{\"snapshot\":\"no\",\"keepDialogsBehind\":false}"), null, //$NON-NLS-1$ //$NON-NLS-2$
            Runnable::run, () -> null);

        assertTrue(result.isError());
        assertTrue(result.getText(), result.getText().startsWith(EARLIER));
        assertTrue(result.getText(), result.getText().contains("'snapshot'")); //$NON-NLS-1$
    }

    @Test
    public void testFailingActionKeepsEarlierFailures() throws Exception {

        addEarlierFailure();
        TestTool tool = new TestTool(aContext -> {
            throw new IllegalStateException("listener of this action failed"); //$NON-NLS-1$
        });
        try {
            tool.execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$
            fail("The exception of the action is expected."); //$NON-NLS-1$
        } catch (IllegalStateException e) {
            assertEquals("listener of this action failed", e.getMessage()); //$NON-NLS-1$
        }

        assertEquals(EARLIER, AbstractUiTool.takePendingFailures());
    }

    @Test
    public void testFailingSnapshotReturnsResult() throws Exception {

        addEarlierFailure();
        int[] clicks = new int[1];
        TestTool tool = new TestTool(aContext -> {
            clicks[0]++;
            return "Clicked button \"OK\" [w20]."; //$NON-NLS-1$
        });
        // Without a display the snapshot fails.
        McpToolResult result = tool.execute(arguments("{\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        assertEquals(1, clicks[0]);
        assertFalse(result.getText(), result.isError());
        assertTrue(result.getText(), result.getText().startsWith(EARLIER + "Clicked button \"OK\" [w20].\nNo snapshot: ")); //$NON-NLS-1$
        assertTrue(result.getText(), result.getText().endsWith(". Take one with ui_snapshot.")); //$NON-NLS-1$
    }

    @Test
    public void testBusySnapshotReturnsResult() throws Exception {

        AtomicInteger calls = new AtomicInteger();
        // The UI thread runs the action, but not the snapshot.
        Executor ui = aRunnable -> {
            if (calls.incrementAndGet() == 1) {
                aRunnable.run();
            }
        };
        McpToolResult result = new TestTool(aContext -> "Clicked button \"OK\" [w20].", 1).execute(arguments("{\"keepDialogsBehind\":false}"), //$NON-NLS-1$ //$NON-NLS-2$
            null, ui, () -> null);

        assertFalse(result.getText(), result.isError());
        assertEquals("Clicked button \"OK\" [w20].\nNo snapshot: UI thread busy for 1 s. Take one later with ui_snapshot.", result.getText()); //$NON-NLS-1$
    }

    @Test
    public void testStepNotExecuted() throws Exception {

        AbstractActionTool.Action action = new AbstractActionTool.Action() {

            @Override
            public String perform(AbstractActionTool.ActionContext aContext) {
                return "Clicked"; //$NON-NLS-1$
            }

            @Override
            public void prelude(AbstractActionTool.ActionEnvironment anEnvironment) throws Exception {
                AbstractActionTool.step(anEnvironment, "Expanding 'General'", () -> null); //$NON-NLS-1$
            }
        };
        // The UI thread runs nothing.
        Executor busy = aRunnable -> {
            // Never runs.
        };
        McpToolResult result = new TestTool(action, 1).execute(arguments("{\"keepDialogsBehind\":false}"), null, busy, () -> null); //$NON-NLS-1$

        assertTrue(result.isError());
        assertEquals("Expanding 'General' not executed - UI thread busy for 1 s. The action will not run; repeat it, when the test instance " //$NON-NLS-1$
            + "answers again.", result.getText()); //$NON-NLS-1$
    }

    @Test
    public void testGuardStartedAfterTheEndOfTheCallIsStopped() throws Exception {

        CountDownLatch callEnded = new CountDownLatch(1);
        CountDownLatch stopped = new CountDownLatch(1);
        Executor threads = aRunnable -> new Thread(aRunnable).start();
        // The action starts the guard only after the call has ended.
        Supplier<Runnable> guard = () -> {
            await(callEnded);
            return stopped::countDown;
        };

        McpToolResult result = new TestTool(aContext -> "Clicked").execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":true}"), null, //$NON-NLS-1$ //$NON-NLS-2$
            threads, guard);
        callEnded.countDown();

        assertTrue(result.getText(), result.getText().contains("a dialog is open")); //$NON-NLS-1$
        assertTrue("The guard is stopped.", stopped.await(5, TimeUnit.SECONDS)); //$NON-NLS-1$
    }

    @Test
    public void testOwnLateFailureIsNotInTheOwnResult() throws Exception {

        CountDownLatch dialogClosed = new CountDownLatch(1);
        AtomicReference<Thread> actionThread = new AtomicReference<>();
        AtomicInteger calls = new AtomicInteger();
        // 1st call: the action, 2nd: the probe, 3rd: the step after the action,
        // while which the dialog closes.
        Executor threads = aRunnable -> {
            int call = calls.incrementAndGet();
            Thread thread = new Thread(() -> {
                if (call == 3) {
                    dialogClosed.countDown();
                    join(actionThread.get());
                }
                aRunnable.run();
            });
            if (call == 1) {
                actionThread.set(thread);
            }
            thread.start();
        };
        TestTool tool = new TestTool(aContext -> {
            await(dialogClosed);
            throw new IllegalStateException("own failure"); //$NON-NLS-1$
        });

        McpToolResult result = tool.execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, threads, () -> null); //$NON-NLS-1$

        assertEquals("The action took longer and has returned meanwhile. Take a snapshot; the next UI tool reports a failure of it.", //$NON-NLS-1$
            result.getText());
        assertEquals("The earlier action ui_test failed: java.lang.IllegalStateException: own failure. The action may have run in part: " //$NON-NLS-1$
            + "check its result in a snapshot before you repeat it.\n", AbstractUiTool.takePendingFailures()); //$NON-NLS-1$
    }

    /**
     * An action, that does not return and opened no dialog: the result shows
     * the stack of the UI thread down to the action, not a dialog.
     */
    @Test
    public void testNotReturnedWithoutDialog() throws Exception {

        CountDownLatch end = new CountDownLatch(1);
        Executor threads = aRunnable -> new Thread(aRunnable).start();
        McpToolResult result;
        try {
            result = new TestTool(aContext -> {
                await(end);
                return "Clicked"; //$NON-NLS-1$
            }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, threads, () -> null, () -> null, () -> () -> false); //$NON-NLS-1$
        } finally {
            end.countDown();
        }

        String text = result.getText();
        assertFalse(text, result.isError());
        assertTrue(text, text.startsWith("The action has not returned yet - no dialog found, that it opened. ")); //$NON-NLS-1$
        assertTrue(text, text.contains("Stack of the UI thread:\n  at ")); //$NON-NLS-1$
        assertTrue(text, text.contains("AbstractActionToolTest.await(")); //$NON-NLS-1$
        assertFalse(text, text.contains("ui.swt.UiThread")); //$NON-NLS-1$
    }

    /**
     * The dialogs are noted before the action: one, that was open already, is
     * none of the action.
     */
    @Test
    public void testDialogsAreNotedBeforeTheAction() throws Exception {

        CountDownLatch end = new CountDownLatch(1);
        AtomicInteger open = new AtomicInteger(1);
        Supplier<OpenDialogs.Check> dialogs = () -> {
            int before = open.get();
            return () -> open.get() > before;
        };
        Executor threads = aRunnable -> new Thread(aRunnable).start();
        McpToolResult result;
        try {
            result = new TestTool(aContext -> {
                open.incrementAndGet();
                await(end);
                return "Clicked"; //$NON-NLS-1$
            }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, threads, () -> null, () -> null, dialogs); //$NON-NLS-1$
        } finally {
            end.countDown();
        }

        assertEquals("The action has not returned yet - a dialog is open. Operate or close the dialog; the next UI tool reports a later " //$NON-NLS-1$
            + "failure of the action.", result.getText()); //$NON-NLS-1$
    }

    /**
     * An action, that ends after the look for a dialog, which found none: the
     * stack would not show the action any more.
     */
    @Test
    public void testReturnedMeanwhile() throws Exception {

        CountDownLatch end = new CountDownLatch(1);
        AtomicReference<Thread> actionThread = new AtomicReference<>();
        Executor threads = aRunnable -> {
            Thread thread = new Thread(aRunnable);
            actionThread.compareAndSet(null, thread);
            thread.start();
        };
        McpToolResult result = new TestTool(aContext -> {
            await(end);
            return "Clicked"; //$NON-NLS-1$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, threads, () -> null, () -> null, () -> () -> { //$NON-NLS-1$
            end.countDown();
            join(actionThread.get());
            return false;
        });

        assertEquals("The action took longer and has returned meanwhile. Take a snapshot; the next UI tool reports a failure of it.", //$NON-NLS-1$
            result.getText());
    }

    /**
     * A step of the prelude, that does not return and opened no dialog, ends
     * the action with the stack.
     */
    @Test
    public void testStepNotReturnedWithoutDialog() throws Exception {

        CountDownLatch end = new CountDownLatch(1);
        AbstractActionTool.Action action = new AbstractActionTool.Action() {

            @Override
            public String perform(AbstractActionTool.ActionContext aContext) {
                return "Clicked"; //$NON-NLS-1$
            }

            @Override
            public void prelude(AbstractActionTool.ActionEnvironment anEnvironment) throws Exception {
                AbstractActionTool.step(anEnvironment, "Expanding 'General'", () -> { //$NON-NLS-1$
                    await(end);
                    return null;
                });
            }
        };
        Executor threads = aRunnable -> new Thread(aRunnable).start();
        McpToolResult result;
        try {
            result = new TestTool(action).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, threads, () -> null, //$NON-NLS-1$
                () -> null, () -> () -> false);
        } finally {
            end.countDown();
        }

        String text = result.getText();
        assertTrue(text, result.isError());
        assertTrue(text, text.startsWith("Expanding 'General' has not returned yet - no dialog found, that it opened. ")); //$NON-NLS-1$
        assertTrue(text, text.contains("The action itself will not run; repeat it, when the step has returned.")); //$NON-NLS-1$
        assertFalse(text, text.contains("do not repeat it")); //$NON-NLS-1$
        assertTrue(text, text.contains("AbstractActionToolTest.await(")); //$NON-NLS-1$
    }

    /**
     * A step of the prelude, that ends after the look for a dialog, ends the
     * action, too: the result says, that the action did not run.
     */
    @Test
    public void testStepReturnedMeanwhile() throws Exception {

        CountDownLatch end = new CountDownLatch(1);
        AtomicReference<Thread> stepThread = new AtomicReference<>();
        AtomicInteger performed = new AtomicInteger();
        AbstractActionTool.Action action = new AbstractActionTool.Action() {

            @Override
            public String perform(AbstractActionTool.ActionContext aContext) {
                performed.incrementAndGet();
                return "Clicked"; //$NON-NLS-1$
            }

            @Override
            public void prelude(AbstractActionTool.ActionEnvironment anEnvironment) throws Exception {
                AbstractActionTool.step(anEnvironment, "Expanding 'General'", () -> { //$NON-NLS-1$
                    await(end);
                    return null;
                });
            }
        };
        Executor threads = aRunnable -> {
            Thread thread = new Thread(aRunnable);
            stepThread.compareAndSet(null, thread);
            thread.start();
        };
        McpToolResult result = new TestTool(action).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, threads, //$NON-NLS-1$
            () -> null, () -> null, () -> () -> {
                end.countDown();
                join(stepThread.get());
                return false;
            });

        assertTrue(result.isError());
        assertEquals(0, performed.get());
        assertEquals("Expanding 'General' took longer and has returned meanwhile. The action itself will not run; take a snapshot and repeat it. " //$NON-NLS-1$
            + "The next UI tool reports a failure of the step.", result.getText()); //$NON-NLS-1$
    }

    @Test
    public void testActionThatEndsTheWorkbench() throws Exception {

        AtomicInteger calls = new AtomicInteger();
        // After the action, e.g. ESC on the last dialog of a closing
        // workbench, the display has ended and rejects the code of the snapshot
        // and of the end of the guard.
        Executor ui = aRunnable -> {
            if (calls.incrementAndGet() > 1) {
                throw new RejectedExecutionException("The display has ended."); //$NON-NLS-1$
            }
            aRunnable.run();
        };
        McpToolResult result = new TestTool(aContext -> "Pressed ESC: closed shell \"Kennwort eingeben\" [w4].") //$NON-NLS-1$
            .execute(arguments("{\"keepDialogsBehind\":true}"), null, ui, () -> () -> { //$NON-NLS-1$
                // Stops the guard.
            });

        assertFalse(result.getText(), result.isError());
        assertEquals("Pressed ESC: closed shell \"Kennwort eingeben\" [w4].\nThe workbench of the test instance has ended. " + INSTANCE_RUNS, //$NON-NLS-1$
            result.getText());
    }

    @Test
    public void testWaitAfterTheEndOfTheWorkbench() throws Exception {

        Executor ended = aRunnable -> {
            throw new RejectedExecutionException("The display has ended."); //$NON-NLS-1$
        };
        McpToolResult result = new UiWaitTool().execute(arguments("{\"shell\":\"Preferences\",\"timeoutSeconds\":1}"), null, ended); //$NON-NLS-1$

        assertTrue(result.isError());
        assertEquals("journal #" + lastEntry().getNumber() + "\nWaiting for the shell \"Preferences\" stopped. The workbench of the test " //$NON-NLS-1$ //$NON-NLS-2$
            + "instance has ended. " + INSTANCE_RUNS, result.getText()); //$NON-NLS-1$
        assertWaitEntry("Waiting for the shell \"Preferences\" stopped."); //$NON-NLS-1$
    }

    /**
     * A UI thread, that runs no check, ends the wait after its time and the
     * reserve for the snapshot: 11 s.
     */
    @Test
    public void testWaitWithBusyUiThread() throws Exception {

        Executor busy = aRunnable -> {
            // Never runs.
        };
        McpToolResult result = new UiWaitTool().execute(arguments("{\"shell\":\"Preferences\",\"timeoutSeconds\":1}"), null, busy); //$NON-NLS-1$

        assertTrue(result.isError());
        assertEquals("journal #" + lastEntry().getNumber() + "\nWaiting for the shell \"Preferences\": UI thread busy for 11 s. Try again " //$NON-NLS-1$ //$NON-NLS-2$
            + "later; ui_error_log answers also, while the UI thread is busy.", result.getText()); //$NON-NLS-1$
        assertWaitEntry("Waiting for the shell \"Preferences\": UI thread busy for 11 s."); //$NON-NLS-1$
    }

    /**
     * A wait, that is not recorded, here a step of ui_replay, throws an
     * unexpected exception of its check on: the failures of earlier actions
     * stay for the next tool.
     */
    @Test
    public void testFailingWaitKeepsEarlierFailures() throws Exception {

        addEarlierFailure();
        try {
            // Without a display the check fails.
            new UiWaitTool().execute(arguments("{\"shell\":\"Preferences\",\"timeoutSeconds\":1,\"replay\":true}"), null, Runnable::run); //$NON-NLS-1$
            fail("The exception of the check is expected."); //$NON-NLS-1$
        } catch (Exception e) {
            // Expected.
        }

        assertEquals(EARLIER, AbstractUiTool.takePendingFailures());
    }

    /**
     * An unexpected exception of the check of a recorded wait ends its entry,
     * and the result names the number of the entry, the failures of earlier
     * actions and the exception.
     */
    @Test
    public void testWaitExceptionNamesTheNumber() throws Exception {

        addEarlierFailure();
        McpToolResult result = new UiWaitTool().execute(arguments("{\"shell\":\"Preferences\",\"timeoutSeconds\":1}"), Runnable::run, //$NON-NLS-1$
            aCondition -> {
                throw new IllegalStateException("Widget is disposed"); //$NON-NLS-1$
            }, () -> SNAPSHOT);

        JournalEntry entry = lastEntry();
        assertTrue(result.isError());
        assertEquals("journal #" + entry.getNumber() + "\n" + EARLIER + "java.lang.IllegalStateException: Widget is disposed", result.getText()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("ui_wait", entry.getTool()); //$NON-NLS-1$
        assertEquals("java.lang.IllegalStateException: Widget is disposed", entry.getResult()); //$NON-NLS-1$
    }

    /**
     * A wait through execute() with a check and a snapshot of the test in place
     * of the display: the line about the condition fits the snapshot.
     */
    @Test
    public void testWaitMet() throws Exception {

        McpToolResult result = new UiWaitTool().execute(arguments("{\"shell\":\"Preferences\",\"timeoutSeconds\":1}"), Runnable::run, //$NON-NLS-1$
            aCondition -> Boolean.TRUE, () -> SNAPSHOT);

        assertFalse(result.isError());
        assertTrue(result.getText(), result.getText().matches("journal #[0-9]+\nWaited [0-9.]+ s for the shell \"Preferences\"\\.\n" + SNAPSHOT)); //$NON-NLS-1$
        assertEquals(JournalEntry.OK, lastEntry().getResult());
        assertEquals("ui_wait", lastEntry().getTool()); //$NON-NLS-1$
        assertEquals("{\"shell\":\"Preferences\",\"timeoutSeconds\":1}", lastEntry().getArguments()); //$NON-NLS-1$
        assertEquals("the shell \"Preferences\"", lastEntry().getTargetText()); //$NON-NLS-1$
    }

    /**
     * ui_replay tells a wait, whose condition was not met in time, from other
     * failures of ui_wait by the text of its result.
     */
    @Test
    public void testWaitTimedOut() {
        String timeout = UiWaitTool.timedOut("1.0", "the shell \"P\"", true); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(UiWaitTool.isTimedOut(timeout + "\nshell \"Q\" [w1]")); //$NON-NLS-1$
        assertTrue("after the failure of an earlier action", UiWaitTool.isTimedOut("The earlier action failed.\n" + timeout)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(UiWaitTool.isTimedOut("UI thread busy for 10 s - the snapshot could not be taken.")); //$NON-NLS-1$
        assertFalse(UiWaitTool.isTimedOut("Argument 'timeoutSeconds' must be at most 60.")); //$NON-NLS-1$
    }

    /**
     * ui_replay tells a wait, whose checks the busy UI thread did not take in
     * time, from other failures of ui_wait by the text of its result: like a
     * timeout, it is no failure of the script, if the time cut the wait.
     */
    @Test
    public void testWaitBusy() {
        String busy = UiWaitTool.busy("the shell \"P\"", "UI thread busy for 12 s"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Waiting for the shell \"P\": UI thread busy for 12 s. Try again later; ui_error_log answers also, while the UI thread is busy.", //$NON-NLS-1$
            busy);
        assertTrue(UiWaitTool.isBusy(busy));
        assertTrue("after the failure of an earlier action", UiWaitTool.isBusy("The earlier action failed.\n" + busy)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(UiWaitTool.isBusy(UiWaitTool.timedOut("1.0", "the shell \"P\"", true))); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(UiWaitTool.isBusy("Waiting for the shell \"P\" stopped.")); //$NON-NLS-1$
    }

    @Test
    public void testWaitTimeoutWithSnapshot() throws Exception {

        McpToolResult result = new UiWaitTool().execute(arguments("{\"shell\":\"Preferences\",\"timeoutSeconds\":1}"), Runnable::run, //$NON-NLS-1$
            aCondition -> Boolean.FALSE, () -> SNAPSHOT);

        assertTrue(result.isError());
        assertTrue(result.getText(), result.getText().matches("journal #[0-9]+\nTimeout after [0-9.]+ s waiting for the shell \"Preferences\"\\. See " //$NON-NLS-1$
            + "the snapshot; ui_error_log may show, why nothing happened\\.\n" + SNAPSHOT)); //$NON-NLS-1$
        assertWaitEntry("Timeout after "); //$NON-NLS-1$
        // ui_journal shows the result of the entry without the snapshot.
        assertFalse(lastEntry().getResult(), lastEntry().getResult().contains("snapshot")); //$NON-NLS-1$
    }

    /**
     * The snapshot after the wait fails: the line about the condition does not
     * point to it.
     */
    @Test
    public void testWaitTimeoutWithoutSnapshot() throws Exception {

        McpToolResult result = new UiWaitTool().execute(arguments("{\"shell\":\"Preferences\",\"timeoutSeconds\":1}"), Runnable::run, //$NON-NLS-1$
            aCondition -> Boolean.FALSE, () -> {
                throw new IllegalStateException("Widget is disposed"); //$NON-NLS-1$
            });

        assertTrue(result.isError());
        assertTrue(result.getText(),
            result.getText()
                .matches("journal #[0-9]+\nTimeout after [0-9.]+ s waiting for the shell \"Preferences\"\\. ui_error_log may " //$NON-NLS-1$
                    + "show, why nothing happened\\.\nNo snapshot: java\\.lang\\.IllegalStateException: Widget is disposed\\. Take one with " //$NON-NLS-1$
                    + "ui_snapshot\\.")); //$NON-NLS-1$
    }

    /**
     * The first line of an action, that was recorded, names its number in the
     * journal, also when it failed after it was recorded; an action, that was
     * not recorded, has no number.
     */
    @Test
    public void testResultNamesTheNumberInTheJournal() throws Exception {

        McpToolResult result = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("command", "org.eclipse.ui.window.preferences").inShell("RDi").inScope("workbench()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            return "Executed the command 'org.eclipse.ui.window.preferences'."; //$NON-NLS-1$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        JournalEntry entry = lastEntry();
        assertFalse(result.getText(), result.isError());
        assertEquals("journal #" + entry.getNumber() + "\nExecuted the command 'org.eclipse.ui.window.preferences'.", result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(JournalEntry.OK, entry.getResult());
        assertEquals("workbench()", entry.getScope()); //$NON-NLS-1$

        McpToolResult rejected = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("command", "org.eclipse.ui.edit.delete").inShell("RDi").inScope("workbench()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            throw new ActionRejectedException("The command 'org.eclipse.ui.edit.delete' is not enabled."); //$NON-NLS-1$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        entry = lastEntry();
        assertTrue(rejected.isError());
        assertEquals("journal #" + entry.getNumber() + "\nThe command 'org.eclipse.ui.edit.delete' is not enabled.", rejected.getText()); //$NON-NLS-1$ //$NON-NLS-2$

        McpToolResult notRecorded = new TestTool(aContext -> "Clicked").execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), //$NON-NLS-1$ //$NON-NLS-2$
            null, Runnable::run, () -> null);
        assertEquals("Clicked", notRecorded.getText()); //$NON-NLS-1$
    }

    /**
     * An unexpected exception or a LinkageError of an action after it was
     * recorded, e.g. of a listener in RDi 9.6, ends its entry, and the result
     * names the number of the entry, the failures of earlier actions and the
     * exception with its causes.
     */
    @Test
    public void testExceptionAfterTheRecordNamesTheNumber() throws Exception {

        addEarlierFailure();
        McpToolResult result = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("command", "org.eclipse.ui.window.preferences").inShell("RDi").inScope("workbench()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            throw new IllegalStateException("Widget is disposed", new NullPointerException("listener")); //$NON-NLS-1$ //$NON-NLS-2$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        JournalEntry entry = lastEntry();
        assertTrue(result.isError());
        assertEquals("journal #" + entry.getNumber() + "\n" + EARLIER //$NON-NLS-1$ //$NON-NLS-2$
            + "java.lang.IllegalStateException: Widget is disposed\nCaused by: java.lang.NullPointerException: listener", result.getText()); //$NON-NLS-1$
        assertEquals("java.lang.IllegalStateException: Widget is disposed", entry.getResult()); //$NON-NLS-1$

        McpToolResult linkage = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("command", "org.eclipse.ui.edit.delete").inShell("RDi").inScope("workbench()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            throw new NoClassDefFoundError("de/example/Gone"); //$NON-NLS-1$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null); //$NON-NLS-1$

        entry = lastEntry();
        assertTrue(linkage.isError());
        assertEquals("journal #" + entry.getNumber() + "\njava.lang.NoClassDefFoundError: de/example/Gone", linkage.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("java.lang.NoClassDefFoundError: de/example/Gone", entry.getResult()); //$NON-NLS-1$
    }

    /**
     * ui_replay calls the tools with 'replay': true. Its steps are not
     * recorded: the journal shows, what the AI operated.
     */
    @Test
    public void testReplayIsNotRecorded() throws Exception {

        int entries = AbstractUiTool.getJournal().getEntries().size();
        McpToolResult action = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("command", "org.eclipse.ui.window.preferences").inShell("RDi").inScope("workbench()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            return "Executed the command 'org.eclipse.ui.window.preferences'."; //$NON-NLS-1$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false,\"replay\":true}"), null, Runnable::run, () -> null); //$NON-NLS-1$
        McpToolResult wait = new UiWaitTool().execute(arguments("{\"shell\":\"Preferences\",\"timeoutSeconds\":1,\"replay\":true}"), Runnable::run, //$NON-NLS-1$
            aCondition -> Boolean.TRUE, () -> SNAPSHOT);

        assertEquals("Executed the command 'org.eclipse.ui.window.preferences'.", action.getText()); //$NON-NLS-1$
        assertTrue(wait.getText(), wait.getText().matches("Waited [0-9.]+ s for the shell \"Preferences\"\\.\n" + SNAPSHOT)); //$NON-NLS-1$
        assertEquals(entries, AbstractUiTool.getJournal().getEntries().size());
    }

    /**
     * While a native menu is open, an action is refused, before it does
     * anything: the check runs in the runnable of the action, without another
     * call of the executor.
     */
    @Test
    public void testActionRefusedWhileNativeMenuIsOpen() throws Exception {

        AtomicInteger calls = new AtomicInteger();
        Executor ui = aRunnable -> {
            calls.incrementAndGet();
            aRunnable.run();
        };
        AtomicInteger performed = new AtomicInteger();
        McpToolResult result = new TestTool(aContext -> {
            performed.incrementAndGet();
            return "Clicked"; //$NON-NLS-1$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, ui, () -> null, () -> MENU); //$NON-NLS-1$

        assertTrue(result.isError());
        assertEquals("A native menu is open: " + MENU + ". " + MENU_WAYS, result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(0, performed.get());
        assertEquals("the action only", 1, calls.get()); //$NON-NLS-1$
    }

    /**
     * A step of the prelude of an action is refused, while a native menu is
     * open.
     */
    @Test
    public void testStepRefusedWhileNativeMenuIsOpen() throws Exception {

        AtomicInteger steps = new AtomicInteger();
        AbstractActionTool.Action action = new AbstractActionTool.Action() {

            @Override
            public String perform(AbstractActionTool.ActionContext aContext) {
                return "Clicked"; //$NON-NLS-1$
            }

            @Override
            public void prelude(AbstractActionTool.ActionEnvironment anEnvironment) throws Exception {
                AbstractActionTool.step(anEnvironment, "Expanding 'General'", () -> steps.incrementAndGet()); //$NON-NLS-1$
            }
        };
        McpToolResult result = new TestTool(action).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, //$NON-NLS-1$
            () -> null, () -> MENU);

        assertTrue(result.isError());
        assertEquals("A native menu is open: " + MENU + ". " + MENU_WAYS, result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(0, steps.get());
    }

    /**
     * An action for the open native menu, ui_menu or ui_key with 'nativeMenu',
     * runs, while the menu is open.
     */
    @Test
    public void testActionForTheNativeMenuRuns() throws Exception {

        AtomicBoolean closed = new AtomicBoolean();
        AbstractActionTool.Action action = new AbstractActionTool.Action() {

            @Override
            public String perform(AbstractActionTool.ActionContext aContext) {
                closed.set(true);
                return "Pressed ESC: closed the native menu."; //$NON-NLS-1$
            }

            @Override
            public boolean isForNativeMenu() {
                return true;
            }
        };
        McpToolResult result = new TestTool(action).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, //$NON-NLS-1$
            () -> null, () -> closed.get() ? null : MENU);

        assertFalse(result.getText(), result.isError());
        assertEquals("Pressed ESC: closed the native menu.", result.getText()); //$NON-NLS-1$
    }

    /**
     * An action, after which a native menu is open, names it in its result,
     * also without a snapshot, and marks its entry in the journal. The query
     * runs in the read after the action, without another call of the executor.
     */
    @Test
    public void testActionOpenedNativeMenu() throws Exception {

        AtomicInteger calls = new AtomicInteger();
        Executor ui = aRunnable -> {
            calls.incrementAndGet();
            aRunnable.run();
        };
        AtomicBoolean opened = new AtomicBoolean();
        McpToolResult result = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("command", "org.eclipse.ui.window.showSystemMenu").inShell("RDi").inScope("workbench()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            opened.set(true);
            return "Executed the command 'org.eclipse.ui.window.showSystemMenu'."; //$NON-NLS-1$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, ui, () -> null, () -> opened.get() ? MENU : null); //$NON-NLS-1$

        JournalEntry entry = lastEntry();
        assertFalse(result.getText(), result.isError());
        assertEquals("journal #" + entry.getNumber() + "\nExecuted the command 'org.eclipse.ui.window.showSystemMenu'.\nThe action opened a native " //$NON-NLS-1$ //$NON-NLS-2$
            + "menu: " + MENU + ". " + MENU_WAYS, result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(JournalEntry.OK, entry.getResult());
        assertTrue(entry.hasOpenedNativeMenu());
        assertEquals("the action and the read after it", 2, calls.get()); //$NON-NLS-1$
    }

    /**
     * A native menu, that is open after an action, whose listener failed, is
     * named in the result and marks the entry, like after an action, that ended
     * without a failure.
     */
    @Test
    public void testListenerFailedWithNativeMenu() throws Exception {

        AtomicBoolean opened = new AtomicBoolean();
        McpToolResult result = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("command", "org.eclipse.ui.window.showSystemMenu").inShell("RDi").inScope("workbench()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            opened.set(true);
            throw new ListenerFailedException(new IllegalStateException("listener failed")); //$NON-NLS-1$
        }).execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, Runnable::run, () -> null, () -> opened.get() ? MENU : null); //$NON-NLS-1$

        JournalEntry entry = lastEntry();
        assertTrue(result.isError());
        assertTrue(result.getText(), result.getText().startsWith("journal #" + entry.getNumber() + "\nA listener of the action failed: ")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(result.getText(), result.getText().endsWith("\nThe action opened a native menu: " + MENU + ". " + MENU_WAYS)); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(entry.hasOpenedNativeMenu());
    }

    /**
     * An action, whose native menu runs an event loop of its own, like the view
     * menu, does not return, while the menu is open: the result says, that a
     * native menu is open, not a dialog. When the menu closes, the entry ends
     * with 'ok' and keeps its mark.
     */
    @Test
    public void testNativeMenuWithLoopOfItsOwn() throws Exception {

        CountDownLatch menuClosed = new CountDownLatch(1);
        AtomicBoolean opened = new AtomicBoolean();
        Executor threads = aRunnable -> new Thread(aRunnable).start();
        TestTool tool = new TestTool(aContext -> {
            aContext.record(JournalTarget.of("tree", null).inShell("RDi").inScope("viewById(\"x\").bot()").withLocator("tree()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            opened.set(true);
            await(menuClosed);
            return "Sent 1 key to tree [w5]."; //$NON-NLS-1$
        });

        McpToolResult result = tool.execute(arguments("{\"snapshot\":false,\"keepDialogsBehind\":false}"), null, threads, () -> null, //$NON-NLS-1$
            () -> opened.get() && menuClosed.getCount() > 0 ? MENU : null);

        JournalEntry entry = lastEntry();
        assertEquals("journal #" + entry.getNumber() + "\nThe action has not returned yet - a native menu is open: " + MENU + ". " + MENU_WAYS, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            result.getText());
        assertEquals(JournalEntry.PENDING, entry.getResult());

        menuClosed.countDown();
        for (int i = 0; i < 50 && JournalEntry.PENDING.equals(entry.getResult()); i++) {
            Thread.sleep(100);
        }
        assertEquals(JournalEntry.OK, entry.getResult());
        assertTrue(entry.hasOpenedNativeMenu());
    }

    /**
     * A wait, that was not met, is a failed entry of the journal: its result is
     * the text of the failure.
     */
    private static void assertWaitEntry(String aResultStart) {
        JournalEntry entry = lastEntry();
        assertEquals("ui_wait", entry.getTool()); //$NON-NLS-1$
        assertTrue(entry.getResult(), entry.getResult().startsWith(aResultStart));
    }

    private static JournalEntry lastEntry() {
        java.util.List<JournalEntry> entries = AbstractUiTool.getJournal().getEntries();
        return entries.get(entries.size() - 1);
    }

    private static void addEarlierFailure() {
        AbstractUiTool.getPendingFailures().add("ui_click w17", new IllegalStateException("listener failed")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }

    private static void join(Thread aThread) {
        try {
            aThread.join(5000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void await(CountDownLatch aLatch) {
        try {
            aLatch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * A tool, whose action the test gives.
     */
    private static final class TestTool extends AbstractActionTool {

        private final Action action;
        private final int deadlineSeconds;

        TestTool(Action anAction) {
            this(anAction, ACTION_DEADLINE_SECONDS);
        }

        TestTool(Action anAction, int aDeadlineSeconds) {
            action = anAction;
            deadlineSeconds = aDeadlineSeconds;
        }

        @Override
        protected int getDeadlineSeconds(JsonObject anArguments) {
            return deadlineSeconds;
        }

        @Override
        public String getName() {
            return "ui_test"; //$NON-NLS-1$
        }

        @Override
        public String getDescription() {
            return ""; //$NON-NLS-1$
        }

        @Override
        protected JsonObject getToolSchema() {
            return new JsonObject();
        }

        @Override
        protected Action prepare(JsonObject anArguments) {
            return action;
        }
    }
}
