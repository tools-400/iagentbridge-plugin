/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

/**
 * Turns the entries of the journal into a script or into lines of text for
 * ui_journal. A step has the arguments of its tool, with 'scope' and 'locator'
 * instead of 'ref'; for an action on a tree item or a row, whose locator means
 * its tree or table, also 'item' (the texts from the root) or 'row' (the text
 * of the first column). The target of ui_drop and the marks of ui_screenshot
 * are objects with the same fields; a step, whose target or mark has no
 * locator, is left out. Only actions, that ended without an error, become
 * steps; a pending one comes with a note.
 */
public final class JournalExport {

    /** Field of a step with the scope of its locator */
    public static final String FIELD_SCOPE = "scope"; //$NON-NLS-1$

    /** Field of a step with the locator of its target */
    public static final String FIELD_LOCATOR = "locator"; //$NON-NLS-1$

    /** Field of a step with the texts of a tree item from the root */
    public static final String FIELD_ITEM = "item"; //$NON-NLS-1$

    /** Field of a step with the text of the first column of a row */
    public static final String FIELD_ROW = "row"; //$NON-NLS-1$

    private static final String ARGUMENT_REF = "ref"; //$NON-NLS-1$
    private static final String ARGUMENT_VALUES = "values"; //$NON-NLS-1$
    private static final String ARGUMENT_GONE = "gone"; //$NON-NLS-1$
    private static final String ARGUMENT_FILE = "file"; //$NON-NLS-1$
    private static final String ARGUMENT_PATH = "path"; //$NON-NLS-1$
    private static final String ARGUMENT_PATHS = "paths"; //$NON-NLS-1$
    private static final String ARGUMENT_MARK = "mark"; //$NON-NLS-1$
    private static final String ARGUMENT_TARGET = "target"; //$NON-NLS-1$
    private static final String MARK_TARGET = "target"; //$NON-NLS-1$

    private static final String TYPE_ITEM = "item"; //$NON-NLS-1$
    private static final String TYPE_ROW = "row"; //$NON-NLS-1$

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private JournalExport() {
    }

    /**
     * Returns the entries with a number from one number to another.
     *
     * @param anEntries - the entries of the journal
     * @param aSince - first number
     * @param aTo - last number
     * @return entries
     */
    public static List<JournalEntry> range(List<JournalEntry> anEntries, int aSince, int aTo) {
        List<JournalEntry> range = new ArrayList<>();
        for (JournalEntry entry : anEntries) {
            if (entry.getNumber() >= aSince && entry.getNumber() <= aTo) {
                range.add(entry);
            }
        }
        return range;
    }

    /**
     * Turns entries into a script, that is not written to a file.
     *
     * @param anEntries - the entries
     * @param aDescription - description of the script, or <code>null</code>
     * @param aLanguage - language of the test instance
     * @return the script and the notes about entries, that were left out or are
     *         pending
     */
    public static Script toScript(List<JournalEntry> anEntries, String aDescription, String aLanguage) {
        return toScript(anEntries, aDescription, aLanguage, null);
    }

    /**
     * Turns entries into a script. The paths of the images of ui_screenshot and
     * of the answers of ui_file_dialog become relative to the folder of the
     * script, so that the folder with the script and its files can be moved; a
     * path on another drive stays.
     *
     * @param anEntries - the entries
     * @param aDescription - description of the script, or <code>null</code>
     * @param aLanguage - language of the test instance
     * @param aScriptFolder - absolute folder of the script file, or
     *        <code>null</code>
     * @return the script and the notes about entries, that were left out or are
     *         pending
     */
    public static Script toScript(List<JournalEntry> anEntries, String aDescription, String aLanguage, File aScriptFolder) {

        Steps steps = steps(anEntries, aScriptFolder);
        return new Script(new UiScript(aDescription, aLanguage, null, steps.getSteps()), steps.getNotes());
    }

    /**
     * Turns entries into the steps of a script, each with the entry, from which
     * it comes, so that the SWTBot code has the same steps as a script.
     *
     * @param anEntries - the entries
     * @param aScriptFolder - absolute folder of the script file, or
     *        <code>null</code>
     * @return the steps and the notes about entries, that were left out or are
     *         pending
     */
    static Steps steps(List<JournalEntry> anEntries, File aScriptFolder) {

        Steps steps = new Steps();
        List<String> notes = steps.notes;
        for (JournalEntry entry : anEntries) {
            String number = "#" + entry.getNumber() + " " + entry.getTool(); //$NON-NLS-1$ //$NON-NLS-2$
            String result = entry.getResult();
            if (isFailed(result)) {
                notes.add(number + " failed - left out: " + result); //$NON-NLS-1$
                continue;
            }

            JsonObject arguments = arguments(entry);
            JsonElement gone = arguments.get(ARGUMENT_GONE);
            if (gone != null && gone.isJsonPrimitive() && ReplayStep.isReference(gone.getAsString())) {
                notes.add(number + ": '" + ARGUMENT_GONE + "' names the reference " + gone.getAsString().trim() //$NON-NLS-1$ //$NON-NLS-2$
                    + ", which a script cannot use - left out."); //$NON-NLS-1$
                continue;
            }
            boolean widget = arguments.has(ARGUMENT_REF);
            if (widget && entry.getLocator() == null) {
                notes.add(number + ": " + target(entry) + " has no locator - left out."); //$NON-NLS-1$ //$NON-NLS-2$
                continue;
            }
            String markWithoutLocator = markWithoutLocator(arguments);
            if (markWithoutLocator != null) {
                notes.add(number + ": its mark of " + markWithoutLocator + " has no locator - left out; ui_replay cannot renew this image."); //$NON-NLS-1$ //$NON-NLS-2$
                continue;
            }
            String targetWithoutLocator = UiToolNames.DROP.equals(entry.getTool()) ? withoutLocator(arguments.get(ARGUMENT_TARGET)) : null;
            if (targetWithoutLocator != null) {
                notes.add(number + ": its target " + targetWithoutLocator + " has no locator - left out."); //$NON-NLS-1$ //$NON-NLS-2$
                continue;
            }

            JsonObject step = new JsonObject();
            step.addProperty(UiScript.FIELD_TOOL, entry.getTool());
            if (entry.getScope() != null) {
                step.addProperty(FIELD_SCOPE, entry.getScope());
            }
            if (widget) {
                step.addProperty(FIELD_LOCATOR, entry.getLocator());
                addEntry(step, entry, arguments);
            }
            addOtherArguments(step, arguments);
            if (UiToolNames.SCREENSHOT.equals(entry.getTool()) && aScriptFolder != null) {
                relativizeFile(step, ARGUMENT_FILE, aScriptFolder);
            }
            if (UiToolNames.FILE_DIALOG.equals(entry.getTool()) && aScriptFolder != null) {
                relativizeFile(step, ARGUMENT_PATH, aScriptFolder);
                relativizeFiles(step, ARGUMENT_PATHS, aScriptFolder);
            }
            steps.entries.add(entry);
            steps.steps.add(step);

            if (JournalEntry.PENDING.equals(result)) {
                notes.add(number + " is pending - its dialog was open, when the journal was read: check, that the step belongs into the script."); //$NON-NLS-1$
            }
        }

        return steps;
    }

    /**
     * Turns entries into lines of text, one per entry, also for failed and
     * pending ones: number, result, tool, scope, locator, the other arguments.
     *
     * @param anEntries - the entries
     * @return text, each line ending with a line feed
     */
    public static String toText(List<JournalEntry> anEntries) {

        StringBuilder text = new StringBuilder();
        for (JournalEntry entry : anEntries) {
            String result = entry.getResult();
            boolean failed = isFailed(result);
            text.append('#').append(entry.getNumber()).append(' ').append(failed ? "failed" : result).append(' ').append(entry.getTool()); //$NON-NLS-1$
            if (entry.getScope() != null) {
                text.append(' ').append(entry.getScope());
            }

            JsonObject arguments = arguments(entry);
            if (arguments.has(ARGUMENT_REF)) {
                if (entry.getLocator() == null) {
                    text.append(' ').append(target(entry)).append(" (no locator)"); //$NON-NLS-1$
                } else {
                    text.append(' ').append(entry.getLocator());
                    JsonObject item = new JsonObject();
                    addEntry(item, entry, arguments);
                    for (Map.Entry<String, JsonElement> field : item.entrySet()) {
                        text.append(' ').append(field.getKey()).append(' ').append(GSON.toJson(field.getValue()));
                    }
                }
            }

            JsonObject others = new JsonObject();
            addOtherArguments(others, arguments);
            if (!others.entrySet().isEmpty()) {
                text.append(' ').append(GSON.toJson(others));
            }
            if (failed) {
                text.append(" - ").append(result); //$NON-NLS-1$
            }
            text.append('\n');
        }

        return text.toString();
    }

    /**
     * Writes a path of a step relative to the folder of the script, e.g. the
     * image of ui_screenshot.
     */
    private static void relativizeFile(JsonObject aStep, String anArgument, File aScriptFolder) {
        JsonElement file = aStep.get(anArgument);
        if (file != null) {
            aStep.add(anArgument, relativize(file, aScriptFolder));
        }
    }

    /**
     * Writes the paths of an array of a step relative to the folder of the
     * script, e.g. 'paths' of ui_file_dialog.
     */
    private static void relativizeFiles(JsonObject aStep, String anArgument, File aScriptFolder) {

        JsonElement files = aStep.get(anArgument);
        if (files == null || !files.isJsonArray()) {
            return;
        }

        JsonArray relative = new JsonArray();
        for (JsonElement file : files.getAsJsonArray()) {
            relative.add(relativize(file, aScriptFolder));
        }
        aStep.add(anArgument, relative);
    }

    /**
     * Returns a path relative to the folder of the script, with '/', if both
     * lie on the same drive. Both paths are normalized, because Java 8 counts
     * '..' as a folder in relativize(). A path, that is no valid path, stays.
     */
    private static JsonElement relativize(JsonElement aFile, File aScriptFolder) {

        if (!aFile.isJsonPrimitive()) {
            return aFile;
        }

        Path file;
        try {
            file = Paths.get(aFile.getAsString()).normalize();
        } catch (InvalidPathException e) {
            return aFile;
        }
        Path folder = aScriptFolder.toPath().normalize();
        if (!file.isAbsolute() || !folder.isAbsolute() || !folder.getRoot().equals(file.getRoot())) {
            return aFile;
        }

        return new JsonPrimitive(folder.relativize(file).toString().replace('\\', '/'));
    }

    /**
     * Returns the first mark of an image, that ui_screenshot recorded with its
     * reference, because its widget has no locator: without it ui_replay would
     * write the image without its frame.
     *
     * @return e.g. 'composite [w17]', or <code>null</code>
     */
    private static String markWithoutLocator(JsonObject anArguments) {

        JsonElement marks = anArguments.get(ARGUMENT_MARK);
        if (marks == null || !marks.isJsonArray()) {
            return null;
        }
        for (JsonElement mark : marks.getAsJsonArray()) {
            String withoutLocator = withoutLocator(mark);
            if (withoutLocator != null) {
                return withoutLocator;
            }
        }
        return null;
    }

    /**
     * Describes a widget of a step, that the journal names with its reference,
     * because it has no locator: a mark of ui_screenshot or the target of
     * ui_drop.
     *
     * @param aLocation - the mark or the target, or <code>null</code>
     * @return e.g. 'composite [w17]', or <code>null</code>, if it has a locator
     */
    private static String withoutLocator(JsonElement aLocation) {
        if (aLocation == null || !aLocation.isJsonObject() || !aLocation.getAsJsonObject().has(ARGUMENT_REF)) {
            return null;
        }
        JsonElement target = aLocation.getAsJsonObject().get(MARK_TARGET);
        return (target == null ? "" : target.getAsString() + " ") + "[" + aLocation.getAsJsonObject().get(ARGUMENT_REF).getAsString() + "]"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    private static boolean isFailed(String aResult) {
        return !JournalEntry.OK.equals(aResult) && !JournalEntry.PENDING.equals(aResult);
    }

    /**
     * Adds the texts of the tree item or the row of an action, whose locator
     * means its tree or table. Not for ui_select: its values name the items.
     */
    private static void addEntry(JsonObject aStep, JournalEntry anEntry, JsonObject anArguments) {

        if (anArguments.has(ARGUMENT_VALUES) || anEntry.getPath().isEmpty()) {
            return;
        }
        if (TYPE_ITEM.equals(anEntry.getTargetType())) {
            JsonArray item = new JsonArray();
            for (String text : anEntry.getPath()) {
                item.add(new JsonPrimitive(text));
            }
            aStep.add(FIELD_ITEM, item);
        } else if (TYPE_ROW.equals(anEntry.getTargetType())) {
            aStep.addProperty(FIELD_ROW, anEntry.getPath().get(0));
        }
    }

    /**
     * Adds the arguments of the tool but 'ref'.
     */
    private static void addOtherArguments(JsonObject aStep, JsonObject anArguments) {
        for (Map.Entry<String, JsonElement> argument : anArguments.entrySet()) {
            if (!ARGUMENT_REF.equals(argument.getKey())) {
                aStep.add(argument.getKey(), argument.getValue());
            }
        }
    }

    private static JsonObject arguments(JournalEntry anEntry) {
        JsonElement arguments = new JsonParser().parse(anEntry.getArguments());
        return arguments.isJsonObject() ? arguments.getAsJsonObject() : new JsonObject();
    }

    /**
     * Describes the target of an entry, e.g. 'toolitem "Minimize"'.
     */
    private static String target(JournalEntry anEntry) {
        String text = anEntry.getTargetText();
        return anEntry.getTargetType() + (text == null || text.isEmpty() ? "" : " \"" + text + "\""); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * The steps made from the journal, each with its entry, and the notes about
     * the entries, that were left out or are pending.
     */
    static final class Steps {

        private final List<JournalEntry> entries = new ArrayList<>();
        private final List<JsonObject> steps = new ArrayList<>();
        private final List<String> notes = new ArrayList<>();

        /**
         * Returns the entries, from which the steps come.
         *
         * @return one entry per step, in the same order
         */
        List<JournalEntry> getEntries() {
            return entries;
        }

        List<JsonObject> getSteps() {
            return steps;
        }

        List<String> getNotes() {
            return notes;
        }
    }

    /**
     * A script made from the journal, with notes about the entries, that were
     * left out or are pending.
     */
    public static final class Script {

        private final UiScript script;
        private final List<String> notes;

        Script(UiScript aScript, List<String> aNotes) {
            script = aScript;
            notes = aNotes;
        }

        public UiScript getScript() {
            return script;
        }

        public List<String> getNotes() {
            return notes;
        }
    }
}
