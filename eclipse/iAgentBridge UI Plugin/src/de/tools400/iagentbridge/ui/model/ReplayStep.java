/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * A step of a script, as ui_replay plays it: its tool, the scope and the
 * locator of its target, the texts of a tree item ('item') or of a row ('row')
 * and the other arguments of the tool. ui_replay finds the target and passes it
 * as 'ref' - and the target of a drop of ui_drop as 'target' -; an action
 * returns no snapshot, and no step is recorded in the journal.
 */
public final class ReplayStep {

    /**
     * Argument, with which ui_replay calls a tool: not recorded in the journal
     */
    public static final String ARGUMENT_REPLAY = "replay"; //$NON-NLS-1$

    /**
     * Argument, with which ui_replay calls ui_screenshot with 'screenshots':
     * 'check': the image is compared with its file instead of written
     */
    public static final String ARGUMENT_CHECK_IMAGE = "checkImage"; //$NON-NLS-1$

    /** The arguments of ui_resize, of which a step gives exactly one */
    private static final List<String> RESIZE_FIELDS = Collections.unmodifiableList(Arrays.asList(SashWeights.ARGUMENT_WEIGHTS, "position", "by")); //$NON-NLS-1$ //$NON-NLS-2$

    /** The actions, that take the argument 'snapshot' */
    private static final Set<String> ACTIONS = new HashSet<>(Arrays.asList(UiToolNames.CLICK, UiToolNames.TYPE, UiToolNames.SELECT, UiToolNames.CHECK,
        UiToolNames.KEY, UiToolNames.MENU, UiToolNames.LPEX, UiToolNames.COMMAND, UiToolNames.RESIZE, UiToolNames.DROP));

    /** The checks, that do not act */
    private static final Set<String> CHECKS = new HashSet<>(Arrays.asList(UiToolNames.EXPECT, UiToolNames.WAIT));

    /** The arguments of the checks, that name a shell */
    private static final List<String> SHELL_FIELDS = Collections.unmodifiableList(Arrays.asList("shell", "gone")); //$NON-NLS-1$ //$NON-NLS-2$

    /** A reference of a snapshot, valid in one session only */
    private static final String REFERENCE = "w[0-9]+"; //$NON-NLS-1$

    private static final String FIELD_REF = "ref"; //$NON-NLS-1$
    private static final String FIELD_SNAPSHOT = "snapshot"; //$NON-NLS-1$
    private static final String FIELD_FILE = "file"; //$NON-NLS-1$
    private static final String FIELD_PATH = "path"; //$NON-NLS-1$
    private static final String FIELD_PATHS = "paths"; //$NON-NLS-1$
    private static final String FIELD_RETURN_IMAGE = "returnImage"; //$NON-NLS-1$
    private static final String FIELD_TIMEOUT_SECONDS = "timeoutSeconds"; //$NON-NLS-1$
    private static final String FIELD_MARK = "mark"; //$NON-NLS-1$
    private static final String FIELD_AREA = "area"; //$NON-NLS-1$
    private static final String FIELD_TARGET = "target"; //$NON-NLS-1$

    /** The subject of the errors of the target of a drop */
    private static final String DROP_TARGET = "The target of a step of " + UiToolNames.DROP; //$NON-NLS-1$

    private final JsonObject step;
    private final String tool;
    private final Scope scope;
    private final String locator;
    private final List<String> item;
    private final String row;
    private final List<Mark> marks;
    private final Location dropTarget;
    private final JsonObject arguments;

    private ReplayStep(JsonObject aStep, String aTool, Scope aScope, String aLocator, List<String> anItem, String aRow, List<Mark> aMarks,
        Location aDropTarget, JsonObject anArguments) {
        step = aStep;
        tool = aTool;
        scope = aScope;
        locator = aLocator;
        item = anItem;
        row = aRow;
        marks = aMarks;
        dropTarget = aDropTarget;
        arguments = anArguments;
    }

    /**
     * Returns the tools, whose steps a script may have.
     *
     * @return the names of the tools
     */
    public static Set<String> getTools() {

        Set<String> tools = new HashSet<>(ACTIONS);
        tools.addAll(CHECKS);
        tools.add(UiToolNames.SCREENSHOT);
        tools.add(UiToolNames.FILE_DIALOG);
        tools.add(UiToolNames.MESSAGE_BOX);

        return Collections.unmodifiableSet(tools);
    }

    /**
     * Reads a step of a script.
     *
     * @param aStep - the step
     * @return the step
     * @throws IllegalArgumentException if the step is no step, that ui_replay
     *         can play
     */
    public static ReplayStep of(JsonObject aStep) {

        String tool = string(aStep, UiScript.FIELD_TOOL);
        if (tool == null) {
            throw new IllegalArgumentException("A step has no field '" + UiScript.FIELD_TOOL + "'."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (!getTools().contains(tool)) {
            throw new IllegalArgumentException("Unknown tool '" + tool + "'."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (aStep.has(FIELD_REF)) {
            throw new IllegalArgumentException("A step names its target with 'scope' and 'locator', not with 'ref'."); //$NON-NLS-1$
        }
        // ui_wait has no target, its condition says, what it waits for: a
        // scope would be a second wait outside of its timeout.
        if (UiToolNames.WAIT.equals(tool) && (aStep.has(JournalExport.FIELD_SCOPE) || aStep.has(JournalExport.FIELD_LOCATOR))) {
            throw new IllegalArgumentException(
                "A step of ui_wait names its condition with 'shell', 'text', 'gone' or 'jobsIdle', not with 'scope' or 'locator'."); //$NON-NLS-1$
        }
        // ui_file_dialog answers the next dialog, wherever it opens, and
        // ui_message_box the next message box.
        if (UiToolNames.FILE_DIALOG.equals(tool) && (aStep.has(JournalExport.FIELD_SCOPE) || aStep.has(JournalExport.FIELD_LOCATOR))) {
            throw new IllegalArgumentException("A step of ui_file_dialog has no 'scope' and no 'locator': it answers the next dialog."); //$NON-NLS-1$
        }
        if (UiToolNames.MESSAGE_BOX.equals(tool) && (aStep.has(JournalExport.FIELD_SCOPE) || aStep.has(JournalExport.FIELD_LOCATOR))) {
            throw new IllegalArgumentException("A step of ui_message_box has no 'scope' and no 'locator': it answers the next message box."); //$NON-NLS-1$
        }

        String scopeText = string(aStep, JournalExport.FIELD_SCOPE);
        Scope scope = scopeText == null ? null : Scope.parse(scopeText);
        String locator = string(aStep, JournalExport.FIELD_LOCATOR);
        if (locator != null && scope == null) {
            throw new IllegalArgumentException("A step with 'locator' needs a 'scope'."); //$NON-NLS-1$
        }
        if (locator != null) {
            checkLocator(scope, locator);
        }
        if (CHECKS.contains(tool)) {
            checkShellTitles(aStep);
        }
        if (UiToolNames.RESIZE.equals(tool)) {
            checkResize(aStep, locator);
        }
        Location dropTarget = null;
        if (UiToolNames.DROP.equals(tool)) {
            dropTarget = dropTarget(aStep, locator);
        }

        List<String> item = item(aStep.get(JournalExport.FIELD_ITEM));
        String row = string(aStep, JournalExport.FIELD_ROW);
        if (item != null && row != null) {
            throw new IllegalArgumentException("Give 'item' or 'row', not both."); //$NON-NLS-1$
        }
        if ((item != null || row != null) && locator == null) {
            throw new IllegalArgumentException("'item' and 'row' need a 'locator'."); //$NON-NLS-1$
        }

        List<Mark> marks = UiToolNames.SCREENSHOT.equals(tool) ? marks(aStep.get(FIELD_MARK)) : Collections.<Mark> emptyList();

        JsonObject arguments = new JsonObject();
        for (Map.Entry<String, JsonElement> field : aStep.entrySet()) {
            String name = field.getKey();
            if (!UiScript.FIELD_TOOL.equals(name) && !JournalExport.FIELD_SCOPE.equals(name) && !JournalExport.FIELD_LOCATOR.equals(name)
                && !JournalExport.FIELD_ITEM.equals(name) && !JournalExport.FIELD_ROW.equals(name)
                && !(UiToolNames.SCREENSHOT.equals(tool) && FIELD_MARK.equals(name)) && !(dropTarget != null && FIELD_TARGET.equals(name))) {
                arguments.add(name, field.getValue());
            }
        }

        return new ReplayStep(aStep, tool, scope, locator, item, row, marks, dropTarget, arguments);
    }

    /**
     * Reads the target of a step of ui_drop: an object with the scope and the
     * locator of its widget, like a mark; the step needs a locator of its
     * source, too.
     */
    private static Location dropTarget(JsonObject aStep, String aLocator) {

        if (aLocator == null) {
            throw new IllegalArgumentException("A step of " + UiToolNames.DROP + " needs a 'scope' and a 'locator' of its source."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        JsonElement target = aStep.get(FIELD_TARGET);
        if (target == null || !target.isJsonObject()) {
            throw new IllegalArgumentException(DROP_TARGET + " must be an object with 'scope' and 'locator'."); //$NON-NLS-1$
        }

        return Location.of(target.getAsJsonObject(), DROP_TARGET);
    }

    /**
     * Checks a step of ui_resize: a locator of its sash and exactly one of
     * 'weights', 'position' and 'by'; weights, that are whole numbers of at
     * least 0 and together greater than 0.
     */
    private static void checkResize(JsonObject aStep, String aLocator) {

        if (aLocator == null) {
            throw new IllegalArgumentException("A step of " + UiToolNames.RESIZE + " needs a 'scope' and a 'locator' of its sash."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        int given = 0;
        for (String field : RESIZE_FIELDS) {
            JsonElement element = aStep.get(field);
            if (element != null && !element.isJsonNull()) {
                given++;
            }
        }
        if (given != 1) {
            throw new IllegalArgumentException("A step of " + UiToolNames.RESIZE + " gives exactly one of 'weights', 'position' and 'by'."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        SashWeights.parse(aStep);
    }

    /**
     * Reads the texts of a tree item.
     */
    private static List<String> item(JsonElement anItem) {

        if (anItem == null || anItem.isJsonNull()) {
            return null;
        }
        if (!anItem.isJsonArray()) {
            throw itemNoArray();
        }
        List<String> item = new ArrayList<>();
        for (JsonElement text : anItem.getAsJsonArray()) {
            if (!text.isJsonPrimitive() || !text.getAsJsonPrimitive().isString()) {
                throw itemNoArray();
            }
            item.add(text.getAsString());
        }

        return Collections.unmodifiableList(item);
    }

    /**
     * Reads the marks of an image.
     */
    private static List<Mark> marks(JsonElement aMarks) {

        if (aMarks == null || aMarks.isJsonNull()) {
            return Collections.emptyList();
        }
        if (!aMarks.isJsonArray()) {
            throw marksNoArray();
        }
        List<Mark> marks = new ArrayList<>();
        for (JsonElement mark : aMarks.getAsJsonArray()) {
            marks.add(Mark.of(mark));
        }

        return Collections.unmodifiableList(marks);
    }

    public String getTool() {
        return tool;
    }

    /**
     * Returns whether the step waits with a timeout of its own instead of
     * waiting for a target.
     *
     * @return <code>true</code> for ui_wait
     */
    public boolean isWait() {
        return UiToolNames.WAIT.equals(tool);
    }

    /**
     * Limits the timeout of a step of ui_wait to the time, that is left of all
     * scripts.
     *
     * @param aSeconds - the most seconds, that the step may wait
     * @return the step with 'timeoutSeconds' set to the limit, if its timeout,
     *         or the default of ui_wait, is longer; else this step, also for a
     *         wrong timeout, which ui_wait reports
     */
    public ReplayStep limitTimeout(int aSeconds) {

        if (!isWait()) {
            return this;
        }
        int timeout;
        try {
            timeout = WaitCondition.timeoutSeconds(arguments);
        } catch (IllegalArgumentException e) {
            return this;
        }
        if (timeout <= aSeconds) {
            return this;
        }

        JsonObject limited = copy(arguments);
        limited.addProperty(FIELD_TIMEOUT_SECONDS, Integer.valueOf(aSeconds));

        return new ReplayStep(step, tool, scope, locator, item, row, marks, dropTarget, limited);
    }

    /**
     * Returns whether the step is one of ui_screenshot, which ui_replay runs
     * only on request ('screenshots'); an image for the documentation it writes
     * only with 'file' ({@link #isImage()}).
     *
     * @return <code>true</code> for ui_screenshot
     */
    public boolean isScreenshot() {
        return UiToolNames.SCREENSHOT.equals(tool);
    }

    /**
     * Resolves the paths, that are relative to the script, against the folder
     * of the script: the image of a step of ui_screenshot, and 'path' and
     * 'paths' of a step of ui_file_dialog.
     *
     * @param aFolder - folder of the script, or <code>null</code>
     * @return the step with absolute paths, or this step
     */
    public ReplayStep resolveFile(File aFolder) {

        if (aFolder == null) {
            return this;
        }

        JsonObject resolved = copy(arguments);
        boolean changed;
        if (isScreenshot()) {
            changed = resolve(resolved, FIELD_FILE, aFolder);
        } else if (UiToolNames.FILE_DIALOG.equals(tool)) {
            changed = resolve(resolved, FIELD_PATH, aFolder);
            JsonElement paths = resolved.get(FIELD_PATHS);
            if (paths != null && paths.isJsonArray()) {
                JsonArray absolute = new JsonArray();
                for (JsonElement path : paths.getAsJsonArray()) {
                    JsonElement resolvedPath = resolve(path, aFolder);
                    changed |= resolvedPath != path;
                    absolute.add(resolvedPath);
                }
                resolved.add(FIELD_PATHS, absolute);
            }
        } else {
            changed = false;
        }

        return changed ? new ReplayStep(step, tool, scope, locator, item, row, marks, dropTarget, resolved) : this;
    }

    /**
     * Resolves a path of the arguments, that is relative to the script.
     *
     * @return <code>true</code>, if the path was relative
     */
    private static boolean resolve(JsonObject anArguments, String aName, File aFolder) {
        JsonElement path = anArguments.get(aName);
        if (path == null) {
            return false;
        }
        JsonElement resolved = resolve(path, aFolder);
        anArguments.add(aName, resolved);
        return resolved != path;
    }

    /**
     * Resolves a path, that is relative to the script.
     *
     * @return the absolute path, or the element, if it is no string or absolute
     */
    private static JsonElement resolve(JsonElement aPath, File aFolder) {
        if (!aPath.isJsonPrimitive() || !((JsonPrimitive)aPath).isString() || new File(aPath.getAsString()).isAbsolute()) {
            return aPath;
        }
        return new JsonPrimitive(new File(aFolder, aPath.getAsString()).getPath());
    }

    /**
     * Returns whether the step writes an image for the documentation: a step of
     * ui_screenshot with 'file', like an image of {@link UiScript#hasImages()}.
     *
     * @return <code>true</code> for a step of ui_screenshot with 'file'
     */
    public boolean isImage() {
        return getImageFile() != null;
    }

    /**
     * Lets a step, that writes an image for the documentation, compare it with
     * its file instead of writing it ('screenshots': 'check').
     *
     * @return the step, that checks its image, or this step, if it writes no
     *         image
     */
    public ReplayStep checkingImage() {

        if (!isImage()) {
            return this;
        }

        JsonObject checking = copy(arguments);
        checking.addProperty(ARGUMENT_CHECK_IMAGE, Boolean.TRUE);

        return new ReplayStep(step, tool, scope, locator, item, row, marks, dropTarget, checking);
    }

    /**
     * Returns the file of the image of a step of ui_screenshot.
     *
     * @return the path, as the step names it or as it was resolved, or
     *         <code>null</code>
     */
    public String getImageFile() {
        JsonElement file = arguments.get(FIELD_FILE);
        return isScreenshot() && file != null && file.isJsonPrimitive() ? file.getAsString() : null;
    }

    /**
     * Returns the scope of the target or of the shell, in which the step runs.
     *
     * @return scope or <code>null</code>
     */
    public Scope getScope() {
        return scope;
    }

    public String getLocator() {
        return locator;
    }

    /**
     * Returns the texts of the tree item, that the step acts on, from the root.
     *
     * @return texts or <code>null</code>
     */
    public List<String> getItem() {
        return item;
    }

    /**
     * Returns the text of the first column of the row, that the step acts on.
     *
     * @return text or <code>null</code>
     */
    public String getRow() {
        return row;
    }

    /**
     * Returns whether the step acts on a target, which must be enabled, like
     * SWTBot waits for it; a check does not wait for it, so that it can check
     * 'disabled'.
     *
     * @return <code>true</code> for an action with a locator
     */
    public boolean isActing() {
        return ACTIONS.contains(tool) && locator != null;
    }

    /**
     * Returns the marks of an image, around whose widgets ui_screenshot draws
     * frames.
     *
     * @return marks, empty for a step without
     */
    public List<Mark> getMarks() {
        return marks;
    }

    /**
     * Returns the target of a step of ui_drop, on which its source is dropped;
     * ui_replay finds it like the target of a step.
     *
     * @return the target, or <code>null</code> for a step of another tool
     */
    public Location getDropTarget() {
        return dropTarget;
    }

    /**
     * Returns the arguments of the tool for this step.
     *
     * @param aRef - reference of the target, or <code>null</code>
     * @return arguments: those of the step, 'ref', for an action 'snapshot':
     *         false, and 'replay': true
     */
    public JsonObject toArguments(String aRef) {
        return toArguments(aRef, null);
    }

    /**
     * Returns the arguments of the tool for this step, with the references of
     * the widgets of its marks.
     *
     * @param aRef - reference of the target, or <code>null</code>
     * @param aMarkRefs - references of the widgets of the marks, in their
     *        order, or <code>null</code> without marks
     * @return arguments: those of the step, 'ref', 'mark', for an action
     *         'snapshot': false, and 'replay': true
     */
    public JsonObject toArguments(String aRef, List<String> aMarkRefs) {
        return toArguments(aRef, aMarkRefs, null);
    }

    /**
     * Returns the arguments of the tool for this step, with the references of
     * the widgets of its marks and of the target of a drop.
     *
     * @param aRef - reference of the target, for ui_drop of the source, or
     *        <code>null</code>
     * @param aMarkRefs - references of the widgets of the marks, in their
     *        order, or <code>null</code> without marks
     * @param aDropTargetRef - reference of the target of a drop, or
     *        <code>null</code>
     * @return arguments: those of the step, 'ref', 'mark', 'target', for an
     *         action 'snapshot': false, and 'replay': true
     */
    public JsonObject toArguments(String aRef, List<String> aMarkRefs, String aDropTargetRef) {

        JsonObject toolArguments = copy(arguments);
        if (aRef != null) {
            toolArguments.addProperty(FIELD_REF, aRef);
        }
        if (aDropTargetRef != null) {
            toolArguments.addProperty(FIELD_TARGET, aDropTargetRef);
        }
        if (aMarkRefs != null) {
            JsonArray marked = new JsonArray();
            for (int i = 0; i < aMarkRefs.size(); i++) {
                JsonObject mark = new JsonObject();
                mark.addProperty(FIELD_REF, aMarkRefs.get(i));
                if (marks.get(i).getArea() != null) {
                    mark.addProperty(FIELD_AREA, marks.get(i).getArea());
                }
                marks.get(i).getStyle().addTo(mark);
                marked.add(mark);
            }
            toolArguments.add(FIELD_MARK, marked);
        }
        if (ACTIONS.contains(tool)) {
            toolArguments.addProperty(FIELD_SNAPSHOT, Boolean.FALSE);
        }
        if (isScreenshot()) {
            toolArguments.addProperty(FIELD_RETURN_IMAGE, Boolean.FALSE);
        }
        toolArguments.addProperty(ARGUMENT_REPLAY, Boolean.TRUE);

        return toolArguments;
    }

    /**
     * Describes the step for a result: as in the script.
     *
     * @return JSON in one line
     */
    public String describe() {
        return new GsonBuilder().disableHtmlEscaping().create().toJson(step);
    }

    /**
     * Checks a locator before the run, so that a script with a locator, that is
     * none, runs no step: without entries both methods only read it.
     */
    private static void checkLocator(Scope aScope, String aLocator) {
        if (aScope.getKind() == Scope.Kind.VIEW_TOOLBAR) {
            LocatorBuilder.resolvePartToolBar(Collections.<ScopeEntry> emptyList(), aLocator);
        } else {
            LocatorBuilder.resolve(Collections.<ScopeEntry> emptyList(), aLocator);
        }
    }

    /**
     * Returns whether a value names a reference of a snapshot, e.g. 'w12',
     * which a script cannot use, because it is valid in one session only. The
     * tools take a reference with blanks around it, too. ui_journal leaves out
     * a step with such a value, ui_replay rejects it.
     *
     * @param aValue - the value, e.g. of 'gone', or <code>null</code>
     * @return <code>true</code> for a reference
     */
    public static boolean isReference(String aValue) {
        return aValue != null && aValue.trim().matches(REFERENCE);
    }

    /**
     * Rejects a reference in the arguments of a check, that name a shell: a
     * reference is valid in one session only, so a script names a shell by its
     * title.
     */
    private static void checkShellTitles(JsonObject aStep) {
        for (String field : SHELL_FIELDS) {
            String value = string(aStep, field);
            if (isReference(value)) {
                throw new IllegalArgumentException("'" + field + "' names the reference " + value.trim() //$NON-NLS-1$ //$NON-NLS-2$
                    + ", which a script cannot use: name the shell by its title."); //$NON-NLS-1$
            }
        }
    }

    private static JsonObject copy(JsonObject anArguments) {
        JsonObject copy = new JsonObject();
        for (Map.Entry<String, JsonElement> argument : anArguments.entrySet()) {
            copy.add(argument.getKey(), argument.getValue());
        }
        return copy;
    }

    private static IllegalArgumentException marksNoArray() {
        return new IllegalArgumentException("Field '" + FIELD_MARK + "' must be an array of objects."); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static IllegalArgumentException itemNoArray() {
        return new IllegalArgumentException("Field '" + JournalExport.FIELD_ITEM + "' must be an array of strings."); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String string(JsonObject anObject, String aName) {
        JsonElement value = anObject.get(aName);
        return value == null || !value.isJsonPrimitive() ? null : value.getAsString();
    }

    /**
     * A widget, that a step names besides its target, by its scope and locator,
     * a tree item or a row like a step: the target of a drop of ui_drop, and
     * the base of a mark of an image.
     */
    public static class Location {

        private final Scope scope;
        private final String locator;
        private final List<String> item;
        private final String row;

        Location(Location aLocation) {
            this(aLocation.scope, aLocation.locator, aLocation.item, aLocation.row);
        }

        private Location(Scope aScope, String aLocator, List<String> anItem, String aRow) {
            scope = aScope;
            locator = aLocator;
            item = anItem;
            row = aRow;
        }

        /**
         * Reads the location of a widget.
         *
         * @param anObject - the object with 'scope', 'locator' and 'item' or
         *        'row'
         * @param aSubject - the subject of the errors, e.g. 'A mark'
         * @return the location
         * @throws IllegalArgumentException if it is no location, that ui_replay
         *         can find
         */
        static Location of(JsonObject anObject, String aSubject) {

            if (anObject.has(FIELD_REF)) {
                throw new IllegalArgumentException(aSubject + " names its widget with 'scope' and 'locator', not with 'ref'."); //$NON-NLS-1$
            }
            String scopeText = string(anObject, JournalExport.FIELD_SCOPE);
            String locator = string(anObject, JournalExport.FIELD_LOCATOR);
            if (scopeText == null || locator == null) {
                throw new IllegalArgumentException(aSubject + " needs 'scope' and 'locator'."); //$NON-NLS-1$
            }
            Scope scope = Scope.parse(scopeText);
            checkLocator(scope, locator);

            List<String> item = item(anObject.get(JournalExport.FIELD_ITEM));
            String row = string(anObject, JournalExport.FIELD_ROW);
            if (item != null && row != null) {
                throw new IllegalArgumentException("Give 'item' or 'row', not both."); //$NON-NLS-1$
            }

            return new Location(scope, locator, item, row);
        }

        public Scope getScope() {
            return scope;
        }

        public String getLocator() {
            return locator;
        }

        /**
         * Returns the texts of the tree item from the root.
         *
         * @return texts or <code>null</code>
         */
        public List<String> getItem() {
            return item;
        }

        /**
         * Returns the text of the first column of the row.
         *
         * @return text or <code>null</code>
         */
        public String getRow() {
            return row;
        }
    }

    /**
     * A mark of an image: the widget, around which ui_screenshot draws a frame,
     * by its scope and locator, a tree item or a row like a step, the area,
     * that the frame encloses, and its style.
     */
    public static final class Mark extends Location {

        private final String area;
        private final MarkStyle style;

        private Mark(Location aLocation, String anArea, MarkStyle aStyle) {
            super(aLocation);
            area = anArea;
            style = aStyle;
        }

        /**
         * Reads a mark of a step.
         *
         * @throws IllegalArgumentException if it is no mark, that ui_replay can
         *         find
         */
        static Mark of(JsonElement aMark) {

            if (!aMark.isJsonObject()) {
                throw marksNoArray();
            }
            JsonObject mark = aMark.getAsJsonObject();
            Location location = Location.of(mark, "A mark"); //$NON-NLS-1$
            MarkArea.Area.fromJson(mark.get(FIELD_AREA));
            String area = string(mark, FIELD_AREA);
            MarkStyle style = MarkStyle.fromJson(mark);

            return new Mark(location, area, style);
        }

        /**
         * Returns the area, that the frame encloses.
         *
         * @return 'text', 'control' or <code>null</code> for the default of the
         *         widget
         */
        public String getArea() {
            return area;
        }

        /**
         * Returns the style of the frame, as the step names it: ui_screenshot
         * takes the default of the code for a missing value.
         *
         * @return style, its values <code>null</code>, where the step names
         *         none
         */
        public MarkStyle getStyle() {
            return style;
        }
    }
}
