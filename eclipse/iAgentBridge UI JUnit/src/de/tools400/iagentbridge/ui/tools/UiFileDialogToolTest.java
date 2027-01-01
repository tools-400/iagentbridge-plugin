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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Before;
import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.swt.DialogWeaver;

/**
 * The tool ui_file_dialog without a display: its arguments, the answers, that
 * it prepares or forgets, what the journal records, and the error without the
 * weaver. The test lies in the package of the tools, because it calls their
 * package visible methods.
 */
public class UiFileDialogToolTest {

    @Before
    public void setUp() {
        AbstractUiTool.takePendingFailures();
        AbstractUiTool.getDialogAnswers().clear();
        AbstractUiTool.getDialogAnswers().takeReports();
    }

    @Test
    public void testArguments() {
        assertEquals("file C:\\x\\a.dmp", request("{\"path\":\"C:\\\\x\\\\a.dmp\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("a path of Git Bash", "file C:\\x\\a.dmp", request("{\"path\":\"/c/x/a.dmp\"}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("file C:\\x\\a.dmp", request("{\"path\":\"C:/x/a.dmp\",\"dialog\":\"file\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("directory C:\\x", request("{\"path\":\"C:\\\\x\",\"dialog\":\"directory\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("file C:\\x\\a.txt, C:\\x\\b.txt", request("{\"paths\":[\"C:\\\\x\\\\a.txt\",\"C:\\\\x\\\\b.txt\"]}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("cancel the file dialog", request("{\"cancel\":true}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("cancel the directory dialog", request("{\"cancel\":true,\"dialog\":\"directory\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("clear", request("{\"clear\":true}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("'cancel': false counts as missing", "file C:\\x\\a.dmp", request("{\"path\":\"C:\\\\x\\\\a.dmp\",\"cancel\":false}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        String exactlyOne = "Give exactly one of 'path', 'paths' and 'cancel': true, or 'clear': true alone."; //$NON-NLS-1$
        assertWrong(exactlyOne, "{}"); //$NON-NLS-1$
        assertWrong(exactlyOne, "{\"path\":\"C:\\\\x\\\\a.dmp\",\"cancel\":true}"); //$NON-NLS-1$
        assertWrong(exactlyOne, "{\"path\":\"C:\\\\x\\\\a.dmp\",\"paths\":[\"C:\\\\x\\\\b.dmp\"]}"); //$NON-NLS-1$
        assertWrong("Give 'clear': true alone.", "{\"clear\":true,\"dialog\":\"file\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("'paths' is for a file dialog with multiple selection; give the directory with 'path'.", //$NON-NLS-1$
            "{\"paths\":[\"C:\\\\x\"],\"dialog\":\"directory\"}"); //$NON-NLS-1$
        assertWrong("Argument 'paths' must be an array of strings.", "{\"paths\":\"C:\\\\x\\\\a.dmp\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("Argument 'paths' must be an array of strings.", "{\"paths\":[1]}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("The path 'a.dmp' is not absolute.", "{\"path\":\"a.dmp\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("Argument 'dialog' must be 'file' or 'directory', not 'folder'.", "{\"cancel\":true,\"dialog\":\"folder\"}"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A path with '..', e.g. one of a script relative to its folder, is
     * smoothed, as the real dialog returns it, also in a list of files.
     */
    @Test
    public void testPathsAreNormalized() {
        assertEquals("file C:\\w\\data\\a.txt", request("{\"path\":\"C:\\\\w\\\\ui-scripts\\\\..\\\\data\\\\a.txt\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("directory C:\\w", request("{\"path\":\"C:\\\\w\\\\ui-scripts\\\\..\",\"dialog\":\"directory\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("file C:\\w\\a.txt, C:\\w\\b.txt", request("{\"paths\":[\"C:\\\\w\\\\ui-scripts\\\\..\\\\a.txt\",\"C:/w/b.txt\"]}")); //$NON-NLS-1$ //$NON-NLS-2$
        try {
            request("{\"path\":\"C:\\\\x\\\\a?.txt\"}"); //$NON-NLS-1$
            fail("A path with '?' is expected to fail."); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("The path 'C:\\x\\a?.txt' is no valid path: ")); //$NON-NLS-1$
        }
    }

    /**
     * An answer is prepared and named with the others; the journal records the
     * call with the path of Windows, the function goes into the display first.
     */
    @Test
    public void testPrepare() {
        AtomicInteger functions = new AtomicInteger();
        UiFileDialogTool tool = new UiFileDialogTool();

        McpToolResult first = tool.execute(arguments("{\"path\":\"/c/x/a.dmp\"}"), aName -> DialogWeaver.State.WOVEN, functions::incrementAndGet); //$NON-NLS-1$
        McpToolResult second = tool.execute(arguments("{\"cancel\":true,\"dialog\":\"directory\"}"), aName -> DialogWeaver.State.WOVEN, //$NON-NLS-1$
            functions::incrementAndGet);

        assertFalse(first.getText(), first.isError());
        assertTrue(first.getText(),
            first.getText().matches("journal #\\d+\nPrepared the answer for the next file dialog: file C:\\\\x\\\\a\\.dmp\\.\n" //$NON-NLS-1$
                + "prepared dialog answer: file C:\\\\x\\\\a\\.dmp\n")); //$NON-NLS-1$
        assertTrue(second.getText(),
            second.getText()
                .endsWith("Prepared the answer for the next directory dialog: cancel the directory dialog.\n" //$NON-NLS-1$
                    + "prepared dialog answer: file C:\\x\\a.dmp\n" //$NON-NLS-1$
                    + "prepared dialog answer: cancel the directory dialog\n")); //$NON-NLS-1$
        assertEquals(2, functions.get());
        assertEquals(2, AbstractUiTool.getDialogAnswers().getPrepared().size());

        List<JournalEntry> entries = AbstractUiTool.getJournal().getEntries();
        JournalEntry entry = entries.get(entries.size() - 2);
        assertEquals("ui_file_dialog", entry.getTool()); //$NON-NLS-1$
        assertEquals("{\"path\":\"C:\\\\x\\\\a.dmp\"}", entry.getArguments()); //$NON-NLS-1$
        assertEquals(JournalEntry.OK, entry.getResult());
        assertNull("no scope: it answers the next dialog, wherever it opens", entry.getScope()); //$NON-NLS-1$
    }

    /**
     * 'clear' forgets the prepared answers and names them.
     */
    @Test
    public void testClear() {
        UiFileDialogTool tool = new UiFileDialogTool();
        tool.execute(arguments("{\"paths\":[\"C:\\\\x\\\\a.txt\",\"C:\\\\x\\\\b.txt\"]}"), aName -> DialogWeaver.State.WOVEN, () -> { //$NON-NLS-1$
            // The display is not needed.
        });

        McpToolResult result = tool.execute(arguments("{\"clear\":true,\"replay\":true}"), aName -> DialogWeaver.State.NOT_REGISTERED, () -> { //$NON-NLS-1$
            fail("'clear' needs no function"); //$NON-NLS-1$
        });
        assertFalse(result.getText(), result.isError());
        assertEquals("a step of ui_replay is not recorded", "Forgot the prepared dialog answers:\n  file C:\\x\\a.txt, C:\\x\\b.txt", //$NON-NLS-1$ //$NON-NLS-2$
            result.getText());
        assertTrue(AbstractUiTool.getDialogAnswers().getPrepared().isEmpty());

        result = tool.execute(arguments("{\"clear\":true,\"replay\":true}"), aName -> DialogWeaver.State.WOVEN, () -> { //$NON-NLS-1$
            // The display is not needed.
        });
        assertEquals("No dialog answer was prepared.", result.getText()); //$NON-NLS-1$
    }

    /**
     * Without the weaver, e.g. outside of a test instance, the tool fails with
     * the reason and prepares nothing, so that a step of a script fails.
     */
    @Test
    public void testNotWoven() {
        UiFileDialogTool tool = new UiFileDialogTool();
        McpToolResult result = tool.execute(arguments("{\"path\":\"C:\\\\x\",\"dialog\":\"directory\",\"replay\":true}"), //$NON-NLS-1$
            DialogWeaver.get()::getState, () -> fail("no function without the weaver")); //$NON-NLS-1$

        assertTrue(result.isError());
        assertEquals(
            "ui_file_dialog cannot answer a directory dialog here: only a test instance with -Diagentbridge.uiTools=true and the JUnit " //$NON-NLS-1$
                + "runner of the scripts answer dialogs. Nothing was prepared; the real dialog opens, which the developer operates.", //$NON-NLS-1$
            result.getText());
        assertTrue(AbstractUiTool.getDialogAnswers().getPrepared().isEmpty());

        result = tool.execute(arguments("{\"cancel\":true}"), aName -> DialogWeaver.State.ALREADY_LOADED, () -> fail("no function")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(result.getText(), result.getText().endsWith("ui_file_dialog cannot answer a file dialog here: FileDialog was loaded, before " //$NON-NLS-1$
            + "iAgentBridge could change it. Nothing was prepared; the real dialog opens, which the developer operates. Restart the test instance; " //$NON-NLS-1$
            + "if it stays so, ask the developer, which plug-in loads it, when RDi starts.")); //$NON-NLS-1$
        List<JournalEntry> entries = AbstractUiTool.getJournal().getEntries();
        assertFalse("a failed call is no step of a script", JournalEntry.OK.equals(entries.get(entries.size() - 1).getResult())); //$NON-NLS-1$
    }

    /**
     * The texts, that ui_file_dialog and ui_message_box share.
     */
    @Test
    public void testNotWovenTexts() {
        assertEquals(
            "ui_file_dialog cannot answer a file dialog here: r. Nothing was prepared; the real dialog opens, which the developer " //$NON-NLS-1$
                + "operates. Add org.objectweb.asm to the plug-ins of the launch configuration (check_launch) and restart the test instance.", //$NON-NLS-1$
            AbstractUiTool.notWoven("ui_file_dialog", "file dialog", "r", DialogWeaver.State.Kind.NO_ASM)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(
            "ui_message_box cannot answer a message box here: r. Nothing was prepared; the real dialog opens, which the developer " //$NON-NLS-1$
                + "operates. The class stays unusable, until the test instance restarts; tell the developer the reason.", //$NON-NLS-1$
            AbstractUiTool.notWoven("ui_message_box", "message box", "r", DialogWeaver.State.Kind.FAILED)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("ui_file_dialog cannot answer a directory dialog here: r. Nothing was prepared; the real dialog opens, which the developer " //$NON-NLS-1$
            + "operates.", AbstractUiTool.notWoven("ui_file_dialog", "directory dialog", "r", DialogWeaver.State.Kind.NOT_REGISTERED)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * The lines about the dialogs in the result of an action.
     */
    @Test
    public void testDialogLines() {
        assertEquals("", AbstractActionTool.dialogLines("")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("\na\nb", AbstractActionTool.dialogLines("a\nb\n")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String request(String aJson) {
        return UiFileDialogTool.Request.parse(arguments(aJson)).describe();
    }

    private static void assertWrong(String aMessage, String aJson) {
        try {
            UiFileDialogTool.Request.parse(arguments(aJson));
            fail("The arguments are expected to fail: " + aJson); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals(aMessage, e.getMessage());
        }
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }
}
