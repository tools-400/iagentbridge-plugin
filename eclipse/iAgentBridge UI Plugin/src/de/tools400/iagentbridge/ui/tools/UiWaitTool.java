/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Widget;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.Deadline;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.model.WaitCondition;
import de.tools400.iagentbridge.ui.model.WaitCondition.Kind;
import de.tools400.iagentbridge.ui.swt.ShellPicker;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;
import de.tools400.iagentbridge.ui.swt.WidgetModelBuilder;
import de.tools400.iagentbridge.ui.swt.WidgetRefs;

/**
 * Tool 'ui_wait': waits for a shell, a text, the end of a shell or a widget, or
 * the end of all jobs, and returns the snapshot of the active shell.
 */
public class UiWaitTool extends AbstractUiTool {

    private static final String DESCRIPTION = "Waits in the test instance of RDi for exactly one condition: 'shell' - a visible shell " //$NON-NLS-1$
        + "with this title; 'text' - a text in the active shell, searched in the same texts as the snapshot shows them (tables and lists " //$NON-NLS-1$
        + "only in their first 50 rows, password fields never); 'gone' - a reference or the title of a shell, that is closed or hidden; " //$NON-NLS-1$
        + "'jobsIdle' - no job runs. Returns the snapshot of the active shell, or an error with it after 'timeoutSeconds'. While it " //$NON-NLS-1$
        + "waits, the server answers no other call, also not the one of the RDi, in which the developer works." //$NON-NLS-1$
        + DESCRIPTION_SUFFIX;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"shell\":{\"type\":\"string\",\"description\":\"Title of a shell, that becomes visible.\"}," //$NON-NLS-1$
        + "\"text\":{\"type\":\"string\",\"description\":\"Text, that appears in the active shell.\"}," //$NON-NLS-1$
        + "\"gone\":{\"type\":\"string\",\"description\":\"Reference of a widget or title of a shell, that disappears.\"}," //$NON-NLS-1$
        + "\"jobsIdle\":{\"type\":\"boolean\",\"description\":\"true: wait, until no job runs.\"}," //$NON-NLS-1$
        + "\"timeoutSeconds\":{\"type\":\"integer\",\"description\":\"Time to wait, 1 to 60 seconds. Default: 10.\"}}}"; //$NON-NLS-1$

    private static final long MIN_INTERVAL_MILLIS = 250;

    /** Time of the snapshot after the wait */
    private static final int SNAPSHOT_RESERVE_SECONDS = 10;

    /** Reserve of the forwarding for the snapshot and the transfer */
    private static final int FORWARDING_RESERVE_SECONDS = 20;

    /** Start of the text of a condition, that was not met in time */
    private static final String TIMED_OUT = "Timeout after "; //$NON-NLS-1$

    /**
     * End of the text of a wait, whose checks the busy UI thread did not take
     */
    private static final String BUSY_ADVICE = " Try again later; ui_error_log answers also, while the UI thread is busy."; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.WAIT;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public JsonObject getInputSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    protected int getForwardingTimeoutMillis(JsonObject anArguments) {
        return (int)TimeUnit.SECONDS.toMillis(WaitCondition.timeoutSeconds(anArguments) + FORWARDING_RESERVE_SECONDS);
    }

    @Override
    protected McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {

        Display display = getDisplay();
        return execute(anArguments, display, UiThread.executor(display));
    }

    /**
     * Waits for the condition.
     *
     * @param anArguments - arguments of the tool
     * @param aDisplay - display of the test instance
     * @param anUi - passes code to the UI thread
     * @return result of the tool
     * @throws Exception exception of a check of a wait, that is not recorded,
     *         or an interrupt
     */
    McpToolResult execute(JsonObject anArguments, Display aDisplay, Executor anUi) throws Exception {
        return execute(anArguments, anUi, aCondition -> isMet(aCondition, aDisplay),
            () -> Snapshots.take(aDisplay, null, null).write(Snapshots.DEFAULT_MAX_NODES, false));
    }

    /**
     * Waits for the condition. The check and the snapshot are passed, so that a
     * test runs the wait without a display.
     *
     * @param anArguments - arguments of the tool
     * @param anUi - passes code to the UI thread
     * @param aCheck - checks a condition in the UI thread
     * @param aSnapshot - takes the snapshot in the UI thread
     * @return result of the tool
     * @throws Exception exception of a check of a wait, that is not recorded,
     *         or an interrupt
     */
    McpToolResult execute(JsonObject anArguments, Executor anUi, Function<WaitCondition, Boolean> aCheck, Callable<String> aSnapshot)
        throws Exception {

        WaitCondition condition = WaitCondition.parse(anArguments);

        // Recorded before the wait, so that the journal keeps the order of the
        // calls; a wait, that is not met, is a failed entry. The steps of
        // ui_replay are not recorded.
        JournalEntry entry = UiArguments.isReplay(anArguments) ? null
            : getJournal().add(getName(), UiArguments.forJournal(anArguments), JournalTarget.of("condition", condition.describe())); //$NON-NLS-1$
        String journal = journalLine(entry);

        Deadline wait = Deadline.inSeconds(condition.getTimeoutSeconds());
        Deadline total = Deadline.inSeconds(condition.getTimeoutSeconds() + SNAPSHOT_RESERVE_SECONDS);
        long start = System.nanoTime();

        boolean met;
        try {
            met = await(condition, aCheck, anUi, wait, total);
        } catch (UiThreadBusyException e) {
            setResult(entry, busyText(condition.describe(), e.getMessage()));
            return McpToolResult.error(journal + takePendingFailures() + busy(condition.describe(), e.getMessage()));
        } catch (RejectedExecutionException e) {
            String text = "Waiting for " + condition.describe() + " stopped."; //$NON-NLS-1$ //$NON-NLS-2$
            setResult(entry, text);
            return McpToolResult.error(journal + takePendingFailures() + text + " " + WORKBENCH_ENDED); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            setResult(entry, e.getMessage());
            return McpToolResult.error(journal + takePendingFailures() + e.getMessage());
        } catch (InterruptedException e) {
            // The server stops: the exception ends the call.
            setResult(entry, e.toString());
            throw e;
        } catch (Exception | LinkageError e) {
            if (entry == null) {
                // Not recorded: the server reports and logs the exception.
                throw e;
            }
            return failedAfterRecord(getName(), entry, e);
        }

        String seconds = String.format(Locale.ROOT, "%.1f", Double.valueOf((System.nanoTime() - start) / 1e9)); //$NON-NLS-1$
        String snapshot;
        boolean taken = false;
        try {
            snapshot = UiThread.read(anUi, total, aSnapshot);
            taken = true;
        } catch (UiThreadBusyException e) {
            snapshot = snapshotBusy(e.getMessage());
        } catch (RejectedExecutionException e) {
            snapshot = WORKBENCH_ENDED;
        } catch (Exception e) {
            // The wait is over: its result counts, not the snapshot.
            snapshot = snapshotFailed(e);
        }

        // The entry has no snapshot.
        setResult(entry, met ? JournalEntry.OK : timedOut(seconds, condition.describe(), false));

        // Taken now, so that they stay for the next tool, if a check fails.
        return result(journal + takePendingFailures(), met, seconds, condition.describe(), snapshot, taken);
    }

    /**
     * Returns the result of a wait, after the snapshot: the failures of earlier
     * actions, a line about the condition and the snapshot or the text, why
     * there is none.
     *
     * @param aPendingFailures - the failures of earlier actions, or an empty
     *        string
     * @param aMet - <code>true</code>, if the condition was met
     * @param aSeconds - the seconds waited, e.g. '10.0'
     * @param aCondition - the description of the condition
     * @param aSnapshot - the snapshot, or the text, why there is none
     * @param aTaken - <code>true</code>, if the snapshot was taken
     * @return success, if the condition was met, else an error
     */
    static McpToolResult result(String aPendingFailures, boolean aMet, String aSeconds, String aCondition, String aSnapshot, boolean aTaken) {

        String text = aPendingFailures + (aMet ? "Waited " + aSeconds + " s for " + aCondition + "." : timedOut(aSeconds, aCondition, aTaken)) + "\n" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + aSnapshot;

        return aMet ? McpToolResult.success(text) : McpToolResult.error(text);
    }

    /**
     * Returns the text for a condition, that was not met in time.
     *
     * @param aSeconds - the seconds waited, e.g. '10.0'
     * @param aCondition - the description of the condition
     * @param aSnapshot - <code>true</code>, if the snapshot after the wait
     *        follows
     * @return text
     */
    static String timedOut(String aSeconds, String aCondition, boolean aSnapshot) {
        return TIMED_OUT + aSeconds + " s waiting for " + aCondition + "." + (aSnapshot ? " See the snapshot;" : "") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + " ui_error_log may show, why nothing happened."; //$NON-NLS-1$
    }

    /**
     * Returns whether the result of a wait says, that its condition was not met
     * in time, after the failures of earlier actions, if any.
     *
     * @param aText - text of the result
     * @return <code>true</code> for a timeout
     */
    static boolean isTimedOut(String aText) {
        return aText.startsWith(TIMED_OUT) || aText.contains("\n" + TIMED_OUT); //$NON-NLS-1$
    }

    /**
     * Returns the result for a wait, whose checks the busy UI thread did not
     * take in time: what happened and what to do.
     *
     * @param aCondition - the description of the condition
     * @param aBusy - the message of the busy UI thread, e.g. 'UI thread busy
     *        for 12 s'
     * @return text
     */
    static String busy(String aCondition, String aBusy) {
        return busyText(aCondition, aBusy) + BUSY_ADVICE;
    }

    /**
     * Returns what happened to a wait, whose checks the busy UI thread did not
     * take in time: the result of its entry in the journal.
     */
    private static String busyText(String aCondition, String aBusy) {
        return "Waiting for " + aCondition + ": " + aBusy + "."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns whether the result of a wait says, that the busy UI thread did
     * not take its checks in time.
     *
     * @param aText - text of the result
     * @return <code>true</code> for a busy UI thread
     */
    static boolean isBusy(String aText) {
        return aText.contains(BUSY_ADVICE);
    }

    /**
     * Checks the condition until it is met or the wait is over. The interval
     * grows with the time, that a check takes in the UI thread, so that the
     * checks never keep it busy for more than a third of the time.
     */
    private static boolean await(WaitCondition aCondition, Function<WaitCondition, Boolean> aCheck, Executor anUi, Deadline aWait, Deadline aTotal)
        throws Exception {

        while (true) {
            long start = System.nanoTime();
            boolean met;
            if (aCondition.getKind() == Kind.JOBS_IDLE) {
                met = Job.getJobManager().isIdle();
            } else {
                met = UiThread.read(anUi, aTotal, () -> aCheck.apply(aCondition)).booleanValue();
            }
            long took = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

            if (met) {
                return true;
            }
            if (aWait.isExpired()) {
                return false;
            }
            Thread.sleep(Math.min(Math.max(MIN_INTERVAL_MILLIS, 2 * took), aWait.remainingMillis()));
        }
    }

    /**
     * Checks the condition in the UI thread.
     */
    private static Boolean isMet(WaitCondition aCondition, Display aDisplay) {

        String value = aCondition.getValue();
        switch (aCondition.getKind()) {
        case SHELL:
            return Boolean.valueOf(findShell(aDisplay, value) != null);
        case TEXT:
            Shell active = ShellPicker.activeShell(aDisplay);
            return Boolean.valueOf(active != null && WaitCondition.contains(new WidgetModelBuilder(null).build(active), value));
        default:
            if (value.matches("w[0-9]+")) { //$NON-NLS-1$
                return Boolean.valueOf(isGone(value));
            }
            return Boolean.valueOf(findShell(aDisplay, value) == null);
        }
    }

    /**
     * Returns a visible shell with a title. Runs in the UI thread only.
     *
     * @param aDisplay - display of the test instance
     * @param aTitle - the title, compared exactly
     * @return the first such shell or <code>null</code>, if no visible shell
     *         has the title
     */
    static Shell findShell(Display aDisplay, String aTitle) {
        for (Shell shell : ShellPicker.visibleShells(aDisplay)) {
            if (aTitle.equals(shell.getText())) {
                return shell;
            }
        }
        return null;
    }

    /**
     * Returns whether the widget of a reference is gone. Runs in the UI thread
     * only.
     *
     * @param aRef - reference of a snapshot, e.g. 'w17'
     * @return <code>true</code>, if the widget is disposed or a control, that
     *         is not visible; <code>false</code> for a visible control and an
     *         item, that is not disposed
     * @throws IllegalArgumentException if the reference is unknown, i.e. no
     *         snapshot of this test instance assigned it
     */
    static boolean isGone(String aRef) {

        if (!WidgetRefs.wasAssigned(aRef)) {
            throw new IllegalArgumentException("Ref " + aRef + " is unknown. Take a snapshot."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        try {
            Widget widget = WidgetRefs.get(aRef);
            return widget instanceof Control && !((Control)widget).isVisible();
        } catch (IllegalArgumentException e) {
            // The widget is disposed.
            return true;
        }
    }
}
