/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalExport;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.UiScript;

/**
 * The arguments of ui_screenshot: a file for an image of the documentation in
 * full size, and the size of the shell before the image; what the journal
 * records of them, and the text about a size, that Windows limited. The test
 * lies in the package of the tools, because the request is package visible.
 */
public class UiScreenshotToolTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testDefaults() {
        UiScreenshotTool.Request request = UiScreenshotTool.Request.parse(arguments("{}")); //$NON-NLS-1$
        assertNull(request.getFile());
        assertEquals(0, request.getWidth());
        assertEquals(0, request.getHeight());
        assertEquals(1280, request.getMaxWidth());
        assertEquals(true, request.isReturnImage());
    }

    @Test
    public void testFileAndSize() {
        File file = new File(folder.getRoot(), "images/preferences.PNG"); //$NON-NLS-1$
        UiScreenshotTool.Request request = UiScreenshotTool.Request
            .parse(arguments("{\"shell\":\"Benutzervorgaben\",\"file\":" + quote(file.getPath()) + ",\"width\":800,\"height\":600}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(file, request.getFile());
        assertEquals(800, request.getWidth());
        assertEquals(600, request.getHeight());
        assertEquals("Benutzervorgaben", request.getShell()); //$NON-NLS-1$
    }

    @Test
    public void testInvalid() {
        String png = quote(new File(folder.getRoot(), "a.png").getPath()); //$NON-NLS-1$
        String[][] cases = { { "{\"file\":\"a.png\"}", "Argument 'file' must be an absolute path." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"file\":" + quote(new File(folder.getRoot(), "a.jpg").getPath()) + "}", "Argument 'file' must name a PNG file (*.png)." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            { "{\"file\":" + png + ",\"width\":800}", "Give 'width' and 'height' together." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"height\":600}", "Give 'width' and 'height' together." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"width\":99,\"height\":600}", "Argument 'width' must be at least 100." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"width\":800,\"height\":10001}", "Argument 'height' must be at most 10000." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"shell\":\"x\",\"ref\":\"w1\"}", "Use either the argument 'shell' or the argument 'ref', not both." } }; //$NON-NLS-1$ //$NON-NLS-2$
        for (String[] invalid : cases) {
            try {
                UiScreenshotTool.Request.parse(arguments(invalid[0]));
                fail("accepted: " + invalid[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(invalid[0], invalid[1], e.getMessage());
            }
        }
    }

    /**
     * A file, that is absolute and named *.png, but no valid path, is an error
     * of the arguments, before the size of the shell is set and the image is
     * recorded.
     */
    @Test
    public void testInvalidPath() {
        String file = new File(folder.getRoot(), "dialog<1>.png").getPath(); //$NON-NLS-1$
        try {
            UiScreenshotTool.Request.parse(arguments("{\"file\":" + quote(file) + ",\"width\":900,\"height\":700}")); //$NON-NLS-1$ //$NON-NLS-2$
            fail("accepted: " + file); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("Argument 'file' is no valid path: ")); //$NON-NLS-1$
        }
    }

    /**
     * A path of Git Bash, e.g. '/c/...', is recorded as the path, to which the
     * image is written, so that ui_replay writes the image of a script to the
     * same file: with the script in a file, whose folder makes the path
     * relative, and without.
     */
    @Test
    public void testGitBashPathSurvivesJournalAndReplay() throws Exception {
        File scripts = folder.newFolder("ui-scripts"); //$NON-NLS-1$
        File image = new File(scripts, "images/p.png"); //$NON-NLS-1$
        String path = image.getPath();
        String gitBash = "/" + Character.toLowerCase(path.charAt(0)) + path.substring(2).replace('\\', '/'); //$NON-NLS-1$
        JsonObject arguments = arguments("{\"file\":" + quote(gitBash) + ",\"maxWidth\":800,\"returnImage\":false}"); //$NON-NLS-1$ //$NON-NLS-2$
        UiScreenshotTool.Request request = UiScreenshotTool.Request.parse(arguments);
        assertEquals("the image is written to", image, request.getFile()); //$NON-NLS-1$

        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal
            .add("ui_screenshot", UiScreenshotTool.journalArguments(arguments, request, false), //$NON-NLS-1$
                JournalTarget.of("shell", "Benutzervorgaben").inShell("Benutzervorgaben").inScope("shell(\"Benutzervorgaben\").bot()")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            .setResult(JournalEntry.OK);

        File script = new File(scripts, "flow.json"); //$NON-NLS-1$
        McpToolResult result = UiJournalTool.journal(arguments("{\"file\":" + quote(script.getPath()) + "}"), journal.getEntries(), "de"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFalse(result.getText(), result.isError());
        JsonObject step = UiScript.parse(new String(Files.readAllBytes(script.toPath()), StandardCharsets.UTF_8)).getSteps().get(0);
        assertEquals("with a file: " + step, image, replayed(step, scripts)); //$NON-NLS-1$

        step = JournalExport.toScript(journal.getEntries(), null, "de").getScript().getSteps().get(0); //$NON-NLS-1$
        assertEquals("without a file: " + step, image, replayed(step, scripts)); //$NON-NLS-1$
    }

    /**
     * The journal names a window of the workbench by its scope workbench(), not
     * by its title, which changes with the perspective and the editor, and a
     * shell never by a reference: ui_replay checks, that the shell of the scope
     * is active, and the step without 'shell' takes the active shell. The title
     * of a dialog stays.
     */
    @Test
    public void testJournalArgumentsOfAShell() {
        String file = quote(new File(folder.getRoot(), "p.png").getPath()); //$NON-NLS-1$

        JsonObject window = arguments("{\"shell\":\"workspace - Java - RDi\",\"file\":" + file + ",\"width\":900,\"height\":700,\"maxWidth\":800}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"file\":" + file + ",\"width\":900,\"height\":700}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(window, UiScreenshotTool.Request.parse(window), true));

        JsonObject dialog = arguments("{\"shell\":\"Benutzervorgaben\",\"file\":" + file + ",\"returnImage\":false}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"shell\":\"Benutzervorgaben\",\"file\":" + file + "}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(dialog, UiScreenshotTool.Request.parse(dialog), false));

        JsonObject reference = arguments("{\"shell\":\"w5\",\"file\":" + file + "}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"file\":" + file + "}", UiScreenshotTool.journalArguments(reference, UiScreenshotTool.Request.parse(reference), false)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Windows limits the size of a shell to the screen and to a minimum size:
     * the result names the size of the shell, if it differs from the requested
     * one.
     */
    @Test
    public void testSizeLimit() {
        assertEquals("The shell is 900 x 1460 instead of 900 x 3000: the screen limits its size.", //$NON-NLS-1$
            UiScreenshotTool.sizeLimit(900, 1460, 900, 3000));
        assertEquals("The shell is 136 x 100 instead of 100 x 100: it cannot be smaller.", //$NON-NLS-1$
            UiScreenshotTool.sizeLimit(136, 100, 100, 100));
        assertNull(UiScreenshotTool.sizeLimit(900, 700, 900, 700));
    }

    /**
     * The image for the documentation was written and recorded, but its copy
     * for the result could not be saved, e.g. because the drive of the temp
     * folder is full: the result names the number of the entry and says, that
     * the step must not be repeated; the entry stays OK.
     */
    @Test
    public void testCopyNotSaved() {
        JournalEntry entry = AbstractUiTool.getJournal().add("ui_screenshot", "{}", JournalTarget.of("shell", "P")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        AbstractUiTool.setResult(entry, JournalEntry.OK);
        File image = new File("C:/docs/images/p.png"); //$NON-NLS-1$

        McpToolResult result = UiScreenshotTool.copyNotSaved("ui_screenshot", entry, image, //$NON-NLS-1$
            new java.io.IOException("There is not enough space on the disk")); //$NON-NLS-1$

        assertTrue(result.isError());
        assertEquals("journal #" + entry.getNumber() + "\nThe image for the documentation was written to " + image.getPath() //$NON-NLS-1$ //$NON-NLS-2$
            + ", but its copy for this result could not be saved; do not repeat the step: java.io.IOException: There is not enough space on the disk", //$NON-NLS-1$
            result.getText());
        assertEquals(JournalEntry.OK, entry.getResult());
    }

    /**
     * Returns the file, to which ui_replay writes the image of a step of a
     * script in a folder.
     */
    private static File replayed(JsonObject aStep, File aScriptFolder) {
        return UiScreenshotTool.Request.parse(ReplayStep.of(aStep).resolveFile(aScriptFolder).toArguments(null)).getFile();
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }

    private static String quote(String aText) {
        return "\"" + aText.replace("\\", "\\\\") + "\""; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }
}
