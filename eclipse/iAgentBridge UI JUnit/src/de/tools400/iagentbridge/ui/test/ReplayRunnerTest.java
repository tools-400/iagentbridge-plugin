/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.ui.model.ClosedDialogs;
import de.tools400.iagentbridge.ui.model.Rendering;
import de.tools400.iagentbridge.ui.model.ReplayRunner;
import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.WorkspaceObjects;

/**
 * ui_replay plays scripts one after the other, each until its first failing
 * step; then it closes the dialogs, that the script opened. A script fails,
 * too, if the error log has new errors. The runner runs here with an
 * environment of the test in place of the test instance and its clock.
 */
public class ReplayRunnerTest {

    private static final String CLICK = "{\"tool\":\"ui_click\",\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"button(\\\"OK\\\")\"}"; //$NON-NLS-1$
    private static final String COMMAND = "{\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"x\"}"; //$NON-NLS-1$
    private static final String RENDERING = "{\"swt\":4950,\"os\":\"Windows 11 10.0\",\"dpi\":96,\"autoScale\":\"default\",\"theme\":\"t\",\"font\":\"Segoe UI 9\"}"; //$NON-NLS-1$
    private static final String SCREENSHOT = "{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"P\\\").bot()\",\"file\":\"images/p.png\"}"; //$NON-NLS-1$
    /** A screenshot without file: no image for the documentation */
    private static final String SCREENSHOT_WITHOUT_FILE = "{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"P\\\").bot()\"}"; //$NON-NLS-1$
    private static final String WAIT_30 = "{\"tool\":\"ui_wait\",\"jobsIdle\":true,\"timeoutSeconds\":30}"; //$NON-NLS-1$
    private static final String NOT_FOUND = "button(\"OK\") not found in shell(\"P\").bot() after 0.4 s."; //$NON-NLS-1$
    private static final String TIME_UP = "The time of 1 s is up: call ui_replay again for the scripts, that stopped or did not run.\n"; //$NON-NLS-1$
    private static final String SNAPSHOT = "  Snapshot of the active shell:\n  shell \"P\" [w1]\n    button \"OK\" [w2] disabled\n"; //$NON-NLS-1$

    @Test
    public void testPassed() {
        TestEnvironment environment = new TestEnvironment();
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK), //$NON-NLS-1$ //$NON-NLS-2$
            script("b.json", null, COMMAND))); //$NON-NLS-1$

        assertEquals("Scripts: 2 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed a.json: 2 steps in 0.2 s.\n" //$NON-NLS-1$
            + "passed b.json: 1 step in 0.1 s.\n", report); //$NON-NLS-1$
        assertEquals("a script without language runs in every language", 3, environment.steps.size()); //$NON-NLS-1$
        assertEquals(Arrays.asList(Long.valueOf(10000), Long.valueOf(10000), Long.valueOf(10000)), environment.waits);
    }

    @Test
    public void testFailed() {
        TestEnvironment environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(2), "button(\"OK\") not found in shell(\"P\").bot() after 10 s."); //$NON-NLS-1$
        environment.errors = Arrays.asList("java.lang.NullPointerException in de.example.Listener"); //$NON-NLS-1$
        environment.dialogs = Arrays.asList("P"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK, COMMAND), //$NON-NLS-1$ //$NON-NLS-2$
            script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 0 passed, 2 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: step 2 of 3 " + CLICK + ": button(\"OK\") not found in shell(\"P\").bot() after 10 s.\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  New errors in the error log:\n" //$NON-NLS-1$
            + "  - java.lang.NullPointerException in de.example.Listener\n" //$NON-NLS-1$
            + "  Closed the dialogs of the script: \"P\".\n" //$NON-NLS-1$
            + "  Snapshot of the active shell:\n" //$NON-NLS-1$
            + "  shell \"P\" [w1]\n" //$NON-NLS-1$
            + "    button \"OK\" [w2] disabled\n" //$NON-NLS-1$
            + "failed b.json: no step failed, but the error log has new errors:\n" //$NON-NLS-1$
            + "  - java.lang.NullPointerException in de.example.Listener\n", report); //$NON-NLS-1$
        assertEquals("the failed step ends its script, the next script runs", 3, environment.steps.size()); //$NON-NLS-1$
    }

    /**
     * A dialog, that refuses Cancel, e.g. a wizard, whose performCancel()
     * returns false, stays open: the report names it, because the next script
     * starts with it.
     */
    @Test
    public void testDialogsStillOpen() {
        TestEnvironment environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(1), "button(\"OK\") not found in shell(\"P\").bot() after 10 s."); //$NON-NLS-1$
        environment.dialogs = Arrays.asList("Message"); //$NON-NLS-1$
        environment.stillOpen = Arrays.asList("Veto", "Wizard"); //$NON-NLS-1$ //$NON-NLS-2$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", CLICK))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 0 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: step 1 of 1 " + CLICK + ": button(\"OK\") not found in shell(\"P\").bot() after 10 s.\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  Closed the dialogs of the script: \"Message\".\n" //$NON-NLS-1$
            + "  Still open, the next script starts with them: \"Veto\", \"Wizard\".\n" //$NON-NLS-1$
            + "  Snapshot of the active shell:\n" //$NON-NLS-1$
            + "  shell \"P\" [w1]\n" //$NON-NLS-1$
            + "    button \"OK\" [w2] disabled\n", report); //$NON-NLS-1$
    }

    /**
     * A native menu, that a failed script left open, is closed before its
     * dialogs; otherwise every action of the next script would be refused. The
     * report names it, and one, that stayed open.
     */
    @Test
    public void testNativeMenuClosed() {
        TestEnvironment environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(1), "No menu item 'Maximise'. The menu has: 'Close', 'Maximize'."); //$NON-NLS-1$
        environment.nativeMenu = "'Close', 'Maximize'"; //$NON-NLS-1$
        environment.dialogs = Arrays.asList("Message"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", CLICK))); //$NON-NLS-1$ //$NON-NLS-2$

        assertTrue(report, report.contains("\n  Closed the native menu of the script: 'Close', 'Maximize'.\n" //$NON-NLS-1$
            + "  Closed the dialogs of the script: \"Message\".\n")); //$NON-NLS-1$

        environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(1), NOT_FOUND);
        environment.nativeMenu = "'Close', 'Maximize'"; //$NON-NLS-1$
        environment.nativeMenuClosed = false;
        report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", CLICK))); //$NON-NLS-1$ //$NON-NLS-2$

        assertTrue(report, report.contains("\n  Still open, the next script starts with it: the native menu 'Close', 'Maximize'.\n")); //$NON-NLS-1$
    }

    /**
     * An answer of ui_file_dialog or ui_message_box, that no dialog took, fails
     * a script, in which no step failed: the dialog, that the script expects,
     * did not open. The next script starts without it.
     */
    @Test
    public void testUnusedDialogAnswer() {
        TestEnvironment environment = new TestEnvironment();
        environment.unusedAnswers.add("file C:\\x\\a.dmp"); //$NON-NLS-1$
        environment.unusedAnswers.add("message box NO, if it shows \"Aktion\""); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND), //$NON-NLS-1$ //$NON-NLS-2$
            script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 1 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: no step failed, but no dialog took the answers of ui_file_dialog or ui_message_box, that the script prepared:\n" //$NON-NLS-1$
            + "  - file C:\\x\\a.dmp\n" //$NON-NLS-1$
            + "  - message box NO, if it shows \"Aktion\"\n" //$NON-NLS-1$
            + "passed b.json: 1 step in 0.1 s.\n", report); //$NON-NLS-1$
    }

    /**
     * The answers of ui_file_dialog are forgotten at the end of every script,
     * also of one, that failed or stopped, and without the isolation: the
     * failure of the step is the reason, not the answer, that is left.
     */
    @Test
    public void testDialogAnswersEndWithEveryScript() {
        TestEnvironment environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(1), NOT_FOUND);
        environment.unusedAnswers.add("directory C:\\x"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", CLICK))); //$NON-NLS-1$ //$NON-NLS-2$

        assertTrue(report, report.startsWith("Scripts: 0 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: step 1 of 1 " + CLICK + ": " + NOT_FOUND + "\n")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertTrue(report, !report.contains("ui_file_dialog")); //$NON-NLS-1$
        assertEquals(1, environment.endScriptCalls);
        assertTrue(environment.unusedAnswers.isEmpty());

        environment = new TestEnvironment();
        environment.stepMillis = 2000;
        environment.unusedAnswers.add("directory C:\\x"); //$NON-NLS-1$
        report = new ReplayRunner(environment, 1, 10).run(Arrays.asList(script("a.json", "de", COMMAND, COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertTrue(report, report.contains("stopped a.json")); //$NON-NLS-1$
        assertEquals(1, environment.endScriptCalls);
        assertTrue(environment.unusedAnswers.isEmpty());
    }

    @Test
    public void testSkipped() {
        TestEnvironment environment = new TestEnvironment();
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("en.json", "en", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals(
            "Scripts: 0 passed, 0 failed, 0 stopped, 1 skipped, 0 not run.\n" //$NON-NLS-1$
                + "skipped en.json: written in the language 'en', the test instance runs in 'de'. Replay it in a test instance with -nl en.\n", //$NON-NLS-1$
            report);
        assertEquals(0, environment.steps.size());
    }

    /**
     * Without -nl the test instance runs in the language of the JVM, e.g.
     * 'de_DE', and loads the same texts as with 'de': only the language counts,
     * not the country.
     */
    @Test
    public void testLanguageWithoutCountry() {
        TestEnvironment environment = new TestEnvironment();
        environment.language = "de_DE"; //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("de.json", "de", COMMAND), //$NON-NLS-1$ //$NON-NLS-2$
            script("de_CH.json", "de_CH", COMMAND), script("en.json", "en", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertEquals(
            "Scripts: 2 passed, 0 failed, 0 stopped, 1 skipped, 0 not run.\n" //$NON-NLS-1$
                + "passed de.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
                + "passed de_CH.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
                + "skipped en.json: written in the language 'en', the test instance runs in 'de_DE'. Replay it in a test instance with -nl en.\n", //$NON-NLS-1$
            report);

        environment = new TestEnvironment();
        report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("de_DE.json", "de_DE", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\npassed de_DE.json: 1 step in 0.1 s.\n", report); //$NON-NLS-1$
    }

    @Test
    public void testTimeUp() {
        TestEnvironment environment = new TestEnvironment();
        environment.stepMillis = 600;
        environment.dialogs = Arrays.asList("P"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 1, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK, COMMAND), //$NON-NLS-1$ //$NON-NLS-2$
            script("b.json", "de", COMMAND), script("c.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 2 not run.\n" //$NON-NLS-1$
            + "stopped a.json: the time of 1 s was up before step 3 of 3.\n" //$NON-NLS-1$
            + "  Closed the dialogs of the script: \"P\".\n" //$NON-NLS-1$
            + "not run b.json\n" //$NON-NLS-1$
            + "not run c.json\n" //$NON-NLS-1$
            + TIME_UP, report);
        assertEquals("a step waits no longer than the time, that is left", Arrays.asList(Long.valueOf(1000), Long.valueOf(400)), //$NON-NLS-1$
            environment.waits);
        assertEquals("the closing ends at the latest 5 s after the stop", Arrays.asList(Long.valueOf(5000)), environment.closeTimeouts); //$NON-NLS-1$
    }

    /**
     * A step of ui_wait waits with its own timeout, not for a target: it gets
     * at most the time, that is left, in whole seconds, rounded up.
     */
    @Test
    public void testWaitGetsTheTimeThatIsLeft() {
        TestEnvironment environment = new TestEnvironment();
        environment.stepDurations.put(Integer.valueOf(2), Long.valueOf(45000));
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", WAIT_30, COMMAND, WAIT_30, //$NON-NLS-1$ //$NON-NLS-2$
            "{\"tool\":\"ui_wait\",\"shell\":\"P\"}", "{\"tool\":\"ui_wait\",\"shell\":\"P\",\"timeoutSeconds\":2}"))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\npassed a.json: 5 steps in 45.4 s.\n", report); //$NON-NLS-1$
        assertEquals("time left: 50 s, 4.9 s, 4.8 s, 4.7 s", Arrays.asList("30", null, "5", "5", "2"), timeouts(environment.steps)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    }

    /**
     * A step, whose wait the time of all scripts cut short, and that fails when
     * the time is up, stops the script; it is no failure of the script. A
     * failure before the end of the time, or of a step of ui_wait, whose own
     * timeout was not cut, is one.
     */
    @Test
    public void testWaitCutByTheTimeIsNoFailureOfTheScript() {
        TestEnvironment environment = new TestEnvironment();
        environment.stepMillis = 600;
        environment.failures.put(Integer.valueOf(2), NOT_FOUND);
        environment.dialogs = Arrays.asList("P"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 1, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK, COMMAND), //$NON-NLS-1$ //$NON-NLS-2$
            script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals(Arrays.asList(Long.valueOf(1000), Long.valueOf(400)), environment.waits);
        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 1 not run.\n" //$NON-NLS-1$
            + "stopped a.json: the time of 1 s was up during step 2 of 3: " + NOT_FOUND + "\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  Closed the dialogs of the script: \"P\".\n" //$NON-NLS-1$
            + "not run b.json\n" //$NON-NLS-1$
            + TIME_UP, report);
        assertEquals("no snapshot of a stopped script", 0, environment.snapshotTimeouts.size()); //$NON-NLS-1$

        // The cut timeout of ui_wait.
        environment = new TestEnvironment();
        environment.stepDurations.put(Integer.valueOf(1), Long.valueOf(45200));
        environment.stepDurations.put(Integer.valueOf(2), Long.valueOf(5000));
        environment.failures.put(Integer.valueOf(2), "Waiting for the end of all jobs timed out."); //$NON-NLS-1$
        report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND, WAIT_30))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "stopped a.json: the time of 50 s was up during step 2 of 2: Waiting for the end of all jobs timed out.\n" //$NON-NLS-1$
            + "The time of 50 s is up: call ui_replay again for the scripts, that stopped or did not run.\n", report); //$NON-NLS-1$

        // A cut wait, that fails before the end of the time.
        environment = new TestEnvironment();
        environment.stepDurations.put(Integer.valueOf(1), Long.valueOf(700));
        environment.failures.put(Integer.valueOf(2), "button(\"OK\") in shell(\"P\").bot() is no tree, but the step names an item."); //$NON-NLS-1$
        report = new ReplayRunner(environment, 1, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(report, true, report.contains("failed a.json: step 2 of 2 ")); //$NON-NLS-1$

        // A step of ui_wait, whose own timeout is shorter than the time left.
        environment = new TestEnvironment();
        environment.stepDurations.put(Integer.valueOf(1), Long.valueOf(47500));
        environment.stepDurations.put(Integer.valueOf(2), Long.valueOf(3000));
        environment.failures.put(Integer.valueOf(2), "Waiting for the shell \"P\" timed out after 2.0 s."); //$NON-NLS-1$
        report = new ReplayRunner(environment, 50, 10)
            .run(Arrays.asList(script("a.json", "de", COMMAND, "{\"tool\":\"ui_wait\",\"shell\":\"P\",\"timeoutSeconds\":2}"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(report, true, report.contains("failed a.json: step 2 of 2 ")); //$NON-NLS-1$
    }

    /**
     * A step, whose wait the time cut, found its target, but its action fails
     * after the end of the time, e.g. the UI thread stays busy: that is a
     * failure of the script, not the end of the time, with snapshot.
     */
    @Test
    public void testActionFailureAfterTheEndIsAFailure() {
        TestEnvironment environment = new TestEnvironment();
        environment.stepDurations.put(Integer.valueOf(1), Long.valueOf(45000));
        environment.stepDurations.put(Integer.valueOf(2), Long.valueOf(20100));
        environment.failures.put(Integer.valueOf(2), "UI thread busy for 20 s - the action is still running."); //$NON-NLS-1$
        environment.actionFailures.add(Integer.valueOf(2));
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 0 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: step 2 of 2 " + CLICK + ": UI thread busy for 20 s - the action is still running.\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  Snapshot of the active shell:\n" //$NON-NLS-1$
            + "  shell \"P\" [w1]\n" //$NON-NLS-1$
            + "    button \"OK\" [w2] disabled\n", report); //$NON-NLS-1$
    }

    /**
     * A script, that the end of the time stops, names the new errors of the
     * error log, too, during a step and before one.
     */
    @Test
    public void testNewErrorsOfAStoppedScript() {
        TestEnvironment during = new TestEnvironment();
        during.stepMillis = 600;
        during.failures.put(Integer.valueOf(2), NOT_FOUND);
        during.errors = Arrays.asList("de.example: java.lang.NullPointerException"); //$NON-NLS-1$
        String report = new ReplayRunner(during, 1, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK, COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "stopped a.json: the time of 1 s was up during step 2 of 3: " + NOT_FOUND + "\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  New errors in the error log:\n" //$NON-NLS-1$
            + "  - de.example: java.lang.NullPointerException\n" //$NON-NLS-1$
            + TIME_UP, report);

        TestEnvironment before = new TestEnvironment();
        before.stepMillis = 600;
        before.errors = during.errors;
        report = new ReplayRunner(before, 1, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK, COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "stopped a.json: the time of 1 s was up before step 3 of 3.\n" //$NON-NLS-1$
            + "  New errors in the error log:\n" //$NON-NLS-1$
            + "  - de.example: java.lang.NullPointerException\n" //$NON-NLS-1$
            + TIME_UP, report);
    }

    /**
     * After a failing step the snapshot and the closing of the dialogs end at
     * the latest 5 s after the failure, if the time is up; the closing gets at
     * least 2 s. Here the action of the second step, which starts at 45 s of 50
     * s, is still running after 20 s, and the UI thread stays busy.
     */
    @Test
    public void testWorkAfterTheTimeIsLimited() {
        TestEnvironment environment = new TestEnvironment();
        environment.stepDurations.put(Integer.valueOf(1), Long.valueOf(45000));
        environment.stepDurations.put(Integer.valueOf(2), Long.valueOf(20000));
        environment.failures.put(Integer.valueOf(2), "UI thread busy for 20 s - the action is still running."); //$NON-NLS-1$
        environment.snapshotMillis = 10000;
        environment.closeMillis = 10000;
        long start = environment.currentMillis();
        String report = new ReplayRunner(environment, 50, 5).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 0 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: step 2 of 2 " + CLICK + ": UI thread busy for 20 s - the action is still running.\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  The dialogs of the script could not be closed: java.lang.IllegalStateException: UI thread busy for 2 s\n" //$NON-NLS-1$
            + "  No snapshot: java.lang.IllegalStateException: UI thread busy for 5 s\n", report); //$NON-NLS-1$
        assertEquals(Arrays.asList(Long.valueOf(5000)), environment.snapshotTimeouts);
        assertEquals(Arrays.asList(Long.valueOf(2000)), environment.closeTimeouts);
        assertEquals("ends 22 s after the time of 50 s", 72000, environment.currentMillis() - start); //$NON-NLS-1$
    }

    @Test
    public void testInvalidScripts() {
        TestEnvironment environment = new TestEnvironment();
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(new ReplayRunner.Source("broken.json", "{"), //$NON-NLS-1$ //$NON-NLS-2$
            script("step.json", "de", COMMAND, "{\"tool\":\"ui_foo\"}"), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            ReplayRunner.Source.unreadable("gone.json", "java.nio.file.NoSuchFileException: gone.json"))); //$NON-NLS-1$ //$NON-NLS-2$

        String[] lines = report.split("\n"); //$NON-NLS-1$
        assertEquals(report, 4, lines.length);
        assertEquals("Scripts: 0 passed, 3 failed, 0 stopped, 0 skipped, 0 not run.", lines[0]); //$NON-NLS-1$
        // The text of the exception depends on the version of Gson.
        assertEquals(lines[1], true, lines[1].startsWith("failed broken.json: The script is no valid JSON: ")); //$NON-NLS-1$
        assertEquals("failed step.json: step 2: Unknown tool 'ui_foo'.", lines[2]); //$NON-NLS-1$
        assertEquals("failed gone.json: cannot be read: java.nio.file.NoSuchFileException: gone.json", lines[3]); //$NON-NLS-1$
        assertEquals("a script with an invalid step runs no step", 0, environment.steps.size()); //$NON-NLS-1$
    }

    /**
     * A locator, that is no locator, is found before the first step runs, not
     * after the steps before it.
     */
    @Test
    public void testInvalidLocatorIsCheckedBeforeTheRun() {
        TestEnvironment environment = new TestEnvironment();
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND, //$NON-NLS-1$ //$NON-NLS-2$
            "{\"tool\":\"ui_click\",\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"buton(\\\"OK\\\")\"}"))); //$NON-NLS-1$

        assertEquals("Scripts: 0 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: step 2: 'buton(\"OK\")' is no locator of the UI tools.\n", report); //$NON-NLS-1$
        assertEquals(0, environment.steps.size());
    }

    /**
     * A field 'requires', that is neither a string nor an array of strings,
     * fails its script; the other scripts run.
     */
    @Test
    public void testRequiresNullFailsOnlyItsScript() {
        TestEnvironment environment = new TestEnvironment();
        ReplayRunner.Source broken = new ReplayRunner.Source("broken.json", //$NON-NLS-1$
            "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":[null],\"steps\":[" + COMMAND + "]}"); //$NON-NLS-1$ //$NON-NLS-2$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND), broken)); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 1 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed a.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
            + "failed broken.json: Field 'requires' must be a string or an array of strings.\n", report); //$NON-NLS-1$
    }

    @Test
    public void testFailingEnvironment() {
        TestEnvironment environment = new TestEnvironment();
        environment.exception = new IllegalStateException("Widget is disposed"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 0 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: step 1 of 1 " + COMMAND + ": java.lang.IllegalStateException: Widget is disposed\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  Snapshot of the active shell:\n" //$NON-NLS-1$
            + "  shell \"P\" [w1]\n" //$NON-NLS-1$
            + "    button \"OK\" [w2] disabled\n", report); //$NON-NLS-1$
    }

    /**
     * A LinkageError of a step, e.g. a class of the plug-in under test, that is
     * missing, fails its script; the results of the other scripts stay.
     */
    @Test
    public void testLinkageErrorFailsOnlyItsScript() {
        TestEnvironment environment = new TestEnvironment();
        environment.error = new NoClassDefFoundError("de/example/Gone"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        String[] lines = report.split("\n"); //$NON-NLS-1$
        assertEquals("Scripts: 0 passed, 2 failed, 0 stopped, 0 skipped, 0 not run.", lines[0]); //$NON-NLS-1$
        assertEquals("failed a.json: step 1 of 1 " + COMMAND + ": java.lang.NoClassDefFoundError: de/example/Gone", lines[1]); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(2, environment.steps.size());
    }

    /**
     * An interrupt of the thread of the server, e.g. when the server is
     * stopped, ends the run: the interrupted script is stopped, no dialog is
     * closed, the other scripts do not run, and the thread stays interrupted.
     */
    @Test
    public void testInterruptEndsTheRun() {
        TestEnvironment environment = new TestEnvironment();
        environment.interruptAtStep = 1;
        environment.dialogs = Arrays.asList("P"); //$NON-NLS-1$
        String report;
        boolean interrupted;
        try {
            report = new ReplayRunner(environment, 50, 10)
                .run(Arrays.asList(script("a.json", "de", COMMAND, COMMAND), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        } finally {
            interrupted = Thread.interrupted();
        }

        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 1 not run.\n" //$NON-NLS-1$
            + "stopped a.json: interrupted during step 1 of 2.\n" //$NON-NLS-1$
            + "not run b.json\n", report); //$NON-NLS-1$
        assertEquals(1, environment.steps.size());
        assertEquals("the thread stays interrupted", true, interrupted); //$NON-NLS-1$
        assertEquals("no dialog is closed", 0, environment.closeTimeouts.size()); //$NON-NLS-1$

        // The test instance, that sets the flag again and wraps the exception.
        environment = new TestEnvironment();
        environment.beginException = new IllegalStateException("java.lang.InterruptedException"); //$NON-NLS-1$
        environment.interruptBegin = true;
        try {
            report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        } finally {
            interrupted = Thread.interrupted();
        }
        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 1 not run.\n" //$NON-NLS-1$
            + "stopped a.json: interrupted before the script.\n" //$NON-NLS-1$
            + "not run b.json\n", report); //$NON-NLS-1$
        assertEquals(true, interrupted);
    }

    /**
     * Like every UI tool, ui_replay puts the late failures of earlier actions
     * in front of its result; they belong to no script.
     */
    @Test
    public void testPendingFailuresBeforeTheFirstScript() {
        TestEnvironment environment = new TestEnvironment();
        environment.pendingFailures = "The earlier action ui_click w5 failed: java.lang.NullPointerException\n"; //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("The earlier action ui_click w5 failed: java.lang.NullPointerException\n" //$NON-NLS-1$
            + "Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed a.json: 1 step in 0.1 s.\n", report); //$NON-NLS-1$
        assertEquals("taken before the first script and after the last one", 2, environment.pendingFailuresTaken); //$NON-NLS-1$
    }

    /**
     * A late failure of an action, that ends after the last step of its script,
     * e.g. because the closing of the dialogs after a failure lets the action
     * go on, is named under that script, also after the last script.
     */
    @Test
    public void testLateFailuresAfterAScript() {
        TestEnvironment environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(2), NOT_FOUND);
        environment.lateFailuresOnClose.add("The earlier action ui_click w5 failed: java.lang.NullPointerException: after Cancel of Q\n"); //$NON-NLS-1$
        environment.lateFailuresOnClose.add("The earlier action ui_click w9 failed: java.lang.IllegalStateException\n"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND, CLICK), //$NON-NLS-1$ //$NON-NLS-2$
            script("b.json", "de", COMMAND), script("c.json", "de", COMMAND, CLICK))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertEquals("failed a.json: step 2 of 2 " + CLICK + ": " + NOT_FOUND + "\n" + SNAPSHOT //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "  Late failure of an action of this script: The earlier action ui_click w5 failed: java.lang.NullPointerException: after Cancel of Q\n" //$NON-NLS-1$
            + "passed b.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
            + "failed c.json: step 2 of 2 " + CLICK + ": " + NOT_FOUND + "\n" + SNAPSHOT //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "  Late failure of an action of this script: The earlier action ui_click w9 failed: java.lang.IllegalStateException\n", //$NON-NLS-1$
            scriptLines(report));
        assertEquals("all taken", "", environment.pendingFailures); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A late failure, that ends, while the runner reads a script, that does not
     * play, e.g. one of another language, belongs to an action of the script,
     * that played before.
     */
    @Test
    public void testLateFailureWhileAScriptIsSkipped() {
        TestEnvironment environment = new TestEnvironment();
        environment.lateFailureAtLanguageCall = 2;
        environment.lateFailure = "The earlier action ui_click w5 failed: java.lang.NullPointerException\n"; //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND), //$NON-NLS-1$ //$NON-NLS-2$
            script("en.json", "en", COMMAND), script("c.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertEquals("passed a.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
            + "  Late failure of an action of this script: The earlier action ui_click w5 failed: java.lang.NullPointerException\n" //$NON-NLS-1$
            + "skipped en.json: written in the language 'en', the test instance runs in 'de'. Replay it in a test instance with -nl en.\n" //$NON-NLS-1$
            + "passed c.json: 1 step in 0.1 s.\n", scriptLines(report)); //$NON-NLS-1$
    }

    /**
     * A LinkageError of the snapshot after a failing step, e.g. a class of the
     * plug-in under test, that is missing, ends neither the run nor its result:
     * the report names it, and the next script runs.
     */
    @Test
    public void testLinkageErrorOfTheSnapshot() {
        TestEnvironment environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(2), NOT_FOUND);
        environment.snapshotError = new NoClassDefFoundError("de/example/Painter"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10)
            .run(Arrays.asList(script("a.json", "de", COMMAND, CLICK), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertEquals("failed a.json: step 2 of 2 " + CLICK + ": " + NOT_FOUND + "\n" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "  No snapshot: java.lang.NoClassDefFoundError: de/example/Painter\n" //$NON-NLS-1$
            + "passed b.json: 1 step in 0.1 s.\n", scriptLines(report)); //$NON-NLS-1$
    }

    /**
     * The same for a LinkageError of the closing of the dialogs.
     */
    @Test
    public void testLinkageErrorOfTheClosing() {
        TestEnvironment environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(2), NOT_FOUND);
        environment.closeError = new NoClassDefFoundError("de/example/CancelHelper"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10)
            .run(Arrays.asList(script("a.json", "de", COMMAND, CLICK), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertEquals("failed a.json: step 2 of 2 " + CLICK + ": " + NOT_FOUND + "\n" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "  The dialogs of the script could not be closed: java.lang.NoClassDefFoundError: de/example/CancelHelper\n" + SNAPSHOT //$NON-NLS-1$
            + "passed b.json: 1 step in 0.1 s.\n", scriptLines(report)); //$NON-NLS-1$
    }

    /**
     * A dialog, whose closing throws, e.g. in performCancel() of a wizard of
     * the plug-in under test, stays open: the report names it with the
     * exception and its causes.
     */
    @Test
    public void testFailureOfTheClosing() {
        TestEnvironment environment = new TestEnvironment();
        environment.failures.put(Integer.valueOf(1), NOT_FOUND);
        environment.stillOpen = Arrays.asList("D1"); //$NON-NLS-1$
        environment.closeFailures = Arrays
            .asList(new ClosedDialogs.Failure("D1", new IllegalStateException("cancel failed", new NullPointerException("in performCancel()")))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", CLICK))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("failed a.json: step 1 of 1 " + CLICK + ": " + NOT_FOUND + "\n" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "  Still open, the next script starts with them: \"D1\".\n" //$NON-NLS-1$
            + "  Closing \"D1\" failed: java.lang.IllegalStateException: cancel failed\n" //$NON-NLS-1$
            + "  Caused by: java.lang.NullPointerException: in performCancel()\n" + SNAPSHOT, scriptLines(report)); //$NON-NLS-1$
    }

    /**
     * Images for the documentation are written only with 'screenshots': true; a
     * path relative to the script is resolved against its folder.
     */
    @Test
    public void testScreenshots() {
        String name = new File("scripts", "a.json").getPath(); //$NON-NLS-1$ //$NON-NLS-2$
        TestEnvironment skipping = new TestEnvironment();
        String report = new ReplayRunner(skipping, 50, 10, ReplayRunner.Images.SKIP)
            .run(Arrays.asList(script(name, "de", COMMAND, SCREENSHOT, SCREENSHOT))); //$NON-NLS-1$
        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed " + name + ": 3 steps in 0.1 s; 2 images not written (screenshots: false).\n", report); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(1, skipping.steps.size());

        TestEnvironment writing = new TestEnvironment();
        report = new ReplayRunner(writing, 50, 10, ReplayRunner.Images.WRITE).run(Arrays.asList(imageScript(name, "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$
        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed " + name + ": 2 steps in 0.2 s; 1 image written.\n", report); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(new File("scripts", "images/p.png").getPath(), writing.steps.get(1).toArguments(null).get("file").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * The images of a script are written only in the rendering, in which it was
     * recorded, and only for a script with a language: else no step plays.
     * Without 'screenshots' the images are not written, and nothing is checked.
     */
    @Test
    public void testScreenshots_languageAndRendering() {
        TestEnvironment environment = new TestEnvironment();
        String report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.WRITE)
            .run(Arrays.asList(imageScript("a.json", null, COMMAND, SCREENSHOT))); //$NON-NLS-1$
        assertEquals("failed a.json: a script with images needs the field 'language', so that an image belongs to one language.\n", //$NON-NLS-1$
            scriptLines(report));

        report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.WRITE).run(Arrays.asList(script("b.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("failed b.json: a script with images needs the field 'rendering'. The test instance renders with " + RENDERING //$NON-NLS-1$
            + ": add it to the script, if its images shall look like that.\n", scriptLines(report)); //$NON-NLS-1$

        environment.rendering = Rendering.of(4630, "Windows 11 10.0", 120, "default", "t", "Segoe UI 9"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.WRITE)
            .run(Arrays.asList(imageScript("c.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(
            "failed c.json: its images are not written, the rendering differs from the script: swt 4630 instead of 4950, dpi 120 " //$NON-NLS-1$
                + "instead of 96. Record the script again or change its field 'rendering', if the images shall look like that.\n", //$NON-NLS-1$
            scriptLines(report));
        assertEquals("no step played", 0, environment.steps.size()); //$NON-NLS-1$

        report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.SKIP).run(Arrays.asList(script("d.json", null, COMMAND, SCREENSHOT))); //$NON-NLS-1$
        assertEquals("passed d.json: 2 steps in 0.1 s; 1 image not written (screenshots: false).\n", scriptLines(report)); //$NON-NLS-1$
        assertEquals("a script without images needs no rendering", ReplayRunner.ScriptResult.Kind.PASSED, //$NON-NLS-1$
            new ReplayRunner(new TestEnvironment(), 50, 10, ReplayRunner.Images.WRITE).play(Arrays.asList(script("e.json", "de", COMMAND))) //$NON-NLS-1$ //$NON-NLS-2$
                .getScripts().get(0).getKind());
    }

    @Test
    public void testScreenshots_renderingCannotBeRead() {
        TestEnvironment environment = new TestEnvironment();
        environment.renderingException = new IllegalStateException("UI thread busy for 10 s"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.WRITE)
            .run(Arrays.asList(imageScript("a.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("failed a.json: the rendering of the test instance could not be read: java.lang.IllegalStateException: UI thread busy " //$NON-NLS-1$
            + "for 10 s\n", scriptLines(report)); //$NON-NLS-1$
    }

    /**
     * Review 1.6: an interrupt while the rendering is read ends the run like
     * one before the script: the script is stopped, not failed.
     */
    @Test
    public void testScreenshots_interruptedWhileReadingTheRendering() {
        TestEnvironment environment = new TestEnvironment();
        environment.renderingException = new IllegalStateException("java.lang.InterruptedException"); //$NON-NLS-1$
        environment.interruptRendering = true;
        String report;
        boolean interrupted;
        try {
            report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.WRITE)
                .run(Arrays.asList(imageScript("a.json", "de", COMMAND, SCREENSHOT), imageScript("b.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        } finally {
            interrupted = Thread.interrupted();
        }
        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 1 not run.\n" //$NON-NLS-1$
            + "stopped a.json: interrupted before the script.\n" //$NON-NLS-1$
            + "not run b.json\n", report); //$NON-NLS-1$
        assertEquals(true, interrupted);
    }

    /**
     * A hint of a step, e.g. that the screen limited the size of the shell of
     * an image, is no failure: the step passes, and the line of the script
     * names the hint.
     */
    @Test
    public void testHintOfAStep() {
        TestEnvironment environment = new TestEnvironment();
        environment.hints.put(Integer.valueOf(2), "The shell is 900 x 1460 instead of 900 x 3000: the screen limits its size."); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.WRITE)
            .run(Arrays.asList(imageScript("a.json", "de", COMMAND, SCREENSHOT, COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed a.json: 3 steps in 0.3 s; 1 image written. Step 2 of 3: The shell is 900 x 1460 instead of 900 x 3000: the screen limits " //$NON-NLS-1$
            + "its size.\n", report); //$NON-NLS-1$
    }

    /**
     * A test instance, that does not answer before a script or whose error log
     * cannot be read: the report names it, the other scripts run.
     */
    @Test
    public void testFailingBeginAndErrorLog() {
        TestEnvironment environment = new TestEnvironment();
        environment.beginException = new IllegalStateException("UI thread busy for 10 s"); //$NON-NLS-1$
        environment.errorsException = new IllegalStateException("log locked"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(script("a.json", "de", COMMAND), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertEquals("Scripts: 0 passed, 2 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "failed a.json: the test instance did not answer before the script: java.lang.IllegalStateException: UI thread busy for 10 s\n" //$NON-NLS-1$
            + "failed b.json: no step failed, but the error log has new errors:\n" //$NON-NLS-1$
            + "  - the error log could not be read: java.lang.IllegalStateException: log locked\n", report); //$NON-NLS-1$
        assertEquals(1, environment.steps.size());
    }

    /**
     * The result per script, that the JUnit runner of the scripts reports: its
     * name, kind and text, with the late failures of its actions; the failures
     * of earlier actions stand apart. The text of the report is the one of
     * run().
     */
    @Test
    public void testPlay_resultPerScript() {
        TestEnvironment environment = new TestEnvironment();
        environment.pendingFailures = "The earlier action ui_click w5 failed: java.lang.NullPointerException\n"; //$NON-NLS-1$
        environment.failures.put(Integer.valueOf(3), NOT_FOUND);
        environment.lateFailuresOnClose.add("The earlier action ui_click w9 failed: java.lang.IllegalStateException\n"); //$NON-NLS-1$
        ReplayRunner.Report report = new ReplayRunner(environment, 50, 10).play(Arrays.asList(script("a.json", "de", COMMAND), //$NON-NLS-1$ //$NON-NLS-2$
            script("en.json", "en", COMMAND), script("b.json", "de", COMMAND, COMMAND, CLICK))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        String passed = "passed a.json: 1 step in 0.1 s.\n"; //$NON-NLS-1$
        String skipped = "skipped en.json: written in the language 'en', the test instance runs in 'de'. Replay it in a test instance with -nl en.\n"; //$NON-NLS-1$
        String failed = "failed b.json: step 3 of 3 " + CLICK + ": " + NOT_FOUND + "\n" + SNAPSHOT //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "  Late failure of an action of this script: The earlier action ui_click w9 failed: java.lang.IllegalStateException\n"; //$NON-NLS-1$
        assertEquals("The earlier action ui_click w5 failed: java.lang.NullPointerException\n", report.getPendingFailures()); //$NON-NLS-1$
        assertEquals(3, report.getScripts().size());
        assertScript(report.getScripts().get(0), "a.json", ReplayRunner.ScriptResult.Kind.PASSED, passed); //$NON-NLS-1$
        assertScript(report.getScripts().get(1), "en.json", ReplayRunner.ScriptResult.Kind.SKIPPED, skipped); //$NON-NLS-1$
        assertScript(report.getScripts().get(2), "b.json", ReplayRunner.ScriptResult.Kind.FAILED, failed); //$NON-NLS-1$
        assertEquals(Arrays.asList("The earlier action ui_click w9 failed: java.lang.IllegalStateException"), //$NON-NLS-1$
            report.getScripts().get(2).getLateFailures());
        assertEquals(Collections.emptyList(), report.getScripts().get(0).getLateFailures());
        assertEquals("The earlier action ui_click w5 failed: java.lang.NullPointerException\n" //$NON-NLS-1$
            + "Scripts: 1 passed, 1 failed, 0 stopped, 1 skipped, 0 not run.\n" + passed + skipped + failed, report.toText()); //$NON-NLS-1$
    }

    /**
     * A script, that the end of the time or an interrupt stopped, is stopped;
     * the scripts after it did not run.
     */
    @Test
    public void testPlay_stoppedAndNotRun() {
        TestEnvironment environment = new TestEnvironment();
        environment.stepMillis = 600;
        ReplayRunner.Report report = new ReplayRunner(environment, 1, 10)
            .play(Arrays.asList(script("a.json", "de", COMMAND, CLICK, COMMAND), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertScript(report.getScripts().get(0), "a.json", ReplayRunner.ScriptResult.Kind.STOPPED, //$NON-NLS-1$
            "stopped a.json: the time of 1 s was up before step 3 of 3.\n"); //$NON-NLS-1$
        assertScript(report.getScripts().get(1), "b.json", ReplayRunner.ScriptResult.Kind.NOT_RUN, "not run b.json\n"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Scripts: 0 passed, 0 failed, 1 stopped, 0 skipped, 1 not run.\n" //$NON-NLS-1$
            + "stopped a.json: the time of 1 s was up before step 3 of 3.\n" //$NON-NLS-1$
            + "not run b.json\n" + TIME_UP, report.toText()); //$NON-NLS-1$

        environment = new TestEnvironment();
        environment.interruptAtStep = 1;
        try {
            report = new ReplayRunner(environment, 50, 10)
                .play(Arrays.asList(script("a.json", "de", COMMAND, COMMAND), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        } finally {
            Thread.interrupted();
        }
        assertScript(report.getScripts().get(0), "a.json", ReplayRunner.ScriptResult.Kind.STOPPED, //$NON-NLS-1$
            "stopped a.json: interrupted during step 1 of 2.\n"); //$NON-NLS-1$
        assertScript(report.getScripts().get(1), "b.json", ReplayRunner.ScriptResult.Kind.NOT_RUN, "not run b.json\n"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A script, that requires more than the test instance, e.g. a connection to
     * the IBM i ("requires": "host"), plays in ui_replay, where the developer
     * signs on. The JUnit runner of the scripts skips it with the reason.
     */
    @Test
    public void testRequirements() {
        ReplayRunner.Source host = new ReplayRunner.Source("host.json", //$NON-NLS-1$
            "{\"format\":\"iagentbridge-ui-script/1\",\"language\":\"de\",\"requires\":\"host\",\"steps\":[" + COMMAND + "]}"); //$NON-NLS-1$ //$NON-NLS-2$
        ReplayRunner.Source two = new ReplayRunner.Source("two.json", //$NON-NLS-1$
            "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":[\"host\",\"printer\"],\"steps\":[" + COMMAND + "]}"); //$NON-NLS-1$ //$NON-NLS-2$

        TestEnvironment environment = new TestEnvironment();
        String report = new ReplayRunner(environment, 50, 10).run(Arrays.asList(host, two));
        assertEquals("Scripts: 2 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed host.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
            + "passed two.json: 1 step in 0.1 s.\n", report); //$NON-NLS-1$

        environment = new TestEnvironment();
        report = ReplayRunner.forTestRunner(environment, 50, 10, false, ReplayRunner.Isolation.off())
            .run(Arrays.asList(host, two, script("a.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 2 skipped, 0 not run.\n" //$NON-NLS-1$
            + "skipped host.json: it requires 'host', which the JUnit runner of the scripts does not give. Play it with ui_replay in a test " //$NON-NLS-1$
            + "instance.\n" //$NON-NLS-1$
            + "skipped two.json: it requires 'host', 'printer', which the JUnit runner of the scripts does not give. Play it with ui_replay " //$NON-NLS-1$
            + "in a test instance.\n" //$NON-NLS-1$
            + "passed a.json: 1 step in 0.1 s.\n", report); //$NON-NLS-1$
        assertEquals("only the script without requirements played", 1, environment.steps.size()); //$NON-NLS-1$
    }

    /**
     * The JUnit runner of the scripts writes images only, when it is told to,
     * like ui_replay.
     */
    @Test
    public void testScreenshotsOfTheTestRunner() {
        TestEnvironment environment = new TestEnvironment();
        String report = ReplayRunner.forTestRunner(environment, 50, 10, false, ReplayRunner.Isolation.off())
            .run(Arrays.asList(script("a.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed a.json: 2 steps in 0.1 s; 1 image not written (screenshots: false).\n", report); //$NON-NLS-1$

        environment = new TestEnvironment();
        report = ReplayRunner.forTestRunner(environment, 50, 10, true, ReplayRunner.Isolation.off())
            .run(Arrays.asList(imageScript("a.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed a.json: 2 steps in 0.2 s; 1 image written.\n", report); //$NON-NLS-1$
    }

    /**
     * With 'screenshots': 'check' the steps of ui_screenshot compare their
     * images with their files instead of writing them: the script names the
     * result per image, the report counts the images, that are the same and
     * that differ, of the passed scripts. The language and the rendering are
     * checked as for writing.
     */
    @Test
    public void testScreenshots_check() {
        String name = new File("scripts", "a.json").getPath(); //$NON-NLS-1$ //$NON-NLS-2$
        String image = new File("scripts", "images/p.png").getPath(); //$NON-NLS-1$ //$NON-NLS-2$
        TestEnvironment environment = new TestEnvironment();
        environment.imageChecks.put(Integer.valueOf(2), "same"); //$NON-NLS-1$
        environment.imageChecks.put(Integer.valueOf(3), "differs: 12 px in x=3..6, y=10..12 - tree [w7] (12 px)"); //$NON-NLS-1$
        ReplayRunner.Report report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.CHECK)
            .play(Arrays.asList(imageScript(name, "de", COMMAND, SCREENSHOT, SCREENSHOT), imageScript("b.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        assertEquals("Scripts: 2 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "Images: 1 same, 2 differ (of the passed scripts).\n" //$NON-NLS-1$
            + "passed " + name + ": 3 steps in 0.3 s; 2 images checked.\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  Image " + image + ": same\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  Image " + image + ": differs: 12 px in x=3..6, y=10..12 - tree [w7] (12 px)\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "passed b.json: 2 steps in 0.2 s; 1 image checked.\n" //$NON-NLS-1$
            + "  Image images/p.png: not checked\n", report.toText()); //$NON-NLS-1$
        assertEquals(Arrays.asList("same", "differs: 12 px in x=3..6, y=10..12 - tree [w7] (12 px)"), //$NON-NLS-1$ //$NON-NLS-2$
            report.getScripts().get(0).getImageChecks());
        assertEquals("the step checks its image", "true", environment.steps.get(1).toArguments(null).get("checkImage").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("a step, that is no image, is unchanged", null, environment.steps.get(0).toArguments(null).get("checkImage")); //$NON-NLS-1$ //$NON-NLS-2$

        TestEnvironment writing = new TestEnvironment();
        new ReplayRunner(writing, 50, 10, ReplayRunner.Images.WRITE).run(Arrays.asList(imageScript("c.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("writing does not check", null, writing.steps.get(1).toArguments(null).get("checkImage")); //$NON-NLS-1$ //$NON-NLS-2$

        String failed = new ReplayRunner(new TestEnvironment(), 50, 10, ReplayRunner.Images.CHECK)
            .run(Arrays.asList(script("d.json", "de", COMMAND, SCREENSHOT))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Scripts: 0 passed, 1 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "Images: 0 same, 0 differ (of the passed scripts).\n" //$NON-NLS-1$
            + "failed d.json: a script with images needs the field 'rendering'. The test instance renders with " + RENDERING //$NON-NLS-1$
            + ": add it to the script, if its images shall look like that.\n", failed); //$NON-NLS-1$
    }

    /**
     * Review 1.2: a step of ui_screenshot without 'file' writes no image for
     * the documentation and has none to check: it plays, but the script names
     * and counts no image.
     */
    @Test
    public void testScreenshots_checkWithoutFile() {
        TestEnvironment environment = new TestEnvironment();
        String report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.CHECK)
            .run(Arrays.asList(script("a.json", "de", COMMAND, SCREENSHOT_WITHOUT_FILE))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Scripts: 1 passed, 0 failed, 0 stopped, 0 skipped, 0 not run.\n" //$NON-NLS-1$
            + "Images: 0 same, 0 differ (of the passed scripts).\n" //$NON-NLS-1$
            + "passed a.json: 2 steps in 0.2 s.\n", report); //$NON-NLS-1$
        assertEquals("the step plays without checking", null, environment.steps.get(1).toArguments(null).get("checkImage")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * The isolation resets the remembered state before each script, that plays,
     * and names the script, that left it - of this call, else an earlier one -,
     * under the first line of the script; after the script it names the
     * objects, that are new or missing. A script, that does not play, is not
     * isolated.
     */
    @Test
    public void testIsolation() {
        TestEnvironment environment = new TestEnvironment();
        environment.resets = Arrays.asList("start page of Preferences (was \"Run/Debug > Launching\")"); //$NON-NLS-1$
        environment.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P"))); //$NON-NLS-1$
        environment.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P", "Q")) //$NON-NLS-1$ //$NON-NLS-2$
            .add(WorkspaceObjects.LAUNCH_CONFIGURATION, Arrays.asList("L"))); //$NON-NLS-1$
        environment.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P", "Q"))); //$NON-NLS-1$ //$NON-NLS-2$
        environment.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P"))); //$NON-NLS-1$
        String name = new File("scripts", "a.json").getPath(); //$NON-NLS-1$ //$NON-NLS-2$
        ReplayRunner.Report report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.SKIP,
            ReplayRunner.Isolation.on("\"isolation\": false")) //$NON-NLS-1$
                .play(Arrays.asList(script(name, "de", COMMAND), script("en.json", "en", COMMAND), script("b.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$

        assertEquals("Scripts: 2 passed, 0 failed, 0 stopped, 1 skipped, 0 not run.\n" //$NON-NLS-1$
            + "passed " + name + ": 1 step in 0.1 s.\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  reset: start page of Preferences (was \"Run/Debug > Launching\") left by an earlier call\n" //$NON-NLS-1$
            + "  left behind: new project \"Q\"\n" //$NON-NLS-1$
            + "skipped en.json: written in the language 'en', the test instance runs in 'de'. Replay it in a test instance with -nl en.\n" //$NON-NLS-1$
            + "passed b.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
            + "  reset: start page of Preferences (was \"Run/Debug > Launching\") left by a.json\n" //$NON-NLS-1$
            + "  left behind: missing project \"Q\"\n", report.toText()); //$NON-NLS-1$
        assertEquals(Arrays.asList("new project \"Q\""), report.getScripts().get(0).getLeftBehind()); //$NON-NLS-1$
        assertEquals("the objects were read", null, report.getScripts().get(0).getUnreadObjects()); //$NON-NLS-1$
        assertEquals("the skipped script is not isolated", 2, environment.resetCalls); //$NON-NLS-1$
        assertEquals("b.json", environment.lastScript); //$NON-NLS-1$
    }

    /**
     * A reset, that fails, e.g. because a field is missing in an RDi, fails the
     * script before its first step and names the way out of the caller.
     */
    @Test
    public void testIsolation_resetFails() {
        TestEnvironment environment = new TestEnvironment();
        environment.resetException = new IllegalStateException(
            "The field org.eclipse.jface.preference.PreferenceDialog.lastPreferenceId cannot be reset"); //$NON-NLS-1$
        String report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.SKIP, ReplayRunner.Isolation.on("\"isolation\": false")) //$NON-NLS-1$
            .run(Arrays.asList(script("a.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("failed a.json: the isolation could not reset the test instance: java.lang.IllegalStateException: The field " //$NON-NLS-1$
            + "org.eclipse.jface.preference.PreferenceDialog.lastPreferenceId cannot be reset. Play the script with \"isolation\": false, if the " //$NON-NLS-1$
            + "isolation does not work in this RDi.\n", scriptLines(report)); //$NON-NLS-1$
        assertEquals("no step played", 0, environment.steps.size()); //$NON-NLS-1$
    }

    /**
     * Objects, that cannot be read after the script, are named instead of
     * those, that it left behind.
     */
    @Test
    public void testIsolation_objectsCannotBeRead() {
        TestEnvironment environment = new TestEnvironment();
        environment.objectsException = new IllegalStateException("workspace closed"); //$NON-NLS-1$
        environment.objectsExceptionFromCall = 2;
        ReplayRunner.Report report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.SKIP,
            ReplayRunner.Isolation.on("\"isolation\": false")) //$NON-NLS-1$
                .play(Arrays.asList(script("a.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals(
            "passed a.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
                + "  The objects after the script could not be read, so those, that it left behind, are not named: " //$NON-NLS-1$
                + "java.lang.IllegalStateException: workspace closed\n", //$NON-NLS-1$
            report.getScripts().get(0).getText());
        assertEquals(ReplayRunner.ScriptResult.Kind.PASSED, report.getScripts().get(0).getKind());
        assertEquals("after the script: java.lang.IllegalStateException: workspace closed", report.getScripts().get(0).getUnreadObjects()); //$NON-NLS-1$
    }

    /**
     * Objects, that cannot be read before the script, are no failure of the
     * reset: the script plays, the reset is named, and instead of the objects,
     * that it left behind, that they could not be read.
     */
    @Test
    public void testIsolation_objectsCannotBeReadBefore() {
        TestEnvironment environment = new TestEnvironment();
        environment.resets = Arrays.asList("start page of Preferences (was \"General\")"); //$NON-NLS-1$
        environment.objectsException = new IllegalStateException("launch configurations cannot be read"); //$NON-NLS-1$
        environment.objectsExceptionFromCall = 1;
        ReplayRunner.Report report = new ReplayRunner(environment, 50, 10, ReplayRunner.Images.SKIP,
            ReplayRunner.Isolation.on("\"isolation\": false")) //$NON-NLS-1$
                .play(Arrays.asList(script("a.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertScript(report.getScripts().get(0), "a.json", ReplayRunner.ScriptResult.Kind.PASSED, //$NON-NLS-1$
            "passed a.json: 1 step in 0.1 s.\n" //$NON-NLS-1$
                + "  reset: start page of Preferences (was \"General\") left by an earlier call\n" //$NON-NLS-1$
                + "  The objects before the script could not be read, so those, that it left behind, are not named: " //$NON-NLS-1$
                + "java.lang.IllegalStateException: launch configurations cannot be read\n"); //$NON-NLS-1$
        assertEquals("not read again after the script", 1, environment.objectsCalls); //$NON-NLS-1$
        assertEquals("before the script: java.lang.IllegalStateException: launch configurations cannot be read", //$NON-NLS-1$
            report.getScripts().get(0).getUnreadObjects());
    }

    /**
     * Without the isolation nothing is reset or compared; the last script is
     * noted all the same.
     */
    @Test
    public void testIsolation_off() {
        TestEnvironment environment = new TestEnvironment();
        new ReplayRunner(environment, 50, 10, ReplayRunner.Images.SKIP).run(Arrays.asList(script("c.json", "de", COMMAND))); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals(0, environment.resetCalls);
        assertEquals("c.json", environment.lastScript); //$NON-NLS-1$
    }

    private static void assertScript(ReplayRunner.ScriptResult aResult, String aName, ReplayRunner.ScriptResult.Kind aKind, String aText) {
        assertEquals(aName, aResult.getName());
        assertEquals(aKind, aResult.getKind());
        assertEquals(aText, aResult.getText());
    }

    /**
     * Returns a script with images: with the rendering of the test environment.
     */
    private static ReplayRunner.Source imageScript(String aName, String aLanguage, String... aSteps) {
        return scriptWithRendering(aName, aLanguage, RENDERING, aSteps);
    }

    private static ReplayRunner.Source script(String aName, String aLanguage, String... aSteps) {
        return scriptWithRendering(aName, aLanguage, null, aSteps);
    }

    private static ReplayRunner.Source scriptWithRendering(String aName, String aLanguage, String aRendering, String... aSteps) {
        StringBuilder json = new StringBuilder("{\"format\":\"iagentbridge-ui-script/1\","); //$NON-NLS-1$
        if (aLanguage != null) {
            json.append("\"language\":\"").append(aLanguage).append("\","); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (aRendering != null) {
            json.append("\"rendering\":").append(aRendering).append(','); //$NON-NLS-1$
        }
        json.append("\"steps\":["); //$NON-NLS-1$
        for (int i = 0; i < aSteps.length; i++) {
            json.append(i == 0 ? "" : ",").append(aSteps[i]); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return new ReplayRunner.Source(aName, json.append("]}").toString()); //$NON-NLS-1$
    }

    /**
     * Returns the lines of the scripts: the report without its line of counts.
     */
    private static String scriptLines(String aReport) {
        return aReport.substring(aReport.indexOf('\n') + 1);
    }

    /**
     * Returns the argument 'timeoutSeconds' of every step.
     */
    private static List<String> timeouts(List<ReplayStep> aSteps) {
        List<String> timeouts = new ArrayList<>();
        for (ReplayStep step : aSteps) {
            JsonElement timeout = step.toArguments(null).get("timeoutSeconds"); //$NON-NLS-1$
            timeouts.add(timeout == null ? null : timeout.getAsString());
        }
        return timeouts;
    }

    /**
     * The test instance of a test: a clock, that each step moves on, and
     * failures, errors and dialogs, that the test gives. The snapshot and the
     * closing honour their timeouts like the UI thread: work, that takes
     * longer, fails, when the timeout is over. A closing can let an action of
     * the script fail late, like a dialog of an action, that is closed.
     */
    private static final class TestEnvironment implements ReplayRunner.Environment {

        final List<ReplayStep> steps = new ArrayList<>();
        final List<Long> waits = new ArrayList<>();
        final List<Long> snapshotTimeouts = new ArrayList<>();
        final List<Long> closeTimeouts = new ArrayList<>();
        final Map<Integer, String> failures = new HashMap<>();
        final Map<Integer, Long> stepDurations = new HashMap<>();
        final Map<Integer, String> hints = new HashMap<>();
        /** The results of the comparisons of the images of the steps */
        final Map<Integer, String> imageChecks = new HashMap<>();
        /** The objects, that the next calls of listObjects() return */
        final List<WorkspaceObjects> objects = new ArrayList<>();
        List<String> resets = Collections.emptyList();
        RuntimeException resetException;
        RuntimeException objectsException;
        /** The first call of listObjects(), that throws objectsException */
        int objectsExceptionFromCall = 1;
        int objectsCalls;
        int resetCalls;
        String lastScript;
        /** Steps, whose failure is one of the action, not of the wait */
        final Set<Integer> actionFailures = new HashSet<>();
        /** Late failures, that the next closings add, one per closing */
        final List<String> lateFailuresOnClose = new ArrayList<>();
        /**
         * A late failure, that the question for the language with this number
         * adds: the runner asks it, when it has read a script
         */
        int lateFailureAtLanguageCall;
        String lateFailure;
        String language = "de"; //$NON-NLS-1$
        Rendering rendering = Rendering.fromJson(new JsonParser().parse(RENDERING));
        RuntimeException renderingException;
        boolean interruptRendering;
        String pendingFailures = ""; //$NON-NLS-1$
        int pendingFailuresTaken;
        List<String> errors = Collections.emptyList();
        List<String> dialogs = Collections.emptyList();
        List<String> stillOpen = Collections.emptyList();
        List<ClosedDialogs.Failure> closeFailures = Collections.emptyList();
        String nativeMenu;
        boolean nativeMenuClosed = true;
        RuntimeException exception;
        Error error;
        Error snapshotError;
        Error closeError;
        RuntimeException beginException;
        boolean interruptBegin;
        /**
         * The answers of ui_file_dialog, that the next end of a script finds
         */
        final List<String> unusedAnswers = new ArrayList<>();
        int endScriptCalls;
        RuntimeException errorsException;
        int interruptAtStep;
        long stepMillis = 100;
        long snapshotMillis;
        long closeMillis;
        private long now = 1000000;
        private int step;
        private int languageCalls;

        @Override
        public String getLanguage() {
            languageCalls++;
            if (languageCalls == lateFailureAtLanguageCall) {
                pendingFailures += lateFailure;
            }
            return language;
        }

        @Override
        public Rendering getRendering() {
            if (renderingException != null) {
                if (interruptRendering) {
                    Thread.currentThread().interrupt();
                }
                throw renderingException;
            }
            return rendering;
        }

        @Override
        public long currentMillis() {
            return now;
        }

        @Override
        public String takePendingFailures() {
            pendingFailuresTaken++;
            String failures = pendingFailures;
            pendingFailures = ""; //$NON-NLS-1$
            return failures;
        }

        @Override
        public void beginScript() {
            step = 0;
            if (beginException != null) {
                RuntimeException failure = beginException;
                beginException = null;
                if (interruptBegin) {
                    Thread.currentThread().interrupt();
                }
                throw failure;
            }
        }

        @Override
        public List<String> endScript() {
            endScriptCalls++;
            List<String> unused = new ArrayList<>(unusedAnswers);
            unusedAnswers.clear();
            return unused;
        }

        @Override
        public String runStep(ReplayStep aStep, long aWaitMillis) throws InterruptedException {
            steps.add(aStep);
            waits.add(Long.valueOf(aWaitMillis));
            step++;
            if (step == interruptAtStep) {
                // Like Thread.sleep() of an interrupted thread: throws and
                // clears the flag.
                Thread.currentThread().interrupt();
                Thread.sleep(10);
            }
            Long duration = stepDurations.get(Integer.valueOf(step));
            now += duration == null ? stepMillis : duration.longValue();
            if (exception != null) {
                throw exception;
            }
            if (error != null) {
                throw error;
            }
            return failures.get(Integer.valueOf(step));
        }

        @Override
        public String takeHint() {
            return hints.remove(Integer.valueOf(step));
        }

        @Override
        public String takeImageCheck() {
            return imageChecks.remove(Integer.valueOf(step));
        }

        @Override
        public List<String> resetRememberedState() {
            if (resetException != null) {
                throw resetException;
            }
            resetCalls++;
            return resets;
        }

        @Override
        public WorkspaceObjects listObjects() {
            objectsCalls++;
            if (objectsException != null && objectsCalls >= objectsExceptionFromCall) {
                throw objectsException;
            }
            return objects.isEmpty() ? new WorkspaceObjects() : objects.remove(0);
        }

        @Override
        public String getLastScript() {
            return lastScript;
        }

        @Override
        public void setLastScript(String aName) {
            lastScript = aName;
        }

        @Override
        public boolean isWaitFailure() {
            return !actionFailures.contains(Integer.valueOf(step));
        }

        @Override
        public List<String> newErrors() {
            if (errorsException != null) {
                throw errorsException;
            }
            return errors;
        }

        @Override
        public ClosedDialogs closeDialogs(long aTimeoutMillis) {
            closeTimeouts.add(Long.valueOf(aTimeoutMillis));
            if (!lateFailuresOnClose.isEmpty()) {
                pendingFailures += lateFailuresOnClose.remove(0);
            }
            if (closeError != null) {
                throw closeError;
            }
            busy(closeMillis, aTimeoutMillis);
            return new ClosedDialogs(dialogs, stillOpen, closeFailures).withNativeMenu(nativeMenu, nativeMenuClosed);
        }

        @Override
        public String snapshot(long aTimeoutMillis) {
            snapshotTimeouts.add(Long.valueOf(aTimeoutMillis));
            if (snapshotError != null) {
                throw snapshotError;
            }
            busy(snapshotMillis, aTimeoutMillis);
            return "shell \"P\" [w1]\n  button \"OK\" [w2] disabled\n"; //$NON-NLS-1$
        }

        private void busy(long aMillis, long aTimeoutMillis) {
            if (aMillis > aTimeoutMillis) {
                now += aTimeoutMillis;
                throw new IllegalStateException("UI thread busy for " + aTimeoutMillis / 1000 + " s"); //$NON-NLS-1$ //$NON-NLS-2$
            }
            now += aMillis;
        }
    }
}
