/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.gson.JsonParser;

import de.tools400.iagentbridge.ui.model.ClosedDialogs;
import de.tools400.iagentbridge.ui.model.Rendering;
import de.tools400.iagentbridge.ui.model.ReplayRunner;
import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.WorkspaceObjects;

/**
 * The JUnit runner of the scripts (bundle iAgentBridge UI Test Runner) lists
 * the scripts of a folder and plays each script as a test of its own with
 * UiScriptPlayer, which turns the result of the script into passed, failed or
 * skipped. The player runs here with a test instance of the test.
 */
public class UiScriptPlayerTest {

    private static final String COMMAND = "{\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"x\"}"; //$NON-NLS-1$
    private static final String CLICK = "{\"tool\":\"ui_click\",\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"button(\\\"OK\\\")\"}"; //$NON-NLS-1$
    private static final String RENDERING = "{\"swt\":4950,\"dpi\":96}"; //$NON-NLS-1$
    private static final String SCREENSHOT = "{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"P\\\").bot()\",\"file\":\"images/p.png\"}"; //$NON-NLS-1$

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testList() throws Exception {
        File second = write("b-second.json", "{}"); //$NON-NLS-1$ //$NON-NLS-2$
        File first = write("A-first.json", "{}"); //$NON-NLS-1$ //$NON-NLS-2$
        File upper = write("c-third.JSON", "{}"); //$NON-NLS-1$ //$NON-NLS-2$
        write("notes.txt", "no script"); //$NON-NLS-1$ //$NON-NLS-2$
        folder.newFolder("d-folder.json"); //$NON-NLS-1$

        assertEquals("by name, ignoring case; only files *.json", Arrays.asList(first, second, upper), UiScriptPlayer.list(folder.getRoot())); //$NON-NLS-1$
    }

    /**
     * The folder of a bundle of the workspace may come with '..', e.g.
     * C:\IBM\RDi_096\..\..\workspaces\...: the paths of the scripts, that the
     * results name, are normalized.
     */
    @Test
    public void testList_normalized() throws Exception {
        File script = write("a.json", "{}"); //$NON-NLS-1$ //$NON-NLS-2$
        folder.newFolder("sub"); //$NON-NLS-1$

        assertEquals(Arrays.asList(script), UiScriptPlayer.list(new File(new File(folder.getRoot(), "sub"), ".."))); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testListErrors() throws Exception {
        File missing = new File(folder.getRoot(), "missing"); //$NON-NLS-1$
        try {
            UiScriptPlayer.list(missing);
            fail();
        } catch (IllegalArgumentException e) {
            assertEquals("There is no folder " + missing.getPath() + ".", e.getMessage()); //$NON-NLS-1$ //$NON-NLS-2$
        }

        File empty = folder.newFolder("empty"); //$NON-NLS-1$
        try {
            UiScriptPlayer.list(empty);
            fail();
        } catch (IllegalArgumentException e) {
            assertEquals("The folder " + empty.getPath() + " has no scripts (*.json).", e.getMessage()); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    @Test
    public void testPlay_passed() throws Exception {
        File script = write("a.json", script("de", COMMAND, CLICK)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        UiScriptPlayer.Result result = new UiScriptPlayer(instance, false, false).play(script);

        assertResult(result, UiScriptPlayer.Result.Kind.PASSED, "passed " + script.getPath() + ": 2 steps in 0.2 s."); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("a step waits up to 10 s for its target", Arrays.asList(Long.valueOf(10000), Long.valueOf(10000)), instance.waits); //$NON-NLS-1$
    }

    @Test
    public void testPlay_failed() throws Exception {
        File script = write("a.json", script("de", COMMAND, CLICK)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        instance.failureAtStep = 2;
        UiScriptPlayer.Result result = new UiScriptPlayer(instance, false, false).play(script);

        assertResult(result, UiScriptPlayer.Result.Kind.FAILED,
            "failed " + script.getPath() + ": step 2 of 2 " + CLICK //$NON-NLS-1$ //$NON-NLS-2$
                + ": button(\"OK\") not found in shell(\"P\").bot() after 10.0 s.\n" //$NON-NLS-1$
                + "  Closed the dialogs of the script: \"P\".\n" //$NON-NLS-1$
                + "  Snapshot of the active shell:\n" //$NON-NLS-1$
                + "  shell \"P\" [w1]"); //$NON-NLS-1$
    }

    /**
     * A script, that cannot be read or is no script, fails.
     */
    @Test
    public void testPlay_invalid() throws Exception {
        File missing = new File(folder.getRoot(), "gone.json"); //$NON-NLS-1$
        UiScriptPlayer.Result result = new UiScriptPlayer(new TestInstance(), false, false).play(missing);
        assertEquals(UiScriptPlayer.Result.Kind.FAILED, result.getKind());
        assertEquals(result.getMessage(), true, result.getMessage().startsWith("failed " + missing.getPath() + ": cannot be read: ")); //$NON-NLS-1$ //$NON-NLS-2$

        File broken = write("broken.json", "{\"format\":\"other/1\",\"steps\":[]}"); //$NON-NLS-1$ //$NON-NLS-2$
        result = new UiScriptPlayer(new TestInstance(), false, false).play(broken);
        assertEquals(UiScriptPlayer.Result.Kind.FAILED, result.getKind());
        assertEquals(result.getMessage(), true, result.getMessage().startsWith("failed " + broken.getPath() + ": ")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A script of another language, or one, that requires a connection to the
     * IBM i, is skipped with its reason: JUnit reports it as an assumption,
     * that failed.
     */
    @Test
    public void testPlay_skipped() throws Exception {
        File english = write("en.json", script("en", COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        UiScriptPlayer.Result result = new UiScriptPlayer(instance, false, false).play(english);
        assertResult(result, UiScriptPlayer.Result.Kind.SKIPPED, "skipped " + english.getPath() //$NON-NLS-1$
            + ": written in the language 'en', the test instance runs in 'de'. Replay it in a test instance with -nl en."); //$NON-NLS-1$

        File host = write("host.json", "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":\"host\",\"steps\":[" + COMMAND + "]}"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        result = new UiScriptPlayer(instance, false, false).play(host);
        assertResult(result, UiScriptPlayer.Result.Kind.SKIPPED, "skipped " + host.getPath() //$NON-NLS-1$
            + ": it requires 'host', which the JUnit runner of the scripts does not give. Play it with ui_replay in a test instance."); //$NON-NLS-1$
        assertEquals("no step played", 0, instance.steps.size()); //$NON-NLS-1$
    }

    /**
     * Each script plays on its own. A late failure of an action, that ends,
     * after its script has ended, comes before the next script: it belongs to
     * the script, that played last, not to one, that was skipped. The player
     * collects them, also those after the last script, and the runner reports
     * them after the last script as one failure of the test class.
     */
    @Test
    public void testLateFailures() throws Exception {
        File a = write("a.json", script("de", COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        File english = write("en.json", script("en", COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        File c = write("c.json", script("de", COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        UiScriptPlayer player = new UiScriptPlayer(instance, false, false);
        assertEquals("nothing yet", "", player.takeFailuresAfterTheScripts()); //$NON-NLS-1$ //$NON-NLS-2$

        instance.pendingFailures = "The earlier action ui_click w1 failed: java.lang.IllegalStateException\n"; //$NON-NLS-1$
        assertEquals(UiScriptPlayer.Result.Kind.PASSED, player.play(a).getKind());
        instance.pendingFailures = "The earlier action ui_click w5 failed: java.lang.NullPointerException\n"; //$NON-NLS-1$
        assertEquals(UiScriptPlayer.Result.Kind.SKIPPED, player.play(english).getKind());
        instance.pendingFailures = "The earlier action ui_check w7 failed: java.lang.IllegalArgumentException\n"; //$NON-NLS-1$
        assertResult(player.play(c), UiScriptPlayer.Result.Kind.PASSED, "passed " + c.getPath() + ": 1 step in 0.1 s."); //$NON-NLS-1$ //$NON-NLS-2$
        instance.pendingFailures = "The earlier action ui_click w9 failed: java.lang.NullPointerException\n"; //$NON-NLS-1$

        assertEquals("Late failures of actions, that ended after their script:\n" //$NON-NLS-1$
            + "  before the first script: The earlier action ui_click w1 failed: java.lang.IllegalStateException\n" //$NON-NLS-1$
            + "  a.json: The earlier action ui_click w5 failed: java.lang.NullPointerException\n" //$NON-NLS-1$
            + "  a.json: The earlier action ui_check w7 failed: java.lang.IllegalArgumentException\n" //$NON-NLS-1$
            + "  c.json: The earlier action ui_click w9 failed: java.lang.NullPointerException", player.takeFailuresAfterTheScripts()); //$NON-NLS-1$
        assertEquals("taken", "", player.takeFailuresAfterTheScripts()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * With the isolation the player reports the objects, that scripts left
     * behind, after the last script, with the late failures, also those of a
     * failed script; the resets are expected and not reported. Its way out is
     * the system property, that switches the isolation off.
     */
    @Test
    public void testIsolation() throws Exception {
        File a = write("a.json", script("de", COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        File b = write("b.json", script("de", COMMAND, CLICK)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        instance.resets = Arrays.asList("start page of Preferences (was \"General\")"); //$NON-NLS-1$
        instance.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P"))); //$NON-NLS-1$
        instance.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P", "Q"))); //$NON-NLS-1$ //$NON-NLS-2$
        instance.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P", "Q"))); //$NON-NLS-1$ //$NON-NLS-2$
        instance.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P", "Q", "R")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            .add(WorkspaceObjects.CONNECTION, Arrays.asList("DEMO400"))); //$NON-NLS-1$
        UiScriptPlayer player = new UiScriptPlayer(instance, false, true);

        assertResult(player.play(a), UiScriptPlayer.Result.Kind.PASSED,
            "passed " + a.getPath() + ": 1 step in 0.1 s.\n" //$NON-NLS-1$ //$NON-NLS-2$
                + "  reset: start page of Preferences (was \"General\") left by an earlier call\n" //$NON-NLS-1$
                + "  left behind: new project \"Q\""); //$NON-NLS-1$
        instance.failureAtStep = 2;
        UiScriptPlayer.Result result = player.play(b);
        assertEquals(UiScriptPlayer.Result.Kind.FAILED, result.getKind());
        assertEquals(result.getMessage(), true,
            result.getMessage().contains("  reset: start page of Preferences (was \"General\") left by a.json\n")); //$NON-NLS-1$

        assertEquals("a kind, that only the objects after the script name, is not compared", //$NON-NLS-1$
            "Objects, that scripts left behind:\n" //$NON-NLS-1$
                + "  a.json: new project \"Q\"\n" //$NON-NLS-1$
                + "  b.json: new project \"R\"", //$NON-NLS-1$
            player.takeFailuresAfterTheScripts());
        assertEquals("taken", "", player.takeFailuresAfterTheScripts()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-Diagentbridge.uiScripts.isolation=false", UiScriptPlayer.ISOLATION_OFF); //$NON-NLS-1$
    }

    /**
     * Objects, that cannot be read before or after a script, leave the script
     * passed; the player reports them after the last script, so that JUnit
     * shows, that the script was not compared.
     */
    @Test
    public void testIsolation_objectsCannotBeRead() throws Exception {
        File a = write("a.json", script("de", COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        File b = write("b.json", script("de", COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        instance.objectsException = new IllegalStateException("launch configurations cannot be read"); //$NON-NLS-1$
        instance.objects.add(null);
        instance.objects.add(new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P"))); //$NON-NLS-1$
        instance.objects.add(null);
        UiScriptPlayer player = new UiScriptPlayer(instance, false, true);

        assertEquals(UiScriptPlayer.Result.Kind.PASSED, player.play(a).getKind());
        assertEquals(UiScriptPlayer.Result.Kind.PASSED, player.play(b).getKind());
        assertEquals(
            "Objects, that could not be read:\n" //$NON-NLS-1$
                + "  a.json: before the script: java.lang.IllegalStateException: launch configurations cannot be read\n" //$NON-NLS-1$
                + "  b.json: after the script: java.lang.IllegalStateException: launch configurations cannot be read", //$NON-NLS-1$
            player.takeFailuresAfterTheScripts());
    }

    /**
     * The system property, that switches the isolation off: by default on, when
     * the images are written; a value other than true or false keeps the
     * default.
     */
    @Test
    public void testIsIsolation() {
        assertEquals(false, UiScriptPlayer.isIsolation(null, false));
        assertEquals(true, UiScriptPlayer.isIsolation(null, true));
        assertEquals(true, UiScriptPlayer.isIsolation(" ", true));
        assertEquals(false, UiScriptPlayer.isIsolation("false", true)); //$NON-NLS-1$
        assertEquals(false, UiScriptPlayer.isIsolation("FALSE ", true)); //$NON-NLS-1$
        assertEquals(true, UiScriptPlayer.isIsolation("true", false)); //$NON-NLS-1$
        assertEquals(true, UiScriptPlayer.isIsolation(" TRUE ", false)); //$NON-NLS-1$
        assertEquals("another value keeps the default", true, UiScriptPlayer.isIsolation("yes", true)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("another value keeps the default", false, UiScriptPlayer.isIsolation("on", false)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A late failure, that ends after the error log was read and before the
     * script ended, is named under the passed script: JUnit reports the script
     * as passed, so the runner reports the failure with the failure of the test
     * class. Under a failed script it is in the failure of its test.
     */
    @Test
    public void testLateFailureAtTheEndOfAScript() throws Exception {
        File a = write("a.json", script("de", COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        File b = write("b.json", script("de", COMMAND, CLICK)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        UiScriptPlayer player = new UiScriptPlayer(instance, false, false);

        instance.lateFailureAfterTheSteps = "The earlier action ui_click w9 failed: java.lang.NullPointerException\n"; //$NON-NLS-1$
        UiScriptPlayer.Result result = player.play(a);
        assertEquals(UiScriptPlayer.Result.Kind.PASSED, result.getKind());
        assertEquals("Late failures of actions, that ended after their script:\n" //$NON-NLS-1$
            + "  a.json: The earlier action ui_click w9 failed: java.lang.NullPointerException", player.takeFailuresAfterTheScripts()); //$NON-NLS-1$

        instance.failureAtStep = 2;
        result = player.play(b);
        assertEquals(UiScriptPlayer.Result.Kind.FAILED, result.getKind());
        assertEquals(result.getMessage(), true, result.getMessage()
            .endsWith("  Late failure of an action of this script: The earlier action ui_click w9 failed: java.lang.NullPointerException")); //$NON-NLS-1$
        assertEquals("in the failure of the test of the script", "", player.takeFailuresAfterTheScripts()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Images for the documentation are written only with the system property
     * iagentbridge.uiScripts.screenshots=true; a path relative to the script is
     * resolved against its folder.
     */
    @Test
    public void testPlay_screenshots() throws Exception {
        File script = write("a.json", script("de", COMMAND, SCREENSHOT)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        UiScriptPlayer.Result result = new UiScriptPlayer(instance, false, false).play(script);
        assertResult(result, UiScriptPlayer.Result.Kind.PASSED,
            "passed " + script.getPath() + ": 2 steps in 0.1 s; 1 image not written (screenshots: false)."); //$NON-NLS-1$ //$NON-NLS-2$

        instance = new TestInstance();
        result = new UiScriptPlayer(instance, true, false).play(script);
        assertResult(result, UiScriptPlayer.Result.Kind.PASSED, "passed " + script.getPath() + ": 2 steps in 0.2 s; 1 image written."); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(new File(folder.getRoot(), "images/p.png").getPath(), instance.steps.get(1).toArguments(null).get("file").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testScreenshotsProperty() {
        assertEquals("iagentbridge.uiScripts.screenshots", UiScriptPlayer.PROPERTY_SCREENSHOTS); //$NON-NLS-1$
        assertEquals(false, UiScriptPlayer.isScreenshots(null));
        assertEquals(false, UiScriptPlayer.isScreenshots("false")); //$NON-NLS-1$
        assertEquals(false, UiScriptPlayer.isScreenshots("yes")); //$NON-NLS-1$
        assertEquals(true, UiScriptPlayer.isScreenshots("true")); //$NON-NLS-1$
        assertEquals(true, UiScriptPlayer.isScreenshots(" TRUE ")); //$NON-NLS-1$
    }

    /**
     * A script, that runs longer than 600 s, stops: the runner gives each
     * script that time.
     */
    @Test
    public void testTimeOfAScript() throws Exception {
        File script = write("a.json", script("de", COMMAND, COMMAND, COMMAND)); //$NON-NLS-1$ //$NON-NLS-2$
        TestInstance instance = new TestInstance();
        instance.stepMillis = 300000;
        UiScriptPlayer.Result result = new UiScriptPlayer(instance, false, false).play(script);

        assertResult(result, UiScriptPlayer.Result.Kind.FAILED, "stopped " + script.getPath() + ": the time of 600 s was up before step 3 of 3.\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "  Closed the dialogs of the script: \"P\"."); //$NON-NLS-1$
    }

    private static void assertResult(UiScriptPlayer.Result aResult, UiScriptPlayer.Result.Kind aKind, String aMessage) {
        assertEquals(aKind, aResult.getKind());
        assertEquals(aMessage, aResult.getMessage());
    }

    private File write(String aName, String aText) throws Exception {
        File file = new File(folder.getRoot(), aName);
        Files.write(file.toPath(), aText.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static String script(String aLanguage, String... aSteps) {
        StringBuilder json = new StringBuilder("{\"format\":\"iagentbridge-ui-script/1\",\"language\":\"").append(aLanguage) //$NON-NLS-1$
            .append("\",\"rendering\":").append(RENDERING).append(",\"steps\":["); //$NON-NLS-1$ //$NON-NLS-2$
        for (int i = 0; i < aSteps.length; i++) {
            json.append(i == 0 ? "" : ",").append(aSteps[i]); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return json.append("]}").toString(); //$NON-NLS-1$
    }

    /**
     * The test instance of a test: a clock, that each step moves on, a step,
     * that does not find its target, and a dialog, that the script opened.
     */
    private static final class TestInstance implements ReplayRunner.Environment {

        final List<ReplayStep> steps = new ArrayList<>();
        final List<Long> waits = new ArrayList<>();
        /**
         * The objects, that the next calls of listObjects() return; for
         * <code>null</code> it throws {@link #objectsException}
         */
        final List<WorkspaceObjects> objects = new ArrayList<>();
        RuntimeException objectsException;
        List<String> resets = Collections.emptyList();
        String lastScript;
        String pendingFailures = ""; //$NON-NLS-1$
        /** A late failure, that ends right after the new errors were read */
        String lateFailureAfterTheSteps = ""; //$NON-NLS-1$
        int failureAtStep;
        long stepMillis = 100;
        private long now = 1000000;
        private int step;

        @Override
        public String getLanguage() {
            return "de"; //$NON-NLS-1$
        }

        @Override
        public Rendering getRendering() {
            return Rendering.fromJson(new JsonParser().parse(RENDERING));
        }

        @Override
        public long currentMillis() {
            return now;
        }

        @Override
        public String takePendingFailures() {
            String failures = pendingFailures;
            pendingFailures = ""; //$NON-NLS-1$
            return failures;
        }

        @Override
        public void beginScript() {
            step = 0;
        }

        @Override
        public List<String> endScript() {
            return Collections.emptyList();
        }

        @Override
        public String runStep(ReplayStep aStep, long aWaitMillis) {
            steps.add(aStep);
            waits.add(Long.valueOf(aWaitMillis));
            step++;
            now += stepMillis;
            return step == failureAtStep ? "button(\"OK\") not found in shell(\"P\").bot() after 10.0 s." : null; //$NON-NLS-1$
        }

        @Override
        public String takeHint() {
            return null;
        }

        @Override
        public String takeImageCheck() {
            return null;
        }

        @Override
        public List<String> resetRememberedState() {
            return resets;
        }

        @Override
        public WorkspaceObjects listObjects() {
            WorkspaceObjects next = objects.isEmpty() ? new WorkspaceObjects() : objects.remove(0);
            if (next == null) {
                throw objectsException;
            }
            return next;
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
            return true;
        }

        @Override
        public List<String> newErrors() {
            // Like ReplayEnvironment it takes the late failures, that ended
            // until now; one, that ends right after, stays open.
            List<String> errors = new ArrayList<>();
            for (String failure : takePendingFailures().split("\n")) { //$NON-NLS-1$
                if (!failure.isEmpty()) {
                    errors.add(failure);
                }
            }
            pendingFailures = lateFailureAfterTheSteps;
            return errors;
        }

        @Override
        public ClosedDialogs closeDialogs(long aTimeoutMillis) {
            return new ClosedDialogs(Arrays.asList("P"), Collections.<String> emptyList()); //$NON-NLS-1$
        }

        @Override
        public String snapshot(long aTimeoutMillis) {
            return "shell \"P\" [w1]"; //$NON-NLS-1$
        }
    }
}
