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

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.ClosedDialogs;
import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalExport;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.Rendering;
import de.tools400.iagentbridge.ui.model.ReplayRunner;
import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.WorkspaceObjects;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;

/**
 * ui_journal returns the journal of the actions as a script or as text, or
 * writes the script to a file. The test lies in the package of the tools,
 * because it calls the package visible method journal().
 */
public class UiJournalToolTest {

    private static final String DIALOG = "shell(\\\"Benutzervorgaben\\\").bot()"; //$NON-NLS-1$

    private static final String SCRIPT = "{\n" //
        + "  \"format\": \"iagentbridge-ui-script/1\",\n" //
        + "  \"language\": \"de\",\n" //
        + "  \"steps\": [\n" //
        + "    {\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"org.eclipse.ui.window.preferences\"},\n" //
        + "    {\"tool\":\"ui_click\",\"scope\":\"" + DIALOG + "\",\"locator\":\"button(\\\"Anwenden\\\")\"}\n" //
        + "  ]\n" //
        + "}\n";

    private static final String NOTES = "Notes:\n#3 ui_click failed - left out: java.lang.IllegalStateException: listener failed.\n"; //$NON-NLS-1$

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testScript() {
        McpToolResult result = UiJournalTool.journal(arguments("{}"), entries(Journal.DEFAULT_CAPACITY), "de"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(result.getText(), result.isError());
        assertEquals("Script of the actions #1 to #3 with 2 steps:\n" + SCRIPT + NOTES, result.getText()); //$NON-NLS-1$
    }

    @Test
    public void testScript_rangeAndDescription() {
        McpToolResult result = UiJournalTool.journal(arguments("{\"since\":2,\"to\":2,\"description\":\"Anwenden\"}"), //$NON-NLS-1$
            entries(Journal.DEFAULT_CAPACITY), "de");
        assertEquals("Script of the actions #2 to #2 with 1 step:\n{\n  \"format\": \"iagentbridge-ui-script/1\",\n  \"description\": \"Anwenden\",\n" //$NON-NLS-1$
            + "  \"language\": \"de\",\n  \"steps\": [\n    {\"tool\":\"ui_click\",\"scope\":\"" + DIALOG //$NON-NLS-1$
            + "\",\"locator\":\"button(\\\"Anwenden\\\")\"}\n  ]\n}\n", result.getText()); //$NON-NLS-1$
    }

    @Test
    public void testText() {
        McpToolResult result = UiJournalTool.journal(arguments("{\"format\":\"text\"}"), entries(Journal.DEFAULT_CAPACITY), "de"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(
            "#1 ok ui_command workbench() {\"id\":\"org.eclipse.ui.window.preferences\"}\n" //$NON-NLS-1$
                + "#2 ok ui_click shell(\"Benutzervorgaben\").bot() button(\"Anwenden\")\n" //$NON-NLS-1$
                + "#3 failed ui_click shell(\"Benutzervorgaben\").bot() button(\"OK\") - java.lang.IllegalStateException: listener failed.\n", //$NON-NLS-1$
            result.getText());
    }

    /**
     * The format 'swtbot' returns SWTBot code of the actions, that ended
     * without an error, and names the others like the script.
     */
    @Test
    public void testSwtBot() {
        McpToolResult result = UiJournalTool.journal(arguments("{\"format\":\"swtbot\",\"description\":\"Anwenden\"}"), //$NON-NLS-1$
            entries(Journal.DEFAULT_CAPACITY), "de"); //$NON-NLS-1$
        assertFalse(result.getText(), result.isError());
        String text = result.getText();
        assertTrue(text, text.startsWith("SWTBot code of the actions #1 to #3 with 2 steps:\n// SWTBot 3.1.0 code: Anwenden\n")); //$NON-NLS-1$
        assertTrue(text, text.endsWith("\n// #1 ui_command\ncommand(\"org.eclipse.ui.window.preferences\");\n// #2 ui_click\n" //$NON-NLS-1$
            + "bot.shell(\"Benutzervorgaben\").bot().button(\"Anwenden\").click();\n" + NOTES)); //$NON-NLS-1$
    }

    @Test
    public void testNoActions() {
        assertEquals("The journal has no actions yet.", //$NON-NLS-1$
            UiJournalTool.journal(arguments("{}"), new ArrayList<JournalEntry>(), "de").getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("The journal has no actions from #5 on; it holds #1 to #3.", //$NON-NLS-1$
            UiJournalTool.journal(arguments("{\"since\":5}"), entries(Journal.DEFAULT_CAPACITY), "de").getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("The journal has no actions from #5 to #7; it holds #1 to #3.", //$NON-NLS-1$
            UiJournalTool.journal(arguments("{\"since\":5,\"to\":7}"), entries(Journal.DEFAULT_CAPACITY), "de").getText()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testDroppedActions() {
        McpToolResult result = UiJournalTool.journal(arguments("{\"format\":\"text\"}"), entries(2), "de"); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(result.getText(), result.getText().startsWith("#2 ok ui_click")); //$NON-NLS-1$
        assertTrue(result.getText(), result.getText().endsWith("\nThe journal holds the actions from #2 on; the older ones were dropped.\n")); //$NON-NLS-1$
    }

    @Test
    public void testFile() throws Exception {
        File file = new File(folder.getRoot(), "ui-scripts/sub/preferences.json"); //$NON-NLS-1$
        McpToolResult result = UiJournalTool.journal(arguments("{\"file\":" + quote(file.getPath()) + "}"), entries(Journal.DEFAULT_CAPACITY), "de"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFalse(result.getText(), result.isError());
        assertEquals("Wrote the script of the actions #1 to #3 with 2 steps to " + file.getPath() + ".\n" + NOTES, result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(SCRIPT, new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void testFile_imagesRelativeToTheScript() throws Exception {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        File image = new File(folder.getRoot(), "ui-scripts/images/preferences.png"); //$NON-NLS-1$
        journal.add("ui_screenshot", "{\"file\":" + quote(image.getPath()) + "}", inDialog("shell", "Benutzervorgaben")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        File file = new File(folder.getRoot(), "ui-scripts/preferences.json"); //$NON-NLS-1$

        McpToolResult result = UiJournalTool.journal(arguments("{\"file\":" + quote(file.getPath()) + "}"), journal.getEntries(), "de"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFalse(result.getText(), result.isError());
        String script = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertTrue(script, script.contains("\"file\":\"images/preferences.png\"")); //$NON-NLS-1$
    }

    /**
     * A '..' in the path of the script file: the path of the image is still
     * relative to the folder, in which the script lies.
     */
    @Test
    public void testFile_dotDotInThePath() throws Exception {
        File base = folder.newFolder("base"); //$NON-NLS-1$
        new File(base, "scripts").mkdirs(); //$NON-NLS-1$
        File image = new File(base, "docs/images/preferences.png"); //$NON-NLS-1$
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal.add("ui_screenshot", "{\"file\":" + quote(image.getPath()) + "}", inDialog("shell", "Benutzervorgaben")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        String path = base.getPath() + File.separator + "scripts" + File.separator + ".." + File.separator + "docs" + File.separator + "flow.json"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        McpToolResult result = UiJournalTool.journal(arguments("{\"file\":" + quote(path) + "}"), journal.getEntries(), "de"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFalse(result.getText(), result.isError());
        String script = new String(Files.readAllBytes(new File(base, "docs/flow.json").toPath()), StandardCharsets.UTF_8); //$NON-NLS-1$
        assertTrue(script, script.contains("\"file\":\"images/preferences.png\"")); //$NON-NLS-1$
    }

    /**
     * Review 1.9: a script with an image gets the rendering of the test
     * instance.
     */
    @Test
    public void testRendering() throws Exception {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal.add("ui_screenshot", "{\"file\":\"C:/images/p.png\"}", inDialog("shell", "Benutzervorgaben")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        McpToolResult result = UiJournalTool.journal(arguments("{}"), journal.getEntries(), "de", //$NON-NLS-1$ //$NON-NLS-2$
            () -> Rendering.of(4950, "Windows 11 10.0", 96, "default", "default", "Segoe UI 9")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertFalse(result.getText(), result.isError());
        assertTrue(result.getText(), result.getText().contains("\"rendering\": {\"swt\":4950,\"os\":\"Windows 11 10.0\",\"dpi\":96," //$NON-NLS-1$
            + "\"autoScale\":\"default\",\"theme\":\"default\",\"font\":\"Segoe UI 9\"}")); //$NON-NLS-1$
    }

    /**
     * Review 1.7: the rendering is read only, if the script has an image - not
     * for an image, that failed, or one, that is left out, because a mark has
     * no locator.
     */
    @Test
    public void testRendering_onlyForAScriptWithImages() throws Exception {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal.add("ui_screenshot", "{\"file\":\"C:/images/p.png\"}", inDialog("shell", "Benutzervorgaben")).setResult("The shell is minimized."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        journal.add("ui_screenshot", "{\"file\":\"C:/images/q.png\",\"mark\":[{\"ref\":\"w5\",\"target\":\"button\"}]}", //$NON-NLS-1$ //$NON-NLS-2$
            inDialog("shell", "Benutzervorgaben")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$
        journal.add("ui_click", "{\"ref\":\"w20\"}", inDialog("button", "Anwenden").withLocator("button(\"Anwenden\")")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$

        McpToolResult result = UiJournalTool.journal(arguments("{}"), journal.getEntries(), "de", () -> { //$NON-NLS-1$ //$NON-NLS-2$
            throw new AssertionError("the rendering was read"); //$NON-NLS-1$
        });
        assertFalse(result.getText(), result.isError());
        assertFalse(result.getText(), result.getText().contains("rendering")); //$NON-NLS-1$
    }

    /**
     * Review 1.7: a busy UI thread, while the rendering is read, is a result
     * like in the other UI tools, not an exception.
     */
    @Test
    public void testRendering_busy() throws Exception {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal.add("ui_screenshot", "{\"file\":\"C:/images/p.png\"}", inDialog("shell", "Benutzervorgaben")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        McpToolResult result = UiJournalTool.journal(arguments("{}"), journal.getEntries(), "de", () -> { //$NON-NLS-1$ //$NON-NLS-2$
            throw new UiThreadBusyException(10);
        });
        assertTrue(result.isError());
        assertTrue(result.getText(), result.getText().startsWith("UI thread busy for 10 s - ")); //$NON-NLS-1$
    }

    @Test
    public void testFile_exists() throws Exception {
        File file = folder.newFile("preferences.json"); //$NON-NLS-1$
        McpToolResult result = UiJournalTool.journal(arguments("{\"file\":" + quote(file.getPath()) + "}"), entries(Journal.DEFAULT_CAPACITY), "de"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertTrue(result.isError());
        assertEquals("The file " + file.getPath() + " exists. Give 'overwrite': true to replace it.", result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(0, file.length());

        result = UiJournalTool.journal(arguments("{\"overwrite\":true,\"file\":" + quote(file.getPath()) + "}"), entries(Journal.DEFAULT_CAPACITY), //$NON-NLS-1$ //$NON-NLS-2$
            "de"); //$NON-NLS-1$
        assertFalse(result.getText(), result.isError());
        assertEquals(SCRIPT, new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void testInvalidArguments() {
        String[][] cases = { { "{\"file\":\"preferences.json\"}", "Argument 'file' must be an absolute path." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"format\":\"text\",\"file\":" + quote(new File(folder.getRoot(), "a.json").getPath()) + "}", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "Argument 'file' needs the format script." }, //$NON-NLS-1$
            { "{\"format\":\"swtbot\",\"file\":" + quote(new File(folder.getRoot(), "A.java").getPath()) + "}", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "Argument 'file' needs the format script." }, //$NON-NLS-1$
            { "{\"format\":\"java\"}", "Argument 'format' must be one of: script, text, swtbot." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"since\":3,\"to\":2}", "Argument 'to' must not be smaller than 'since'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"since\":0}", "Argument 'since' must be at least 1." } }; //$NON-NLS-1$ //$NON-NLS-2$
        for (String[] invalid : cases) {
            McpToolResult result = UiJournalTool.journal(arguments(invalid[0]), entries(Journal.DEFAULT_CAPACITY), "de"); //$NON-NLS-1$
            assertTrue(invalid[0], result.isError());
            assertEquals(invalid[0], invalid[1], result.getText());
        }
    }

    /**
     * ui_expect takes 'gone' with blanks around a reference, e.g. ' w12', as
     * the reference: a script leaves the check out with a note, as without
     * blanks.
     */
    @Test
    public void testGoneReferenceWithBlanks_expect() {
        JsonObject arguments = arguments("{\"gone\":\" w12\"}"); //$NON-NLS-1$
        assertEquals("w12", UiExpectTool.Request.parse(arguments).getGone()); //$NON-NLS-1$
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal.add("ui_expect", UiArguments.forJournal(arguments), JournalTarget.of("gone", "w12").inShell("w12")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "de"); //$NON-NLS-1$
        assertEquals(export.getScript().getSteps().toString(), 0, export.getScript().getSteps().size());
        assertEquals(Arrays.asList("#1 ui_expect: 'gone' names the reference w12, which a script cannot use - left out."), export.getNotes()); //$NON-NLS-1$
    }

    /**
     * The same for a wait, that the real ui_wait recorded.
     */
    @Test
    public void testGoneReferenceWithBlanks_wait() throws Exception {
        McpToolResult result = new UiWaitTool().execute(arguments("{\"gone\":\" w12\",\"timeoutSeconds\":1}"), Runnable::run, //$NON-NLS-1$
            aCondition -> Boolean.TRUE, () -> "shell \"P\" [w1]"); //$NON-NLS-1$
        assertFalse(result.getText(), result.isError());
        List<JournalEntry> entries = AbstractUiTool.getJournal().getEntries();
        JournalEntry entry = entries.get(entries.size() - 1);
        assertEquals("ui_wait", entry.getTool()); //$NON-NLS-1$

        JournalExport.Script export = JournalExport.toScript(Collections.singletonList(entry), null, "de"); //$NON-NLS-1$
        assertEquals(export.getScript().getSteps().toString(), 0, export.getScript().getSteps().size());
        assertEquals(Arrays.asList("#" + entry.getNumber() + " ui_wait: 'gone' names the reference w12, which a script cannot use - left out."), //$NON-NLS-1$ //$NON-NLS-2$
            export.getNotes());
    }

    /**
     * ui_journal writes no step, that ui_replay rejects: the script without the
     * check runs.
     */
    @Test
    public void testGoneReferenceWithBlanks_replay() throws Exception {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal.add("ui_command", "{\"id\":\"x\"}", JournalTarget.of("command", "x").inShell("RDi").inScope("workbench()")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$
            .setResult(JournalEntry.OK);
        journal.add("ui_expect", UiArguments.forJournal(arguments("{\"gone\":\" w12\"}")), JournalTarget.of("gone", "w12").inShell("w12")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
            .setResult(JournalEntry.OK);
        File file = new File(folder.getRoot(), "flow.json"); //$NON-NLS-1$
        McpToolResult written = UiJournalTool.journal(arguments("{\"file\":" + quote(file.getPath()) + "}"), journal.getEntries(), "de"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFalse(written.getText(), written.isError());

        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        String report = new ReplayRunner(new PassingEnvironment(), 50, 10).run(Arrays.asList(new ReplayRunner.Source(file.getPath(), text)));
        assertTrue(report, report.contains("passed " + file.getPath() + ": 1 step")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static List<JournalEntry> entries(int aCapacity) {
        Journal journal = new Journal(aCapacity);
        journal.add("ui_command", "{\"id\":\"org.eclipse.ui.window.preferences\"}", //$NON-NLS-1$ //$NON-NLS-2$
            JournalTarget.of("command", "org.eclipse.ui.window.preferences").inShell("RDi").inScope("workbench()")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        journal.add("ui_click", "{\"ref\":\"w20\"}", inDialog("button", "Anwenden").withLocator("button(\"Anwenden\")")).setResult(JournalEntry.OK); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        journal.add("ui_click", "{\"ref\":\"w21\"}", inDialog("button", "OK").withLocator("button(\"OK\")")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
            .setResult("java.lang.IllegalStateException: listener failed."); //$NON-NLS-1$
        return journal.getEntries();
    }

    /**
     * Returns a target in the dialog 'Benutzervorgaben'.
     */
    private static JournalTarget inDialog(String aType, String aText) {
        return JournalTarget.of(aType, aText).inShell("Benutzervorgaben").inScope("shell(\"Benutzervorgaben\").bot()"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }

    private static String quote(String aText) {
        return "\"" + aText.replace("\\", "\\\\") + "\""; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * A test instance, in which every step passes, without errors and dialogs.
     */
    private static final class PassingEnvironment implements ReplayRunner.Environment {

        @Override
        public String getLanguage() {
            return "de"; //$NON-NLS-1$
        }

        @Override
        public Rendering getRendering() {
            throw new IllegalStateException("not read without screenshots"); //$NON-NLS-1$
        }

        @Override
        public long currentMillis() {
            return System.currentTimeMillis();
        }

        @Override
        public String takePendingFailures() {
            return ""; //$NON-NLS-1$
        }

        @Override
        public void beginScript() {
            // Nothing to note.
        }

        @Override
        public List<String> endScript() {
            return Collections.emptyList();
        }

        @Override
        public String runStep(ReplayStep aStep, long aWaitMillis) {
            return null;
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
            return Collections.emptyList();
        }

        @Override
        public WorkspaceObjects listObjects() {
            return new WorkspaceObjects();
        }

        @Override
        public String getLastScript() {
            return null;
        }

        @Override
        public void setLastScript(String aName) {
            // Not needed by these tests.
        }

        @Override
        public boolean isWaitFailure() {
            return false;
        }

        @Override
        public List<String> newErrors() {
            return Collections.emptyList();
        }

        @Override
        public ClosedDialogs closeDialogs(long aTimeoutMillis) {
            return new ClosedDialogs(Collections.<String> emptyList(), Collections.<String> emptyList());
        }

        @Override
        public String snapshot(long aTimeoutMillis) {
            return ""; //$NON-NLS-1$
        }
    }
}
