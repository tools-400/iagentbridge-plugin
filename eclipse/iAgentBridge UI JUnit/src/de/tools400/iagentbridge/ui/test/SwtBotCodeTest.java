/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.SwtBotCode;

/**
 * ui_journal with the format 'swtbot' turns the journal into the body of a test
 * method of SWTBot 3.1.0, with the imports and helper methods, that the body
 * needs: one bot per scope, setText with the helper typed() instead of keys, no
 * activate(); every line of the table in section 7 of the plan of phase 4. What
 * SWTBot cannot do becomes a comment with the step.
 */
public class SwtBotCodeTest {

    private static final String DIALOG = "shell(\"Benutzervorgaben\").bot()"; //$NON-NLS-1$
    private static final String IN_DIALOG = "bot.shell(\"Benutzervorgaben\").bot()."; //$NON-NLS-1$
    private static final String VIEW_ID = "org.eclipse.rse.ui.view.systemView"; //$NON-NLS-1$
    private static final String VIEW = "viewById(\"" + VIEW_ID + "\").bot()"; //$NON-NLS-1$ //$NON-NLS-2$
    private static final String IN_VIEW = "bot.viewById(\"" + VIEW_ID + "\").bot()."; //$NON-NLS-1$ //$NON-NLS-2$

    @Test
    public void testClick() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_click", "{\"ref\":\"w1\"}", inDialog("button", "Anwenden", "button(\"Anwenden\")"));
        ok(journal, "ui_click", "{\"ref\":\"w2\"}", inDialog("checkbox", "Benutzer-ID speichern", "checkBox(\"Benutzer-ID speichern\")"));
        ok(journal, "ui_click", "{\"ref\":\"w3\"}", inDialog("radio", "Im Vordergrund", "radio(\"Im Vordergrund\")"));
        ok(journal, "ui_click", "{\"ref\":\"w4\"}", inDialog("toggle", "Fett", "toggleButton(\"Fett\")"));
        ok(journal, "ui_click", "{\"ref\":\"w5\"}", inDialog("link", "<a>Proxy</a> einstellen", "link(\"<a>Proxy</a> einstellen\")"));
        ok(journal, "ui_click", "{\"ref\":\"w6\"}", inDialog("tab", "Erweitert", "cTabItem(\"Erweitert\")"));
        ok(journal, "ui_click", "{\"ref\":\"w7\"}", inDialog("tab", "Allgemein", "tabItem(\"Allgemein\")"));
        ok(journal, "ui_click", "{\"ref\":\"w8\"}", inDialog("toolitem", null, "toolbarDropDownButtonWithTooltip(\"Ausführen\")"));
        ok(journal, "ui_click", "{\"ref\":\"w9\"}", JournalTarget.of("toolitem", null).inShell("RDi").inScope("viewById(\"" + VIEW_ID + "\")")
            .withLocator("toolbarPushButton(\"Neue Verbindung\")"));
        ok(journal, "ui_click", "{\"ref\":\"w10\",\"double\":true}", inView("item", "Lokal", "tree()").withPath(Arrays.asList("Lokal")));
        ok(journal, "ui_click", "{\"ref\":\"w11\"}", inDialog("item", "UI-Tools", "tree()").withPath(Arrays.asList("iAgentBridge", "UI-Tools")));
        ok(journal, "ui_click", "{\"ref\":\"w12\"}", inDialog("row", "Zeile 1", "table()").withPath(Arrays.asList("Zeile 1")));
        ok(journal, "ui_click", "{\"ref\":\"w13\",\"double\":true}", inDialog("row", "Zeile 2", "table(1)").withPath(Arrays.asList("Zeile 2")));
        ok(journal, "ui_click", "{\"ref\":\"w14\"}", inDialog("text", null, "textWithLabel(\"Port:\")"));

        assertEquals(Arrays.asList( //
            IN_DIALOG + "button(\"Anwenden\").click();", //
            IN_DIALOG + "checkBox(\"Benutzer-ID speichern\").click();", //
            IN_DIALOG + "radio(\"Im Vordergrund\").click();", //
            IN_DIALOG + "toggleButton(\"Fett\").click();", //
            IN_DIALOG + "link(\"<a>Proxy</a> einstellen\").click();", //
            IN_DIALOG + "cTabItem(\"Erweitert\").activate();", //
            IN_DIALOG + "tabItem(\"Allgemein\").activate();", //
            IN_DIALOG + "toolbarDropDownButtonWithTooltip(\"Ausführen\").click();", //
            "bot.viewById(\"" + VIEW_ID + "\").toolbarPushButton(\"Neue Verbindung\").click();", //
            IN_VIEW + "tree().getTreeItem(\"Lokal\").doubleClick();", //
            "treeItem(" + IN_DIALOG + "tree(), \"iAgentBridge\", \"UI-Tools\").select();", //
            IN_DIALOG + "table().getTableItem(\"Zeile 1\").select();", //
            IN_DIALOG + "table(1).getTableItem(\"Zeile 2\").doubleClick();", //
            "// not in SWTBot: no click for textWithLabel(\"Port:\"): {\"tool\":\"ui_click\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"textWithLabel(\\\"Port:\\\")\"}"),
            statements(journal));
    }

    @Test
    public void testType() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_type", "{\"ref\":\"w1\",\"text\":\"8080\"}", inDialog("text", null, "textWithLabel(\"Port:\")"));
        ok(journal, "ui_type", "{\"ref\":\"w2\",\"text\":\"C:\\\\temp \\\"x\\\"\",\"submit\":true}", inDialog("text", null, "text(1)"));
        ok(journal, "ui_type", "{\"ref\":\"w3\",\"text\":\"15\"}", inDialog("spinner", null, "spinnerWithLabel(\"Zeit:\")"));
        ok(journal, "ui_type", "{\"ref\":\"w4\",\"text\":\"DEMO400\"}", inDialog("combo", null, "comboBoxWithLabel(\"Host:\")"));
        ok(journal, "ui_type", "{\"ref\":\"w5\",\"text\":\"x\"}", inDialog("ccombo", null, "ccomboBox()"));
        ok(journal, "ui_type", "{\"ref\":\"w6\",\"text\":\"abc\",\"clear\":false}", inDialog("text", null, "text(2)"));
        ok(journal, "ui_type", "{\"ref\":\"w7\",\"text\":\"zwei\"}",
            JournalTarget.of("styledtext", null).inShell("RDi").inScope("editorByTitle(\"hello.txt\").bot()").withLocator("styledText()"));

        assertEquals(Arrays.asList( //
            IN_DIALOG + "textWithLabel(\"Port:\").setText(\"8080\");", //
            "typed(" + IN_DIALOG + "textWithLabel(\"Port:\"), \"8080\");", //
            IN_DIALOG + "text(1).setText(\"C:\\\\temp \\\"x\\\"\");", //
            "typed(" + IN_DIALOG + "text(1), \"C:\\\\temp \\\"x\\\"\");", //
            "submit(" + IN_DIALOG + "text(1));", //
            IN_DIALOG + "spinnerWithLabel(\"Zeit:\").setSelection(15);", //
            "typed(" + IN_DIALOG + "spinnerWithLabel(\"Zeit:\"), \"15\");", //
            IN_DIALOG + "comboBoxWithLabel(\"Host:\").setText(\"DEMO400\");", //
            "typed(" + IN_DIALOG + "comboBoxWithLabel(\"Host:\"), \"DEMO400\");", //
            IN_DIALOG + "ccomboBox().setText(\"x\");", //
            "typed(" + IN_DIALOG + "ccomboBox(), \"x\");", //
            "// not in SWTBot: no insert at the cursor: {\"tool\":\"ui_type\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"text(2)\",\"text\":\"abc\",\"clear\":false}", //
            "bot.editorByTitle(\"hello.txt\").bot().styledText().setText(\"zwei\");", //
            "typed(bot.editorByTitle(\"hello.txt\").bot().styledText(), \"zwei\");"), statements(journal));
    }

    @Test
    public void testSelect() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_select", "{\"ref\":\"w1\",\"values\":[\"IBM i\"]}", inDialog("combo", null, "comboBoxWithLabel(\"Typ:\")"));
        ok(journal, "ui_select", "{\"ref\":\"w2\",\"values\":[\"IBM i\"]}", inDialog("ccombo", null, "ccomboBox(1)"));
        ok(journal, "ui_select", "{\"ref\":\"w3\",\"values\":[\"a\",\"b\"]}", inDialog("list", null, "list()"));
        ok(journal, "ui_select", "{\"ref\":\"w4\",\"values\":[\"Zeile 1\"]}", inDialog("table", null, "table()"));
        ok(journal, "ui_select", "{\"ref\":\"w5\",\"values\":[\"iAgentBridge > UI-Tools\"]}",
            inDialog("item", "UI-Tools", "tree()").withPath(Arrays.asList("iAgentBridge", "UI-Tools")));
        ok(journal, "ui_select", "{\"ref\":\"w6\",\"values\":[\"Allgemein\",\"A \\\\> B > C\"]}", inDialog("item", "Allgemein", "tree()"));

        assertEquals(Arrays.asList( //
            IN_DIALOG + "comboBoxWithLabel(\"Typ:\").setSelection(\"IBM i\");", //
            IN_DIALOG + "ccomboBox(1).setSelection(\"IBM i\");", //
            IN_DIALOG + "list().select(\"a\", \"b\");", //
            IN_DIALOG + "table().select(\"Zeile 1\");", //
            "treeItem(" + IN_DIALOG + "tree(), \"iAgentBridge\", \"UI-Tools\").select();", //
            IN_DIALOG + "tree().select(" + IN_DIALOG + "tree().getTreeItem(\"Allgemein\"), treeItem(" + IN_DIALOG + "tree(), \"A > B\", \"C\"));"),
            statements(journal));
    }

    @Test
    public void testCheck() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_check", "{\"ref\":\"w1\",\"checked\":true}", inDialog("checkbox", "A", "checkBox(\"A\")"));
        ok(journal, "ui_check", "{\"ref\":\"w2\",\"checked\":false}", inDialog("checkbox", "A", "checkBox(\"A\")"));
        ok(journal, "ui_check", "{\"ref\":\"w3\",\"checked\":true}", inDialog("radio", "B", "radio(\"B\")"));
        ok(journal, "ui_check", "{\"ref\":\"w4\",\"checked\":true}", inDialog("toggle", "C", "toggleButton(\"C\")"));
        ok(journal, "ui_check", "{\"ref\":\"w5\",\"checked\":false}", inDialog("toggle", "C", "toggleButton(\"C\")"));
        ok(journal, "ui_check", "{\"ref\":\"w6\",\"checked\":true}", inView("item", "Lokal", "tree()").withPath(Arrays.asList("Lokal")));
        ok(journal, "ui_check", "{\"ref\":\"w7\",\"checked\":false}", inDialog("row", "Zeile 1", "table()").withPath(Arrays.asList("Zeile 1")));
        ok(journal, "ui_check", "{\"ref\":\"w8\",\"checked\":false}", inDialog("radio", "B", "radio(\"B\")"));

        assertEquals(Arrays.asList( //
            IN_DIALOG + "checkBox(\"A\").select();", //
            IN_DIALOG + "checkBox(\"A\").deselect();", //
            IN_DIALOG + "radio(\"B\").click();", //
            IN_DIALOG + "toggleButton(\"C\").press();", //
            IN_DIALOG + "toggleButton(\"C\").unpress();", //
            IN_VIEW + "tree().getTreeItem(\"Lokal\").check();", //
            IN_DIALOG + "table().getTableItem(\"Zeile 1\").uncheck();", //
            "// not in SWTBot: no uncheck for radio(\"B\"): {\"tool\":\"ui_check\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"radio(\\\"B\\\")\",\"checked\":false}"),
            statements(journal));
    }

    /**
     * SWTBot has no sash: the helpers find it by the scope and the index of its
     * locator; a step without weights, a sash without its index and another
     * target become comments.
     */
    @Test
    public void testResize() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_expect", "{\"ref\":\"w1\",\"weights\":[237,762]}", inDialog("sash", null, "sash()"));
        ok(journal, "ui_resize", "{\"ref\":\"w1\",\"weights\":[262,738]}", inDialog("sash", null, "sash()"));
        ok(journal, "ui_resize", "{\"ref\":\"w2\",\"weights\":[100,200,700]}", inWindow("sash", null).withLocator("sash(1)"));
        ok(journal, "ui_resize", "{\"ref\":\"w1\",\"by\":40}", inDialog("sash", null, "sash()"));
        ok(journal, "ui_resize", "{\"ref\":\"w3\",\"weights\":[1,2]}", inDialog("tree", null, "tree()"));
        ok(journal, "ui_expect", "{\"ref\":\"w1\",\"state\":[\"disabled\"]}", inDialog("sash", null, "sash()"));
        ok(journal, "ui_expect", "{\"ref\":\"w3\",\"weights\":[1,2]}", inDialog("tree", null, "tree()"));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList( //
            "assertArrayEquals(new int[] { 237, 762 }, weights(bot.shell(\"Benutzervorgaben\").bot(), 0));", //
            "setWeights(bot.shell(\"Benutzervorgaben\").bot(), 0, 262, 738);", //
            "setWeights(workbench().bot(), 1, 100, 200, 700);", //
            "// not in SWTBot: no weights for sash(): {\"tool\":\"ui_resize\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"sash()\",\"by\":40}",
            "// not in SWTBot: no weights for tree(): {\"tool\":\"ui_resize\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"tree()\",\"weights\":[1,2]}",
            "// not in SWTBot: only the weights of a sash: {\"tool\":\"ui_expect\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"sash()\",\"state\":[\"disabled\"]}",
            "// not in SWTBot: no weights of tree(): {\"tool\":\"ui_expect\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"tree()\",\"weights\":[1,2]}"),
            statements(code));
        assertEquals(Arrays.asList("workbench", "setWeights", "weights"), code.getHelpers());
        assertTrue(code.getImports().contains("import static org.eclipse.swtbot.swt.finder.matchers.WidgetMatcherFactory.widgetOfType;"));
        assertTrue(code.getImports().contains("import static org.junit.Assert.assertArrayEquals;"));
        assertTrue(code.getImports().contains("import org.eclipse.swt.custom.SashForm;"));
        assertTrue(code.getImports().contains("import org.eclipse.swt.widgets.Sash;"));
        assertTrue(code.getImports().contains("import org.eclipse.swtbot.swt.finder.results.Result;"));
        String text = code.getText();
        assertTrue(text, text.contains("\n    private static void setWeights(SWTBot aBot, int anIndex, final int... aWeights) {\n"));
        assertTrue(text, text.contains("\n    private static int[] weights(SWTBot aBot, int anIndex) {\n"));
    }

    @Test
    public void testMenu() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_menu", "{\"path\":\"Datei > Neu\"}", JournalTarget.of("menu", "Datei > Neu").inShell("Benutzervorgaben").inScope(DIALOG));
        ok(journal, "ui_menu", "{\"path\":\"Fenster > Benutzervorgaben\"}",
            JournalTarget.of("menu", "Fenster > Benutzervorgaben").inShell("RDi").inScope("workbench()"));
        ok(journal, "ui_menu", "{\"ref\":\"w3\",\"path\":\"Neu > Verbindung...\"}",
            inView("item", "DEMO400", "tree()").withPath(Arrays.asList("DEMO400")));
        ok(journal, "ui_menu", "{\"ref\":\"w4\",\"path\":\"Kopieren\"}", inDialog("text", null, "text(1)"));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList( //
            "bot.shell(\"Benutzervorgaben\").menu().menu(\"Datei\", \"Neu\").click();", //
            "workbench().menu().menu(\"Fenster\", \"Benutzervorgaben\").click();", //
            IN_VIEW + "tree().getTreeItem(\"DEMO400\").contextMenu().menu(\"Neu\", \"Verbindung...\").click();", //
            IN_DIALOG + "text(1).contextMenu().menu(\"Kopieren\").click();"), statements(code));
        assertEquals(Arrays.asList("SWTBot compares the texts of menu items exactly, without '&' and shortcut, but with '...' at the end, "
            + "which ui_menu ignores: check the texts of the menus."), code.getNotes());
    }

    /**
     * The view menu of a view: viewMenu() of SWTBot's view is the menu, so a
     * step of ui_menu calls menu() on it; any other step on the tool item
     * becomes a comment.
     */
    @Test
    public void testViewMenu() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        JournalTarget viewMenu = JournalTarget.of("toolitem", "View Menu").inShell("RDi").inScope("viewById(\"" + VIEW_ID + "\")")
            .withLocator("viewMenu()").withPath(Arrays.asList("View Menu"));
        ok(journal, "ui_menu", "{\"ref\":\"w8\",\"path\":\"Filter > Profile\"}", viewMenu);
        ok(journal, "ui_expect", "{\"ref\":\"w8\",\"state\":\"not disabled\"}", viewMenu);

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        List<String> statements = statements(code);
        assertEquals("bot.viewById(\"" + VIEW_ID + "\").viewMenu().menu(\"Filter\", \"Profile\").click();", statements.get(0));
        assertTrue(statements.get(1),
            statements.get(1).startsWith("// not in SWTBot: the tool item of a view menu - SWTBot's viewMenu() returns the menu: "));
        assertEquals(2, statements.size());
        assertTrue(code.getNotes().toString(), code.getNotes().contains("#2 ui_expect: not in SWTBot - the code has a comment instead."));
    }

    @Test
    public void testKey() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_key", "{\"keys\":\"ESC\"}", JournalTarget.of("shell", "Benutzervorgaben").inShell("Benutzervorgaben").inScope(DIALOG));
        ok(journal, "ui_key", "{\"keys\":\"ENTER\"}", inDialog("button", "OK", "button(\"OK\")"));
        ok(journal, "ui_key", "{\"ref\":\"w3\",\"keys\":\"Ctrl+S\"}",
            JournalTarget.of("styledtext", null).inShell("RDi").inScope("editorByTitle(\"hello.txt\").bot()").withLocator("styledText()"));
        ok(journal, "ui_key", "{\"keys\":\"ESC\"}", JournalTarget.of("shell", "RDi").inShell("RDi").inScope("workbench()"));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList( //
            "bot.shell(\"Benutzervorgaben\").close();", //
            "defaultButton(bot.shell(\"Benutzervorgaben\")).click();", //
            "// not in SWTBot: keys to a widget - the code sends no keys: {\"tool\":\"ui_key\",\"scope\":\"editorByTitle(\\\"hello.txt\\\").bot()\","
                + "\"locator\":\"styledText()\",\"keys\":\"Ctrl+S\"}", //
            "// not in SWTBot: ESC outside of a dialog: {\"tool\":\"ui_key\",\"scope\":\"workbench()\",\"keys\":\"ESC\"}"), statements(code));
        assertEquals(
            Arrays.asList("#3 ui_key: not in SWTBot - the code has a comment instead.", "#4 ui_key: not in SWTBot - the code has a comment instead."),
            code.getNotes());
    }

    /**
     * SWTBot cannot operate a native menu: the step, that opened it, and the
     * steps with 'nativeMenu' become comments. ESC on a native menu in a dialog
     * does not become close() of the dialog.
     */
    @Test
    public void testNativeMenu() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        JournalEntry opening = journal.add("ui_command", "{\"id\":\"org.eclipse.ui.window.showSystemMenu\"}",
            inWindow("command", "org.eclipse.ui.window.showSystemMenu"));
        opening.setResult(JournalEntry.OK);
        opening.markOpenedNativeMenu();
        ok(journal, "ui_menu", "{\"path\":\"Maximize\",\"nativeMenu\":true}", inWindow(JournalTarget.TYPE_NATIVE_MENU, "Maximize"));
        ok(journal, "ui_key", "{\"keys\":\"ESC\",\"nativeMenu\":true}",
            JournalTarget.of(JournalTarget.TYPE_NATIVE_MENU, "ESC").inShell("Benutzervorgaben").inScope(DIALOG));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList( //
            "// not in SWTBot: a step, that opens a native menu - SWTBot cannot operate it: "
                + "{\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"org.eclipse.ui.window.showSystemMenu\"}", //
            "// not in SWTBot: a native menu - SWTBot cannot operate it: {\"tool\":\"ui_menu\",\"scope\":\"workbench()\",\"path\":\"Maximize\","
                + "\"nativeMenu\":true}", //
            "// not in SWTBot: a native menu - SWTBot cannot operate it: {\"tool\":\"ui_key\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"keys\":\"ESC\",\"nativeMenu\":true}"),
            statements(code));
        assertEquals(3, code.getNotes().size());
    }

    @Test
    public void testCommand() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_command", "{\"id\":\"org.eclipse.ui.window.preferences\"}", inWindow("command", "org.eclipse.ui.window.preferences"));
        ok(journal, "ui_command",
            "{\"id\":\"org.eclipse.ui.views.showView\",\"parameters\":{\"org.eclipse.ui.views.showView.viewId\":\"org.eclipse.ui.views.ProblemView\"}}",
            inWindow("command", "org.eclipse.ui.views.showView"));

        assertEquals(
            Arrays.asList( //
                "command(\"org.eclipse.ui.window.preferences\");", //
                "command(\"org.eclipse.ui.views.showView\", \"org.eclipse.ui.views.showView.viewId\", \"org.eclipse.ui.views.ProblemView\");"),
            statements(journal));
    }

    @Test
    public void testWait() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_wait", "{\"shell\":\"Benutzervorgaben\"}", JournalTarget.of("shell", "Benutzervorgaben").inShell("RDi"));
        ok(journal, "ui_wait", "{\"gone\":\"Benutzervorgaben\",\"timeoutSeconds\":20}", JournalTarget.of("gone", "Benutzervorgaben").inShell("RDi"));
        ok(journal, "ui_wait", "{\"text\":\"fertig\"}", JournalTarget.of("text", "fertig").inShell("RDi"));
        ok(journal, "ui_wait", "{\"jobsIdle\":true,\"timeoutSeconds\":30}", JournalTarget.of("jobsIdle", null).inShell("RDi"));

        assertEquals(Arrays.asList( //
            "waitForShell(\"Benutzervorgaben\", true, 10000);", //
            "waitForShell(\"Benutzervorgaben\", false, 20000);", //
            "waitForText(\"fertig\", 10000);", //
            "waitForJobs(30000);"), statements(journal));
    }

    @Test
    public void testExpect() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_expect", "{\"ref\":\"w1\",\"state\":[\"selected\"]}", inDialog("radio", "Im Hintergrund", "radio(\"Im Hintergrund\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w2\",\"state\":\"not selected\"}", inDialog("radio", "Im Vordergrund", "radio(\"Im Vordergrund\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w3\",\"state\":[\"selected\",\"not disabled\"]}", inDialog("checkbox", "A", "checkBox(\"A\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w4\",\"state\":[\"selected\"]}", inDialog("toggle", "C", "toggleButton(\"C\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w5\",\"text\":\"OK\",\"state\":[\"disabled\"]}", inDialog("button", "OK", "button(1)"));
        ok(journal, "ui_expect", "{\"ref\":\"w6\",\"value\":\"8080\"}", inDialog("text", null, "textWithLabel(\"Port:\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w7\",\"value\":\"80\",\"contains\":true}", inDialog("combo", null, "comboBox()"));
        ok(journal, "ui_expect", "{\"ref\":\"w8\",\"value\":\"15\"}", inDialog("spinner", null, "spinner()"));
        ok(journal, "ui_expect", "{\"ref\":\"w9\",\"state\":[\"checked\",\"expanded\"]}",
            inView("item", "Lokal", "tree()").withPath(Arrays.asList("Lokal")));
        ok(journal, "ui_expect", "{\"ref\":\"w10\",\"state\":[\"collapsed\"]}", inView("item", "Lokal", "tree()").withPath(Arrays.asList("Lokal")));
        ok(journal, "ui_expect", "{\"ref\":\"w11\",\"text\":\"Zeile\",\"contains\":true,\"state\":[\"not checked\"]}",
            inDialog("row", "Zeile 1", "table()").withPath(Arrays.asList("Zeile 1")));
        ok(journal, "ui_expect", "{\"ref\":\"w12\",\"state\":[\"selected\"]}", inDialog("tab", "Erweitert", "cTabItem(\"Erweitert\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w13\",\"state\":[\"default\"]}", inDialog("button", "OK", "button(\"OK\")"));
        ok(journal, "ui_expect", "{\"shell\":\"Benutzervorgaben\"}", JournalTarget.of("shell", "Benutzervorgaben").inShell("RDi"));
        ok(journal, "ui_expect", "{\"gone\":\"Benutzervorgaben\"}", JournalTarget.of("gone", "Benutzervorgaben").inShell("RDi"));

        assertEquals(Arrays.asList( //
            "assertTrue(" + IN_DIALOG + "radio(\"Im Hintergrund\").isSelected());", //
            "assertFalse(" + IN_DIALOG + "radio(\"Im Vordergrund\").isSelected());", //
            "assertTrue(" + IN_DIALOG + "checkBox(\"A\").isChecked());", //
            "assertTrue(" + IN_DIALOG + "checkBox(\"A\").isEnabled());", //
            "assertTrue(" + IN_DIALOG + "toggleButton(\"C\").isPressed());", //
            "assertEquals(\"OK\", withoutMnemonic(" + IN_DIALOG + "button(1).getText()));", //
            "assertFalse(" + IN_DIALOG + "button(1).isEnabled());", //
            "assertEquals(\"8080\", " + IN_DIALOG + "textWithLabel(\"Port:\").getText());", //
            "assertTrue(" + IN_DIALOG + "comboBox().getText().contains(\"80\"));", //
            "assertEquals(\"15\", String.valueOf(" + IN_DIALOG + "spinner().getSelection()));", //
            "assertTrue(" + IN_VIEW + "tree().getTreeItem(\"Lokal\").isChecked());", //
            "assertTrue(" + IN_VIEW + "tree().getTreeItem(\"Lokal\").isExpanded());", //
            "assertFalse(" + IN_VIEW + "tree().getTreeItem(\"Lokal\").isExpanded());", //
            "assertTrue(" + IN_DIALOG + "table().getTableItem(\"Zeile 1\").getText().contains(\"Zeile\"));", //
            "assertFalse(" + IN_DIALOG + "table().getTableItem(\"Zeile 1\").isChecked());", //
            "assertTrue(" + IN_DIALOG + "cTabItem(\"Erweitert\").isActive());", //
            "// not in SWTBot: state 'default': {\"tool\":\"ui_expect\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"button(\\\"OK\\\")\",\"state\":[\"default\"]}", //
            "waitForShell(\"Benutzervorgaben\", true, 10000);", //
            "waitForShell(\"Benutzervorgaben\", false, 10000);"), statements(journal));
    }

    /**
     * Review H1.17: labels have locators of their own like in SWTBot, also by
     * their ID; a group SWTBot does not find by its text.
     */
    @Test
    public void testLabelsAndGroups() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_expect", "{\"ref\":\"w1\",\"text\":\"Port:\"}", inDialog("label", "Port:", "label(\"Port:\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w2\",\"text\":\"Hinweis\"}", inDialog("clabel", "Hinweis", "clabel(\"Hinweis\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w3\",\"text\":\"Port:\"}", inDialog("label", "Port:", "withId(\"port.label\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w4\",\"text\":\"Hinweis\"}", inDialog("clabel", "Hinweis", "withId(\"note\")"));
        ok(journal, "ui_expect", "{\"ref\":\"w5\",\"text\":\"Debug:\"}", inDialog("group", "Debug:", "group(\"Debug:\")"));

        assertEquals(
            Arrays.asList( //
                "assertEquals(\"Port:\", withoutMnemonic(" + IN_DIALOG + "label(\"Port:\").getText()));", //
                "assertEquals(\"Hinweis\", withoutMnemonic(" + IN_DIALOG + "clabel(\"Hinweis\").getText()));", //
                "assertEquals(\"Port:\", withoutMnemonic(" + IN_DIALOG + "labelWithId(\"port.label\").getText()));", //
                "assertEquals(\"Hinweis\", withoutMnemonic(" + IN_DIALOG + "clabelWithId(\"note\").getText()));", //
                "// not in SWTBot: a group, which SWTBot does not find by its text: {\"tool\":\"ui_expect\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                    + "\"locator\":\"group(\\\"Debug:\\\")\",\"text\":\"Debug:\"}"), //
            statements(journal));
    }

    /**
     * ui_expect takes the title of a shell without the blanks around it, as
     * ui_replay does: the code waits for the same shell.
     */
    @Test
    public void testExpect_titleWithBlanks() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_expect", "{\"shell\":\" Benutzervorgaben \"}", JournalTarget.of("shell", "Benutzervorgaben").inShell("RDi"));
        ok(journal, "ui_expect", "{\"gone\":\" Benutzervorgaben \"}", JournalTarget.of("gone", "Benutzervorgaben").inShell("RDi"));

        assertEquals(Arrays.asList( //
            "waitForShell(\"Benutzervorgaben\", true, 10000);", //
            "waitForShell(\"Benutzervorgaben\", false, 10000);"), statements(journal));
    }

    /**
     * The LPEX editor and images for the documentation are no part of SWTBot:
     * the code has a comment with the step instead.
     */
    @Test
    public void testNotInSwtBot() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_lpex", "{\"ref\":\"w1\",\"line\":3,\"text\":\"x\"}",
            JournalTarget.of("lpex", null).inShell("RDi").inScope("editorByTitle(\"hello.rpgle\").bot()").withLocator("lpex()"));
        ok(journal, "ui_screenshot", "{\"file\":\"C:/docs/p.png\",\"width\":900,\"height\":700}",
            JournalTarget.of("shell", "Benutzervorgaben").inShell("Benutzervorgaben").inScope(DIALOG));
        ok(journal, "ui_menu", "{\"ref\":\"w3\",\"path\":\"Quelle > Formatieren\"}",
            JournalTarget.of("lpex", null).inShell("RDi").inScope("editorByTitle(\"hello.rpgle\").bot()").withLocator("lpex()"));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList( //
            "// not in SWTBot: the LPEX editor: {\"tool\":\"ui_lpex\",\"scope\":\"editorByTitle(\\\"hello.rpgle\\\").bot()\",\"locator\":\"lpex()\","
                + "\"line\":3,\"text\":\"x\"}", //
            "// not in SWTBot: an image for the documentation: {\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"file\":\"C:/docs/p.png\",\"width\":900,\"height\":700}", //
            "// not in SWTBot: the LPEX editor: {\"tool\":\"ui_menu\",\"scope\":\"editorByTitle(\\\"hello.rpgle\\\").bot()\",\"locator\":\"lpex()\","
                + "\"path\":\"Quelle > Formatieren\"}"),
            statements(code));
        assertEquals(3, code.getStepCount());
    }

    /**
     * SWTBot cannot answer a native dialog: a step of ui_file_dialog becomes a
     * comment.
     */
    @Test
    public void testFileDialog() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_file_dialog", "{\"path\":\"C:\\\\x\\\\a.dmp\"}", JournalTarget.of("dialog", "file C:\\x\\a.dmp"));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList( //
            "// not in SWTBot: the answer of a native file or directory dialog - SWTBot cannot answer it: {\"tool\":\"ui_file_dialog\","
                + "\"path\":\"C:\\\\x\\\\a.dmp\"}"),
            statements(code));
        assertEquals(1, code.getStepCount());
    }

    /**
     * SWTBot cannot answer a native message box: a step of ui_message_box
     * becomes a comment.
     */
    @Test
    public void testMessageBox() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_message_box", "{\"button\":\"NO\",\"text\":\"Aktion\"}", JournalTarget.of("message box", "NO, if it shows \"Aktion\""));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList( //
            "// not in SWTBot: the answer of a native message box - SWTBot cannot answer it: {\"tool\":\"ui_message_box\",\"button\":\"NO\","
                + "\"text\":\"Aktion\"}"),
            statements(code));
        assertEquals(1, code.getStepCount());
    }

    /**
     * A drop of ui_drop becomes a comment: SWTBot's dragAndDrop() would drop
     * nothing on a control without its own DropTarget, e.g. a label of a
     * composite, that takes drops (decision D6 of the plan of ui_drop).
     */
    @Test
    public void testDrop() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_drop", "{\"ref\":\"w31\",\"target\":{\"scope\":\"workbench()\",\"locator\":\"label(\\\"Text A\\\")\"}}", //$NON-NLS-1$ //$NON-NLS-2$
            JournalTarget.of("item", "A").inShell("RDi").inScope("workbench()").withLocator("tree()").withPath(Arrays.asList("A"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(
            Arrays.asList( //
                "// not in SWTBot: a drag and drop - SWTBot's dragAndDrop() drops only on a widget with its own DropTarget, with fixed operations: " //$NON-NLS-1$
                    + "{\"tool\":\"ui_drop\",\"scope\":\"workbench()\",\"locator\":\"tree()\",\"item\":[\"A\"],\"target\":{\"scope\":\"workbench()\"," //$NON-NLS-1$
                    + "\"locator\":\"label(\\\"Text A\\\")\"}}"), //$NON-NLS-1$
            statements(code));
        assertEquals(Arrays.asList("#1 ui_drop: not in SWTBot - the code has a comment instead."), code.getNotes()); //$NON-NLS-1$
    }

    /**
     * The scope of the workbench is the helper workbench(); a locator withId()
     * becomes the method of the type of the widget, e.g. textWithId().
     */
    @Test
    public void testScopesAndIds() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_click", "{\"ref\":\"w1\"}", inWindow("toolitem", null).withLocator("toolbarButtonWithTooltip(\"Speichern\")"));
        ok(journal, "ui_type", "{\"ref\":\"w2\",\"text\":\"1\"}", inDialog("text", null, "withId(\"port\")"));
        ok(journal, "ui_check", "{\"ref\":\"w3\",\"checked\":true}", inDialog("checkbox", "A", "withId(\"save\", 1)"));
        ok(journal, "ui_click", "{\"ref\":\"w4\"}", inDialog("item", "A", "withId(\"pages\")").withPath(Arrays.asList("A")));
        ok(journal, "ui_click", "{\"ref\":\"w5\"}", inDialog("tab", "B", "withId(\"tab\")"));

        assertEquals(Arrays.asList( //
            "workbench().bot().toolbarButtonWithTooltip(\"Speichern\").click();", //
            IN_DIALOG + "textWithId(\"port\").setText(\"1\");", //
            "typed(" + IN_DIALOG + "textWithId(\"port\"), \"1\");", //
            IN_DIALOG + "checkBoxWithId(\"save\", 1).select();", //
            IN_DIALOG + "treeWithId(\"pages\").getTreeItem(\"A\").select();", //
            "// not in SWTBot: withId() of a tab needs the method of its type: {\"tool\":\"ui_click\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\","
                + "\"locator\":\"withId(\\\"tab\\\")\"}"),
            statements(journal));
    }

    /**
     * The code begins with the imports and the helper methods, that the body
     * needs, then the body with one comment per step; the notes of the script
     * come with it.
     */
    @Test
    public void testText() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_command", "{\"id\":\"org.eclipse.ui.window.preferences\"}", inWindow("command", "org.eclipse.ui.window.preferences"));
        ok(journal, "ui_select", "{\"ref\":\"w2\",\"values\":[\"iAgentBridge > UI-Tools\"]}",
            inDialog("item", "UI-Tools", "tree()").withPath(Arrays.asList("iAgentBridge", "UI-Tools")));
        journal.add("ui_click", "{\"ref\":\"w3\"}", inDialog("button", "OK", "button(\"OK\")")).setResult("java.lang.IllegalStateException: failed.");
        ok(journal, "ui_expect", "{\"ref\":\"w4\",\"state\":[\"selected\"]}", inDialog("radio", "Im Hintergrund", "radio(\"Im Hintergrund\")"));
        ok(journal, "ui_key", "{\"keys\":\"ENTER\"}", inDialog("button", "OK", "button(\"OK\")"));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), "Seite UI-Tools");
        assertEquals(Arrays.asList("command", "treeItem", "defaultButton"), code.getHelpers());
        assertEquals(Arrays.asList( //
            "import static org.junit.Assert.assertNotNull;", //
            "import static org.junit.Assert.assertTrue;", //
            "import java.util.HashMap;", //
            "import java.util.Map;", //
            "import org.eclipse.core.commands.Command;", //
            "import org.eclipse.core.commands.ParameterizedCommand;", //
            "import org.eclipse.swt.widgets.Button;", //
            "import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;", //
            "import org.eclipse.swtbot.swt.finder.SWTBot;", //
            "import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;", //
            "import org.eclipse.swtbot.swt.finder.results.VoidResult;", //
            "import org.eclipse.swtbot.swt.finder.results.WidgetResult;", //
            "import org.eclipse.swtbot.swt.finder.waits.Conditions;", //
            "import org.eclipse.swtbot.swt.finder.widgets.SWTBotButton;", //
            "import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;", //
            "import org.eclipse.swtbot.swt.finder.widgets.SWTBotTree;", //
            "import org.eclipse.swtbot.swt.finder.widgets.SWTBotTreeItem;", //
            "import org.eclipse.ui.IWorkbench;", //
            "import org.eclipse.ui.IWorkbenchWindow;", //
            "import org.eclipse.ui.PlatformUI;", //
            "import org.eclipse.ui.commands.ICommandService;", //
            "import org.eclipse.ui.handlers.IHandlerService;"), code.getImports());
        assertEquals(Arrays.asList( //
            "SWTWorkbenchBot bot = new SWTWorkbenchBot();", //
            "// #1 ui_command", //
            "command(\"org.eclipse.ui.window.preferences\");", //
            "// #2 ui_select", //
            "treeItem(" + IN_DIALOG + "tree(), \"iAgentBridge\", \"UI-Tools\").select();", //
            "// #4 ui_expect", //
            "assertTrue(" + IN_DIALOG + "radio(\"Im Hintergrund\").isSelected());", //
            "// #5 ui_key", //
            "defaultButton(bot.shell(\"Benutzervorgaben\")).click();"), code.getBody());
        assertEquals(4, code.getStepCount());
        assertEquals(Arrays.asList("#3 ui_click failed - left out: java.lang.IllegalStateException: failed."), code.getNotes());

        String text = code.getText();
        assertTrue(text,
            text.startsWith("// SWTBot 3.1.0 code: Seite UI-Tools\n// Imports of the test class:\nimport static org.junit.Assert.assertNotNull;\n"));
        assertTrue(text, text.contains("import org.eclipse.ui.handlers.IHandlerService;\n\n// Helper methods of the test class:\n"));
        assertTrue(text, text.contains("\n    private static void command(final String anId, final String... aParameters) {\n"));
        assertTrue(text, text.contains("\n    private static SWTBotTreeItem treeItem(SWTBotTree aTree, String... aPath) {\n"));
        assertTrue(text, text.contains("\n    private static SWTBotButton defaultButton(final SWTBotShell aShell) {\n"));
        assertTrue(text,
            text.endsWith("\n// Body of the test method - JUnit runner, not SWTBotJunit4ClassRunner or SWTBotTestCase; it takes the focus:\n"
                + "SWTWorkbenchBot bot = new SWTWorkbenchBot();\n// #1 ui_command\ncommand(\"org.eclipse.ui.window.preferences\");\n// #2 ui_select\n"
                + "treeItem(" + IN_DIALOG + "tree(), \"iAgentBridge\", \"UI-Tools\").select();\n// #4 ui_expect\nassertTrue(" + IN_DIALOG
                + "radio(\"Im Hintergrund\").isSelected());\n// #5 ui_key\ndefaultButton(bot.shell(\"Benutzervorgaben\")).click();\n"));
    }

    /**
     * The description is a comment: Java reads a unicode escape (a backslash
     * and 'u') also in a comment, so a backslash of the description is doubled,
     * e.g. in a path.
     */
    @Test
    public void testText_backslashInDescription() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_click", "{\"ref\":\"w1\"}", inDialog("button", "Anwenden", "button(\"Anwenden\")"));

        String text = SwtBotCode.of(journal.getEntries(), "Ablauf wie ui-scripts\\ui-tools.json").getText();
        assertTrue(text, text.startsWith("// SWTBot 3.1.0 code: Ablauf wie ui-scripts\\\\ui-tools.json\n"));
    }

    /**
     * Every helper method comes with its imports: a body, that needs no helper,
     * has neither helpers nor their imports.
     */
    @Test
    public void testText_withoutHelpers() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_click", "{\"ref\":\"w1\"}", inDialog("button", "Anwenden", "button(\"Anwenden\")"));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(new ArrayList<String>(), code.getHelpers());
        assertEquals(Arrays.asList("import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;"), code.getImports());
        assertEquals("// Imports of the test class:\nimport org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;\n\n"
            + "// Body of the test method - JUnit runner, not SWTBotJunit4ClassRunner or SWTBotTestCase; it takes the focus:\n"
            + "SWTWorkbenchBot bot = new SWTWorkbenchBot();\n// #1 ui_click\n" + IN_DIALOG + "button(\"Anwenden\").click();\n", code.getText());
    }

    /**
     * Each helper method, as the body calls it, with the imports, that it
     * needs.
     */
    @Test
    public void testHelpers() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_click", "{\"ref\":\"w1\"}", inWindow("toolitem", null).withLocator("toolbarButtonWithTooltip(\"Speichern\")"));
        ok(journal, "ui_type", "{\"ref\":\"w2\",\"text\":\"1\",\"submit\":true}", inDialog("text", null, "text()"));
        ok(journal, "ui_wait", "{\"text\":\"fertig\"}", JournalTarget.of("text", "fertig").inShell("RDi"));
        ok(journal, "ui_wait", "{\"gone\":\"Benutzervorgaben\"}", JournalTarget.of("gone", "Benutzervorgaben").inShell("RDi"));
        ok(journal, "ui_wait", "{\"jobsIdle\":true}", JournalTarget.of("jobsIdle", null).inShell("RDi"));
        ok(journal, "ui_expect", "{\"ref\":\"w5\",\"text\":\"OK\"}", inDialog("button", "OK", "button(1)"));
        ok(journal, "ui_expect", "{\"ref\":\"w6\",\"value\":\"1\"}", inDialog("text", null, "text()"));

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList("workbench", "typed", "submit", "waitForShell", "waitForText", "waitForJobs", "withoutMnemonic"),
            code.getHelpers());
        assertEquals(Arrays.asList( //
            "import static org.eclipse.swtbot.swt.finder.matchers.WidgetMatcherFactory.withRegex;", //
            "import static org.junit.Assert.assertEquals;", //
            "import java.util.regex.Pattern;", //
            "import org.eclipse.core.runtime.jobs.Job;", //
            "import org.eclipse.swt.SWT;", //
            "import org.eclipse.swt.widgets.Event;", //
            "import org.eclipse.swt.widgets.Shell;", //
            "import org.eclipse.swt.widgets.Widget;", //
            "import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;", //
            "import org.eclipse.swtbot.swt.finder.SWTBot;", //
            "import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;", //
            "import org.eclipse.swtbot.swt.finder.results.VoidResult;", //
            "import org.eclipse.swtbot.swt.finder.results.WidgetResult;", //
            "import org.eclipse.swtbot.swt.finder.waits.DefaultCondition;", //
            "import org.eclipse.swtbot.swt.finder.widgets.AbstractSWTBot;", //
            "import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;", //
            "import org.eclipse.ui.IWorkbench;", //
            "import org.eclipse.ui.IWorkbenchWindow;", //
            "import org.eclipse.ui.PlatformUI;"), code.getImports());
    }

    private static List<String> statements(Journal aJournal) {
        return statements(SwtBotCode.of(aJournal.getEntries(), null));
    }

    /**
     * Returns the lines of the body without the bot and the comments, that name
     * the steps.
     */
    private static List<String> statements(SwtBotCode.Code aCode) {
        List<String> statements = new ArrayList<>();
        for (String line : aCode.getBody()) {
            if (!line.startsWith("// #") && !line.equals("SWTWorkbenchBot bot = new SWTWorkbenchBot();")) {
                statements.add(line);
            }
        }
        return statements;
    }

    private static void ok(Journal aJournal, String aTool, String anArguments, JournalTarget aTarget) {
        aJournal.add(aTool, anArguments, aTarget).setResult(JournalEntry.OK);
    }

    /**
     * Returns a target in the dialog 'Benutzervorgaben'.
     */
    private static JournalTarget inDialog(String aType, String aText, String aLocator) {
        return JournalTarget.of(aType, aText).inShell("Benutzervorgaben").inScope(DIALOG).withLocator(aLocator);
    }

    /**
     * Returns a target in the view Remote Systems.
     */
    private static JournalTarget inView(String aType, String aText, String aLocator) {
        return JournalTarget.of(aType, aText).inShell("RDi").inScope(VIEW).withLocator(aLocator);
    }

    /**
     * Returns a target in the window of the workbench outside of views and
     * editors.
     */
    private static JournalTarget inWindow(String aType, String aText) {
        return JournalTarget.of(aType, aText).inShell("RDi").inScope("workbench()");
    }
}
