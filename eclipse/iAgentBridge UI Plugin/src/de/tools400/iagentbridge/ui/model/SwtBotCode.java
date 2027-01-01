/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Turns the entries of the journal into code of SWTBot 3.1.0 for ui_journal
 * with the format 'swtbot': the body of a test method, after the imports and
 * the helper methods, that it needs. The code has the steps of a script: only
 * the actions, that ended without an error. A step is <code>bot.</code> + scope
 * + <code>.</code> + locator + the call of SWTBot for the tool, e.g.
 * <code>bot.shell("Preferences").bot().button("Apply").click();</code>; the
 * scope of the window of the workbench is the helper <code>workbench()</code>.
 * The code uses no keyboard and never activates a shell: a field gets setText()
 * and the helper typed(), ESC closes the shell, ENTER clicks its default
 * button. SWTBot has no sash: the helpers setWeights() and weights() find it by
 * its index like the locator sash(). What SWTBot cannot do, e.g. the LPEX
 * editor or keys to a widget, becomes a comment with the step. Pure text
 * without SWT types, so that it is tested outside of RDi.
 */
public final class SwtBotCode {

    private static final String BOT = "bot."; //$NON-NLS-1$
    private static final String NOT_IN_SWTBOT = "// not in SWTBot: "; //$NON-NLS-1$
    private static final String NOT = "not "; //$NON-NLS-1$
    private static final String HEADER = "// SWTBot 3.1.0 code: "; //$NON-NLS-1$
    private static final String IMPORTS = "// Imports of the test class:"; //$NON-NLS-1$
    private static final String HELPERS = "// Helper methods of the test class:"; //$NON-NLS-1$
    private static final String BODY = "// Body of the test method - JUnit runner, not SWTBotJunit4ClassRunner or SWTBotTestCase; it takes the focus:"; //$NON-NLS-1$
    private static final String FIRST_LINE = "SWTWorkbenchBot bot = new SWTWorkbenchBot();"; //$NON-NLS-1$
    private static final String MENU_NOTE = "SWTBot compares the texts of menu items exactly, without '&' and shortcut, but with '...' at the end, " //$NON-NLS-1$
        + "which ui_menu ignores: check the texts of the menus."; //$NON-NLS-1$

    /**
     * Time, that a check of ui_expect for a shell waits: as long as the JUnit
     * runner of the scripts waits for a target
     */
    private static final long EXPECT_MILLIS = 10000;

    private static final String IMPORT_WORKBENCH_BOT = "org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot"; //$NON-NLS-1$
    private static final String IMPORT_CONDITIONS = "org.eclipse.swtbot.swt.finder.waits.Conditions"; //$NON-NLS-1$
    private static final String IMPORT_ASSERT = "org.junit.Assert."; //$NON-NLS-1$
    private static final String WIDGET_OF_TYPE = "org.eclipse.swtbot.swt.finder.matchers.WidgetMatcherFactory.widgetOfType"; //$NON-NLS-1$

    private static final String KIND_ITEM = "item"; //$NON-NLS-1$
    private static final String KIND_ROW = "row"; //$NON-NLS-1$

    private static final String WITH_ID = "withId"; //$NON-NLS-1$
    private static final String WITH_LABEL = "WithLabel"; //$NON-NLS-1$
    private static final String WITH_TOOLTIP = "WithTooltip"; //$NON-NLS-1$
    private static final String TOOLBAR = "toolbar"; //$NON-NLS-1$
    private static final String VIEW_TOOLBAR_PUSH_BUTTON = "toolbarPushButton"; //$NON-NLS-1$

    /** The families, whose widget has a click() in SWTBot */
    private static final Set<String> CLICK_FAMILIES = new HashSet<>(
        Arrays.asList(LocatorBuilder.BUTTON, LocatorBuilder.CHECK_BOX, LocatorBuilder.RADIO, LocatorBuilder.TOGGLE_BUTTON, LocatorBuilder.LINK));

    /** The families, whose text the snapshot shows without mnemonic */
    private static final Set<String> MNEMONIC_FAMILIES = new HashSet<>(
        Arrays.asList(LocatorBuilder.BUTTON, LocatorBuilder.CHECK_BOX, LocatorBuilder.RADIO, LocatorBuilder.TOGGLE_BUTTON, LocatorBuilder.CTAB_ITEM,
            LocatorBuilder.TAB_ITEM, LocatorBuilder.LABEL, LocatorBuilder.CLABEL));

    /** The families of the fields, whose value is their text */
    private static final Set<String> TEXT_FIELDS = new HashSet<>(
        Arrays.asList(LocatorBuilder.TEXT, LocatorBuilder.STYLED_TEXT, LocatorBuilder.COMBO_BOX, LocatorBuilder.CCOMBO_BOX));

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final Set<String> imports = new TreeSet<>();
    private final Set<String> staticImports = new TreeSet<>();
    private final Set<Helper> helpers = EnumSet.noneOf(Helper.class);
    private final List<String> body = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private boolean menus;
    private int comments;

    private SwtBotCode() {
        imports.add(IMPORT_WORKBENCH_BOT);
        body.add(FIRST_LINE);
    }

    /**
     * Turns entries of the journal into SWTBot code.
     *
     * @param anEntries - the entries
     * @param aDescription - what the code does, or <code>null</code>
     * @return the code and the notes about the entries, that were left out, are
     *         pending or became a comment
     */
    public static Code of(List<JournalEntry> anEntries, String aDescription) {

        JournalExport.Steps steps = JournalExport.steps(anEntries, null);
        SwtBotCode code = new SwtBotCode();
        code.notes.addAll(steps.getNotes());
        for (int i = 0; i < steps.getSteps().size(); i++) {
            code.add(steps.getEntries().get(i), steps.getSteps().get(i));
        }
        if (code.menus) {
            code.notes.add(MENU_NOTE);
        }

        return new Code(aDescription, code, steps.getSteps().size());
    }

    /**
     * Adds the code of a step: a comment with its number and tool, then its
     * statements.
     */
    private void add(JournalEntry anEntry, JsonObject aStep) {

        body.add("// #" + anEntry.getNumber() + " " + anEntry.getTool()); //$NON-NLS-1$ //$NON-NLS-2$
        int commentsBefore = comments;
        String tool = anEntry.getTool();
        try {
            // Checked first: ui_command and ui_key branch off below by tool.
            if (anEntry.hasOpenedNativeMenu()) {
                comment("a step, that opens a native menu - SWTBot cannot operate it", aStep); //$NON-NLS-1$
            } else if (JournalTarget.TYPE_NATIVE_MENU.equals(anEntry.getTargetType())) {
                comment("a native menu - SWTBot cannot operate it", aStep); //$NON-NLS-1$
            } else if (UiToolNames.COMMAND.equals(tool)) {
                command(aStep);
            } else if (UiToolNames.WAIT.equals(tool)) {
                waitFor(aStep);
            } else if (UiToolNames.LPEX.equals(tool)) {
                comment("the LPEX editor", aStep); //$NON-NLS-1$
            } else if (UiToolNames.SCREENSHOT.equals(tool)) {
                comment("an image for the documentation", aStep); //$NON-NLS-1$
            } else if (UiToolNames.FILE_DIALOG.equals(tool)) {
                comment("the answer of a native file or directory dialog - SWTBot cannot answer it", aStep); //$NON-NLS-1$
            } else if (UiToolNames.MESSAGE_BOX.equals(tool)) {
                comment("the answer of a native message box - SWTBot cannot answer it", aStep); //$NON-NLS-1$
            } else if (UiToolNames.DROP.equals(tool)) {
                // SWTBot's dragAndDrop() would do nothing on a control without
                // DropTarget, e.g. a label of a composite, that takes drops.
                comment("a drag and drop - SWTBot's dragAndDrop() drops only on a widget with its own DropTarget, with fixed operations", aStep); //$NON-NLS-1$
            } else if (!aStep.has(JournalExport.FIELD_LOCATOR)) {
                addWithoutTarget(tool, aStep);
            } else {
                addWithTarget(tool, target(anEntry, aStep), aStep);
            }
        } catch (IllegalArgumentException e) {
            comment(e.getMessage(), aStep);
        }

        if (comments > commentsBefore) {
            notes.add("#" + anEntry.getNumber() + " " + tool + ": not in SWTBot - the code has a comment instead."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
    }

    /**
     * Adds a step, that has no widget: the menu bar, ESC, ENTER and the checks
     * of a shell.
     */
    private void addWithoutTarget(String aTool, JsonObject aStep) {
        if (UiToolNames.MENU.equals(aTool)) {
            menuBar(aStep);
        } else if (UiToolNames.KEY.equals(aTool)) {
            key(aStep);
        } else if (UiToolNames.EXPECT.equals(aTool)) {
            expectShell(aStep);
        } else {
            comment("a step without target", aStep); //$NON-NLS-1$
        }
    }

    /**
     * Adds a step, that acts on or checks a widget, a tree item or a row.
     */
    private void addWithTarget(String aTool, Target aTarget, JsonObject aStep) {

        boolean viewMenu = LocatorBuilder.VIEW_MENU.equals(aTarget.family);
        if (aTarget.problem != null) {
            comment(aTarget.problem, aStep);
        } else if (viewMenu && !UiToolNames.MENU.equals(aTool)) {
            comment("the tool item of a view menu - SWTBot's viewMenu() returns the menu", aStep); //$NON-NLS-1$
        } else if (UiToolNames.CLICK.equals(aTool)) {
            click(aTarget, aStep);
        } else if (UiToolNames.TYPE.equals(aTool)) {
            type(aTarget, aStep);
        } else if (UiToolNames.SELECT.equals(aTool)) {
            select(aTarget, aStep);
        } else if (UiToolNames.CHECK.equals(aTool)) {
            check(aTarget, aStep);
        } else if (UiToolNames.RESIZE.equals(aTool)) {
            resize(aTarget, aStep);
        } else if (UiToolNames.MENU.equals(aTool)) {
            // viewMenu() of the view is the menu itself.
            statement(aTarget.code + (viewMenu ? "" : ".contextMenu()") + ".menu(" + literals(ItemPath.parse(string(aStep, "path"))) + ").click();"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
            menus = true;
        } else if (UiToolNames.KEY.equals(aTool)) {
            comment("keys to a widget - the code sends no keys", aStep); //$NON-NLS-1$
        } else if (UiToolNames.EXPECT.equals(aTool)) {
            expect(aTarget, aStep);
        } else {
            comment("a step with target", aStep); //$NON-NLS-1$
        }
    }

    /**
     * Adds the weights of ui_resize: the helper setWeights() with the scope and
     * the index of the sash, because SWTBot has no sash.
     */
    private void resize(Target aTarget, JsonObject aStep) {
        int[] weights = LocatorBuilder.SASH.equals(aTarget.family) ? SashWeights.parse(aStep) : null;
        if (weights == null) {
            comment("no weights for " + aTarget.locator, aStep); //$NON-NLS-1$
            return;
        }
        statement(Helper.SET_WEIGHTS, "setWeights(" + aTarget.code + ", " + numbers(weights) + ");"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static String numbers(int[] aNumbers) {
        List<String> numbers = new ArrayList<>();
        for (int number : aNumbers) {
            numbers.add(String.valueOf(number));
        }
        return join(numbers);
    }

    private void click(Target aTarget, JsonObject aStep) {
        if (aTarget.kind != null) {
            statement(aTarget.code + (bool(aStep, "double", false) ? ".doubleClick();" : ".select();")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        } else if (CLICK_FAMILIES.contains(aTarget.family) || aTarget.family.startsWith(TOOLBAR)) {
            statement(aTarget.code + ".click();"); //$NON-NLS-1$
        } else if (LocatorBuilder.CTAB_ITEM.equals(aTarget.family) || LocatorBuilder.TAB_ITEM.equals(aTarget.family)) {
            statement(aTarget.code + ".activate();"); //$NON-NLS-1$
        } else {
            comment("no click for " + aTarget.locator, aStep); //$NON-NLS-1$
        }
    }

    private void type(Target aTarget, JsonObject aStep) {

        String text = string(aStep, "text"); //$NON-NLS-1$
        if (text == null || aTarget.kind != null) {
            comment("no typing into " + aTarget.locator, aStep); //$NON-NLS-1$
            return;
        }
        if (!bool(aStep, "clear", true)) { //$NON-NLS-1$
            comment("no insert at the cursor", aStep); //$NON-NLS-1$
            return;
        }

        if (TEXT_FIELDS.contains(aTarget.family)) {
            statement(aTarget.code + ".setText(" + LocatorBuilder.literal(text) + ");"); //$NON-NLS-1$ //$NON-NLS-2$
        } else if (LocatorBuilder.SPINNER.equals(aTarget.family) && text.trim().matches("-?[0-9]{1,9}")) { //$NON-NLS-1$
            statement(aTarget.code + ".setSelection(" + Integer.parseInt(text.trim()) + ");"); //$NON-NLS-1$ //$NON-NLS-2$
        } else {
            comment("no typing into " + aTarget.locator, aStep); //$NON-NLS-1$
            return;
        }
        statement(Helper.TYPED, "typed(" + aTarget.code + ", " + LocatorBuilder.literal(text) + ");"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        if (bool(aStep, "submit", false)) { //$NON-NLS-1$
            statement(Helper.SUBMIT, "submit(" + aTarget.code + ");"); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    private void select(Target aTarget, JsonObject aStep) {

        List<String> values = strings(aStep.get("values")); //$NON-NLS-1$
        if (values.isEmpty() || aTarget.kind != null) {
            comment("no selection in " + aTarget.locator, aStep); //$NON-NLS-1$
        } else if (LocatorBuilder.COMBO_BOX.equals(aTarget.family) || LocatorBuilder.CCOMBO_BOX.equals(aTarget.family)) {
            if (values.size() == 1) {
                statement(aTarget.code + ".setSelection(" + LocatorBuilder.literal(values.get(0)) + ");"); //$NON-NLS-1$ //$NON-NLS-2$
            } else {
                comment("several entries of a combo", aStep); //$NON-NLS-1$
            }
        } else if (LocatorBuilder.LIST.equals(aTarget.family) || LocatorBuilder.TABLE.equals(aTarget.family)) {
            statement(aTarget.code + ".select(" + literals(values) + ");"); //$NON-NLS-1$ //$NON-NLS-2$
        } else if (LocatorBuilder.TREE.equals(aTarget.family)) {
            List<String> items = new ArrayList<>();
            for (String value : values) {
                items.add(treeItem(aTarget.code, ItemPath.parse(value)));
            }
            if (items.size() == 1) {
                statement(items.get(0) + ".select();"); //$NON-NLS-1$
            } else {
                statement(aTarget.code + ".select(" + join(items) + ");"); //$NON-NLS-1$ //$NON-NLS-2$
            }
        } else {
            comment("no selection in " + aTarget.locator, aStep); //$NON-NLS-1$
        }
    }

    private void check(Target aTarget, JsonObject aStep) {

        boolean checked = bool(aStep, "checked", true); //$NON-NLS-1$
        if (aTarget.kind != null) {
            statement(aTarget.code + (checked ? ".check();" : ".uncheck();")); //$NON-NLS-1$ //$NON-NLS-2$
        } else if (LocatorBuilder.CHECK_BOX.equals(aTarget.family)) {
            statement(aTarget.code + (checked ? ".select();" : ".deselect();")); //$NON-NLS-1$ //$NON-NLS-2$
        } else if (LocatorBuilder.TOGGLE_BUTTON.equals(aTarget.family)) {
            statement(aTarget.code + (checked ? ".press();" : ".unpress();")); //$NON-NLS-1$ //$NON-NLS-2$
        } else if (LocatorBuilder.RADIO.equals(aTarget.family) && checked) {
            statement(aTarget.code + ".click();"); //$NON-NLS-1$
        } else {
            comment("no " + (checked ? "check" : "uncheck") + " for " + aTarget.locator, aStep); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }
    }

    /**
     * Adds an item of the menu bar of a shell or of the window of the
     * workbench.
     */
    private void menuBar(JsonObject aStep) {

        String shell = shell(scope(aStep));
        if (shell == null) {
            comment("a menu bar outside of a shell", aStep); //$NON-NLS-1$
            return;
        }

        statement(shell + ".menu().menu(" + literals(ItemPath.parse(string(aStep, "path"))) + ").click();"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        menus = true;
    }

    /**
     * Adds ESC, that closes the shell, or ENTER, that clicks its default
     * button, without keys.
     */
    private void key(JsonObject aStep) {

        String keys = string(aStep, "keys"); //$NON-NLS-1$
        keys = keys == null ? "" : keys.trim(); //$NON-NLS-1$
        boolean esc = "ESC".equalsIgnoreCase(keys); //$NON-NLS-1$
        if (!esc && !"ENTER".equalsIgnoreCase(keys)) { //$NON-NLS-1$
            comment("keys - the code sends no keys", aStep); //$NON-NLS-1$
            return;
        }
        Scope scope = scope(aStep);
        if (scope == null || scope.getKind() != Scope.Kind.SHELL) {
            comment(keys.toUpperCase() + " outside of a dialog", aStep); //$NON-NLS-1$
            return;
        }

        if (esc) {
            statement(shell(scope) + ".close();"); //$NON-NLS-1$
        } else {
            statement(Helper.DEFAULT_BUTTON, "defaultButton(" + shell(scope) + ").click();"); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    private void command(JsonObject aStep) {

        String id = string(aStep, "id"); //$NON-NLS-1$
        if (id == null) {
            comment("a command without ID", aStep); //$NON-NLS-1$
            return;
        }

        StringBuilder call = new StringBuilder("command(").append(LocatorBuilder.literal(id)); //$NON-NLS-1$
        JsonElement parameters = aStep.get("parameters"); //$NON-NLS-1$
        if (parameters != null && parameters.isJsonObject()) {
            for (Map.Entry<String, JsonElement> parameter : parameters.getAsJsonObject().entrySet()) {
                if (!parameter.getValue().isJsonPrimitive()) {
                    comment("a parameter, that is no string", aStep); //$NON-NLS-1$
                    return;
                }
                call.append(", ").append(LocatorBuilder.literal(parameter.getKey())); //$NON-NLS-1$
                call.append(", ").append(LocatorBuilder.literal(parameter.getValue().getAsString())); //$NON-NLS-1$
            }
        }

        statement(Helper.COMMAND, call.append(");").toString()); //$NON-NLS-1$
    }

    /**
     * Adds the wait of ui_wait with its timeout.
     */
    private void waitFor(JsonObject aStep) {

        WaitCondition condition = WaitCondition.parse(aStep);
        long millis = condition.getTimeoutSeconds() * 1000L;
        String value = condition.getValue() == null ? null : LocatorBuilder.literal(condition.getValue());
        switch (condition.getKind()) {
        case SHELL:
            waitForShell(value, true, millis);
            break;
        case GONE:
            waitForShell(value, false, millis);
            break;
        case TEXT:
            statement(Helper.WAIT_FOR_TEXT, "waitForText(" + value + ", " + millis + ");"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            break;
        default:
            statement(Helper.WAIT_FOR_JOBS, "waitForJobs(" + millis + ");"); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Adds the checks of ui_expect, that a shell is open or gone: the code
     * waits for it as long as the JUnit runner of the scripts waits for a
     * target.
     */
    private void expectShell(JsonObject aStep) {

        String shell = string(aStep, "shell"); //$NON-NLS-1$
        String gone = string(aStep, "gone"); //$NON-NLS-1$
        // The title without blanks around it, like ui_expect and ui_replay.
        if (shell != null) {
            waitForShell(LocatorBuilder.literal(shell.trim()), true, EXPECT_MILLIS);
        } else if (gone != null) {
            waitForShell(LocatorBuilder.literal(gone.trim()), false, EXPECT_MILLIS);
        } else {
            comment("a check without target", aStep); //$NON-NLS-1$
        }
    }

    /**
     * Adds a wait for a visible shell with a title, that is open or gone.
     *
     * @param aTitle - the title as Java literal
     * @param anOpen - <code>true</code> for an open shell, <code>false</code>
     *        for a gone one
     * @param aMillis - time to wait
     */
    private void waitForShell(String aTitle, boolean anOpen, long aMillis) {
        statement(Helper.WAIT_FOR_SHELL, "waitForShell(" + aTitle + ", " + anOpen + ", " + aMillis + ");"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * Adds the checks of ui_expect for a widget, a tree item or a row: one
     * assertion for the text, the value and each state.
     */
    private void expect(Target aTarget, JsonObject aStep) {

        if (LocatorBuilder.SASH.equals(aTarget.family)) {
            expectWeights(aTarget, aStep);
            return;
        }
        if (aStep.has(SashWeights.ARGUMENT_WEIGHTS)) {
            comment("no weights of " + aTarget.locator, aStep); //$NON-NLS-1$
        }

        boolean contains = bool(aStep, "contains", false); //$NON-NLS-1$
        String text = string(aStep, "text"); //$NON-NLS-1$
        if (text != null) {
            String actual = textOf(aTarget);
            if (actual == null) {
                comment("no text of " + aTarget.locator, aStep); //$NON-NLS-1$
            } else {
                compare(actual, text, contains);
            }
        }

        String value = string(aStep, "value"); //$NON-NLS-1$
        if (value != null) {
            String actual = valueOf(aTarget);
            if (actual == null) {
                comment("no value of " + aTarget.locator, aStep); //$NON-NLS-1$
            } else {
                compare(actual, value, contains);
            }
        }

        for (String state : strings(aStep.get("state"))) { //$NON-NLS-1$
            String state2 = state.trim();
            boolean negated = state2.startsWith(NOT);
            String word = negated ? state2.substring(NOT.length()).trim() : state2;
            String condition = stateOf(aTarget, word);
            if (condition == null) {
                comment("state '" + state2 + "'", aStep); //$NON-NLS-1$ //$NON-NLS-2$
                continue;
            }
            boolean inverted = condition.startsWith("!"); //$NON-NLS-1$
            String call = inverted ? condition.substring(1) : condition;
            assertion(negated == inverted ? "assertTrue" : "assertFalse", call); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Adds the check of ui_expect for a sash: its weights with the helper
     * weights(); a sash has no text, value or state in SWTBot.
     */
    private void expectWeights(Target aTarget, JsonObject aStep) {

        int[] weights = SashWeights.parse(aStep);
        if (weights == null || aStep.has("text") || aStep.has("value") || aStep.has("state")) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            comment("only the weights of a sash", aStep); //$NON-NLS-1$
            return;
        }
        helpers.add(Helper.WEIGHTS);
        assertion("assertArrayEquals", "new int[] { " + numbers(weights) + " }, weights(" + aTarget.code + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * Returns the code of the text of a target, as the snapshot shows it:
     * without mnemonic for buttons and tabs.
     */
    private String textOf(Target aTarget) {
        if (aTarget.kind != null || LocatorBuilder.LINK.equals(aTarget.family)) {
            return aTarget.code + ".getText()"; //$NON-NLS-1$
        } else if (MNEMONIC_FAMILIES.contains(aTarget.family) || aTarget.family.startsWith(TOOLBAR)) {
            helpers.add(Helper.WITHOUT_MNEMONIC);
            return "withoutMnemonic(" + aTarget.code + ".getText())"; //$NON-NLS-1$ //$NON-NLS-2$
        }
        return null;
    }

    /**
     * Returns the code of the value of a field, as the snapshot shows it.
     */
    private static String valueOf(Target aTarget) {
        if (aTarget.kind != null) {
            return null;
        } else if (TEXT_FIELDS.contains(aTarget.family)) {
            return aTarget.code + ".getText()"; //$NON-NLS-1$
        } else if (LocatorBuilder.SPINNER.equals(aTarget.family) || LocatorBuilder.SLIDER.equals(aTarget.family)) {
            return "String.valueOf(" + aTarget.code + ".getSelection())"; //$NON-NLS-1$ //$NON-NLS-2$
        } else if (LocatorBuilder.SCALE.equals(aTarget.family)) {
            return "String.valueOf(" + aTarget.code + ".getValue())"; //$NON-NLS-1$ //$NON-NLS-2$
        }
        return null;
    }

    /**
     * Returns the code of a state word of the snapshot, e.g.
     * <code>…isChecked()</code>; with a leading '!', if the call returns the
     * opposite, e.g. isEnabled() for 'disabled'.
     *
     * @return code or <code>null</code>, if SWTBot has no such call
     */
    private static String stateOf(Target aTarget, String aWord) {

        String family = aTarget.family;
        String call = null;
        if ("disabled".equals(aWord)) { //$NON-NLS-1$
            return "!" + aTarget.code + ".isEnabled()"; //$NON-NLS-1$ //$NON-NLS-2$
        } else if ("selected".equals(aWord)) { //$NON-NLS-1$
            if (KIND_ITEM.equals(aTarget.kind) || aTarget.kind == null && LocatorBuilder.RADIO.equals(family)) {
                call = "isSelected()"; //$NON-NLS-1$
            } else if (aTarget.kind == null && (LocatorBuilder.CHECK_BOX.equals(family) || LocatorBuilder.TOOLBAR_TOGGLE_BUTTON.equals(family)
                || LocatorBuilder.TOOLBAR_RADIO_BUTTON.equals(family))) {
                call = "isChecked()"; //$NON-NLS-1$
            } else if (aTarget.kind == null && LocatorBuilder.TOGGLE_BUTTON.equals(family)) {
                call = "isPressed()"; //$NON-NLS-1$
            } else if (aTarget.kind == null && (LocatorBuilder.CTAB_ITEM.equals(family) || LocatorBuilder.TAB_ITEM.equals(family))) {
                call = "isActive()"; //$NON-NLS-1$
            }
        } else if ("checked".equals(aWord) && aTarget.kind != null) { //$NON-NLS-1$
            call = "isChecked()"; //$NON-NLS-1$
        } else if (("expanded".equals(aWord) || "collapsed".equals(aWord)) && KIND_ITEM.equals(aTarget.kind)) { //$NON-NLS-1$ //$NON-NLS-2$
            return ("collapsed".equals(aWord) ? "!" : "") + aTarget.code + ".isExpanded()"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }

        return call == null ? null : aTarget.code + "." + call; //$NON-NLS-1$
    }

    private void compare(String anActual, String anExpected, boolean aContains) {
        if (aContains) {
            assertion("assertTrue", anActual + ".contains(" + LocatorBuilder.literal(anExpected) + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        } else {
            assertion("assertEquals", LocatorBuilder.literal(anExpected) + ", " + anActual); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    private void assertion(String aMethod, String anArguments) {
        staticImports.add(IMPORT_ASSERT + aMethod);
        statement(aMethod + "(" + anArguments + ");"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the target of a step in SWTBot code: the control of its locator
     * in its scope and the tree item or the row, that the step names.
     */
    private Target target(JournalEntry anEntry, JsonObject aStep) {

        Target target = new Target();
        target.locator = string(aStep, JournalExport.FIELD_LOCATOR);
        Scope scope = scope(aStep);
        LocatorBuilder.Call call = LocatorBuilder.Call.parse(target.locator);
        if (LocatorBuilder.LPEX.equals(call.method)) {
            target.problem = "the LPEX editor"; //$NON-NLS-1$
            return target;
        }
        if (LocatorBuilder.GROUP.equals(call.method)) {
            target.problem = "a group, which SWTBot does not find by its text"; //$NON-NLS-1$
            return target;
        }
        if (LocatorBuilder.SASH.equals(call.method)) {
            // The arguments of the helpers, that find the sash.
            target.family = LocatorBuilder.SASH;
            target.code = scope(scope) + ", " + call.index; //$NON-NLS-1$
            return target;
        }

        String locator = target.locator;
        if (WITH_ID.equals(call.method)) {
            String type = typeOf(anEntry);
            target.family = familyOfType(type);
            if (target.family == null) {
                target.problem = "withId() of a " + type + " needs the method of its type"; //$NON-NLS-1$ //$NON-NLS-2$
                return target;
            }
            locator = LocatorBuilder.call(target.family + "WithId", call.text, call.index); //$NON-NLS-1$
        } else {
            target.family = familyOfMethod(call.method);
        }

        String control = scope(scope) + "." + locator; //$NON-NLS-1$
        List<String> item = strings(aStep.get(JournalExport.FIELD_ITEM));
        String row = string(aStep, JournalExport.FIELD_ROW);
        if (!item.isEmpty()) {
            target.kind = KIND_ITEM;
            target.code = treeItem(control, item);
        } else if (row != null) {
            target.kind = KIND_ROW;
            target.code = control + ".getTableItem(" + LocatorBuilder.literal(row) + ")"; //$NON-NLS-1$ //$NON-NLS-2$
        } else {
            target.code = control;
        }

        return target;
    }

    /**
     * Returns the code of a tree item: getTreeItem() for an item of the first
     * level, else the helper treeItem(), which expands and waits.
     */
    private String treeItem(String aTree, List<String> aPath) {
        if (aPath.size() == 1) {
            return aTree + ".getTreeItem(" + LocatorBuilder.literal(aPath.get(0)) + ")"; //$NON-NLS-1$ //$NON-NLS-2$
        }
        helpers.add(Helper.TREE_ITEM);
        return "treeItem(" + aTree + ", " + literals(aPath) + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the code of the object of SWTBot, on which the locator is called.
     */
    private String scope(Scope aScope) {
        if (aScope.getKind() == Scope.Kind.WORKBENCH) {
            helpers.add(Helper.WORKBENCH);
            return "workbench().bot()"; //$NON-NLS-1$
        }
        return BOT + aScope.getText();
    }

    /**
     * Returns the code of the shell of a scope: a dialog or the window of the
     * workbench.
     *
     * @return code or <code>null</code> for a view or an editor
     */
    private String shell(Scope aScope) {
        if (aScope == null) {
            return null;
        } else if (aScope.getKind() == Scope.Kind.SHELL) {
            return BOT + LocatorBuilder.call("shell", aScope.getArgument(), 0); //$NON-NLS-1$
        } else if (aScope.getKind() == Scope.Kind.WORKBENCH) {
            helpers.add(Helper.WORKBENCH);
            return "workbench()"; //$NON-NLS-1$
        }
        return null;
    }

    private static Scope scope(JsonObject aStep) {
        String scope = string(aStep, JournalExport.FIELD_SCOPE);
        return scope == null ? null : Scope.parse(scope);
    }

    /**
     * Returns the type of the target of an entry without the class, that the
     * snapshot names for a subclass, e.g. 'text' for 'text(PasswordText)'.
     */
    private static String typeOf(JournalEntry anEntry) {
        String type = anEntry.getTargetType() == null ? "" : anEntry.getTargetType(); //$NON-NLS-1$
        int bracket = type.indexOf('(');
        return bracket < 0 ? type : type.substring(0, bracket);
    }

    /**
     * Returns the family of the methods of SWTBot for a type of the snapshot,
     * for a locator withId(): an item or a row means its tree or table.
     *
     * @return family or <code>null</code>, if the type does not tell the
     *         method, e.g. for a tab or a tool item
     */
    private static String familyOfType(String aType) {
        String[][] families = { { "button", LocatorBuilder.BUTTON }, { "checkbox", LocatorBuilder.CHECK_BOX }, //$NON-NLS-1$ //$NON-NLS-2$
            { "radio", LocatorBuilder.RADIO }, { "toggle", LocatorBuilder.TOGGLE_BUTTON }, { "text", LocatorBuilder.TEXT }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "combo", LocatorBuilder.COMBO_BOX }, { "ccombo", LocatorBuilder.CCOMBO_BOX }, { "spinner", LocatorBuilder.SPINNER }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "styledtext", LocatorBuilder.STYLED_TEXT }, { "list", LocatorBuilder.LIST }, { "tree", LocatorBuilder.TREE }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { KIND_ITEM, LocatorBuilder.TREE }, { "table", LocatorBuilder.TABLE }, { KIND_ROW, LocatorBuilder.TABLE }, //$NON-NLS-1$
            { "link", LocatorBuilder.LINK }, { "scale", LocatorBuilder.SCALE }, { "slider", LocatorBuilder.SLIDER }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "datetime", LocatorBuilder.DATE_TIME }, { "label", LocatorBuilder.LABEL }, { "clabel", LocatorBuilder.CLABEL } }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        for (String[] family : families) {
            if (family[0].equals(aType)) {
                return family[1];
            }
        }
        return null;
    }

    /**
     * Returns the family of a method of a locator, e.g. 'text' for
     * textWithLabel or 'toolbarButton' for toolbarPushButton of a view.
     */
    private static String familyOfMethod(String aMethod) {
        if (aMethod.endsWith(WITH_LABEL)) {
            return aMethod.substring(0, aMethod.length() - WITH_LABEL.length());
        } else if (aMethod.endsWith(WITH_TOOLTIP)) {
            return aMethod.substring(0, aMethod.length() - WITH_TOOLTIP.length());
        } else if (VIEW_TOOLBAR_PUSH_BUTTON.equals(aMethod)) {
            return LocatorBuilder.TOOLBAR_BUTTON;
        }
        return aMethod;
    }

    private void statement(String aStatement) {
        body.add(aStatement);
    }

    private void statement(Helper aHelper, String aStatement) {
        helpers.add(aHelper);
        body.add(aStatement);
    }

    /**
     * Adds a comment with the step, that SWTBot cannot do.
     */
    private void comment(String aReason, JsonObject aStep) {
        body.add(NOT_IN_SWTBOT + aReason + ": " + GSON.toJson(aStep)); //$NON-NLS-1$
        comments++;
    }

    private static String literals(List<String> aTexts) {
        List<String> literals = new ArrayList<>();
        for (String text : aTexts) {
            literals.add(LocatorBuilder.literal(text));
        }
        return join(literals);
    }

    private static String join(List<String> aParts) {
        StringBuilder joined = new StringBuilder();
        for (String part : aParts) {
            if (joined.length() > 0) {
                joined.append(", "); //$NON-NLS-1$
            }
            joined.append(part);
        }
        return joined.toString();
    }

    /**
     * Returns a string or an array of strings as a list, e.g. the states of
     * ui_expect, which take a single word, too.
     */
    private static List<String> strings(JsonElement anElement) {
        List<String> strings = new ArrayList<>();
        if (anElement == null || anElement.isJsonNull()) {
            return strings;
        }
        if (anElement.isJsonPrimitive()) {
            strings.add(anElement.getAsString());
            return strings;
        }
        if (anElement.isJsonArray()) {
            for (JsonElement element : anElement.getAsJsonArray()) {
                if (element.isJsonPrimitive()) {
                    strings.add(element.getAsString());
                }
            }
        }
        return strings;
    }

    private static String string(JsonObject anObject, String aName) {
        JsonElement value = anObject.get(aName);
        return value == null || !value.isJsonPrimitive() ? null : value.getAsString();
    }

    private static boolean bool(JsonObject anObject, String aName, boolean aDefault) {
        JsonElement value = anObject.get(aName);
        return value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean() ? aDefault : value.getAsBoolean();
    }

    /**
     * The target of a step: the code, that finds it in SWTBot, its family and
     * whether it is a tree item or a row.
     */
    private static final class Target {

        /** Locator of the step */
        private String locator;

        /** Family of the control, e.g. 'tree' or 'toolbarButton' */
        private String family;

        /** 'item', 'row' or <code>null</code> for a widget */
        private String kind;

        /** Code, that finds the target */
        private String code;

        /** Why there is no code, or <code>null</code> */
        private String problem;
    }

    /**
     * SWTBot code made from the journal: imports, helper methods, the body of a
     * test method and notes about the entries.
     */
    public static final class Code {

        private final String description;
        private final List<String> imports;
        private final List<Helper> helpers;
        private final List<String> body;
        private final List<String> notes;
        private final int stepCount;

        private Code(String aDescription, SwtBotCode aCode, int aStepCount) {
            description = aDescription;
            List<String> lines = new ArrayList<>();
            for (String name : aCode.staticImports) {
                lines.add("import static " + name + ";"); //$NON-NLS-1$ //$NON-NLS-2$
            }
            Set<String> classes = new TreeSet<>(aCode.imports);
            for (Helper helper : aCode.helpers) {
                classes.addAll(Arrays.asList(helper.imports));
                for (String name : helper.staticImports) {
                    lines.add("import static " + name + ";"); //$NON-NLS-1$ //$NON-NLS-2$
                }
            }
            Collections.sort(lines);
            lines = new ArrayList<>(new TreeSet<>(lines));
            for (String name : classes) {
                lines.add("import " + name + ";"); //$NON-NLS-1$ //$NON-NLS-2$
            }
            imports = Collections.unmodifiableList(lines);
            helpers = Collections.unmodifiableList(new ArrayList<>(aCode.helpers));
            body = Collections.unmodifiableList(new ArrayList<>(aCode.body));
            notes = Collections.unmodifiableList(new ArrayList<>(aCode.notes));
            stepCount = aStepCount;
        }

        /**
         * Returns the code as one text: a line with the description, the
         * imports, the helper methods and the body, each after a comment.
         *
         * @return text, each line ending with a line feed
         */
        public String getText() {

            StringBuilder text = new StringBuilder();
            if (description != null && !description.trim().isEmpty()) {
                // Java reads a unicode escape also in a comment: a backslash
                // of the description is doubled, like in the literals.
                text.append(HEADER).append(description.trim().replaceAll("[\\r\\n]+", " ").replace("\\", "\\\\")).append('\n'); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            }

            text.append(IMPORTS).append('\n');
            boolean statics = true;
            for (String line : imports) {
                if (statics && !line.startsWith("import static ")) { //$NON-NLS-1$
                    if (text.charAt(text.length() - 2) == ';') {
                        text.append('\n');
                    }
                    statics = false;
                }
                text.append(line).append('\n');
            }
            text.append('\n');

            if (!helpers.isEmpty()) {
                text.append(HELPERS).append('\n');
                for (Helper helper : helpers) {
                    for (String line : helper.lines) {
                        text.append(line.isEmpty() ? "" : "    " + line).append('\n'); //$NON-NLS-1$ //$NON-NLS-2$
                    }
                    text.append('\n');
                }
            }

            text.append(BODY).append('\n');
            for (String line : body) {
                text.append(line).append('\n');
            }

            return text.toString();
        }

        /**
         * Returns the imports, that the code needs.
         *
         * @return lines like <code>import org.junit.Test;</code>, the static
         *         ones first, each group sorted
         */
        public List<String> getImports() {
            return imports;
        }

        /**
         * Returns the names of the helper methods, that the body calls.
         *
         * @return names, e.g. 'typed'
         */
        public List<String> getHelpers() {
            List<String> names = new ArrayList<>();
            for (Helper helper : helpers) {
                names.add(helper.methodName);
            }
            return names;
        }

        /**
         * Returns the lines of the body of the test method: the bot, then per
         * step a comment with its number and tool and its statements.
         *
         * @return lines without line feed
         */
        public List<String> getBody() {
            return body;
        }

        /**
         * Returns the notes about the entries, that were left out, are pending
         * or became a comment, and about the texts of menus.
         *
         * @return notes
         */
        public List<String> getNotes() {
            return notes;
        }

        /**
         * Returns the number of steps, also those, that became a comment.
         *
         * @return number
         */
        public int getStepCount() {
            return stepCount;
        }
    }

    /**
     * A helper method of the test class with the imports, that it needs. SWTBot
     * 3.1.0 has no such call, or its call would use the keyboard or activate a
     * shell.
     */
    private enum Helper {

        WORKBENCH (
            "workbench", //$NON-NLS-1$
            new String[] { "org.eclipse.swt.widgets.Shell", "org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.results.WidgetResult", "org.eclipse.swtbot.swt.finder.widgets.SWTBotShell", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.ui.IWorkbench", "org.eclipse.ui.IWorkbenchWindow", "org.eclipse.ui.PlatformUI" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            new String[0], //
            "/**", //$NON-NLS-1$
            " * Returns the window of the workbench, which the UI tools call workbench(): its title names the", //$NON-NLS-1$
            " * workspace and the perspective.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static SWTBotShell workbench() {", //$NON-NLS-1$
            "    Shell shell = UIThreadRunnable.syncExec(new WidgetResult<Shell>() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public Shell run() {", //$NON-NLS-1$
            "            IWorkbench workbench = PlatformUI.getWorkbench();", //$NON-NLS-1$
            "            IWorkbenchWindow window = workbench.getActiveWorkbenchWindow();", //$NON-NLS-1$
            "            return (window != null ? window : workbench.getWorkbenchWindows()[0]).getShell();", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    });", //$NON-NLS-1$
            "    return new SWTBotShell(shell);", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        COMMAND (
            "command", //$NON-NLS-1$
            new String[] { "java.util.HashMap", "java.util.Map", "org.eclipse.core.commands.Command", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "org.eclipse.core.commands.ParameterizedCommand", "org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.results.VoidResult", "org.eclipse.ui.IWorkbench", "org.eclipse.ui.IWorkbenchWindow", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "org.eclipse.ui.PlatformUI", "org.eclipse.ui.commands.ICommandService", "org.eclipse.ui.handlers.IHandlerService" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            new String[0], //
            "/**", //$NON-NLS-1$
            " * Executes a command like ui_command, asynchronously, because it may open a modal dialog. The", //$NON-NLS-1$
            " * parameters are pairs of ID and value. An error goes to the error log of the test instance.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static void command(final String anId, final String... aParameters) {", //$NON-NLS-1$
            "    UIThreadRunnable.asyncExec(new VoidResult() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public void run() {", //$NON-NLS-1$
            "            IWorkbench workbench = PlatformUI.getWorkbench();", //$NON-NLS-1$
            "            IWorkbenchWindow window = workbench.getActiveWorkbenchWindow();", //$NON-NLS-1$
            "            if (window == null) {", //$NON-NLS-1$
            "                window = workbench.getWorkbenchWindows()[0];", //$NON-NLS-1$
            "            }", //$NON-NLS-1$
            "            Command command = window.getService(ICommandService.class).getCommand(anId);", //$NON-NLS-1$
            "            Map<String, String> parameters = new HashMap<>();", //$NON-NLS-1$
            "            for (int i = 0; i + 1 < aParameters.length; i += 2) {", //$NON-NLS-1$
            "                parameters.put(aParameters[i], aParameters[i + 1]);", //$NON-NLS-1$
            "            }", //$NON-NLS-1$
            "            try {", //$NON-NLS-1$
            "                window.getService(IHandlerService.class).executeCommand(", //$NON-NLS-1$
            "                    parameters.isEmpty() ? new ParameterizedCommand(command, null)", //$NON-NLS-1$
            "                        : ParameterizedCommand.generateCommand(command, parameters), null);", //$NON-NLS-1$
            "            } catch (Exception e) {", //$NON-NLS-1$
            "                throw new IllegalStateException(\"The command \" + anId + \" failed.\", e);", //$NON-NLS-1$
            "            }", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    });", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        TREE_ITEM (
            "treeItem", //$NON-NLS-1$
            new String[] { "org.eclipse.swtbot.swt.finder.SWTBot", IMPORT_CONDITIONS, "org.eclipse.swtbot.swt.finder.widgets.SWTBotTree", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.widgets.SWTBotTreeItem" }, //$NON-NLS-1$
            new String[0], //
            "/**", //$NON-NLS-1$
            " * Returns a tree item by its texts from the root, like ui_select: expands the items on the way", //$NON-NLS-1$
            " * and waits for each next item, as viewers create children later.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static SWTBotTreeItem treeItem(SWTBotTree aTree, String... aPath) {", //$NON-NLS-1$
            "    SWTBotTreeItem item = aTree.getTreeItem(aPath[0]);", //$NON-NLS-1$
            "    for (int i = 1; i < aPath.length; i++) {", //$NON-NLS-1$
            "        item.expand();", //$NON-NLS-1$
            "        new SWTBot().waitUntil(Conditions.treeItemHasNode(item, aPath[i]));", //$NON-NLS-1$
            "        item = item.getNode(aPath[i]);", //$NON-NLS-1$
            "    }", //$NON-NLS-1$
            "    return item;", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        TYPED (
            "typed", //$NON-NLS-1$
            new String[] { "org.eclipse.swt.SWT", "org.eclipse.swt.widgets.Event", "org.eclipse.swt.widgets.Widget", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable", "org.eclipse.swtbot.swt.finder.results.VoidResult", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.widgets.AbstractSWTBot" }, //$NON-NLS-1$
            new String[0], //
            "/**", //$NON-NLS-1$
            " * Sends KeyUp with the last character of the text and FocusOut to a field, like ui_type after the", //$NON-NLS-1$
            " * text, so that a preference page checks the value as after typing: setText() sends neither.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static void typed(final AbstractSWTBot<? extends Widget> aField, final String aText) {", //$NON-NLS-1$
            "    UIThreadRunnable.asyncExec(new VoidResult() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public void run() {", //$NON-NLS-1$
            "            Event keyUp = new Event();", //$NON-NLS-1$
            "            if (!aText.isEmpty()) {", //$NON-NLS-1$
            "                keyUp.character = aText.charAt(aText.length() - 1);", //$NON-NLS-1$
            "                keyUp.keyCode = Character.toLowerCase(keyUp.character);", //$NON-NLS-1$
            "            }", //$NON-NLS-1$
            "            aField.widget.notifyListeners(SWT.KeyUp, keyUp);", //$NON-NLS-1$
            "            aField.widget.notifyListeners(SWT.FocusOut, new Event());", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    });", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        SUBMIT (
            "submit", //$NON-NLS-1$
            new String[] { "org.eclipse.swt.SWT", "org.eclipse.swt.widgets.Event", "org.eclipse.swt.widgets.Widget", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable", "org.eclipse.swtbot.swt.finder.results.VoidResult", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.widgets.AbstractSWTBot" }, //$NON-NLS-1$
            new String[0], //
            "/**", //$NON-NLS-1$
            " * Sends DefaultSelection to a field, like ui_type with 'submit' and as SWT does it for ENTER in a", //$NON-NLS-1$
            " * single line field; asynchronously, because it may open a modal dialog.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static void submit(final AbstractSWTBot<? extends Widget> aField) {", //$NON-NLS-1$
            "    UIThreadRunnable.asyncExec(new VoidResult() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public void run() {", //$NON-NLS-1$
            "            aField.widget.notifyListeners(SWT.DefaultSelection, new Event());", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    });", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        DEFAULT_BUTTON (
            "defaultButton", //$NON-NLS-1$
            new String[] { "org.eclipse.swt.widgets.Button", "org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.results.WidgetResult", "org.eclipse.swtbot.swt.finder.widgets.SWTBotButton", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.widgets.SWTBotShell" }, //$NON-NLS-1$
            new String[] { IMPORT_ASSERT + "assertNotNull" }, //$NON-NLS-1$
            "/**", //$NON-NLS-1$
            " * Returns the default button of a shell, which ENTER clicks, like ui_key ENTER: its text differs", //$NON-NLS-1$
            " * between the versions of RDi.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static SWTBotButton defaultButton(final SWTBotShell aShell) {", //$NON-NLS-1$
            "    Button button = UIThreadRunnable.syncExec(new WidgetResult<Button>() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public Button run() {", //$NON-NLS-1$
            "            return aShell.widget.getDefaultButton();", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    });", //$NON-NLS-1$
            "    assertNotNull(\"The shell \" + aShell.getText() + \" has no default button.\", button);", //$NON-NLS-1$
            "    return new SWTBotButton(button);", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        WAIT_FOR_SHELL (
            "waitForShell", //$NON-NLS-1$
            new String[] { "org.eclipse.swtbot.swt.finder.SWTBot", "org.eclipse.swtbot.swt.finder.waits.DefaultCondition", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.widgets.SWTBotShell" }, //$NON-NLS-1$
            new String[0],
            "/**", //$NON-NLS-1$
            " * Waits like ui_wait and ui_expect with 'shell' (anOpen true) or 'gone' (false), until a visible", //$NON-NLS-1$
            " * shell with the title is open or none is: Conditions.waitForShell() counts a hidden shell, too.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static void waitForShell(final String aTitle, final boolean anOpen, long aTimeout) {", //$NON-NLS-1$
            "    final SWTBot bot = new SWTBot();", //$NON-NLS-1$
            "    bot.waitUntil(new DefaultCondition() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public boolean test() {", //$NON-NLS-1$
            "            for (SWTBotShell shell : bot.shells()) {", //$NON-NLS-1$
            "                if (shell.isVisible() && aTitle.equals(shell.getText())) {", //$NON-NLS-1$
            "                    return anOpen;", //$NON-NLS-1$
            "                }", //$NON-NLS-1$
            "            }", //$NON-NLS-1$
            "            return !anOpen;", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public String getFailureMessage() {", //$NON-NLS-1$
            "            return \"The shell \\\"\" + aTitle + (anOpen ? \"\\\" did not open.\" : \"\\\" did not close.\");", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    }, aTimeout);", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        WAIT_FOR_TEXT (
            "waitForText", //$NON-NLS-1$
            new String[] { "java.util.regex.Pattern", "org.eclipse.swtbot.swt.finder.SWTBot", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.waits.DefaultCondition", "org.eclipse.swtbot.swt.finder.widgets.SWTBotShell" }, //$NON-NLS-1$ //$NON-NLS-2$
            new String[] { "org.eclipse.swtbot.swt.finder.matchers.WidgetMatcherFactory.withRegex" }, //$NON-NLS-1$
            "/**", //$NON-NLS-1$
            " * Waits like ui_wait with 'text', until a widget of a visible shell shows the text.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static void waitForText(final String aText, long aTimeout) {", //$NON-NLS-1$
            "    final SWTBot bot = new SWTBot();", //$NON-NLS-1$
            "    bot.waitUntil(new DefaultCondition() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public boolean test() {", //$NON-NLS-1$
            "            for (SWTBotShell shell : bot.shells()) {", //$NON-NLS-1$
            "                if (shell.isVisible()", //$NON-NLS-1$
            "                    && !new SWTBot(shell.widget).widgets(withRegex(\"(?s).*\" + Pattern.quote(aText) + \".*\")).isEmpty()) {", //$NON-NLS-1$
            "                    return true;", //$NON-NLS-1$
            "                }", //$NON-NLS-1$
            "            }", //$NON-NLS-1$
            "            return false;", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public String getFailureMessage() {", //$NON-NLS-1$
            "            return \"The text \\\"\" + aText + \"\\\" did not appear.\";", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    }, aTimeout);", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        WAIT_FOR_JOBS (
            "waitForJobs", //$NON-NLS-1$
            new String[] { "org.eclipse.core.runtime.jobs.Job", "org.eclipse.swtbot.swt.finder.SWTBot", //$NON-NLS-1$ //$NON-NLS-2$
                "org.eclipse.swtbot.swt.finder.waits.DefaultCondition" }, //$NON-NLS-1$
            new String[0], //
            "/**", //$NON-NLS-1$
            " * Waits like ui_wait with 'jobsIdle', until no job runs.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static void waitForJobs(long aTimeout) {", //$NON-NLS-1$
            "    new SWTBot().waitUntil(new DefaultCondition() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public boolean test() {", //$NON-NLS-1$
            "            return Job.getJobManager().isIdle();", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public String getFailureMessage() {", //$NON-NLS-1$
            "            return \"Jobs still run.\";", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    }, aTimeout);", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        SET_WEIGHTS (
            "setWeights", //$NON-NLS-1$
            new String[] { "org.eclipse.swt.custom.SashForm", "org.eclipse.swt.widgets.Sash", "org.eclipse.swtbot.swt.finder.SWTBot", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable", "org.eclipse.swtbot.swt.finder.results.VoidResult" }, //$NON-NLS-1$ //$NON-NLS-2$
            new String[] { WIDGET_OF_TYPE }, //
            "/**", //$NON-NLS-1$
            " * Sets the weights of the SashForm of a sash like ui_resize: SWTBot has no sash, and a sash moves", //$NON-NLS-1$
            " * only in its native code. The index counts the sashes of the scope like the locator sash().", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static void setWeights(SWTBot aBot, int anIndex, final int... aWeights) {", //$NON-NLS-1$
            "    final Sash sash = aBot.widget(widgetOfType(Sash.class), anIndex);", //$NON-NLS-1$
            "    UIThreadRunnable.syncExec(new VoidResult() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public void run() {", //$NON-NLS-1$
            "            ((SashForm)sash.getParent()).setWeights(aWeights);", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    });", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        WEIGHTS (
            "weights", //$NON-NLS-1$
            new String[] { "org.eclipse.swt.custom.SashForm", "org.eclipse.swt.widgets.Sash", "org.eclipse.swtbot.swt.finder.SWTBot", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable", "org.eclipse.swtbot.swt.finder.results.Result" }, //$NON-NLS-1$ //$NON-NLS-2$
            new String[] { WIDGET_OF_TYPE }, //
            "/**", //$NON-NLS-1$
            " * Returns the weights of the SashForm of a sash, as ui_expect checks them. The index counts the", //$NON-NLS-1$
            " * sashes of the scope like the locator sash().", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static int[] weights(SWTBot aBot, int anIndex) {", //$NON-NLS-1$
            "    final Sash sash = aBot.widget(widgetOfType(Sash.class), anIndex);", //$NON-NLS-1$
            "    return UIThreadRunnable.syncExec(new Result<int[]>() {", //$NON-NLS-1$
            "        @Override", //$NON-NLS-1$
            "        public int[] run() {", //$NON-NLS-1$
            "            return ((SashForm)sash.getParent()).getWeights();", //$NON-NLS-1$
            "        }", //$NON-NLS-1$
            "    });", //$NON-NLS-1$
            "}"), //$NON-NLS-1$

        WITHOUT_MNEMONIC (
            "withoutMnemonic", //$NON-NLS-1$
            new String[0], //
            new String[0], //
            "/**", //$NON-NLS-1$
            " * Returns a text without mnemonic, as the UI tools show it: '&&' is '&', another '&' is left out.", //$NON-NLS-1$
            " */", //$NON-NLS-1$
            "private static String withoutMnemonic(String aText) {", //$NON-NLS-1$
            "    return aText.replaceAll(\"(?s)&(.)\", \"$1\").replaceAll(\"&$\", \"\");", //$NON-NLS-1$
            "}"); //$NON-NLS-1$

        private final String methodName;
        private final String[] imports;
        private final String[] staticImports;
        private final String[] lines;

        Helper(String aMethodName, String[] anImports, String[] aStaticImports, String... aLines) {
            methodName = aMethodName;
            imports = anImports;
            staticImports = aStaticImports;
            lines = aLines;
        }
    }
}
