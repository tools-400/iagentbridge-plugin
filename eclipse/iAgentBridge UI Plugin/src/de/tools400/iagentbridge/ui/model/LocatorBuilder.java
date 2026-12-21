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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds and resolves the locators of widgets in the style of SWTBot 3.1.0,
 * e.g. <code>button("OK")</code>, <code>textWithLabel("Library:", 1)</code> or
 * <code>tree()</code>. A locator means exactly the widget, that SWTBot finds
 * with the method of that name and these arguments in the same scope, so that
 * the same text serves a script of <code>ui_replay</code> and a SWTBot test.
 * The references of a snapshot are valid in one session only.
 * <p>
 * The rules of SWTBot (read in its sources): the finder visits the visible
 * widgets of a scope in pre-order; a text matches, when it is equal after all
 * '&amp;' are removed and, on the side of the widget, each CR LF is a line feed
 * and everything from a tab on is removed; '...WithLabel(L)' matches every
 * widget of the family, before which any label with the text L lies; the index
 * counts the matches in the order of the finder. The forms, that SWTBot does
 * not know, are <code>lpex()</code>, <code>sash()</code> and
 * <code>group()</code>.
 */
public final class LocatorBuilder {

    public static final String BUTTON = "button"; //$NON-NLS-1$
    public static final String CHECK_BOX = "checkBox"; //$NON-NLS-1$
    public static final String RADIO = "radio"; //$NON-NLS-1$
    public static final String TOGGLE_BUTTON = "toggleButton"; //$NON-NLS-1$
    public static final String TEXT = "text"; //$NON-NLS-1$
    public static final String COMBO_BOX = "comboBox"; //$NON-NLS-1$
    public static final String CCOMBO_BOX = "ccomboBox"; //$NON-NLS-1$
    public static final String SPINNER = "spinner"; //$NON-NLS-1$
    public static final String STYLED_TEXT = "styledText"; //$NON-NLS-1$
    public static final String LIST = "list"; //$NON-NLS-1$
    public static final String SCALE = "scale"; //$NON-NLS-1$
    public static final String SLIDER = "slider"; //$NON-NLS-1$
    public static final String DATE_TIME = "dateTime"; //$NON-NLS-1$
    public static final String TREE = "tree"; //$NON-NLS-1$
    public static final String TABLE = "table"; //$NON-NLS-1$
    public static final String LINK = "link"; //$NON-NLS-1$
    public static final String CTAB_ITEM = "cTabItem"; //$NON-NLS-1$
    public static final String TAB_ITEM = "tabItem"; //$NON-NLS-1$
    public static final String TOOLBAR_BUTTON = "toolbarButton"; //$NON-NLS-1$
    public static final String TOOLBAR_TOGGLE_BUTTON = "toolbarToggleButton"; //$NON-NLS-1$
    public static final String TOOLBAR_RADIO_BUTTON = "toolbarRadioButton"; //$NON-NLS-1$
    public static final String TOOLBAR_DROP_DOWN_BUTTON = "toolbarDropDownButton"; //$NON-NLS-1$
    public static final String LPEX = "lpex"; //$NON-NLS-1$

    /**
     * The tool item, that shows the view menu of a view, in the scope of the
     * tool bar of the view: <code>viewMenu()</code> of SWTBot's view, which
     * returns the menu, not the tool item
     */
    public static final String VIEW_MENU = "viewMenu"; //$NON-NLS-1$

    /**
     * A sash by its index: a form of the UI tools, that SWTBot 3.1.0 does not
     * know, for ui_resize
     */
    public static final String SASH = "sash"; //$NON-NLS-1$
    public static final String LABEL = "label"; //$NON-NLS-1$
    public static final String CLABEL = "clabel"; //$NON-NLS-1$

    /**
     * A group by its text: a form of the UI tools, that SWTBot 3.1.0 does not
     * know, for the marks of an image
     */
    public static final String GROUP = "group"; //$NON-NLS-1$

    private static final String WITH_ID = "withId"; //$NON-NLS-1$
    private static final String WITH_LABEL = "WithLabel"; //$NON-NLS-1$
    private static final String WITH_TOOLTIP = "WithTooltip"; //$NON-NLS-1$

    /** Families, that SWTBot finds by their text: button("OK") */
    private static final Set<String> TEXT_FORMS = set(BUTTON, CHECK_BOX, RADIO, TOGGLE_BUTTON, LINK, CTAB_ITEM, TAB_ITEM, TOOLBAR_BUTTON,
        TOOLBAR_TOGGLE_BUTTON, TOOLBAR_RADIO_BUTTON, TOOLBAR_DROP_DOWN_BUTTON);

    /**
     * Families, that SWTBot finds by their tooltip: toolbarButtonWithTooltip()
     */
    private static final Set<String> TOOLTIP_FORMS = set(TOOLBAR_BUTTON, TOOLBAR_TOGGLE_BUTTON, TOOLBAR_RADIO_BUTTON, TOOLBAR_DROP_DOWN_BUTTON);

    /** Families, that SWTBot finds by a label in front of them */
    private static final Set<String> LABEL_FORMS = set(BUTTON, CHECK_BOX, RADIO, TOGGLE_BUTTON, TEXT, COMBO_BOX, CCOMBO_BOX, SPINNER, STYLED_TEXT,
        LIST, SCALE, SLIDER, DATE_TIME, TREE, TABLE);

    /**
     * Families of labels and groups, that are found by their text, but are no
     * targets of actions
     */
    private static final Set<String> TEXT_ONLY_FORMS = set(LABEL, CLABEL, GROUP);

    /** Families, that SWTBot finds by their index alone: tree(1) */
    private static final Set<String> INDEX_FORMS = set(BUTTON, CHECK_BOX, RADIO, TOGGLE_BUTTON, TEXT, COMBO_BOX, CCOMBO_BOX, SPINNER, STYLED_TEXT,
        LIST, SCALE, SLIDER, DATE_TIME, TREE, TABLE, LINK, CTAB_ITEM, TAB_ITEM, TOOLBAR_BUTTON, TOOLBAR_TOGGLE_BUTTON, TOOLBAR_RADIO_BUTTON,
        TOOLBAR_DROP_DOWN_BUTTON, LPEX, SASH);

    /**
     * Methods of a view of SWTBot (SWTBotWorkbenchPart) for the items of its
     * tool bar, by the family of the item
     */
    private static final Map<String, String> PART_TOOLBAR_METHODS = partToolBarMethods();

    private LocatorBuilder() {
    }

    /**
     * Sets the label and the locator of every target of a scope, and the
     * locator of every label and group, e.g. for a mark of an image. A label is
     * the nearest label in front of the target, which is neither empty nor '*';
     * containers, empty labels and labels '*' may lie between them, other
     * widgets not.
     *
     * @param anEntries - the entries of the scope in the order of SWTBot's
     *        finder
     */
    public static void build(List<ScopeEntry> anEntries) {

        for (int i = 0; i < anEntries.size(); i++) {
            ScopeEntry entry = anEntries.get(i);
            if (entry.getKind() != ScopeEntry.Kind.TARGET) {
                buildTextOnly(anEntries, i);
                continue;
            }

            String family = entry.getFamily();
            String text = display(entry.getText());
            int label = !text.isEmpty() || !LABEL_FORMS.contains(family) ? -1 : nearestLabel(anEntries, i);
            if (label >= 0) {
                entry.setLabel(display(anEntries.get(label).getText()));
            }

            if (entry.getId() != null) {
                entry.setLocator(call(WITH_ID, entry.getId(), countSameId(anEntries, i, entry.getId())));
            } else if (!text.isEmpty() && TEXT_FORMS.contains(family)) {
                entry.setLocator(call(family, text, countSameText(anEntries, i)));
            } else if (!isEmpty(entry.getTooltip()) && TOOLTIP_FORMS.contains(family)) {
                entry.setLocator(call(family + WITH_TOOLTIP, entry.getTooltip(), countSameTooltip(anEntries, i)));
            } else if (label >= 0) {
                entry
                    .setLocator(call(family + WITH_LABEL, entry.getLabel(), countAfterFirstLabel(anEntries, i, key(anEntries.get(label).getText()))));
            } else if (INDEX_FORMS.contains(family)) {
                entry.setLocator(call(family, countFamily(anEntries, i)));
            }
        }
    }

    /**
     * Sets the locator of a label or a group: by its id or by its text, with
     * the index among the entries of its family with the same text. A label or
     * a group without text has none.
     */
    private static void buildTextOnly(List<ScopeEntry> anEntries, int anIndex) {

        ScopeEntry entry = anEntries.get(anIndex);
        String family = entry.getFamily();
        if (family == null || !TEXT_ONLY_FORMS.contains(family)) {
            return;
        }
        String text = display(entry.getText());
        if (entry.getId() != null) {
            entry.setLocator(call(WITH_ID, entry.getId(), countSameId(anEntries, anIndex, entry.getId())));
        } else if (!text.trim().isEmpty()) {
            entry.setLocator(call(family, text, countSameText(anEntries, anIndex)));
        }
    }

    /**
     * Finds the entry, that a locator means, with the rules of SWTBot.
     *
     * @param anEntries - the entries of the scope in the order of SWTBot's
     *        finder
     * @param aLocator - the locator, e.g.
     *        <code>textWithLabel("Port:", 1)</code>
     * @return index of the entry or -1, if there is none
     * @throws IllegalArgumentException if the locator is no locator
     */
    public static int resolve(List<ScopeEntry> anEntries, String aLocator) {

        Call call = Call.parse(aLocator);
        List<Integer> matches = new ArrayList<>();

        if (WITH_ID.equals(call.method) && call.text != null) {
            for (int i = 0; i < anEntries.size(); i++) {
                if (call.text.equals(anEntries.get(i).getId())) {
                    matches.add(Integer.valueOf(i));
                }
            }
        } else if (call.method.endsWith(WITH_LABEL) && call.text != null && LABEL_FORMS.contains(familyOf(call.method, WITH_LABEL))) {
            String family = familyOf(call.method, WITH_LABEL);
            String label = argumentKey(call.text);
            boolean labelSeen = false;
            for (int i = 0; i < anEntries.size(); i++) {
                ScopeEntry entry = anEntries.get(i);
                if (entry.getKind() == ScopeEntry.Kind.LABEL && key(entry.getText()).equals(label)) {
                    labelSeen = true;
                } else if (labelSeen && isTarget(entry, family)) {
                    matches.add(Integer.valueOf(i));
                }
            }
        } else if (call.method.endsWith(WITH_TOOLTIP) && call.text != null && TOOLTIP_FORMS.contains(familyOf(call.method, WITH_TOOLTIP))) {
            String family = familyOf(call.method, WITH_TOOLTIP);
            for (int i = 0; i < anEntries.size(); i++) {
                ScopeEntry entry = anEntries.get(i);
                if (isTarget(entry, family) && call.text.equals(entry.getTooltip())) {
                    matches.add(Integer.valueOf(i));
                }
            }
        } else if (call.text != null && TEXT_ONLY_FORMS.contains(call.method)) {
            String text = argumentKey(call.text);
            for (int i = 0; i < anEntries.size(); i++) {
                ScopeEntry entry = anEntries.get(i);
                if (call.method.equals(entry.getFamily()) && key(entry.getText()).equals(text)) {
                    matches.add(Integer.valueOf(i));
                }
            }
        } else if (call.text != null && TEXT_FORMS.contains(call.method)) {
            String text = argumentKey(call.text);
            for (int i = 0; i < anEntries.size(); i++) {
                ScopeEntry entry = anEntries.get(i);
                if (isTarget(entry, call.method) && key(entry.getText()).equals(text)) {
                    matches.add(Integer.valueOf(i));
                }
            }
        } else if (call.text == null && INDEX_FORMS.contains(call.method)) {
            for (int i = 0; i < anEntries.size(); i++) {
                if (isTarget(anEntries.get(i), call.method)) {
                    matches.add(Integer.valueOf(i));
                }
            }
        } else {
            throw Call.invalid(aLocator);
        }

        return call.index < matches.size() ? matches.get(call.index).intValue() : -1;
    }

    /**
     * Sets the locator of every item of the tool bar of a view. SWTBot finds
     * these items with the methods of the view, not of its bot()
     * (SWTBotWorkbenchPart, read): by the tooltip as it is, the first item with
     * that tooltip, whose style must fit the method; without index and id. An
     * item without tooltip, or with the tooltip of an item before it, has no
     * locator. The tool item of the view menu has <code>viewMenu()</code>.
     *
     * @param anEntries - the tool bar and its items in the order of the tool
     *        bar
     */
    public static void buildPartToolBar(List<ScopeEntry> anEntries) {

        for (int i = 0; i < anEntries.size(); i++) {
            ScopeEntry entry = anEntries.get(i);
            if (isTarget(entry, VIEW_MENU)) {
                if (firstOfFamily(anEntries, VIEW_MENU) == i) {
                    entry.setLocator(call(VIEW_MENU, 0));
                }
                continue;
            }
            String method = PART_TOOLBAR_METHODS.get(entry.getFamily());
            if (entry.getKind() == ScopeEntry.Kind.TARGET && method != null && !isEmpty(entry.getTooltip())
                && firstWithTooltip(anEntries, entry.getTooltip()) == i) {
                entry.setLocator(call(method, entry.getTooltip(), 0));
            }
        }
    }

    /**
     * Finds the item of the tool bar of a view, that a locator means, with the
     * rules of SWTBot.
     *
     * @param anEntries - the tool bar and its items in the order of the tool
     *        bar
     * @param aLocator - the locator, e.g.
     *        <code>toolbarPushButton("Refresh")</code> or
     *        <code>viewMenu()</code>
     * @return index of the entry or -1, if there is none
     * @throws IllegalArgumentException if the locator is no locator of an item
     *         of the tool bar of a view
     */
    public static int resolvePartToolBar(List<ScopeEntry> anEntries, String aLocator) {

        Call call = Call.parse(aLocator);
        if (VIEW_MENU.equals(call.method)) {
            if (call.text != null || call.index != 0) {
                throw Call.invalid(aLocator);
            }
            return firstOfFamily(anEntries, VIEW_MENU);
        }

        String family = null;
        for (Map.Entry<String, String> method : PART_TOOLBAR_METHODS.entrySet()) {
            if (method.getValue().equals(call.method)) {
                family = method.getKey();
            }
        }
        if (family == null || call.text == null || call.index != 0) {
            throw Call.invalid(aLocator);
        }

        int first = firstWithTooltip(anEntries, call.text);
        return first >= 0 && isTarget(anEntries.get(first), family) ? first : -1;
    }

    /**
     * Returns whether a locator means the tool item of the view menu of a view,
     * in the scope of the tool bar of the view.
     *
     * @param aLocator - a locator or <code>null</code>
     * @return <code>true</code> for <code>viewMenu()</code>, <code>false</code>
     *         also for a text, that is no locator
     */
    public static boolean isViewMenu(String aLocator) {

        if (aLocator == null) {
            return false;
        }
        try {
            Call call = Call.parse(aLocator.trim());
            return VIEW_MENU.equals(call.method) && call.text == null && call.index == 0;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Returns the index of the first target of a family, or -1.
     */
    private static int firstOfFamily(List<ScopeEntry> anEntries, String aFamily) {
        for (int i = 0; i < anEntries.size(); i++) {
            if (isTarget(anEntries.get(i), aFamily)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns the index of the first item of a tool bar of a view with a
     * tooltip, or -1.
     */
    private static int firstWithTooltip(List<ScopeEntry> anEntries, String aTooltip) {
        for (int i = 0; i < anEntries.size(); i++) {
            ScopeEntry entry = anEntries.get(i);
            if (entry.getKind() == ScopeEntry.Kind.TARGET && PART_TOOLBAR_METHODS.containsKey(entry.getFamily())
                && aTooltip.equals(entry.getTooltip())) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns the index of the label, that a target uses, or -1.
     */
    private static int nearestLabel(List<ScopeEntry> anEntries, int aTarget) {

        for (int i = aTarget - 1; i >= 0; i--) {
            ScopeEntry entry = anEntries.get(i);
            if (entry.getKind() == ScopeEntry.Kind.CONTAINER) {
                continue;
            }
            if (entry.getKind() != ScopeEntry.Kind.LABEL) {
                return -1;
            }
            String text = key(entry.getText()).trim();
            if (!text.isEmpty() && !"*".equals(text)) { //$NON-NLS-1$
                return i;
            }
        }

        return -1;
    }

    private static int countSameId(List<ScopeEntry> anEntries, int aTarget, String anId) {
        int count = 0;
        for (int i = 0; i < aTarget; i++) {
            if (anId.equals(anEntries.get(i).getId())) {
                count++;
            }
        }
        return count;
    }

    private static int countSameText(List<ScopeEntry> anEntries, int aTarget) {
        ScopeEntry target = anEntries.get(aTarget);
        String text = key(target.getText());
        int count = 0;
        for (int i = 0; i < aTarget; i++) {
            ScopeEntry entry = anEntries.get(i);
            if (entry.getKind() == target.getKind() && target.getFamily().equals(entry.getFamily()) && key(entry.getText()).equals(text)) {
                count++;
            }
        }
        return count;
    }

    private static int countSameTooltip(List<ScopeEntry> anEntries, int aTarget) {
        ScopeEntry target = anEntries.get(aTarget);
        int count = 0;
        for (int i = 0; i < aTarget; i++) {
            ScopeEntry entry = anEntries.get(i);
            if (isTarget(entry, target.getFamily()) && target.getTooltip().equals(entry.getTooltip())) {
                count++;
            }
        }
        return count;
    }

    /**
     * Counts the targets of the family of a target between the first label with
     * the text of its label and the target: SWTBot matches all of them.
     */
    private static int countAfterFirstLabel(List<ScopeEntry> anEntries, int aTarget, String aLabelKey) {
        String family = anEntries.get(aTarget).getFamily();
        boolean labelSeen = false;
        int count = 0;
        for (int i = 0; i < aTarget; i++) {
            ScopeEntry entry = anEntries.get(i);
            if (entry.getKind() == ScopeEntry.Kind.LABEL && key(entry.getText()).equals(aLabelKey)) {
                labelSeen = true;
            } else if (labelSeen && isTarget(entry, family)) {
                count++;
            }
        }
        return count;
    }

    private static int countFamily(List<ScopeEntry> anEntries, int aTarget) {
        String family = anEntries.get(aTarget).getFamily();
        int count = 0;
        for (int i = 0; i < aTarget; i++) {
            if (isTarget(anEntries.get(i), family)) {
                count++;
            }
        }
        return count;
    }

    private static boolean isTarget(ScopeEntry anEntry, String aFamily) {
        return anEntry.getKind() == ScopeEntry.Kind.TARGET && aFamily.equals(anEntry.getFamily());
    }

    private static String familyOf(String aMethod, String aSuffix) {
        return aMethod.substring(0, aMethod.length() - aSuffix.length());
    }

    /**
     * Returns the text of a widget, as SWTBot compares it: with a line feed for
     * each CR LF, without any '&amp;' and without the part from a tab on, e.g.
     * the shortcut of a button.
     */
    private static String key(String aText) {
        if (aText == null) {
            return ""; //$NON-NLS-1$
        }
        return cutAtTab(lineFeeds(aText).replace("&", "")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the argument of a locator, as SWTBot compares it: without any
     * '&amp;'.
     */
    private static String argumentKey(String anArgument) {
        return anArgument.replace("&", ""); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the text of a widget, as the locator shows it: with a line feed
     * for each CR LF, without mnemonic and without the part from a tab on.
     */
    private static String display(String aText) {
        return aText == null ? "" : cutAtTab(Mnemonics.remove(lineFeeds(aText))); //$NON-NLS-1$
    }

    /**
     * Replaces each CR LF by a line feed, as SWTBot reads the text of a widget
     * (WithText.getText replaces Text.DELIMITER of Windows); a single CR stays.
     */
    private static String lineFeeds(String aText) {
        return aText.replace("\r\n", "\n"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String cutAtTab(String aText) {
        int tab = aText.indexOf('\t');
        return tab < 0 ? aText : aText.substring(0, tab);
    }

    private static boolean isEmpty(String aText) {
        return aText == null || aText.isEmpty();
    }

    private static Map<String, String> partToolBarMethods() {
        Map<String, String> methods = new LinkedHashMap<>();
        methods.put(TOOLBAR_BUTTON, "toolbarPushButton"); //$NON-NLS-1$
        methods.put(TOOLBAR_TOGGLE_BUTTON, "toolbarToggleButton"); //$NON-NLS-1$
        methods.put(TOOLBAR_RADIO_BUTTON, "toolbarRadioButton"); //$NON-NLS-1$
        methods.put(TOOLBAR_DROP_DOWN_BUTTON, "toolbarDropDownButton"); //$NON-NLS-1$
        return Collections.unmodifiableMap(methods);
    }

    private static Set<String> set(String... aValues) {
        return new HashSet<>(Arrays.asList(aValues));
    }

    private static String call(String aMethod, int anIndex) {
        return aMethod + "(" + (anIndex == 0 ? "" : String.valueOf(anIndex)) + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the call of a method of SWTBot with a string argument and an
     * index, written as a Java string literal, so that it fits into one line of
     * the snapshot and into the code of a test.
     */
    static String call(String aMethod, String anArgument, int anIndex) {

        StringBuilder call = new StringBuilder(aMethod).append('(').append(literal(anArgument));
        if (anIndex > 0) {
            call.append(", ").append(anIndex); //$NON-NLS-1$
        }

        return call.append(')').toString();
    }

    /**
     * Returns a text as a Java string literal in one line.
     *
     * @param aText - the text
     * @return the literal, e.g. <code>"C:\\temp"</code>
     */
    static String literal(String aText) {

        StringBuilder literal = new StringBuilder("\""); //$NON-NLS-1$
        for (char c : aText.toCharArray()) {
            switch (c) {
            case '\\':
                literal.append("\\\\"); //$NON-NLS-1$
                break;
            case '"':
                literal.append("\\\""); //$NON-NLS-1$
                break;
            case '\n':
                literal.append("\\n"); //$NON-NLS-1$
                break;
            case '\r':
                literal.append("\\r"); //$NON-NLS-1$
                break;
            case '\t':
                literal.append("\\t"); //$NON-NLS-1$
                break;
            default:
                literal.append(c);
            }
        }

        return literal.append('"').toString();
    }

    /**
     * A parsed locator: method, optional string argument, index.
     */
    static final class Call {

        String method;
        String text;
        int index;

        static Call parse(String aLocator) {

            Call call = new Call();
            int open = aLocator.indexOf('(');
            if (open <= 0 || !aLocator.endsWith(")")) { //$NON-NLS-1$
                throw invalid(aLocator);
            }
            call.method = aLocator.substring(0, open);
            for (char c : call.method.toCharArray()) {
                if (!Character.isLetter(c)) {
                    throw invalid(aLocator);
                }
            }

            String arguments = aLocator.substring(open + 1, aLocator.length() - 1).trim();
            int i = 0;
            if (arguments.startsWith("\"")) { //$NON-NLS-1$
                StringBuilder text = new StringBuilder();
                i = 1;
                while (true) {
                    if (i >= arguments.length()) {
                        throw invalid(aLocator);
                    }
                    char c = arguments.charAt(i++);
                    if (c == '"') {
                        break;
                    }
                    if (c == '\\') {
                        if (i >= arguments.length()) {
                            throw invalid(aLocator);
                        }
                        char e = arguments.charAt(i++);
                        text.append(e == 'n' ? '\n' : e == 'r' ? '\r' : e == 't' ? '\t' : e);
                    } else {
                        text.append(c);
                    }
                }
                call.text = text.toString();
                String rest = arguments.substring(i).trim();
                if (rest.isEmpty()) {
                    return call;
                }
                if (!rest.startsWith(",")) { //$NON-NLS-1$
                    throw invalid(aLocator);
                }
                arguments = rest.substring(1).trim();
            }

            if (!arguments.isEmpty()) {
                for (char c : arguments.toCharArray()) {
                    if (!Character.isDigit(c)) {
                        throw invalid(aLocator);
                    }
                }
                try {
                    call.index = Integer.parseInt(arguments);
                } catch (NumberFormatException e) {
                    throw invalid(aLocator);
                }
            }

            return call;
        }

        static IllegalArgumentException invalid(String aLocator) {
            return new IllegalArgumentException("'" + aLocator + "' is no locator of the UI tools."); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }
}
