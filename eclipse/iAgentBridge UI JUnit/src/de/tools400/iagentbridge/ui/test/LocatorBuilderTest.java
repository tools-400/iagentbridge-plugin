/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.LocatorBuilder;
import de.tools400.iagentbridge.ui.model.ScopeEntry;

/**
 * The locators follow the rules of SWTBot 3.1.0, which the check locatorcheck
 * (helpers of the developer) compares with SWTBot itself: a locator finds
 * exactly its widget in its scope.
 */
public class LocatorBuilderTest {

    @Test
    public void testButtons() {
        List<ScopeEntry> scope = scope(box(), target(LocatorBuilder.BUTTON, "OK"), target(LocatorBuilder.CHECK_BOX, "Start the &server"),
            target(LocatorBuilder.RADIO, "Run"), target(LocatorBuilder.TOGGLE_BUTTON, "Bold"));
        assertLocators(scope, null, "button(\"OK\")", "checkBox(\"Start the server\")", "radio(\"Run\")", "toggleButton(\"Bold\")");
    }

    @Test
    public void testIndex_sameButtonText() {
        List<ScopeEntry> scope = scope(target(LocatorBuilder.BUTTON, "&Browse..."), target(LocatorBuilder.BUTTON, "B&rowse..."),
            target(LocatorBuilder.CHECK_BOX, "Browse..."));
        assertLocators(scope, "button(\"Browse...\")", "button(\"Browse...\", 1)", "checkBox(\"Browse...\")");
    }

    @Test
    public void testIndex_perFamily() {
        List<ScopeEntry> scope = scope(box(), target(LocatorBuilder.CHECK_BOX, "&Replace"), target(LocatorBuilder.RADIO, "Keep"), box(),
            target(LocatorBuilder.CHECK_BOX, "&Replace"), target(LocatorBuilder.RADIO, "Keep"));
        assertLocators(scope, null, "checkBox(\"Replace\")", "radio(\"Keep\")", null, "checkBox(\"Replace\", 1)", "radio(\"Keep\", 1)");
    }

    @Test
    public void testLabel() {
        List<ScopeEntry> scope = scope(label("&Port:"), target(LocatorBuilder.TEXT));
        assertEquals("textWithLabel(\"Port:\")", scope.get(1).getLocator());
        assertEquals("Port:", scope.get(1).getLabel());
    }

    @Test
    public void testLabel_skipsEmptyAndStar() {
        List<ScopeEntry> scope = scope(label("Port:"), label(""), target(LocatorBuilder.TEXT), label("Host name:"), label("*"),
            target(LocatorBuilder.TEXT), label("User:"), label(" * "), target(LocatorBuilder.TEXT));
        assertLocators(scope, "label(\"Port:\")", null, "textWithLabel(\"Port:\")", "label(\"Host name:\")", "label(\"*\")",
            "textWithLabel(\"Host name:\")", "label(\"User:\")", "label(\" * \")", "textWithLabel(\"User:\")");
    }

    @Test
    public void testLabel_inParentComposite() {
        List<ScopeEntry> scope = scope(label("Name:"), box(), target(LocatorBuilder.TEXT), target(LocatorBuilder.BUTTON, "Check"));
        assertLocators(scope, "label(\"Name:\")", null, "textWithLabel(\"Name:\")", "button(\"Check\")");
    }

    @Test
    public void testLabel_stopsAtAnotherWidget() {
        List<ScopeEntry> scope = scope(label("Type:"), target(LocatorBuilder.COMBO_BOX), target(LocatorBuilder.TEXT), ScopeEntry.other(null),
            target(LocatorBuilder.SPINNER));
        assertLocators(scope, "label(\"Type:\")", "comboBoxWithLabel(\"Type:\")", "text()", null, "spinner()");
        assertNull(scope.get(2).getLabel());
    }

    @Test
    public void testLabel_sameLabelInTwoGroups() {
        List<ScopeEntry> scope = scope(box(), label("Library:"), target(LocatorBuilder.TEXT), box(), label("Library:"), target(LocatorBuilder.TEXT));
        assertLocators(scope, null, "label(\"Library:\")", "textWithLabel(\"Library:\")", null, "label(\"Library:\", 1)",
            "textWithLabel(\"Library:\", 1)");
    }

    @Test
    public void testLabel_indexCountsTheFieldsAfterTheFirstLabel() {
        List<ScopeEntry> scope = scope(label("Directory:"), target(LocatorBuilder.TEXT), target(LocatorBuilder.BUTTON, "Browse..."),
            label("Directory:"), box(), target(LocatorBuilder.TEXT), target(LocatorBuilder.TEXT));
        assertLocators(scope, "label(\"Directory:\")", "textWithLabel(\"Directory:\")", "button(\"Browse...\")", "label(\"Directory:\", 1)", null,
            "textWithLabel(\"Directory:\", 1)", "text(2)");
    }

    @Test
    public void testLabel_fieldTypes() {
        List<ScopeEntry> scope = scope(label("Mode:"), target(LocatorBuilder.CCOMBO_BOX), label("Source:"), target(LocatorBuilder.STYLED_TEXT),
            label("Filter strings:"), target(LocatorBuilder.LIST), label("Zoom:"), target(LocatorBuilder.SCALE), label("Position:"),
            target(LocatorBuilder.SLIDER), label("Date:"), target(LocatorBuilder.DATE_TIME), label("Projects:"), target(LocatorBuilder.TREE),
            label("Rows:"), target(LocatorBuilder.TABLE));
        assertLocators(scope, "label(\"Mode:\")", "ccomboBoxWithLabel(\"Mode:\")", "label(\"Source:\")", "styledTextWithLabel(\"Source:\")",
            "label(\"Filter strings:\")", "listWithLabel(\"Filter strings:\")", "label(\"Zoom:\")", "scaleWithLabel(\"Zoom:\")",
            "label(\"Position:\")", "sliderWithLabel(\"Position:\")", "label(\"Date:\")", "dateTimeWithLabel(\"Date:\")", "label(\"Projects:\")",
            "treeWithLabel(\"Projects:\")", "label(\"Rows:\")", "tableWithLabel(\"Rows:\")");
    }

    @Test
    public void testLabel_buttonsWithoutText() {
        List<ScopeEntry> scope = scope(label("Folder:"), target(LocatorBuilder.BUTTON, ""), label("Keep indentation:"),
            target(LocatorBuilder.CHECK_BOX, null), label("Keep indentation:"), target(LocatorBuilder.CHECK_BOX, "On"));
        assertLocators(scope, "label(\"Folder:\")", "buttonWithLabel(\"Folder:\")", "label(\"Keep indentation:\")",
            "checkBoxWithLabel(\"Keep indentation:\")", "label(\"Keep indentation:\", 1)", "checkBox(\"On\")");
    }

    @Test
    public void testTypeAndIndex() {
        List<ScopeEntry> scope = scope(target(LocatorBuilder.TREE), target(LocatorBuilder.TABLE), target(LocatorBuilder.TREE),
            target(LocatorBuilder.LIST), target(LocatorBuilder.STYLED_TEXT), target(LocatorBuilder.LINK, ""));
        assertLocators(scope, "tree()", "table()", "tree(1)", "list()", "styledText()", "link()");
    }

    /**
     * A checkbox, a radio or a toggle without text and label, a tab with an
     * image only and a tool item without text and tooltip have the form of
     * SWTBot with the index alone, which counts all widgets of the family.
     */
    @Test
    public void testTypeAndIndex_buttonsTabsAndToolItems() {
        List<ScopeEntry> scope = scope(target(LocatorBuilder.CHECK_BOX, "On"), target(LocatorBuilder.CHECK_BOX, ""), box(),
            target(LocatorBuilder.CHECK_BOX, null), target(LocatorBuilder.RADIO, ""), target(LocatorBuilder.TOGGLE_BUTTON, ""),
            target(LocatorBuilder.CTAB_ITEM, ""), target(LocatorBuilder.CTAB_ITEM, "General"), target(LocatorBuilder.CTAB_ITEM, ""),
            target(LocatorBuilder.TAB_ITEM, ""), tool(LocatorBuilder.TOOLBAR_BUTTON, "Run", null), tool(LocatorBuilder.TOOLBAR_BUTTON, "", ""),
            tool(LocatorBuilder.TOOLBAR_TOGGLE_BUTTON, "", null), tool(LocatorBuilder.TOOLBAR_RADIO_BUTTON, "", null),
            tool(LocatorBuilder.TOOLBAR_DROP_DOWN_BUTTON, "", null));
        assertLocators(scope, "checkBox(\"On\")", "checkBox(1)", null, "checkBox(2)", "radio()", "toggleButton()", "cTabItem()",
            "cTabItem(\"General\")", "cTabItem(2)", "tabItem()", "toolbarButton(\"Run\")", "toolbarButton(1)", "toolbarToggleButton()",
            "toolbarRadioButton()", "toolbarDropDownButton()");
        assertResolvesBack(scope);
    }

    @Test
    public void testToolItems_byStyle() {
        List<ScopeEntry> scope = scope(ScopeEntry.container(null), tool(LocatorBuilder.TOOLBAR_BUTTON, "Run", null),
            tool(LocatorBuilder.TOOLBAR_BUTTON, "", "Refresh"), tool(LocatorBuilder.TOOLBAR_TOGGLE_BUTTON, "", "Link with Editor"),
            tool(LocatorBuilder.TOOLBAR_TOGGLE_BUTTON, "Sync", null), tool(LocatorBuilder.TOOLBAR_RADIO_BUTTON, "", "Flat"),
            tool(LocatorBuilder.TOOLBAR_DROP_DOWN_BUTTON, "", "History"), tool(LocatorBuilder.TOOLBAR_BUTTON, "", "Refresh"),
            tool(LocatorBuilder.TOOLBAR_BUTTON, "", ""));
        assertLocators(scope, null, "toolbarButton(\"Run\")", "toolbarButtonWithTooltip(\"Refresh\")",
            "toolbarToggleButtonWithTooltip(\"Link with Editor\")", "toolbarToggleButton(\"Sync\")", "toolbarRadioButtonWithTooltip(\"Flat\")",
            "toolbarDropDownButtonWithTooltip(\"History\")", "toolbarButtonWithTooltip(\"Refresh\", 1)", "toolbarButton(3)");
    }

    @Test
    public void testTabs() {
        List<ScopeEntry> scope = scope(target(LocatorBuilder.CTAB_ITEM, "General"), target(LocatorBuilder.CTAB_ITEM, "&Advanced"),
            target(LocatorBuilder.TAB_ITEM, "Main"), target(LocatorBuilder.CTAB_ITEM, "General"));
        assertLocators(scope, "cTabItem(\"General\")", "cTabItem(\"Advanced\")", "tabItem(\"Main\")", "cTabItem(\"General\", 1)");
    }

    @Test
    public void testLink_keepsTheTags() {
        List<ScopeEntry> scope = scope(target(LocatorBuilder.LINK, "<a>Configure</a> the workspace"));
        assertLocators(scope, "link(\"<a>Configure</a> the workspace\")");
    }

    @Test
    public void testId() {
        List<ScopeEntry> scope = scope(label("Port:"), ScopeEntry.target(LocatorBuilder.TEXT, null, null, "iagentbridge.port"),
            ScopeEntry.container("x"), ScopeEntry.target(LocatorBuilder.BUTTON, "OK", null, "x"));
        assertLocators(scope, "label(\"Port:\")", "withId(\"iagentbridge.port\")", null, "withId(\"x\", 1)");
    }

    @Test
    public void testLpex() {
        List<ScopeEntry> scope = scope(target(LocatorBuilder.LPEX), box(), target(LocatorBuilder.LPEX));
        assertLocators(scope, "lpex()", null, "lpex(1)");
    }

    @Test
    public void testSash() {
        // A sash has no text: no label before it gives it a locator, only its
        // index among the sashes of the scope.
        List<ScopeEntry> scope = scope(label("Types:"), target(LocatorBuilder.SASH), box(), target(LocatorBuilder.TREE), target(LocatorBuilder.SASH));
        assertLocators(scope, "label(\"Types:\")", "sash()", null, "tree()", "sash(1)");
        assertNull(scope.get(1).getLabel());
        assertResolvesBack(scope);
        assertEquals(-1, LocatorBuilder.resolve(scope, "sash(2)"));
    }

    @Test
    public void testNoLocator() {
        // A label with a text has a locator, e.g. for a mark; an empty one not.
        List<ScopeEntry> scope = scope(ScopeEntry.other(null), box(), label(""));
        assertLocators(scope, null, null, null);
    }

    @Test
    public void testText_mnemonicTabAndEscapes() {
        List<ScopeEntry> scope = scope(target(LocatorBuilder.BUTTON, "Save && Exit"), target(LocatorBuilder.BUTTON, "&Open\tCtrl+O"),
            target(LocatorBuilder.BUTTON, "Say \"Hi\" \\ bye"), target(LocatorBuilder.BUTTON, "Line 1\nLine 2\r"));
        assertLocators(scope, "button(\"Save & Exit\")", "button(\"Open\")", "button(\"Say \\\"Hi\\\" \\\\ bye\")", "button(\"Line 1\\nLine 2\\r\")");
    }

    /**
     * SWTBot reads the text of a widget with a line feed for each CR LF
     * (WithText.getText replaces Text.DELIMITER), but takes the argument of a
     * locator as it is.
     */
    @Test
    public void testText_crLf() {
        List<ScopeEntry> scope = scope(label("Line 1\r\nLine 2:"), target(LocatorBuilder.TEXT), target(LocatorBuilder.BUTTON, "Run\r\n&now"));
        assertLocators(scope, "label(\"Line 1\\nLine 2:\")", "textWithLabel(\"Line 1\\nLine 2:\")", "button(\"Run\\nnow\")");
        assertEquals("Line 1\nLine 2:", scope.get(1).getLabel());
        assertResolvesBack(scope);
        assertEquals(-1, LocatorBuilder.resolve(scope, "textWithLabel(\"Line 1\\r\\nLine 2:\")"));
        assertEquals(-1, LocatorBuilder.resolve(scope, "button(\"Run\\r\\nnow\")"));
    }

    @Test
    public void testResolve_everyLocatorFindsItsEntry() {
        List<ScopeEntry> scope = scope(box(), label("&Port:"), label(""), target(LocatorBuilder.TEXT), label("Host name:"), label("*"),
            target(LocatorBuilder.TEXT), label("User:"), label("*"), target(LocatorBuilder.TEXT), target(LocatorBuilder.BUTTON, "&Browse..."),
            target(LocatorBuilder.BUTTON, "B&rowse..."), box(), label("Library:"), target(LocatorBuilder.TEXT), box(), label("Library:"),
            target(LocatorBuilder.TEXT), label("Type:"), target(LocatorBuilder.COMBO_BOX), target(LocatorBuilder.TEXT), target(LocatorBuilder.TREE),
            target(LocatorBuilder.TREE), tool(LocatorBuilder.TOOLBAR_TOGGLE_BUTTON, "", "Link"), tool(LocatorBuilder.TOOLBAR_BUTTON, "", "Link"),
            target(LocatorBuilder.CTAB_ITEM, "A"), target(LocatorBuilder.CTAB_ITEM, "A"), target(LocatorBuilder.LINK, "<a>x</a>"),
            ScopeEntry.target(LocatorBuilder.TEXT, null, null, "id"), target(LocatorBuilder.LPEX));
        int targets = 0;
        for (int i = 0; i < scope.size(); i++) {
            String locator = scope.get(i).getLocator();
            if (locator != null) {
                targets++;
                assertEquals(locator, i, LocatorBuilder.resolve(scope, locator));
            }
        }
        assertEquals("number of locators", 26, targets);
    }

    @Test
    public void testResolve_rulesOfSwtBot() {
        List<ScopeEntry> scope = scope(label("Type:"), target(LocatorBuilder.COMBO_BOX), target(LocatorBuilder.TEXT), label("Host:"), label("*"),
            target(LocatorBuilder.TEXT), label("User:"), label("*"), target(LocatorBuilder.TEXT));
        assertEquals("any earlier label counts", 2, LocatorBuilder.resolve(scope, "textWithLabel(\"Type:\")"));
        assertEquals("the first field after the first '*'", 5, LocatorBuilder.resolve(scope, "textWithLabel(\"*\")"));
        assertEquals(8, LocatorBuilder.resolve(scope, "textWithLabel(\"*\", 1)"));
        assertEquals("& is ignored on both sides", 2, LocatorBuilder.resolve(scope, "textWithLabel(\"T&ype:\")"));
        assertEquals(-1, LocatorBuilder.resolve(scope, "textWithLabel(\"Type:\", 3)"));
        assertEquals(-1, LocatorBuilder.resolve(scope, "button(\"OK\")"));
        assertEquals(2, LocatorBuilder.resolve(scope, "text()"));
        assertEquals(8, LocatorBuilder.resolve(scope, "text(2)"));
    }

    @Test
    public void testResolve_invalidLocator() {
        List<ScopeEntry> scope = scope(target(LocatorBuilder.BUTTON, "OK"));
        for (String locator : new String[] { "foo(\"OK\")", "button(", "button(\"OK\"", "button(OK)", "button(\"OK\", 1, 2)", "button(\"OK\", -1)",
            "textWithLabel()", "" }) {
            try {
                LocatorBuilder.resolve(scope, locator);
                fail("accepted: " + locator);
            } catch (IllegalArgumentException e) {
                // expected
            }
        }
    }

    /**
     * The tool bar of a view lies outside the root of the view. SWTBot finds
     * its items with the methods of the view (SWTBotWorkbenchPart, read): by
     * the tooltip as it is, the first item with that tooltip, whose style must
     * fit the method; no index, no id.
     */
    @Test
    public void testPartToolBar() {
        List<ScopeEntry> bar = partToolBar(box(), tool(LocatorBuilder.TOOLBAR_BUTTON, "", "Refresh"),
            tool(LocatorBuilder.TOOLBAR_TOGGLE_BUTTON, "", "Link with &Editor"), ScopeEntry.other(null),
            tool(LocatorBuilder.TOOLBAR_RADIO_BUTTON, "", "Flat"), tool(LocatorBuilder.TOOLBAR_DROP_DOWN_BUTTON, "Run", "History"),
            tool(LocatorBuilder.TOOLBAR_BUTTON, "", "Refresh"), tool(LocatorBuilder.TOOLBAR_BUTTON, "Text only", null),
            tool(LocatorBuilder.TOOLBAR_BUTTON, "", ""), ScopeEntry.target(LocatorBuilder.TOOLBAR_BUTTON, "", "Clear", "clear.id"));
        assertLocators(bar, null, "toolbarPushButton(\"Refresh\")", "toolbarToggleButton(\"Link with &Editor\")", null,
            "toolbarRadioButton(\"Flat\")", "toolbarDropDownButton(\"History\")", null, null, null, "toolbarPushButton(\"Clear\")");
        assertNull(bar.get(1).getLabel());
    }

    @Test
    public void testResolvePartToolBar() {
        List<ScopeEntry> bar = partToolBar(box(), tool(LocatorBuilder.TOOLBAR_BUTTON, "", "Refresh"),
            tool(LocatorBuilder.TOOLBAR_TOGGLE_BUTTON, "", "Link"), tool(LocatorBuilder.TOOLBAR_BUTTON, "", "Link"),
            tool(LocatorBuilder.TOOLBAR_DROP_DOWN_BUTTON, "", "History"));
        assertEquals(1, LocatorBuilder.resolvePartToolBar(bar, "toolbarPushButton(\"Refresh\")"));
        assertEquals(2, LocatorBuilder.resolvePartToolBar(bar, "toolbarToggleButton(\"Link\")"));
        assertEquals("the first item with the tooltip, then its style", -1, LocatorBuilder.resolvePartToolBar(bar, "toolbarPushButton(\"Link\")"));
        assertEquals(4, LocatorBuilder.resolvePartToolBar(bar, "toolbarDropDownButton(\"History\")"));
        assertEquals(-1, LocatorBuilder.resolvePartToolBar(bar, "toolbarPushButton(\"Missing\")"));
        assertEquals("the tooltip as it is", -1, LocatorBuilder.resolvePartToolBar(bar, "toolbarPushButton(\"Re&fresh\")"));
        for (String locator : new String[] { "toolbarPushButton(\"Refresh\", 1)", "toolbarButton(\"Refresh\")", "button(\"OK\")",
            "toolbarPushButton()", "toolbarButtonWithTooltip(\"Refresh\")", "withId(\"x\")", "" }) {
            try {
                LocatorBuilder.resolvePartToolBar(bar, locator);
                fail("accepted: " + locator);
            } catch (IllegalArgumentException e) {
                assertEquals("'" + locator + "' is no locator of the UI tools.", e.getMessage());
            }
        }
    }

    /**
     * The tool item of the view menu of a view lies in a tool bar of its own;
     * in the scope of the tool bar of the view it is viewMenu(), the method of
     * SWTBot's view, without text, index and tooltip.
     */
    @Test
    public void testViewMenu() {
        List<ScopeEntry> bar = partToolBar(box(), tool(LocatorBuilder.VIEW_MENU, "", "View Menu"), tool(LocatorBuilder.VIEW_MENU, "", "View Menu"));
        assertLocators(bar, null, "viewMenu()", null);
        assertEquals(1, LocatorBuilder.resolvePartToolBar(bar, "viewMenu()"));
        assertEquals(-1, LocatorBuilder.resolvePartToolBar(partToolBar(box(), tool(LocatorBuilder.TOOLBAR_BUTTON, "", "View Menu")), "viewMenu()"));
        assertEquals("the tooltip is no view menu", -1, LocatorBuilder.resolvePartToolBar(bar, "toolbarPushButton(\"View Menu\")"));
        for (String locator : new String[] { "viewMenu(\"View Menu\")", "viewMenu(1)" }) {
            try {
                LocatorBuilder.resolvePartToolBar(bar, locator);
                fail("accepted: " + locator);
            } catch (IllegalArgumentException e) {
                assertEquals("'" + locator + "' is no locator of the UI tools.", e.getMessage());
            }
        }

        assertTrue(LocatorBuilder.isViewMenu("viewMenu()"));
        assertTrue(LocatorBuilder.isViewMenu(" viewMenu() "));
        for (String locator : new String[] { null, "", "viewMenu(1)", "viewMenu(\"x\")", "toolbarPushButton(\"View Menu\")", "viewMenu(" }) {
            assertFalse(locator, LocatorBuilder.isViewMenu(locator));
        }

        List<ScopeEntry> elsewhere = Arrays.asList(box(), tool(LocatorBuilder.VIEW_MENU, "", "View Menu"));
        LocatorBuilder.build(elsewhere);
        assertNull("only the tool bar of a view has viewMenu()", elsewhere.get(1).getLocator());
        try {
            LocatorBuilder.resolve(elsewhere, "viewMenu()");
            fail("accepted viewMenu() outside of the tool bar of a view");
        } catch (IllegalArgumentException e) {
            assertEquals("'viewMenu()' is no locator of the UI tools.", e.getMessage());
        }
    }

    private static List<ScopeEntry> partToolBar(ScopeEntry... anEntries) {
        List<ScopeEntry> entries = Arrays.asList(anEntries);
        LocatorBuilder.buildPartToolBar(entries);
        return entries;
    }

    /**
     * Asserts, that every locator of a scope finds its entry.
     */
    private static void assertResolvesBack(List<ScopeEntry> aScope) {
        for (int i = 0; i < aScope.size(); i++) {
            String locator = aScope.get(i).getLocator();
            if (locator != null) {
                assertEquals(locator, i, LocatorBuilder.resolve(aScope, locator));
            }
        }
    }

    /**
     * Labels and groups get a locator, so that an image can mark them (phase
     * 6): label("...") and clabel("...") like SWTBot 3.1.0 (widgetOfType and
     * withMnemonic), group("...") as a form of the UI tools, which SWTBot does
     * not know. The index counts the widgets of the family with the same text.
     * Labels without text have none; a label still names the field after it.
     */
    @Test
    public void testLabelsAndGroups() {
        List<ScopeEntry> scope = scope(group("&Debug"), labelOf(LocatorBuilder.LABEL, "&Port:"), target(LocatorBuilder.TEXT),
            labelOf(LocatorBuilder.LABEL, "The setting is forwarded."), labelOf(LocatorBuilder.CLABEL, "Status"), labelOf(LocatorBuilder.LABEL, ""),
            group("Debug"), labelOf(LocatorBuilder.LABEL, "Port:"), target(LocatorBuilder.TEXT), group(""));
        assertLocators(scope, "group(\"Debug\")", "label(\"Port:\")", "textWithLabel(\"Port:\")", "label(\"The setting is forwarded.\")", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            "clabel(\"Status\")", null, "group(\"Debug\", 1)", "label(\"Port:\", 1)", "textWithLabel(\"Port:\", 1)", null); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertResolvesBack(scope);
    }

    @Test
    public void testLabelsAndGroups_id() {
        List<ScopeEntry> scope = scope(ScopeEntry.label(LocatorBuilder.LABEL, "Note", "iagentbridge.note"), //$NON-NLS-1$ //$NON-NLS-2$
            ScopeEntry.container(LocatorBuilder.GROUP, "Debug", "iagentbridge.debug")); //$NON-NLS-1$ //$NON-NLS-2$
        assertLocators(scope, "withId(\"iagentbridge.note\")", "withId(\"iagentbridge.debug\")"); //$NON-NLS-1$ //$NON-NLS-2$
        assertResolvesBack(scope);
    }

    private static void assertLocators(List<ScopeEntry> aScope, String... aLocators) {
        List<String> actual = new ArrayList<>();
        for (ScopeEntry entry : aScope) {
            actual.add(entry.getLocator());
        }
        assertEquals(Arrays.asList(aLocators), actual);
    }

    private static List<ScopeEntry> scope(ScopeEntry... anEntries) {
        List<ScopeEntry> entries = Arrays.asList(anEntries);
        LocatorBuilder.build(entries);
        return entries;
    }

    private static ScopeEntry label(String aText) {
        return ScopeEntry.label(LocatorBuilder.LABEL, aText, null);
    }

    private static ScopeEntry labelOf(String aFamily, String aText) {
        return ScopeEntry.label(aFamily, aText, null);
    }

    private static ScopeEntry group(String aText) {
        return ScopeEntry.container(LocatorBuilder.GROUP, aText, null);
    }

    private static ScopeEntry box() {
        return ScopeEntry.container(null);
    }

    private static ScopeEntry target(String aFamily) {
        return ScopeEntry.target(aFamily, null, null, null);
    }

    private static ScopeEntry target(String aFamily, String aText) {
        return ScopeEntry.target(aFamily, aText, null, null);
    }

    private static ScopeEntry tool(String aFamily, String aText, String aTooltip) {
        return ScopeEntry.target(aFamily, aText, aTooltip, null);
    }
}
