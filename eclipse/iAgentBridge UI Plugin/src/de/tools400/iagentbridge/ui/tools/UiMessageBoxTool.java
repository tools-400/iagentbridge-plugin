/*******************************************************************************
 * Copyright (c) 2027 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.List;
import java.util.function.Function;

import org.eclipse.swt.SWTException;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.swt.DialogWeaver;

/**
 * Tool 'ui_message_box': prepares the answer for the next message box of SWT,
 * which then does not open. The weaver changes open() of MessageBox in the test
 * instance and in the JUnit runner of the scripts; without it the tool fails
 * and prepares nothing. The message boxes have a queue of their own, apart from
 * the answers of ui_file_dialog.
 */
public class UiMessageBoxTool extends AbstractUiTool {

    static final String ARGUMENT_BUTTON = "button"; //$NON-NLS-1$
    static final String ARGUMENT_TEXT = "text"; //$NON-NLS-1$
    static final String ARGUMENT_CLEAR = "clear"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Prepares in the test instance of RDi the answer for the next message box of Windows (SWT " //$NON-NLS-1$
        + "MessageBox), which then does not open: 'button' - the button, that the box returns (OK, CANCEL, YES, NO, ABORT, RETRY, IGNORE), " //$NON-NLS-1$
        + "optionally 'text' - a part of its title or message, that it must show; or 'clear': true alone, which forgets all prepared " //$NON-NLS-1$
        + "answers. Call it before the action, that opens the box; several calls answer the next boxes in their order. The result of " //$NON-NLS-1$
        + "that action names the title, the message, the icon and the buttons of the box and the answer. A button, that the box does not " //$NON-NLS-1$
        + "have, or a text, that it does not show, lets the box return the button, that does nothing (CANCEL, else NO, else ABORT, else " //$NON-NLS-1$
        + "OK), and fails the action. The answers of ui_file_dialog are apart: a message box takes none of them. JFace dialogs (e.g. " //$NON-NLS-1$
        + "MessageDialog) are shells: operate them with ui_click. The snapshot and the results of the actions name the prepared answers; " //$NON-NLS-1$
        + "ui_close forgets them, ui_replay before and after each script, and a script, after which an answer is left, fails. Without a " //$NON-NLS-1$
        + "prepared answer the real box opens." //$NON-NLS-1$
        + DESCRIPTION_SUFFIX;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"button\":{\"type\":\"string\",\"enum\":[\"OK\",\"CANCEL\",\"YES\",\"NO\",\"ABORT\",\"RETRY\",\"IGNORE\"]," //$NON-NLS-1$
        + "\"description\":\"The button, that the next message box returns.\"}," //$NON-NLS-1$
        + "\"text\":{\"type\":\"string\",\"description\":" //$NON-NLS-1$
        + "\"Optional: a part of the title or the message, that the box must show, with the case of its letters.\"}," //$NON-NLS-1$
        + "\"clear\":{\"type\":\"boolean\",\"description\":\"true: forget all prepared answers. Not with the other arguments.\"}}}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.MESSAGE_BOX;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    protected JsonObject getToolSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    protected McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {
        DialogWeaver weaver = DialogWeaver.get();
        return execute(anArguments, weaver::getState, AbstractUiTool::setAnswerFunction);
    }

    /**
     * Prepares the answer or forgets them all.
     *
     * @param anArguments - arguments of the tool
     * @param aStates - returns the state of the class MessageBox, that tells,
     *        whether a box can be answered
     * @param aFunction - puts the function, that answers the boxes, into the
     *        display, before an answer is added
     * @return result
     */
    McpToolResult execute(JsonObject anArguments, Function<String, DialogWeaver.State> aStates, Runnable aFunction) {

        MessageBoxAnswers answers = getMessageBoxAnswers();
        MessageBoxAnswers.Answer answer;
        try {
            answer = parse(anArguments);
        } catch (IllegalArgumentException e) {
            return McpToolResult.error(takePendingFailures() + e.getMessage());
        }

        JournalEntry entry = UiArguments.isReplay(anArguments) ? null
            : getJournal().add(getName(), UiArguments.forJournal(anArguments),
                JournalTarget.of("message box", answer == null ? ARGUMENT_CLEAR : answer.describe())); //$NON-NLS-1$
        String journal = journalLine(entry);

        if (answer == null) {
            List<MessageBoxAnswers.Answer> cleared = answers.clear();
            setResult(entry, JournalEntry.OK);
            return McpToolResult.success(journal + takePendingFailures() + cleared(cleared));
        }

        DialogWeaver.State state = aStates.apply(DialogWeaver.MESSAGE_BOX);
        if (!state.isWoven()) {
            String text = notWoven(getName(), "message box", state.getReason(DialogWeaver.MESSAGE_BOX), state.getKind()); //$NON-NLS-1$
            setResult(entry, text);
            return McpToolResult.error(journal + takePendingFailures() + text);
        }

        try {
            aFunction.run();
        } catch (SWTException e) {
            setResult(entry, e.toString());
            return McpToolResult.error(journal + takePendingFailures() + WORKBENCH_ENDED);
        }
        answers.add(answer);
        setResult(entry, JournalEntry.OK);

        return McpToolResult.success(journal + takePendingFailures() + "Prepared the answer for the next message box: " + answer.describe() //$NON-NLS-1$
            + ".\n" + MessageBoxAnswers.describe(answers.getPrepared())); //$NON-NLS-1$
    }

    /**
     * Reads the arguments.
     *
     * @param anArguments - arguments of the tool
     * @return the answer, or <code>null</code> for 'clear'
     * @throws IllegalArgumentException if an argument is wrong
     */
    static MessageBoxAnswers.Answer parse(JsonObject anArguments) {

        String button = UiArguments.getOptionalString(anArguments, ARGUMENT_BUTTON);
        String text = UiArguments.getOptionalString(anArguments, ARGUMENT_TEXT);

        if (UiArguments.getBoolean(anArguments, ARGUMENT_CLEAR, false)) {
            if (button != null || text != null) {
                throw new IllegalArgumentException("Give 'clear': true alone."); //$NON-NLS-1$
            }
            return null;
        }

        if (button == null) {
            throw new IllegalArgumentException("Give 'button', or 'clear': true alone."); //$NON-NLS-1$
        }

        return MessageBoxAnswers.Answer.of(button, text);
    }

    /**
     * Returns the text of 'clear'.
     *
     * @param aCleared - the answers, that no message box took
     * @return text
     */
    static String cleared(List<MessageBoxAnswers.Answer> aCleared) {

        if (aCleared.isEmpty()) {
            return "No message box answer was prepared."; //$NON-NLS-1$
        }

        StringBuilder text = new StringBuilder("Forgot the prepared message box answers:"); //$NON-NLS-1$
        for (MessageBoxAnswers.Answer answer : aCleared) {
            text.append("\n  ").append(answer.describe()); //$NON-NLS-1$
        }

        return text.toString();
    }
}
