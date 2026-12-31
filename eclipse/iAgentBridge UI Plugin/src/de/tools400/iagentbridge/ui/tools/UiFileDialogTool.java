/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.nio.file.InvalidPathException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import org.eclipse.swt.SWTException;
import org.eclipse.swt.widgets.Display;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.swt.DialogAnswerFunction;
import de.tools400.iagentbridge.ui.swt.DialogWeaver;

/**
 * Tool 'ui_file_dialog': prepares the answer for the next file or directory
 * dialog of SWT, which then does not open. The weaver changes open() of
 * FileDialog and DirectoryDialog in the test instance and in the JUnit runner
 * of the scripts; without it the tool fails and prepares nothing.
 */
public class UiFileDialogTool extends AbstractUiTool {

    static final String ARGUMENT_PATH = "path"; //$NON-NLS-1$
    static final String ARGUMENT_PATHS = "paths"; //$NON-NLS-1$
    static final String ARGUMENT_CANCEL = "cancel"; //$NON-NLS-1$
    static final String ARGUMENT_DIALOG = "dialog"; //$NON-NLS-1$
    static final String ARGUMENT_CLEAR = "clear"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Prepares in the test instance of RDi the answer for the next file or directory dialog of " //$NON-NLS-1$
        + "Windows, which then does not open: exactly one of 'path' - the file or directory, that the dialog returns, 'paths' - several " //$NON-NLS-1$
        + "files of one folder for a file dialog with multiple selection, 'cancel': true - the dialog is cancelled; or 'clear': true alone, " //$NON-NLS-1$
        + "which forgets all prepared answers. Call it before the action, that opens the dialog, e.g. the click on 'Browse...'; several " //$NON-NLS-1$
        + "calls answer the next dialogs in their order. The result of that action names, what the dialog asked, and the answer. An " //$NON-NLS-1$
        + "answer of the other kind ('dialog') or with several files for a dialog without multiple selection cancels the dialog and " //$NON-NLS-1$
        + "fails the action. The snapshot and the results of the actions name the prepared answers; ui_close forgets them, ui_replay " //$NON-NLS-1$
        + "before and after each script, and a script, after which an answer is left, fails. Without a prepared answer the real dialog " //$NON-NLS-1$
        + "opens." //$NON-NLS-1$
        + DESCRIPTION_SUFFIX;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"path\":{\"type\":\"string\",\"description\":\"Absolute path of the file or directory, that the next dialog returns.\"}," //$NON-NLS-1$
        + "\"paths\":{\"type\":\"array\",\"items\":{\"type\":\"string\"},\"description\":" //$NON-NLS-1$
        + "\"Absolute paths of several files of one folder, for a file dialog with multiple selection.\"}," //$NON-NLS-1$
        + "\"cancel\":{\"type\":\"boolean\",\"description\":\"true: the next dialog is cancelled.\"}," //$NON-NLS-1$
        + "\"dialog\":{\"type\":\"string\",\"enum\":[\"file\",\"directory\"],\"description\":\"Kind of the next dialog. Default: file.\"}," //$NON-NLS-1$
        + "\"clear\":{\"type\":\"boolean\",\"description\":\"true: forget all prepared answers. Not with the other arguments.\"}}}"; //$NON-NLS-1$

    /** The function, that the woven dialogs call; created at the first call */
    private static volatile DialogAnswerFunction function;

    @Override
    public String getName() {
        return UiToolNames.FILE_DIALOG;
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
        return execute(anArguments, weaver::getState, this::setFunction);
    }

    /**
     * Prepares the answer or forgets them all.
     *
     * @param anArguments - arguments of the tool
     * @param aStates - returns the state of the class of a dialog, that tells,
     *        whether the dialog can be answered
     * @param aFunction - puts the function, that answers the dialogs, into the
     *        display, before an answer is added
     * @return result
     */
    McpToolResult execute(JsonObject anArguments, Function<String, DialogWeaver.State> aStates, Runnable aFunction) {

        DialogAnswers answers = getDialogAnswers();
        Request request;
        try {
            request = Request.parse(anArguments);
        } catch (IllegalArgumentException e) {
            return McpToolResult.error(takePendingFailures() + e.getMessage());
        }

        JournalEntry entry = UiArguments.isReplay(anArguments) ? null
            : getJournal().add(getName(), request.getJournalArguments(anArguments), JournalTarget.of("dialog", request.describe())); //$NON-NLS-1$
        String journal = journalLine(entry);

        if (request.isClear()) {
            List<DialogAnswers.Answer> cleared = answers.clear();
            setResult(entry, JournalEntry.OK);
            return McpToolResult.success(journal + takePendingFailures() + cleared(cleared));
        }

        DialogAnswers.Answer answer = request.getAnswer();
        String dialogClass = answer.getKind() == DialogAnswers.Kind.FILE ? DialogWeaver.FILE_DIALOG : DialogWeaver.DIRECTORY_DIALOG;
        DialogWeaver.State state = aStates.apply(dialogClass);
        if (!state.isWoven()) {
            String text = notWoven(answer.getKind(), state.getReason(dialogClass), state.getKind());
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

        return McpToolResult.success(journal + takePendingFailures() + "Prepared the answer for the next " + answer.getKind().getText() + " dialog: " //$NON-NLS-1$ //$NON-NLS-2$
            + answer.describe() + ".\n" + DialogAnswers.describe(answers.getPrepared())); //$NON-NLS-1$
    }

    /**
     * Puts the function, that answers the dialogs, into the data of the
     * display, in the UI thread. An action, that follows, runs after it.
     */
    private void setFunction() {

        DialogAnswerFunction answering = function;
        if (answering == null) {
            answering = new DialogAnswerFunction(getDialogAnswers(), getPendingFailures()::addText);
            function = answering;
        }

        Display display = getDisplay();
        DialogAnswerFunction set = answering;
        display.asyncExec(() -> display.setData(DialogWeaver.KEY, set));
    }

    /**
     * Returns the text of 'clear'.
     *
     * @param aCleared - the answers, that no dialog took
     * @return text
     */
    static String cleared(List<DialogAnswers.Answer> aCleared) {

        if (aCleared.isEmpty()) {
            return "No dialog answer was prepared."; //$NON-NLS-1$
        }

        StringBuilder text = new StringBuilder("Forgot the prepared dialog answers:"); //$NON-NLS-1$
        for (DialogAnswers.Answer answer : aCleared) {
            text.append("\n  ").append(answer.describe()); //$NON-NLS-1$
        }

        return text.toString();
    }

    /**
     * Returns the text, when a dialog of a kind cannot be answered.
     *
     * @param aKind - the kind of the dialog
     * @param aReason - why its class does not ask for a prepared answer
     * @param aState - the kind of its state
     * @return text
     */
    static String notWoven(DialogAnswers.Kind aKind, String aReason, DialogWeaver.State.Kind aState) {

        String text = "ui_file_dialog cannot answer a " + aKind.getText() + " dialog here: " + aReason //$NON-NLS-1$ //$NON-NLS-2$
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
     * The arguments of a call: an answer or 'clear'.
     */
    static final class Request {

        private final DialogAnswers.Answer answer;

        private Request(DialogAnswers.Answer anAnswer) {
            answer = anAnswer;
        }

        /**
         * Reads the arguments. A path of Git Bash like '/c/...' becomes a path
         * of Windows.
         *
         * @param anArguments - arguments of the tool
         * @return the request
         * @throws IllegalArgumentException if an argument is wrong
         */
        static Request parse(JsonObject anArguments) {

            String path = UiArguments.getOptionalString(anArguments, ARGUMENT_PATH);
            JsonElement paths = anArguments.get(ARGUMENT_PATHS);
            boolean hasPaths = paths != null && !paths.isJsonNull();
            boolean cancel = UiArguments.getBoolean(anArguments, ARGUMENT_CANCEL, false);
            String dialog = UiArguments.getOptionalString(anArguments, ARGUMENT_DIALOG);
            DialogAnswers.Kind kind = dialog == null ? DialogAnswers.Kind.FILE : DialogAnswers.Kind.parse(dialog);

            if (UiArguments.getBoolean(anArguments, ARGUMENT_CLEAR, false)) {
                if (path != null || hasPaths || cancel || dialog != null) {
                    throw new IllegalArgumentException("Give 'clear': true alone."); //$NON-NLS-1$
                }
                return new Request(null);
            }

            int given = (path == null ? 0 : 1) + (hasPaths ? 1 : 0) + (cancel ? 1 : 0);
            if (given != 1) {
                throw new IllegalArgumentException("Give exactly one of 'path', 'paths' and 'cancel': true, or 'clear': true alone."); //$NON-NLS-1$
            }
            if (cancel) {
                return new Request(DialogAnswers.Answer.cancel(kind));
            }
            if (path != null) {
                return new Request(DialogAnswers.Answer.of(kind, Collections.singletonList(localPath(path))));
            }
            if (kind == DialogAnswers.Kind.DIRECTORY) {
                throw new IllegalArgumentException("'paths' is for a file dialog with multiple selection; give the directory with 'path'."); //$NON-NLS-1$
            }
            if (!paths.isJsonArray()) {
                throw new IllegalArgumentException("Argument 'paths' must be an array of strings."); //$NON-NLS-1$
            }
            List<String> files = new ArrayList<>();
            for (JsonElement element : paths.getAsJsonArray()) {
                if (!element.isJsonPrimitive() || !((JsonPrimitive)element).isString() || element.getAsString().trim().isEmpty()) {
                    throw new IllegalArgumentException("Argument 'paths' must be an array of strings."); //$NON-NLS-1$
                }
                files.add(localPath(element.getAsString()));
            }

            return new Request(DialogAnswers.Answer.of(kind, files));
        }

        /**
         * Returns a path of Windows without '.' and '..', as the real dialog
         * returns it, e.g. for a path of a script relative to its folder.
         */
        private static String localPath(String aPath) {
            try {
                return Paths.get(ToolArguments.toLocalPath(aPath)).normalize().toString();
            } catch (InvalidPathException e) {
                throw new IllegalArgumentException("The path '" + aPath + "' is no valid path: " + e.getMessage() + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
        }

        boolean isClear() {
            return answer == null;
        }

        /**
         * Returns the answer.
         *
         * @return answer, or <code>null</code> for 'clear'
         */
        DialogAnswers.Answer getAnswer() {
            return answer;
        }

        /**
         * Describes the request for the journal.
         *
         * @return e.g. 'file C:\x\a.dmp' or 'clear'
         */
        String describe() {
            return answer == null ? ARGUMENT_CLEAR : answer.describe();
        }

        /**
         * Returns the arguments for the journal: the paths as the answer has
         * them, e.g. 'C:\...' for '/c/...' of Git Bash.
         *
         * @param anArguments - arguments of the tool
         * @return the arguments as JSON
         */
        String getJournalArguments(JsonObject anArguments) {

            JsonObject arguments = new JsonParser().parse(UiArguments.forJournal(anArguments)).getAsJsonObject();
            if (answer != null && arguments.has(ARGUMENT_PATH)) {
                arguments.addProperty(ARGUMENT_PATH, answer.getPaths().get(0));
            }
            if (answer != null && arguments.has(ARGUMENT_PATHS)) {
                JsonArray paths = new JsonArray();
                for (String path : answer.getPaths()) {
                    paths.add(new JsonPrimitive(path));
                }
                arguments.add(ARGUMENT_PATHS, paths);
            }

            return arguments.toString();
        }
    }
}
