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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalExport;
import de.tools400.iagentbridge.ui.model.JournalTarget;

/**
 * The journal becomes a script with ui_journal: a step has the arguments of its
 * tool, with 'scope' and 'locator' instead of 'ref' and the texts of a tree
 * item ('item') or a row ('row'), whose control the locator means. Only
 * actions, that ended without an error, become steps; pending ones with a note.
 */
public class JournalExportTest {

    private static final String DIALOG = "shell(\"Benutzervorgaben\").bot()";
    private static final String VIEW = "viewById(\"org.eclipse.rse.ui.view.systemView\").bot()";

    @Test
    public void testScript() {
        JournalExport.Script export = JournalExport.toScript(journal().getEntries(), "Seite UI-Tools", "de");

        assertEquals("Seite UI-Tools", export.getScript().getDescription());
        assertEquals("de", export.getScript().getLanguage());
        assertEquals(Arrays.asList( //
            "{\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"org.eclipse.ui.window.preferences\"}",
            "{\"tool\":\"ui_select\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"locator\":\"tree()\",\"values\":[\"iAgentBridge > UI-Tools\"]}",
            "{\"tool\":\"ui_click\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"locator\":\"button(\\\"Anwenden\\\")\"}",
            "{\"tool\":\"ui_click\",\"scope\":\"viewById(\\\"org.eclipse.rse.ui.view.systemView\\\").bot()\",\"locator\":\"tree()\",\"item\":[\"Lokal\"],"
                + "\"double\":true}",
            "{\"tool\":\"ui_check\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"locator\":\"table()\",\"row\":\"Zeile 1\",\"checked\":true}",
            "{\"tool\":\"ui_menu\",\"scope\":\"viewById(\\\"org.eclipse.rse.ui.view.systemView\\\").bot()\",\"locator\":\"tree()\",\"item\":[\"gfd400\"],"
                + "\"path\":\"Neu > Verbindung...\"}",
            "{\"tool\":\"ui_key\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"keys\":\"ENTER\"}",
            "{\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"org.eclipse.ui.edit.delete\"}"), steps(export));
        assertEquals(
            Arrays.asList( //
                "#8 ui_click: toolitem \"Minimieren\" has no locator - left out.",
                "#9 ui_click failed - left out: java.lang.IllegalStateException: listener failed.",
                "#10 ui_command is pending - its dialog was open, when the journal was read: check, that the step belongs into the script."),
            export.getNotes());
    }

    /**
     * The steps on an open native menu have no locator: the script has their
     * scope and their arguments with 'nativeMenu'.
     */
    @Test
    public void testScript_nativeMenu() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal.add("ui_command", "{\"id\":\"org.eclipse.ui.window.showSystemMenu\"}",
            inWindow("command", "org.eclipse.ui.window.showSystemMenu", "workbench()")));
        ok(journal.add("ui_menu", "{\"path\":\"Maximieren\",\"nativeMenu\":true}",
            inWindow(JournalTarget.TYPE_NATIVE_MENU, "Maximieren", "workbench()")));
        ok(journal.add("ui_key", "{\"keys\":\"ESC\",\"nativeMenu\":true}", inWindow(JournalTarget.TYPE_NATIVE_MENU, "ESC", "workbench()")));

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "de");

        assertEquals(Arrays.asList( //
            "{\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"org.eclipse.ui.window.showSystemMenu\"}",
            "{\"tool\":\"ui_menu\",\"scope\":\"workbench()\",\"path\":\"Maximieren\",\"nativeMenu\":true}",
            "{\"tool\":\"ui_key\",\"scope\":\"workbench()\",\"keys\":\"ESC\",\"nativeMenu\":true}"), steps(export));
        assertTrue(export.getNotes().toString(), export.getNotes().isEmpty());
    }

    /**
     * A step of ui_resize has the weights, that the tool recorded in place of a
     * movement in pixels, as an array, and the locator of its sash.
     */
    @Test
    public void testScript_resize() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal.add("ui_resize", "{\"ref\":\"w12\",\"weights\":[262,738]}",
            JournalTarget.of("sash", null).inShell("Run Configurations").inScope("shell(\"Run Configurations\").bot()").withLocator("sash()")));
        ok(journal.add("ui_expect", "{\"ref\":\"w12\",\"weights\":[262,738]}",
            JournalTarget.of("sash", null).inShell("Run Configurations").inScope("shell(\"Run Configurations\").bot()").withLocator("sash()")));

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "en");

        assertEquals(
            Arrays.asList( //
                "{\"tool\":\"ui_resize\",\"scope\":\"shell(\\\"Run Configurations\\\").bot()\",\"locator\":\"sash()\",\"weights\":[262,738]}",
                "{\"tool\":\"ui_expect\",\"scope\":\"shell(\\\"Run Configurations\\\").bot()\",\"locator\":\"sash()\",\"weights\":[262,738]}"),
            steps(export));
        assertTrue(export.getNotes().isEmpty());
    }

    /**
     * A reference is valid in one session only: a step of ui_expect or ui_wait,
     * whose 'gone' names a reference, cannot be replayed.
     */
    @Test
    public void testScript_goneWithReference() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal.add("ui_expect", "{\"gone\":\"w17\"}", JournalTarget.of("gone", "w17").inShell("RDi")));
        ok(journal.add("ui_expect", "{\"gone\":\"Benutzervorgaben\"}", JournalTarget.of("gone", "Benutzervorgaben").inShell("RDi")));
        ok(journal.add("ui_expect", "{\"shell\":\"Benutzervorgaben\"}", JournalTarget.of("shell", "Benutzervorgaben").inShell("RDi")));
        ok(journal.add("ui_wait", "{\"gone\":\"w18\",\"timeoutSeconds\":5}", JournalTarget.of("gone", "w18").inShell("RDi")));

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "de");
        assertEquals(
            Arrays.asList("{\"tool\":\"ui_expect\",\"gone\":\"Benutzervorgaben\"}", "{\"tool\":\"ui_expect\",\"shell\":\"Benutzervorgaben\"}"),
            steps(export));
        assertEquals(Arrays.asList("#1 ui_expect: 'gone' names the reference w17, which a script cannot use - left out.",
            "#4 ui_wait: 'gone' names the reference w18, which a script cannot use - left out."), export.getNotes());
    }

    /**
     * The path of an image for the documentation is written relative to the
     * folder of the script, so that the folder with scripts and images can be
     * moved; a path on another drive stays as it is.
     */
    @Test
    public void testScript_imagesRelativeToTheScript() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal.add("ui_screenshot", "{\"file\":\"C:/w/ui-scripts/images/p.png\",\"width\":800,\"height\":600}",
            inDialog("shell", "Benutzervorgaben")));
        ok(journal.add("ui_screenshot", "{\"file\":\"C:/w/docs/q.png\"}", inDialog("shell", "Benutzervorgaben")));
        ok(journal.add("ui_screenshot", "{\"file\":\"D:/x/r.png\"}", inDialog("shell", "Benutzervorgaben")));

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "de", new java.io.File("C:/w/ui-scripts"));
        assertEquals(Arrays.asList( //
            "{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"file\":\"images/p.png\",\"width\":800,\"height\":600}",
            "{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"file\":\"../docs/q.png\"}",
            "{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"file\":\"D:/x/r.png\"}"), steps(export));

        export = JournalExport.toScript(journal.getEntries(), null, "de");
        assertEquals("without a script file the path stays", "C:/w/ui-scripts/images/p.png", //$NON-NLS-1$
            export.getScript().getSteps().get(0).get("file").getAsString());
    }

    /**
     * A step of ui_file_dialog has no scope; its paths are written relative to
     * the folder of the script, like the images, a path on another drive stays.
     */
    @Test
    public void testScript_fileDialogRelativeToTheScript() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal.add("ui_file_dialog", "{\"path\":\"C:\\\\w\\\\ui-scripts\\\\data\\\\a.dmp\"}",
            JournalTarget.of("dialog", "file C:\\w\\ui-scripts\\data\\a.dmp")));
        ok(journal.add("ui_file_dialog", "{\"paths\":[\"C:\\\\w\\\\a.txt\",\"C:\\\\w\\\\b.txt\"]}",
            JournalTarget.of("dialog", "file C:\\w\\a.txt, C:\\w\\b.txt")));
        ok(journal.add("ui_file_dialog", "{\"path\":\"D:\\\\x\",\"dialog\":\"directory\"}", JournalTarget.of("dialog", "directory D:\\x")));
        ok(journal.add("ui_file_dialog", "{\"cancel\":true}", JournalTarget.of("dialog", "cancel the file dialog")));

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "de", new java.io.File("C:/w/ui-scripts"));
        assertEquals(
            Arrays.asList( //
                "{\"tool\":\"ui_file_dialog\",\"path\":\"data/a.dmp\"}", "{\"tool\":\"ui_file_dialog\",\"paths\":[\"../a.txt\",\"../b.txt\"]}",
                "{\"tool\":\"ui_file_dialog\",\"path\":\"D:\\\\x\",\"dialog\":\"directory\"}", "{\"tool\":\"ui_file_dialog\",\"cancel\":true}"),
            steps(export));
        assertTrue(export.getNotes().isEmpty());
    }

    /**
     * A path of an image, that is no valid path, stays as it is: the other
     * steps of the script are written.
     */
    @Test
    public void testScript_invalidImagePathStays() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal.add("ui_screenshot", "{\"file\":\"C:\\\\docs\\\\images\\\\dialog<1>.png\",\"width\":900,\"height\":700}",
            inDialog("shell", "Benutzervorgaben"));
        ok(journal.add("ui_key", "{\"keys\":\"ESC\"}", inDialog("shell", "Benutzervorgaben")));

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "de", new java.io.File("C:\\docs"));
        assertEquals(
            Arrays
                .asList( //
                    "{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"file\":\"C:\\\\docs\\\\images\\\\dialog<1>.png\","
                        + "\"width\":900,\"height\":700}",
                    "{\"tool\":\"ui_key\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"keys\":\"ESC\"}"),
            steps(export));
    }

    @Test
    public void testScript_empty() {
        JournalExport.Script export = JournalExport.toScript(new ArrayList<JournalEntry>(), null, "en");
        assertEquals(0, export.getScript().getSteps().size());
        assertEquals(0, export.getNotes().size());
    }

    @Test
    public void testText() {
        assertEquals(
            "#1 ok ui_command workbench() {\"id\":\"org.eclipse.ui.window.preferences\"}\n" //
                + "#2 ok ui_select " + DIALOG + " tree() {\"values\":[\"iAgentBridge > UI-Tools\"]}\n" //
                + "#3 ok ui_click " + DIALOG + " button(\"Anwenden\")\n" //
                + "#4 ok ui_click " + VIEW + " tree() item [\"Lokal\"] {\"double\":true}\n" //
                + "#5 ok ui_check " + DIALOG + " table() row \"Zeile 1\" {\"checked\":true}\n" //
                + "#6 ok ui_menu " + VIEW + " tree() item [\"gfd400\"] {\"path\":\"Neu > Verbindung...\"}\n" //
                + "#7 ok ui_key " + DIALOG + " {\"keys\":\"ENTER\"}\n" //
                + "#8 ok ui_click workbench() toolitem \"Minimieren\" (no locator)\n" //
                + "#9 failed ui_click " + DIALOG + " button(\"OK\") - java.lang.IllegalStateException: listener failed.\n" //
                + "#10 pending ui_command workbench() {\"id\":\"org.eclipse.ui.edit.delete\"}\n", //
            JournalExport.toText(journal().getEntries()));
    }

    @Test
    public void testRange() {
        List<JournalEntry> entries = JournalExport.range(journal().getEntries(), 3, 5);
        assertEquals(3, entries.size());
        assertEquals(3, entries.get(0).getNumber());
        assertEquals(5, entries.get(2).getNumber());
        assertEquals(2, JournalExport.range(journal().getEntries(), 9, Integer.MAX_VALUE).size());
        assertEquals(0, JournalExport.range(journal().getEntries(), 11, 20).size());
    }

    /**
     * A script with an image needs the rendering of the test instance, in which
     * it was recorded, so that ui_replay writes its images only in the same
     * rendering; ui_journal adds it, a script without an image does not need it
     * (UiJournalToolTest). The one definition of an image is a step of
     * ui_screenshot with 'file'.
     */
    @Test
    public void testScript_hasImages() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal.add("ui_command", "{\"id\":\"org.eclipse.ui.window.preferences\"}", //$NON-NLS-1$ //$NON-NLS-2$
            inWindow("command", "org.eclipse.ui.window.preferences", "workbench()"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        ok(journal.add("ui_screenshot", "{\"shell\":\"Preferences\"}", //$NON-NLS-1$ //$NON-NLS-2$
            JournalTarget.of("shell", "Preferences").inShell("Preferences").inScope("shell(\"Preferences\").bot()"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertFalse("an image without 'file' is none for the documentation", //$NON-NLS-1$
            JournalExport.toScript(journal.getEntries(), null, "en").getScript().hasImages()); //$NON-NLS-1$

        ok(journal.add("ui_screenshot", "{\"shell\":\"Preferences\",\"file\":\"C:/images/p.png\",\"titleBar\":\"active\"}", //$NON-NLS-1$ //$NON-NLS-2$
            JournalTarget.of("shell", "Preferences").inShell("Preferences").inScope("shell(\"Preferences\").bot()"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "en"); //$NON-NLS-1$
        assertTrue(export.getScript().hasImages());
        assertNull("ui_journal adds the rendering", export.getScript().getRendering()); //$NON-NLS-1$
    }

    /**
     * An image, one of whose marks has no locator, cannot be renewed: without
     * the mark ui_replay would write the image without its frame. The step is
     * left out like any step without a locator.
     */
    @Test
    public void testScript_markWithoutLocator() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        String marked = "{\"shell\":\"P\",\"file\":\"C:/images/p.png\",\"titleBar\":\"active\",\"mark\":[" //$NON-NLS-1$
            + "{\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"group(\\\"Debug\\\")\"}]}"; //$NON-NLS-1$
        ok(journal.add("ui_screenshot", marked, JournalTarget.of("shell", "P").inShell("P").inScope("shell(\"P\").bot()"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        ok(journal.add("ui_screenshot", //$NON-NLS-1$
            "{\"shell\":\"P\",\"file\":\"C:/images/q.png\",\"titleBar\":\"active\",\"mark\":[{\"ref\":\"w17\",\"target\":\"composite\"}]}", //$NON-NLS-1$
            JournalTarget.of("shell", "P").inShell("P").inScope("shell(\"P\").bot()"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "en"); //$NON-NLS-1$

        assertEquals(Arrays.asList("{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"P\\\").bot()\"," + marked.substring(1)), steps(export)); //$NON-NLS-1$
        assertEquals(Arrays.asList("#2 ui_screenshot: its mark of composite [w17] has no locator - left out; ui_replay cannot renew this image."), //$NON-NLS-1$
            export.getNotes());
    }

    /**
     * The style of a mark, as ui_screenshot records it with all four values,
     * goes into the script unchanged, so that ui_replay draws the same frame,
     * whatever the preferences say (review H1.2 of the marks).
     */
    @Test
    public void testScript_markStyle() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        String marked = "{\"shell\":\"P\",\"file\":\"C:/images/p.png\",\"titleBar\":\"active\",\"mark\":[" //$NON-NLS-1$
            + "{\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"group(\\\"Debug\\\")\",\"color\":\"#0078D4\",\"lineWidth\":3,\"radius\":0,\"padding\":6}]}"; //$NON-NLS-1$
        ok(journal.add("ui_screenshot", marked, JournalTarget.of("shell", "P").inShell("P").inScope("shell(\"P\").bot()"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "en"); //$NON-NLS-1$

        assertEquals(Arrays.asList("{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"P\\\").bot()\"," + marked.substring(1)), steps(export)); //$NON-NLS-1$
        assertTrue(export.getNotes().isEmpty());
    }

    /**
     * A drop of ui_drop: the step names its source like ui_click and its target
     * as an object with scope, locator and item or row, which ui_journal takes
     * over, like the marks of an image; a target without locator, which the
     * journal names with its reference, leaves the step out. The text shows the
     * target object with the other arguments.
     */
    @Test
    public void testScript_drop() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        String onLabel = "{\"ref\":\"w31\",\"target\":{\"scope\":\"editorByTitle(\\\"DSG001\\\").bot()\",\"locator\":\"label(\\\"Text A\\\")\"}," //$NON-NLS-1$
            + "\"operation\":\"copy\"}"; //$NON-NLS-1$
        ok(journal.add("ui_drop", onLabel, inWindow("item", "DSG001 *DTAARA", VIEW).withLocator("tree()") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            .withPath(Arrays.asList("gfd400", "DSG001 *DTAARA")))); //$NON-NLS-1$ //$NON-NLS-2$
        String onRow = "{\"ref\":\"w32\",\"target\":{\"scope\":\"" + DIALOG.replace("\"", "\\\"") + "\",\"locator\":\"table()\",\"row\":\"Zeile 2\"}," //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + "\"x\":5,\"y\":3}"; //$NON-NLS-1$
        ok(journal.add("ui_drop", onRow, inWindow("item", "Lokal", VIEW).withLocator("tree()").withPath(Arrays.asList("Lokal")))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        ok(journal.add("ui_drop", "{\"ref\":\"w33\",\"target\":{\"ref\":\"w44\",\"target\":\"composite\"}}", //$NON-NLS-1$ //$NON-NLS-2$
            inWindow("item", "Lokal", VIEW).withLocator("tree()").withPath(Arrays.asList("Lokal")))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        JournalExport.Script export = JournalExport.toScript(journal.getEntries(), null, "de"); //$NON-NLS-1$

        assertEquals(Arrays.asList( //
            "{\"tool\":\"ui_drop\",\"scope\":\"viewById(\\\"org.eclipse.rse.ui.view.systemView\\\").bot()\",\"locator\":\"tree()\"," //$NON-NLS-1$
                + "\"item\":[\"gfd400\",\"DSG001 *DTAARA\"],\"target\":{\"scope\":\"editorByTitle(\\\"DSG001\\\").bot()\"," //$NON-NLS-1$
                + "\"locator\":\"label(\\\"Text A\\\")\"},\"operation\":\"copy\"}", //$NON-NLS-1$
            "{\"tool\":\"ui_drop\",\"scope\":\"viewById(\\\"org.eclipse.rse.ui.view.systemView\\\").bot()\",\"locator\":\"tree()\"," //$NON-NLS-1$
                + "\"item\":[\"Lokal\"],\"target\":{\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"locator\":\"table()\",\"row\":\"Zeile 2\"}," //$NON-NLS-1$
                + "\"x\":5,\"y\":3}"), //$NON-NLS-1$
            steps(export));
        assertEquals(Arrays.asList("#3 ui_drop: its target composite [w44] has no locator - left out."), export.getNotes()); //$NON-NLS-1$
        assertEquals("#3 ok ui_drop " + VIEW + " tree() item [\"Lokal\"] {\"target\":{\"ref\":\"w44\",\"target\":\"composite\"}}\n", //$NON-NLS-1$ //$NON-NLS-2$
            JournalExport.toText(journal.getEntries().subList(2, 3)));
    }

    private static Journal journal() {
        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal.add("ui_command", "{\"id\":\"org.eclipse.ui.window.preferences\"}",
            inWindow("command", "org.eclipse.ui.window.preferences", "workbench()")));
        ok(journal.add("ui_select", "{\"ref\":\"w2\",\"values\":[\"iAgentBridge > UI-Tools\"]}",
            inDialog("item", "UI-Tools").withLocator("tree()").withPath(Arrays.asList("iAgentBridge", "UI-Tools"))));
        ok(journal.add("ui_click", "{\"ref\":\"w20\"}", inDialog("button", "Anwenden").withLocator("button(\"Anwenden\")")));
        ok(journal.add("ui_click", "{\"ref\":\"w30\",\"double\":true}",
            inWindow("item", "Lokal", VIEW).withLocator("tree()").withPath(Arrays.asList("Lokal"))));
        ok(journal.add("ui_check", "{\"ref\":\"w31\",\"checked\":true}",
            inDialog("row", "Zeile 1").withLocator("table()").withPath(Arrays.asList("Zeile 1"))));
        ok(journal.add("ui_menu", "{\"ref\":\"w32\",\"path\":\"Neu > Verbindung...\"}",
            inWindow("item", "gfd400", VIEW).withLocator("tree()").withPath(Arrays.asList("gfd400"))));
        ok(journal.add("ui_key", "{\"keys\":\"ENTER\"}", inDialog("button", "OK").withLocator("button(\"OK\")")));
        ok(journal.add("ui_click", "{\"ref\":\"w40\"}", inWindow("toolitem", "Minimieren", "workbench()").withPath(Arrays.asList("Minimieren"))));
        journal.add("ui_click", "{\"ref\":\"w41\"}", inDialog("button", "OK").withLocator("button(\"OK\")"))
            .setResult("java.lang.IllegalStateException: listener failed.");
        journal.add("ui_command", "{\"id\":\"org.eclipse.ui.edit.delete\"}", inWindow("command", "org.eclipse.ui.edit.delete", "workbench()"));
        return journal;
    }

    /**
     * Returns a target in the dialog 'Benutzervorgaben'.
     */
    private static JournalTarget inDialog(String aType, String aText) {
        return JournalTarget.of(aType, aText).inShell("Benutzervorgaben").inScope(DIALOG);
    }

    /**
     * Returns a target in the window of the workbench.
     */
    private static JournalTarget inWindow(String aType, String aText, String aScope) {
        return JournalTarget.of(aType, aText).inShell("RDi").inScope(aScope);
    }

    private static void ok(JournalEntry anEntry) {
        anEntry.setResult(JournalEntry.OK);
    }

    private static List<String> steps(JournalExport.Script anExport) {
        List<String> steps = new ArrayList<>();
        for (JsonObject step : anExport.getScript().getSteps()) {
            steps.add(step.toString());
        }
        return steps;
    }
}
