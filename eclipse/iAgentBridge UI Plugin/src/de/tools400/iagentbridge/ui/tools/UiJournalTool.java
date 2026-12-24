/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.Callable;

import org.eclipse.core.runtime.Platform;
import org.eclipse.swt.widgets.Display;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalExport;
import de.tools400.iagentbridge.ui.model.Rendering;
import de.tools400.iagentbridge.ui.model.SwtBotCode;
import de.tools400.iagentbridge.ui.model.UiScript;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.swt.RenderingReader;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;

/**
 * Returns the journal of the actions of the test instance as a script for
 * ui_replay, as text or as SWTBot code, or writes the script to a file. Reads
 * no widget; only for a script with images it reads the rendering of the test
 * instance in the UI thread.
 */
public class UiJournalTool extends AbstractUiTool {

    private static final String FORMAT_SCRIPT = "script"; //$NON-NLS-1$
    private static final String FORMAT_TEXT = "text"; //$NON-NLS-1$
    private static final String FORMAT_SWTBOT = "swtbot"; //$NON-NLS-1$

    private static final String ARGUMENT_SINCE = "since"; //$NON-NLS-1$
    private static final String ARGUMENT_TO = "to"; //$NON-NLS-1$
    private static final String ARGUMENT_FORMAT = "format"; //$NON-NLS-1$
    private static final String ARGUMENT_FILE = "file"; //$NON-NLS-1$
    private static final String ARGUMENT_OVERWRITE = "overwrite"; //$NON-NLS-1$
    private static final String ARGUMENT_DESCRIPTION = "description"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Returns the journal of the actions of the UI tools in the test instance - the newest " //$NON-NLS-1$
        + Journal.DEFAULT_CAPACITY
        + " since its start - as a script for ui_replay (format 'script', the default), as one line per action (format 'text', also the " //$NON-NLS-1$
        + "failed and pending ones) or as SWTBot 3.1.0 code (format 'swtbot': imports, helper methods and the body of a JUnit test method " //$NON-NLS-1$
        + "for a test project with SWTBot, which takes the focus - run it only when the developer says so). The first line of the result of every recorded call - actions, ui_wait, ui_expect and ui_screenshot " //$NON-NLS-1$
        + "with 'file' - names its number, e.g. 'journal #12'; 'since' and 'to' take a part of the journal. A script and the code have only " //$NON-NLS-1$
        + "the actions, that ended without an error; the result names the others. With 'file' the script is written to that file and only a summary " //$NON-NLS-1$
        + "is returned. The journal ends with the test instance: read it before stop_launch." //$NON-NLS-1$
        + " Rules for scripts: ui_guide, topic scripts." + DESCRIPTION_SUFFIX; //$NON-NLS-1$

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"since\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"Number of the first action. Default: 1.\"}," //$NON-NLS-1$
        + "\"to\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"Number of the last action. Default: the last one.\"}," //$NON-NLS-1$
        + "\"format\":{\"type\":\"string\",\"enum\":[\"script\",\"text\",\"swtbot\"],\"description\":\"script: JSON for ui_replay; text: " //$NON-NLS-1$
        + "one line per action; swtbot: SWTBot code of a test method. Default: script.\"}," //$NON-NLS-1$
        + "\"file\":{\"type\":\"string\",\"description\":\"Absolute path of a file, to which the script is written; missing folders are " //$NON-NLS-1$
        + "created.\"}," //$NON-NLS-1$
        + "\"overwrite\":{\"type\":\"boolean\",\"description\":\"Replace an existing file. Default: false.\"}," //$NON-NLS-1$
        + "\"description\":{\"type\":\"string\",\"description\":\"Text for the field 'description' of the script or the first comment " //$NON-NLS-1$
        + "of the SWTBot code: what it does and checks.\"}}}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.JOURNAL;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    protected JsonObject getToolSchema() {
        return new JsonParser().parse(SCHEMA).getAsJsonObject();
    }

    @Override
    protected McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {
        Display display = getDisplay();
        return journal(anArguments, getJournal().getEntries(), Platform.getNL(),
            () -> UiThread.read(display, UI_TIMEOUT_SECONDS, () -> RenderingReader.read(display)));
    }

    /**
     * Returns the journal as the arguments say.
     *
     * @param anArguments - arguments of the tool
     * @param anEntries - the entries of the journal
     * @param aLanguage - language of the test instance, e.g. 'de'
     * @return result of the tool
     */
    static McpToolResult journal(JsonObject anArguments, List<JournalEntry> anEntries, String aLanguage) {
        try {
            // Without a rendering: a script with images gets none.
            return journal(anArguments, anEntries, aLanguage, () -> null);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Returns the journal as the arguments say; a script with images gets the
     * rendering of the test instance.
     *
     * @param anArguments - arguments of the tool
     * @param anEntries - the entries of the journal
     * @param aLanguage - language of the test instance, e.g. 'de'
     * @param aRendering - reads the rendering of the test instance, only for a
     *        script with images
     * @return result of the tool
     * @throws Exception if the rendering cannot be read
     */
    static McpToolResult journal(JsonObject anArguments, List<JournalEntry> anEntries, String aLanguage, Callable<Rendering> aRendering)
        throws Exception {

        Request request;
        try {
            request = Request.parse(anArguments);
        } catch (IllegalArgumentException e) {
            return McpToolResult.error(e.getMessage());
        }

        if (anEntries.isEmpty()) {
            return McpToolResult.success("The journal has no actions yet."); //$NON-NLS-1$
        }
        int since = request.getSince();
        int to = request.getTo();
        int first = anEntries.get(0).getNumber();
        int last = anEntries.get(anEntries.size() - 1).getNumber();
        List<JournalEntry> selected = JournalExport.range(anEntries, since, to);
        if (selected.isEmpty()) {
            String range = to == Integer.MAX_VALUE ? "from #" + since + " on" : "from #" + since + " to #" + to; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            return McpToolResult.success("The journal has no actions " + range + "; it holds #" + first + " to #" + last + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }

        String dropped = since < first ? "The journal holds the actions from #" + first + " on; the older ones were dropped.\n" : ""; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        if (request.isText()) {
            return McpToolResult.success(JournalExport.toText(selected) + dropped);
        }
        String actions = "the actions #" + selected.get(0).getNumber() + " to #" + selected.get(selected.size() - 1).getNumber() + " with "; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        if (request.isSwtBot()) {
            SwtBotCode.Code code = SwtBotCode.of(selected, request.getDescription());
            return McpToolResult.success("SWTBot code of " + actions + steps(code.getStepCount()) + ":\n" + code.getText() //$NON-NLS-1$ //$NON-NLS-2$
                + notes(code.getNotes(), dropped));
        }

        Path file = request.getFile();
        Path folder = file == null ? null : file.getParent();
        JournalExport.Script export = JournalExport.toScript(selected, request.getDescription(), aLanguage, folder == null ? null : folder.toFile());
        UiScript script = export.getScript();
        if (script.hasImages()) {
            try {
                script = script.withRendering(aRendering.call());
            } catch (UiThreadBusyException e) {
                return busy(e);
            }
        }
        String json = script.toJson();
        String summary = actions + steps(script.getSteps().size());
        String notes = notes(export.getNotes(), dropped);

        if (file == null) {
            return McpToolResult.success("Script of " + summary + ":\n" + json + notes); //$NON-NLS-1$ //$NON-NLS-2$
        }

        String error = write(file, json, request.isOverwrite());
        if (error != null) {
            return McpToolResult.error(error);
        }

        return McpToolResult.success("Wrote the script of " + summary + " to " + file + ".\n" + notes); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static String steps(int aCount) {
        return aCount + (aCount == 1 ? " step" : " steps"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the notes about the entries, that were left out, are pending or
     * became a comment, and about the dropped ones.
     *
     * @param aNotes - notes about the entries
     * @param aDropped - the line about the dropped entries or an empty text
     * @return 'Notes:' and the notes, each in a line, or an empty text
     */
    private static String notes(List<String> aNotes, String aDropped) {

        if (aNotes.isEmpty() && aDropped.isEmpty()) {
            return ""; //$NON-NLS-1$
        }

        StringBuilder notes = new StringBuilder("Notes:\n"); //$NON-NLS-1$
        for (String note : aNotes) {
            notes.append(note).append('\n');
        }
        return notes.append(aDropped).toString();
    }

    /**
     * Writes a script to a file and creates its missing folders.
     *
     * @param aFile - the file
     * @param aScript - the script
     * @param anOverwrite - <code>true</code>: an existing file is replaced
     * @return <code>null</code>, if the script was written, else the error
     */
    private static String write(Path aFile, String aScript, boolean anOverwrite) {

        if (Files.exists(aFile) && !anOverwrite) {
            return "The file " + aFile + " exists. Give 'overwrite': true to replace it."; //$NON-NLS-1$ //$NON-NLS-2$
        }

        try {
            if (aFile.getParent() != null) {
                Files.createDirectories(aFile.getParent());
            }
            Files.write(aFile, aScript.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            return "The script could not be written to " + aFile + ": " + e; //$NON-NLS-1$ //$NON-NLS-2$
        }

        return null;
    }

    /**
     * The arguments of ui_journal.
     */
    static final class Request {

        private final int since;
        private final int to;
        private final String format;
        private final Path file;
        private final boolean overwrite;
        private final String description;

        private Request(int aSince, int aTo, String aFormat, Path aFile, boolean anOverwrite, String aDescription) {
            since = aSince;
            to = aTo;
            format = aFormat;
            file = aFile;
            overwrite = anOverwrite;
            description = aDescription;
        }

        /**
         * Reads the arguments.
         *
         * @param anArguments - arguments of the tool
         * @return the request
         * @throws IllegalArgumentException if an argument is wrong
         */
        static Request parse(JsonObject anArguments) {

            int since = ToolArguments.getInt(anArguments, ARGUMENT_SINCE, 1, 1);
            int to = ToolArguments.getInt(anArguments, ARGUMENT_TO, Integer.MAX_VALUE, 1);
            if (to < since) {
                throw new IllegalArgumentException("Argument 'to' must not be smaller than 'since'."); //$NON-NLS-1$
            }
            String format = ToolArguments.getChoice(anArguments, ARGUMENT_FORMAT, FORMAT_SCRIPT, FORMAT_SCRIPT, FORMAT_TEXT, FORMAT_SWTBOT);

            Path file = null;
            String path = UiArguments.getOptionalString(anArguments, ARGUMENT_FILE);
            if (path != null) {
                if (!FORMAT_SCRIPT.equals(format)) {
                    throw new IllegalArgumentException("Argument 'file' needs the format script."); //$NON-NLS-1$
                }
                file = toFile(path);
            }

            boolean overwrite = UiArguments.getBoolean(anArguments, ARGUMENT_OVERWRITE, false);
            String description = UiArguments.getOptionalString(anArguments, ARGUMENT_DESCRIPTION);

            return new Request(since, to, format, file, overwrite, description);
        }

        /**
         * Returns the file of the script, normalized, so that the paths of the
         * images become relative to the folder, in which it lies, also with a
         * '..' in the argument.
         */
        private static Path toFile(String anArgument) {

            Path file;
            try {
                file = Paths.get(ToolArguments.toLocalPath(anArgument));
            } catch (InvalidPathException e) {
                throw new IllegalArgumentException("Argument 'file' is no valid path: " + e.getMessage(), e); //$NON-NLS-1$
            }
            if (!file.isAbsolute()) {
                throw new IllegalArgumentException("Argument 'file' must be an absolute path."); //$NON-NLS-1$
            }

            return file.normalize();
        }

        /**
         * Returns the number of the first action.
         *
         * @return number, at least 1
         */
        int getSince() {
            return since;
        }

        /**
         * Returns the number of the last action.
         *
         * @return number, Integer.MAX_VALUE for the last one
         */
        int getTo() {
            return to;
        }

        /**
         * Returns whether the journal is returned as text, one line per action,
         * instead of as a script.
         *
         * @return <code>true</code> for the format 'text'
         */
        boolean isText() {
            return FORMAT_TEXT.equals(format);
        }

        /**
         * Returns whether the journal is returned as SWTBot code.
         *
         * @return <code>true</code> for the format 'swtbot'
         */
        boolean isSwtBot() {
            return FORMAT_SWTBOT.equals(format);
        }

        /**
         * Returns the file, to which the script is written.
         *
         * @return absolute, normalized path or <code>null</code>
         */
        Path getFile() {
            return file;
        }

        boolean isOverwrite() {
            return overwrite;
        }

        /**
         * Returns the description of the script.
         *
         * @return description or <code>null</code>
         */
        String getDescription() {
            return description;
        }
    }
}
