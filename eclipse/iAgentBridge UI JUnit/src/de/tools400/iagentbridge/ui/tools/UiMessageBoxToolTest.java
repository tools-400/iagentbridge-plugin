/*******************************************************************************
 * Copyright (c) 2027 Thomas Raddatz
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
import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;
import de.tools400.iagentbridge.ui.swt.DialogWeaver;

/**
 * The tool ui_message_box without a display: its arguments, the answers, that
 * it prepares or forgets in a queue apart from that of ui_file_dialog, what the
 * journal records, and the error without the weaver. The test lies in the
 * package of the tools, because it calls their package visible methods.
 */
public class UiMessageBoxToolTest {

    @Before
    public void setUp() {
        AbstractUiTool.takePendingFailures();
        AbstractUiTool.getMessageBoxAnswers().clear();
        AbstractUiTool.getMessageBoxAnswers().takeReports();
        AbstractUiTool.getDialogAnswers().clear();
    }

    @Test
    public void testArguments() {
        assertEquals("NO", parse("{\"button\":\"NO\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("the case does not count", "YES", parse("{\"button\":\"yes\"}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("CANCEL, if it shows \"Aktion\"", parse("{\"button\":\"Cancel\",\"text\":\"Aktion\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("an empty text counts as missing", "OK", parse("{\"button\":\"OK\",\"text\":\"\"}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertNull("clear", UiMessageBoxTool.parse(arguments("{\"clear\":true}"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("'clear': false counts as missing", "OK", parse("{\"button\":\"OK\",\"clear\":false}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        assertWrong("Give 'button', or 'clear': true alone.", "{}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("Give 'button', or 'clear': true alone.", "{\"text\":\"Aktion\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("Give 'clear': true alone.", "{\"clear\":true,\"button\":\"OK\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("Give 'clear': true alone.", "{\"clear\":true,\"text\":\"x\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("Argument 'button' must be one of OK, CANCEL, YES, NO, ABORT, RETRY, IGNORE, not 'Ja'.", "{\"button\":\"Ja\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("Argument 'button' must be a string.", "{\"button\":64}"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * An answer is prepared and named with the others; the journal records the
     * call as it was made, the function goes into the display first. The
     * answers of ui_file_dialog are not touched and not named.
     */
    @Test
    public void testPrepare() {
        AtomicInteger functions = new AtomicInteger();
        AbstractUiTool.getDialogAnswers().add(DialogAnswers.Answer.cancel(DialogAnswers.Kind.FILE));
        UiMessageBoxTool tool = new UiMessageBoxTool();

        McpToolResult first = tool.execute(arguments("{\"button\":\"no\",\"text\":\"Aktion\"}"), aName -> DialogWeaver.State.WOVEN, //$NON-NLS-1$
            functions::incrementAndGet);
        McpToolResult second = tool.execute(arguments("{\"button\":\"OK\"}"), aName -> DialogWeaver.State.WOVEN, functions::incrementAndGet); //$NON-NLS-1$

        assertFalse(first.getText(), first.isError());
        assertTrue(first.getText(), first.getText().matches("journal #\\d+\nPrepared the answer for the next message box: NO, if it shows " //$NON-NLS-1$
            + "\"Aktion\"\\.\nprepared message box answer: NO, if it shows \"Aktion\"\n")); //$NON-NLS-1$
        assertTrue(second.getText(),
            second.getText()
                .endsWith("Prepared the answer for the next message box: OK.\n" //$NON-NLS-1$
                    + "prepared message box answer: NO, if it shows \"Aktion\"\n" //$NON-NLS-1$
                    + "prepared message box answer: OK\n")); //$NON-NLS-1$
        assertEquals(2, functions.get());
        assertEquals(2, AbstractUiTool.getMessageBoxAnswers().getPrepared().size());
        assertEquals(1, AbstractUiTool.getDialogAnswers().getPrepared().size());

        List<JournalEntry> entries = AbstractUiTool.getJournal().getEntries();
        JournalEntry entry = entries.get(entries.size() - 2);
        assertEquals("ui_message_box", entry.getTool()); //$NON-NLS-1$
        assertEquals("{\"button\":\"no\",\"text\":\"Aktion\"}", entry.getArguments()); //$NON-NLS-1$
        assertEquals(JournalEntry.OK, entry.getResult());
        assertNull("no scope: it answers the next message box, wherever it opens", entry.getScope()); //$NON-NLS-1$
    }

    /**
     * 'clear' forgets the prepared answers of the message boxes and names them;
     * those of ui_file_dialog stay.
     */
    @Test
    public void testClear() {
        AbstractUiTool.getDialogAnswers().add(DialogAnswers.Answer.cancel(DialogAnswers.Kind.FILE));
        UiMessageBoxTool tool = new UiMessageBoxTool();
        tool.execute(arguments("{\"button\":\"YES\",\"text\":\"x\"}"), aName -> DialogWeaver.State.WOVEN, () -> { //$NON-NLS-1$
            // The display is not needed.
        });

        McpToolResult result = tool.execute(arguments("{\"clear\":true,\"replay\":true}"), aName -> DialogWeaver.State.NOT_REGISTERED, () -> { //$NON-NLS-1$
            fail("'clear' needs no function"); //$NON-NLS-1$
        });
        assertFalse(result.getText(), result.isError());
        assertEquals("a step of ui_replay is not recorded", "Forgot the prepared message box answers:\n  YES, if it shows \"x\"", //$NON-NLS-1$ //$NON-NLS-2$
            result.getText());
        assertTrue(AbstractUiTool.getMessageBoxAnswers().getPrepared().isEmpty());
        assertEquals(1, AbstractUiTool.getDialogAnswers().getPrepared().size());

        result = tool.execute(arguments("{\"clear\":true,\"replay\":true}"), aName -> DialogWeaver.State.WOVEN, () -> { //$NON-NLS-1$
            // The display is not needed.
        });
        assertEquals("No message box answer was prepared.", result.getText()); //$NON-NLS-1$
    }

    /**
     * Without the weaver, e.g. outside of a test instance, or if MessageBox was
     * loaded before the weaver, the tool fails with the reason and prepares
     * nothing, so that a step of a script fails.
     */
    @Test
    public void testNotWoven() {
        UiMessageBoxTool tool = new UiMessageBoxTool();
        McpToolResult result = tool.execute(arguments("{\"button\":\"NO\",\"replay\":true}"), DialogWeaver.get()::getState, //$NON-NLS-1$
            () -> fail("no function without the weaver")); //$NON-NLS-1$

        assertTrue(result.isError());
        assertEquals(
            "ui_message_box cannot answer a message box here: only a test instance with -Diagentbridge.uiTools=true and the JUnit runner of " //$NON-NLS-1$
                + "the scripts answer dialogs. Nothing was prepared; the real dialog opens, which the developer operates.", //$NON-NLS-1$
            result.getText());
        assertTrue(AbstractUiTool.getMessageBoxAnswers().getPrepared().isEmpty());

        result = tool.execute(arguments("{\"button\":\"NO\"}"), aName -> DialogWeaver.State.ALREADY_LOADED, () -> fail("no function")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(result.getText(),
            result.getText()
                .endsWith("ui_message_box cannot answer a message box here: MessageBox was loaded, " //$NON-NLS-1$
                    + "before iAgentBridge could change it. Nothing was prepared; the real dialog opens, which the developer operates. Restart the " //$NON-NLS-1$
                    + "test instance; if it stays so, ask the developer, which plug-in loads it, when RDi starts.")); //$NON-NLS-1$
        List<JournalEntry> entries = AbstractUiTool.getJournal().getEntries();
        assertFalse("a failed call is no step of a script", JournalEntry.OK.equals(entries.get(entries.size() - 1).getResult())); //$NON-NLS-1$
    }

    /**
     * The schema offers the buttons of SWT.
     */
    @Test
    public void testSchema() {
        JsonObject properties = new UiMessageBoxTool().getToolSchema().getAsJsonObject("properties"); //$NON-NLS-1$
        assertEquals(MessageBoxAnswers.BUTTONS.toString().replace(" ", ""), //$NON-NLS-1$ //$NON-NLS-2$
            properties.getAsJsonObject("button").get("enum").toString().replace("\"", "")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertTrue(properties.has("text")); //$NON-NLS-1$
        assertTrue(properties.has("clear")); //$NON-NLS-1$
    }

    private static String parse(String aJson) {
        return UiMessageBoxTool.parse(arguments(aJson)).describe();
    }

    private static void assertWrong(String aMessage, String aJson) {
        try {
            UiMessageBoxTool.parse(arguments(aJson));
            fail("The arguments are expected to fail: " + aJson); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals(aMessage, e.getMessage());
        }
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }
}
