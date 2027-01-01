/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.Collections;
import java.util.List;

import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.PlatformUI;
import org.osgi.framework.Bundle;
import org.osgi.framework.FrameworkUtil;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpDispatcher;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.forwarding.Forwarding;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient;
import de.tools400.iagentbridge.ui.forwarding.InstanceCalls;
import de.tools400.iagentbridge.ui.forwarding.TestInstance;
import de.tools400.iagentbridge.ui.forwarding.TestInstanceFinder;
import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.Hints;
import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;
import de.tools400.iagentbridge.ui.model.PendingFailures;
import de.tools400.iagentbridge.ui.preferences.UiPreferences;
import de.tools400.iagentbridge.ui.swt.DialogAnswerFunction;
import de.tools400.iagentbridge.ui.swt.DialogWeaver;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;

/**
 * A UI tool: it works only in a test instance of RDi, that was started with
 * '-Diagentbridge.uiTools=true'. In any other RDi, e.g. the one, in which the
 * developer works, it never touches the user interface, but forwards the call
 * to the running test instance, that the argument 'instance' names. Calls for
 * different test instances run side by side, those for one one after the other.
 */
public abstract class AbstractUiTool implements IMcpTool {

    /** Time, that the UI thread has to run a request */
    protected static final int UI_TIMEOUT_SECONDS = 10;

    /**
     * Text, when the display ended, e.g. after an action closed the last dialog
     * of a closing workbench
     */
    protected static final String WORKBENCH_ENDED = "The workbench of the test instance has ended. " + Hints.INSTANCE_RUNS; //$NON-NLS-1$

    /** Text, when the test instance shows no shell */
    protected static final String NO_VISIBLE_SHELL = "No shell of the test instance is visible. It may be starting or ending: " //$NON-NLS-1$
        + Hints.INSTANCE_RUNS;

    private static final PendingFailures PENDING_FAILURES = new PendingFailures();

    private static final Journal JOURNAL = new Journal(Journal.DEFAULT_CAPACITY);

    private static final DialogAnswers DIALOG_ANSWERS = new DialogAnswers();

    private static final MessageBoxAnswers MESSAGE_BOX_ANSWERS = new MessageBoxAnswers();

    /**
     * The function, that the woven dialogs and message boxes call; created at
     * the first call of ui_file_dialog or ui_message_box
     */
    private static volatile DialogAnswerFunction answerFunction;

    /** End of the description of every UI tool */
    protected static final String DESCRIPTION_SUFFIX = " Works on a test instance of RDi, that the developer started from the workspace " //$NON-NLS-1$
        + "with -Diagentbridge.uiTools=true; the RDi, in which the developer works, forwards the call to the one, that " //$NON-NLS-1$
        + "'instance' names. It never reads or changes " //$NON-NLS-1$
        + "the user interface of the RDi, in which the developer works. Password fields have no value. Native dialogs of Windows, e.g. " //$NON-NLS-1$
        + "file dialogs and message boxes, are no widgets: the snapshot names an open one, a message box with its text; ui_file_dialog " //$NON-NLS-1$
        + "and ui_message_box answer them before the action."; //$NON-NLS-1$

    /**
     * Creates the tool. In a test instance the first UI tool registers the
     * weaver, that lets ui_file_dialog answer the file and directory dialogs
     * and ui_message_box the message boxes, before a plug-in under test loads
     * them.
     */
    protected AbstractUiTool() {
        if (isTestInstance()) {
            DialogWeaver.get().register();
        }
    }

    /**
     * Returns the input schema: the one of the tool, and in the RDi, that
     * forwards the calls, with the required argument 'instance'.
     */
    @Override
    public final JsonObject getInputSchema() {
        return isTestInstance() ? getToolSchema() : UiArguments.withInstance(getToolSchema());
    }

    /**
     * Returns the input schema of the tool in the test instance.
     *
     * @return JSON schema of type 'object'
     */
    protected abstract JsonObject getToolSchema();

    /**
     * Returns whether calls run side by side: in the RDi, that forwards them.
     * In the test instance they run one after the other, because the journal
     * and the references of the widgets need it.
     */
    @Override
    public final boolean isConcurrent() {
        return !isTestInstance();
    }

    @Override
    public final McpToolResult execute(JsonObject anArguments) throws Exception {

        if (isTestInstance()) {
            return executeInTestInstance(anArguments);
        }

        if (anArguments.has(ForwardingClient.ARGUMENT_FORWARDED)) {
            return McpToolResult.error("This RDi got a forwarded call of " + getName() //$NON-NLS-1$
                + ", but it is no test instance: -Diagentbridge.uiTools=true is missing. Check -Diagentbridge.port of the launch configuration " //$NON-NLS-1$
                + "of the test instance."); //$NON-NLS-1$
        }

        String instance = UiArguments.getOptionalString(anArguments, UiArguments.ARGUMENT_INSTANCE);
        // Rejects a wrong argument at once, not after the calls before this
        // one.
        int timeoutMillis = getForwardingTimeoutMillis(anArguments);
        if (instance == null) {
            return forward(null, anArguments, timeoutMillis);
        }
        return InstanceCalls.call(instance, getName(), Hints.NOTHING_SENT, () -> forward(instance, anArguments, timeoutMillis));
    }

    /**
     * Forwards a call. The test instance is looked up only now, after the calls
     * before this one: they may have ended it.
     */
    private McpToolResult forward(String anInstance, JsonObject anArguments, int aTimeoutMillis) {

        JsonObject arguments = UiArguments.withMarkDefaults(
            UiArguments.withKeepDialogsBehind(UiArguments.withoutInstance(anArguments), UiPreferences.isKeepDialogsBehind()),
            UiPreferences.getMarkStyle());
        arguments = UiArguments.withTitleBarColorDefault(arguments, UiPreferences.getTitleBarColor());
        arguments = UiArguments.withTabGapDefault(arguments, UiPreferences.getTabGap());

        List<TestInstance> running = TestInstanceFinder.findRunning();
        // The names of the launch configurations only help the message, that no
        // test instance runs.
        List<String> configurations = running.stream().anyMatch(TestInstance::hasUiTools) ? Collections.<String> emptyList()
            : TestInstanceFinder.findConfigurations();
        ForwardingClient client = new ForwardingClient(ForwardingClient.CONNECT_TIMEOUT_MILLIS, aTimeoutMillis);
        return new Forwarding(client, System.getProperties()).forward(running, configurations, anInstance, getName(), arguments);
    }

    /**
     * Returns the time, that the RDi, that forwards a call, waits for the
     * answer of the test instance. A tool, whose time in the test instance
     * depends on its arguments, checks them here, before the call is forwarded.
     *
     * @param anArguments - arguments of the tool
     * @return milliseconds
     * @throws IllegalArgumentException if an argument, that the time depends
     *         on, is wrong
     */
    protected int getForwardingTimeoutMillis(JsonObject anArguments) {
        return ForwardingClient.READ_TIMEOUT_MILLIS;
    }

    /**
     * Executes the tool in the test instance.
     *
     * @param anArguments - arguments of the tool
     * @return result
     * @throws Exception if the tool failed unexpectedly
     */
    protected abstract McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception;

    /**
     * Returns whether this RDi is a test instance, that executes the UI tools.
     *
     * @return <code>true</code>, if the system property 'iagentbridge.uiTools'
     *         is 'true'
     */
    static boolean isTestInstance() {
        String value = System.getProperty(TestInstance.PROPERTY_UI_TOOLS);
        return value != null && Boolean.TRUE.toString().equalsIgnoreCase(value.trim());
    }

    protected static Display getDisplay() {
        return PlatformUI.getWorkbench().getDisplay();
    }

    /**
     * Returns the failures of earlier actions, that ended after their tool had
     * returned, and forgets them. Every UI tool puts them at the top of its
     * result, after the number of the journal, if the call is recorded.
     *
     * @return one line per failure, or an empty string
     */
    protected static String takePendingFailures() {
        return PENDING_FAILURES.take();
    }

    /**
     * Writes an error with its stack trace to the error log of this RDi, e.g.
     * an unexpected exception, that a tool turns into its result. Outside of a
     * running platform, e.g. in a unit test, nothing is written.
     *
     * @param aMessage - the message
     * @param aThrowable - the exception
     */
    protected static void logError(String aMessage, Throwable aThrowable) {

        Bundle bundle;
        try {
            bundle = FrameworkUtil.getBundle(AbstractUiTool.class);
        } catch (SecurityException | LinkageError e) {
            // Outside of OSGi the classes of a package of OSGi may come from
            // jars with other signers and do not load.
            return;
        }
        if (bundle == null) {
            return;
        }

        Platform.getLog(bundle).log(new Status(IStatus.ERROR, bundle.getSymbolicName(), aMessage, aThrowable));
    }

    /**
     * Returns the failures of earlier actions, that ended after their tool had
     * returned.
     *
     * @return the failures
     */
    protected static PendingFailures getPendingFailures() {
        return PENDING_FAILURES;
    }

    /**
     * Returns the answers, that ui_file_dialog prepared for the next file and
     * directory dialogs of this test instance.
     *
     * @return the answers
     */
    static DialogAnswers getDialogAnswers() {
        return DIALOG_ANSWERS;
    }

    /**
     * Returns the answers, that ui_message_box prepared for the next message
     * boxes of this test instance.
     *
     * @return the answers
     */
    static MessageBoxAnswers getMessageBoxAnswers() {
        return MESSAGE_BOX_ANSWERS;
    }

    /**
     * Puts the function, that answers the woven dialogs and message boxes, into
     * the data of the display, in the UI thread. An action, that follows, runs
     * after it.
     *
     * @throws org.eclipse.swt.SWTException if the display is disposed
     */
    static void setAnswerFunction() {

        DialogAnswerFunction function = answerFunction;
        if (function == null) {
            function = new DialogAnswerFunction(getDialogAnswers(), getMessageBoxAnswers(), getPendingFailures()::addText);
            answerFunction = function;
        }

        Display display = getDisplay();
        DialogAnswerFunction set = function;
        display.asyncExec(() -> display.setData(DialogWeaver.KEY, set));
    }

    /**
     * Returns the text, when ui_file_dialog or ui_message_box cannot answer a
     * dialog, because its class was not woven.
     *
     * @param aTool - the name of the tool
     * @param aDialog - the dialog, e.g. 'file dialog' or 'message box'
     * @param aReason - why its class does not ask for a prepared answer
     * @param aState - the kind of its state
     * @return text
     */
    static String notWoven(String aTool, String aDialog, String aReason, DialogWeaver.State.Kind aState) {

        String text = aTool + " cannot answer a " + aDialog + " here: " + aReason //$NON-NLS-1$ //$NON-NLS-2$
            + ". Nothing was prepared; the real dialog opens, which the developer operates."; //$NON-NLS-1$
        switch (aState) {
        case NO_ASM:
            return text + " Add org.objectweb.asm to the plug-ins of the launch configuration (check_launch) and restart the test instance."; //$NON-NLS-1$
        case ALREADY_LOADED:
            return text + " Restart the test instance; if it stays so, ask the developer, which plug-in loads it, when RDi starts."; //$NON-NLS-1$
        case FAILED:
            return text + " The class stays unusable, until the test instance restarts; tell the developer the reason."; //$NON-NLS-1$
        default:
            return text;
        }
    }

    /**
     * Returns the journal of the actions, waits, checks and images of this test
     * instance.
     *
     * @return journal
     */
    static Journal getJournal() {
        return JOURNAL;
    }

    /**
     * Returns the first line of the result of a call, that was recorded in the
     * journal: its number, from which ui_journal can start.
     *
     * @param anEntry - the entry of the call, or <code>null</code>
     * @return line with a line feed, or an empty text, if the call was not
     *         recorded
     */
    protected static String journalLine(JournalEntry anEntry) {
        return anEntry == null ? "" : "journal #" + anEntry.getNumber() + "\n"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Sets how a recorded call ended.
     *
     * @param anEntry - the entry of the call, or <code>null</code>, if it was
     *        not recorded
     * @param aResult - {@link JournalEntry#OK} or the text of an error
     */
    protected static void setResult(JournalEntry anEntry, String aResult) {
        if (anEntry != null) {
            anEntry.setResult(aResult);
        }
    }

    /**
     * Returns the error of a call, that failed with an unexpected exception
     * after it was recorded in the journal. The exception becomes the result of
     * the entry and goes with its stack trace into the error log, as for a
     * tool, that throws it; the error names the number of the entry, so that
     * ui_journal can start from it, the failures of earlier actions and the
     * exception with its causes.
     *
     * @param aTool - name of the tool
     * @param anEntry - the entry of the call
     * @param aFailure - the exception
     * @return error result
     */
    protected static McpToolResult failedAfterRecord(String aTool, JournalEntry anEntry, Throwable aFailure) {
        setResult(anEntry, aFailure.toString());
        return errorAfterRecord(aTool, anEntry, "", aFailure); //$NON-NLS-1$
    }

    /**
     * Writes an unexpected exception of a call, that was recorded in the
     * journal, with its stack trace into the error log and returns the error:
     * the number of the entry, the failures of earlier actions, a text and the
     * exception with its causes. The result of the entry stays as it is.
     *
     * @param aTool - name of the tool
     * @param anEntry - the entry of the call
     * @param aText - text in front of the exception, or an empty text
     * @param aFailure - the exception
     * @return error result
     */
    protected static McpToolResult errorAfterRecord(String aTool, JournalEntry anEntry, String aText, Throwable aFailure) {

        String description = McpDispatcher.describe(aFailure);
        logError("MCP tool '" + aTool + "' failed: " + description, aFailure); //$NON-NLS-1$ //$NON-NLS-2$

        return McpToolResult.error(journalLine(anEntry) + takePendingFailures() + aText + description);
    }

    /**
     * Returns the result for a busy UI thread.
     *
     * @param anException - the exception
     * @return error result
     */
    protected static McpToolResult busy(UiThreadBusyException anException) {
        return McpToolResult.error(anException.getMessage()
            + " - a long operation, a thread stopped in the debugger or a native dialog of Windows (e.g. a file dialog or a message box) may block " //$NON-NLS-1$
            + "it. Try again later. ui_file_dialog answers a file or directory dialog, ui_message_box a message box before the action, so that " //$NON-NLS-1$
            + "it does not open."); //$NON-NLS-1$
    }

    /**
     * Returns the text for a snapshot after an action or a wait, that the busy
     * UI thread did not take.
     *
     * @param aMessage - the message of the UiThreadBusyException
     * @return text
     */
    static String snapshotBusy(String aMessage) {
        return Hints.after("No snapshot: " + aMessage, "Take one later with ui_snapshot."); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the text for a snapshot after an action or a wait, that failed.
     *
     * @param anException - the failure
     * @return text
     */
    static String snapshotFailed(Exception anException) {
        return Hints.after("No snapshot: " + anException, "Take one with ui_snapshot."); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
