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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.graphics.PaletteData;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.ImageComparison;
import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalExport;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.MarkStyle;
import de.tools400.iagentbridge.ui.model.PixelRect;
import de.tools400.iagentbridge.ui.model.Rendering;
import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.TabGap;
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
            { "{\"file\":" + png + "}", "Give 'width' and 'height' with 'file': the size of the shell, so that the image is the same at every run." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"ref\":\"w1\",\"file\":" + png + "}", //$NON-NLS-1$ //$NON-NLS-2$
                "Give 'width' and 'height' with 'file': the size of the shell, so that the image is the same at every run." }, //$NON-NLS-1$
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
        JsonObject arguments = arguments("{\"file\":" + quote(gitBash) + ",\"width\":800,\"height\":600,\"maxWidth\":800,\"returnImage\":false}"); //$NON-NLS-1$ //$NON-NLS-2$
        UiScreenshotTool.Request request = UiScreenshotTool.Request.parse(arguments);
        assertEquals("the image is written to", image, request.getFile()); //$NON-NLS-1$

        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        journal
            .add("ui_screenshot", UiScreenshotTool.journalArguments(arguments, request, false, null), //$NON-NLS-1$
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
        assertEquals("{\"file\":" + file + ",\"width\":900,\"height\":700,\"titleBar\":\"active\"}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(window, UiScreenshotTool.Request.parse(window), true, null));

        JsonObject dialog = arguments("{\"shell\":\"Benutzervorgaben\",\"file\":" + file + ",\"width\":800,\"height\":600,\"returnImage\":false}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"shell\":\"Benutzervorgaben\",\"file\":" + file + ",\"width\":800,\"height\":600,\"titleBar\":\"active\"}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(dialog, UiScreenshotTool.Request.parse(dialog), false, null));

        JsonObject reference = arguments("{\"shell\":\"w5\",\"file\":" + file + ",\"width\":800,\"height\":600}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"file\":" + file + ",\"width\":800,\"height\":600,\"titleBar\":\"active\"}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(reference, UiScreenshotTool.Request.parse(reference), false, null));
    }

    /**
     * The title bar of a shell is part of the step, so that ui_replay draws it
     * the same way, also when the default changes; the image of a control has
     * none. The marks are recorded with their scope and locator, which the tool
     * finds in the UI thread.
     */
    @Test
    public void testJournalArgumentsOfTitleBarAndMarks() {
        String file = quote(new File(folder.getRoot(), "p.png").getPath()); //$NON-NLS-1$
        JsonArray marks = new JsonParser()
            .parse("[{\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"group(\\\"Debug\\\")\"}," //$NON-NLS-1$
                + "{\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"textWithLabel(\\\"Library:\\\")\",\"area\":\"control\"}]") //$NON-NLS-1$
            .getAsJsonArray();

        JsonObject dialog = arguments("{\"shell\":\"P\",\"file\":" + file //$NON-NLS-1$
            + ",\"width\":800,\"height\":600,\"titleBar\":\"inactive\",\"mark\":[{\"ref\":\"w3\"},{\"ref\":\"w4\",\"area\":\"control\"}]}"); //$NON-NLS-1$
        assertEquals("{\"shell\":\"P\",\"file\":" + file + ",\"width\":800,\"height\":600,\"titleBar\":\"inactive\",\"mark\":" + marks + "}", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            UiScreenshotTool.journalArguments(dialog, UiScreenshotTool.Request.parse(dialog), false, marks));

        JsonObject color = arguments("{\"shell\":\"P\",\"file\":" + file + ",\"width\":800,\"height\":600,\"titleBarColor\":\"#ffffff\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"shell\":\"P\",\"file\":" + file + ",\"width\":800,\"height\":600,\"titleBarColor\":\"#FFFFFF\",\"titleBar\":\"active\"}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(color, UiScreenshotTool.Request.parse(color), false, null));

        JsonObject control = arguments("{\"ref\":\"w7\",\"file\":" + file + ",\"width\":800,\"height\":600}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"ref\":\"w7\",\"file\":" + file + ",\"width\":800,\"height\":600}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(control, UiScreenshotTool.Request.parse(control), false, null));
    }

    @Test
    public void testTitleBarAndMarks() {
        UiScreenshotTool.Request request = UiScreenshotTool.Request.parse(arguments("{}")); //$NON-NLS-1$
        assertEquals(UiScreenshotTool.TitleBar.ACTIVE, request.getTitleBar());
        assertNull(request.getTitleBarColor());
        assertTrue(request.getMarks().isEmpty());

        request = UiScreenshotTool.Request.parse(arguments(
            "{\"titleBarColor\":\"#F0a0B0\",\"mark\":[{\"ref\":\"w3\"},{\"ref\":\" w4 \",\"area\":\"control\"},{\"ref\":\"w5\",\"area\":\"text\",\"padding\":0}]}")); //$NON-NLS-1$
        assertEquals(UiScreenshotTool.TitleBar.ACTIVE, request.getTitleBar());
        assertEquals(Integer.valueOf(0xF0A0B0), request.getTitleBarColor());
        assertEquals(3, request.getMarks().size());
        assertEquals("w3", request.getMarks().get(0).getRef()); //$NON-NLS-1$
        assertNull(request.getMarks().get(0).getArea());
        assertEquals("the default of the code", MarkStyle.DEFAULT.getPadding(), request.getMarks().get(0).getStyle().getPadding()); //$NON-NLS-1$
        assertEquals("w4", request.getMarks().get(1).getRef()); //$NON-NLS-1$
        assertEquals(MarkArea.Area.CONTROL, request.getMarks().get(1).getArea());
        assertEquals(MarkArea.Area.TEXT, request.getMarks().get(2).getArea());
        assertEquals(Integer.valueOf(0), request.getMarks().get(2).getStyle().getPadding());

        assertEquals(UiScreenshotTool.TitleBar.INACTIVE, UiScreenshotTool.Request.parse(arguments("{\"titleBar\":\"inactive\"}")).getTitleBar()); //$NON-NLS-1$
        assertEquals(UiScreenshotTool.TitleBar.TINTED, UiScreenshotTool.Request.parse(arguments("{\"titleBar\":\"tinted\"}")).getTitleBar()); //$NON-NLS-1$
        assertEquals(UiScreenshotTool.TitleBar.NONE, UiScreenshotTool.Request.parse(arguments("{\"titleBar\":\"none\"}")).getTitleBar()); //$NON-NLS-1$
        assertEquals("a control has no title bar", UiScreenshotTool.TitleBar.NONE, //$NON-NLS-1$
            UiScreenshotTool.Request.parse(arguments("{\"ref\":\"w1\"}")).getTitleBar()); //$NON-NLS-1$
    }

    @Test
    public void testTitleBarAndMarks_invalid() {
        String marks = "Argument 'mark' must be an array of objects with 'ref' and optionally 'area', 'padding', 'color', 'lineWidth' and 'radius', e.g. [{\"ref\":\"w17\",\"area\":\"text\"}]."; //$NON-NLS-1$
        String[][] cases = { { "{\"titleBar\":\"grey\"}", "Argument 'titleBar' must be 'active', 'inactive', 'tinted' or 'none'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"titleBarColor\":\"white\"}", "Argument 'titleBarColor' must be a color #RRGGBB, e.g. #FFFFFF." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"titleBarColor\":\"#FFF\"}", "Argument 'titleBarColor' must be a color #RRGGBB, e.g. #FFFFFF." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"titleBar\":\"inactive\",\"titleBarColor\":\"#FFFFFF\"}", "Argument 'titleBarColor' needs 'titleBar': 'active'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"titleBar\":\"inactive\"}", //$NON-NLS-1$
                "Arguments 'titleBar' and 'titleBarColor' are for the image of a shell, not of a control ('ref')." }, //$NON-NLS-1$
            { "{\"mark\":\"w1\"}", marks }, { "{\"mark\":[\"w1\"]}", marks }, { "{\"mark\":[{\"area\":\"text\"}]}", marks }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"mark\":[{\"ref\":\"Library:\"}]}", "A mark names its widget by a reference of the latest snapshot, e.g. w17, not 'Library:'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"mark\":[{\"ref\":\"w1\",\"area\":\"all\"}]}", "The area of a mark must be 'text' or 'control'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"mark\":[{\"ref\":\"w1\",\"padding\":-1}]}", "The padding of a mark must be a whole number of pixels from 0 to 50." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"mark\":[{\"ref\":\"w1\",\"color\":\"red\"}]}", "The color of a mark must be a color #RRGGBB, e.g. #FF0000." }, //$NON-NLS-1$ //$NON-NLS-2$
            // Review 1.4: an area, that is no string.
            { "{\"mark\":[{\"ref\":\"w1\",\"area\":{}}]}", "The area of a mark must be 'text' or 'control'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"mark\":[{\"ref\":\"w1\",\"area\":[\"text\"]}]}", "The area of a mark must be 'text' or 'control'." } }; //$NON-NLS-1$ //$NON-NLS-2$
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
     * The style of a mark (plan of the marks): a value of the mark, else the
     * defaults, that the forwarding RDi passes, else the preferences of the
     * test instance; a step of a script without a value takes the default of
     * the code, so that a changed preference does not change its image.
     */
    @Test
    public void testMarkStyle() {
        MarkStyle preferences = MarkStyle.fromPreferences("0,120,212", 3, 4, 6); //$NON-NLS-1$

        assertEquals("the preferences of the test instance", preferences, //$NON-NLS-1$
            UiScreenshotTool.markDefaults(arguments("{}"), preferences)); //$NON-NLS-1$
        MarkStyle forwarded = UiScreenshotTool
            .markDefaults(arguments("{\"markDefaults\":{\"color\":\"#00FF00\",\"lineWidth\":5,\"radius\":0,\"padding\":1}}"), preferences); //$NON-NLS-1$
        assertEquals("the defaults of the forwarding RDi", Integer.valueOf(0x00FF00), forwarded.getColor()); //$NON-NLS-1$
        assertEquals(Integer.valueOf(5), forwarded.getLineWidth());
        assertEquals(MarkStyle.DEFAULT, UiScreenshotTool.markDefaults(arguments("{\"replay\":true}"), preferences)); //$NON-NLS-1$
        assertEquals("a step of a script ignores also forwarded defaults", MarkStyle.DEFAULT, //$NON-NLS-1$
            UiScreenshotTool.markDefaults(arguments("{\"replay\":true,\"markDefaults\":{\"lineWidth\":5}}"), preferences)); //$NON-NLS-1$

        UiScreenshotTool.Request request = UiScreenshotTool.Request
            .parse(arguments("{\"mark\":[{\"ref\":\"w3\"},{\"ref\":\"w4\",\"color\":\"#112233\",\"radius\":2}]}"), preferences, null, TabGap.DEFAULT); //$NON-NLS-1$
        assertEquals(preferences, request.getMarks().get(0).getStyle());
        MarkStyle own = request.getMarks().get(1).getStyle();
        assertEquals(Integer.valueOf(0x112233), own.getColor());
        assertEquals(Integer.valueOf(3), own.getLineWidth());
        assertEquals(Integer.valueOf(2), own.getRadius());
        assertEquals(Integer.valueOf(6), own.getPadding());
    }

    /**
     * The color of the active title bar of an image, that names none, like the
     * defaults of the marks: the color, that the forwarding RDi passes, else
     * the preference of the test instance; a step of a script takes none, so
     * that a changed preference does not change its image.
     */
    @Test
    public void testTitleBarColorDefault() {
        Integer preference = Integer.valueOf(0x0078D4);

        assertEquals("the preference of the test instance", preference, UiScreenshotTool.titleBarColorDefault(arguments("{}"), preference)); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(UiScreenshotTool.titleBarColorDefault(arguments("{}"), null)); //$NON-NLS-1$
        assertEquals("the color of the forwarding RDi", Integer.valueOf(0x00FF00), //$NON-NLS-1$
            UiScreenshotTool.titleBarColorDefault(arguments("{\"titleBarColorDefault\":\"#00ff00\"}"), preference)); //$NON-NLS-1$
        assertNull("the forwarding RDi takes none", //$NON-NLS-1$
            UiScreenshotTool.titleBarColorDefault(arguments("{\"titleBarColorDefault\":\"\"}"), preference)); //$NON-NLS-1$
        assertNull("a step of a script ignores also a forwarded color", //$NON-NLS-1$
            UiScreenshotTool.titleBarColorDefault(arguments("{\"replay\":true,\"titleBarColorDefault\":\"#00FF00\"}"), preference)); //$NON-NLS-1$

        for (String invalid : new String[] { "{\"titleBarColorDefault\":\"white\"}", "{\"titleBarColorDefault\":null}", //$NON-NLS-1$ //$NON-NLS-2$
            "{\"titleBarColorDefault\":255}" }) { //$NON-NLS-1$
            try {
                UiScreenshotTool.titleBarColorDefault(arguments(invalid), preference);
                fail("accepted: " + invalid); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(invalid, "Argument 'titleBarColorDefault' must be a color #RRGGBB or empty.", e.getMessage()); //$NON-NLS-1$
            }
        }
    }

    /**
     * The color of the active title bar: the one of the call, else the default;
     * another title bar and a control ignore the default, and the journal names
     * the color, that the image got.
     */
    @Test
    public void testTitleBarColorFromDefault() {
        Integer white = Integer.valueOf(0xFFFFFF);

        assertEquals(white, UiScreenshotTool.Request.parse(arguments("{}"), MarkStyle.DEFAULT, white, TabGap.DEFAULT).getTitleBarColor()); //$NON-NLS-1$
        assertEquals("the color of the call", Integer.valueOf(0x112233), //$NON-NLS-1$
            UiScreenshotTool.Request.parse(arguments("{\"titleBarColor\":\"#112233\"}"), MarkStyle.DEFAULT, white, TabGap.DEFAULT) //$NON-NLS-1$
                .getTitleBarColor());
        for (String other : new String[] { "{\"titleBar\":\"inactive\"}", "{\"titleBar\":\"tinted\"}", "{\"titleBar\":\"none\"}", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "{\"ref\":\"w1\"}" }) { //$NON-NLS-1$
            assertNull(other, UiScreenshotTool.Request.parse(arguments(other), MarkStyle.DEFAULT, white, TabGap.DEFAULT).getTitleBarColor());
        }

        String file = quote(new File(folder.getRoot(), "p.png").getPath()); //$NON-NLS-1$
        JsonObject image = arguments("{\"shell\":\"P\",\"file\":" + file + ",\"width\":800,\"height\":600,\"titleBarColorDefault\":\"#FFFFFF\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"shell\":\"P\",\"file\":" + file + ",\"width\":800,\"height\":600,\"titleBarColor\":\"#FFFFFF\",\"titleBar\":\"active\"}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(image, UiScreenshotTool.Request.parse(image, MarkStyle.DEFAULT, white, TabGap.DEFAULT), false, null));
    }

    /**
     * Review 1.10: the title bar of an image of a shell - the requested one, if
     * this RDi can draw it; for an image for the documentation else an error,
     * for an image for the AI the next best one with a hint. Review F1.1: a
     * maximized shell is restored first, like a minimized one.
     */
    @Test
    public void testTitleBar() {
        List<String> hints = new ArrayList<>();
        UiScreenshotTool.TitleBar active = UiScreenshotTool.TitleBar.ACTIVE;
        assertEquals(active, UiScreenshotTool.titleBar(active, true, false, false, true, 4950, true, hints));
        assertEquals(UiScreenshotTool.TitleBar.NONE,
            UiScreenshotTool.titleBar(UiScreenshotTool.TitleBar.NONE, false, true, true, false, 4630, true, hints));
        assertEquals("inactive needs no DwmSetWindowAttribute", UiScreenshotTool.TitleBar.INACTIVE, //$NON-NLS-1$
            UiScreenshotTool.titleBar(UiScreenshotTool.TitleBar.INACTIVE, true, false, false, false, 4630, true, hints));
        assertTrue(hints.isEmpty());

        String[][] cases = {
            { "printWindow", "No image: the title bar needs the function PrintWindow of Windows, that is not available.", //$NON-NLS-1$ //$NON-NLS-2$
                "none", "The title bar is none: the title bar needs the function PrintWindow of Windows, that is not available." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "minimized", "No image: the shell is minimized, restore it.", "none", "The title bar is none: the shell is minimized, restore it." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            { "maximized", "No image: the shell is maximized, restore it.", "none", "The title bar is none: the shell is maximized, restore it." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            { "canFix", //$NON-NLS-1$
                "No image: the title bar 'active' needs the function DwmSetWindowAttribute, that SWT 4630 of this RDi lacks (RDi 9.8 or later has " //$NON-NLS-1$
                    + "it): give 'titleBar': 'inactive', 'tinted' or 'none'.", //$NON-NLS-1$
                "tinted", "The title bar is tinted: the title bar 'active' needs the function DwmSetWindowAttribute, that SWT 4630 of this RDi lacks " //$NON-NLS-1$ //$NON-NLS-2$
                    + "(RDi 9.8 or later has it): give 'titleBar': 'inactive', 'tinted' or 'none'." } }; //$NON-NLS-1$
        for (String[] missing : cases) {
            boolean printWindow = !"printWindow".equals(missing[0]); //$NON-NLS-1$
            boolean minimized = "minimized".equals(missing[0]); //$NON-NLS-1$
            boolean maximized = "maximized".equals(missing[0]); //$NON-NLS-1$
            boolean canFix = !"canFix".equals(missing[0]); //$NON-NLS-1$
            try {
                UiScreenshotTool.titleBar(active, printWindow, minimized, maximized, canFix, 4630, true, hints);
                fail("an image for the documentation without " + missing[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(missing[1], e.getMessage());
            }
            assertTrue(hints.isEmpty());
            assertEquals(missing[0], missing[2],
                UiScreenshotTool.titleBar(active, printWindow, minimized, maximized, canFix, 4630, false, hints).getText());
            assertEquals(Collections.singletonList(missing[3]), hints);
            hints.clear();
        }
    }

    /**
     * Review 1.10: Windows did not draw the window right - an error for an
     * image for the documentation, else the image without title bar and a hint.
     */
    @Test
    public void testWithoutTitleBar() {
        List<String> hints = new ArrayList<>();
        try {
            UiScreenshotTool.withoutTitleBar("PrintWindow failed", true, hints); //$NON-NLS-1$
            fail("an image for the documentation"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("No image with the title bar: PrintWindow failed. Give 'titleBar': 'none' for the content only.", e.getMessage()); //$NON-NLS-1$
        }
        assertTrue(hints.isEmpty());
        UiScreenshotTool.withoutTitleBar("PrintWindow failed", false, hints); //$NON-NLS-1$
        assertEquals(Collections.singletonList("The image has no title bar: PrintWindow failed."), hints); //$NON-NLS-1$
    }

    /**
     * Review 1.8: the result of an image for the documentation names the
     * rendering, in which it was taken, also without a script.
     */
    @Test
    public void testWritten() {
        assertEquals(
            ", written in full size (720x920 pixels) to C:/images/p.png, rendered with {\"swt\":4630,\"os\":\"Windows 11 10.0\"," //$NON-NLS-1$
                + "\"dpi\":96,\"autoScale\":\"default\",\"theme\":\"default\",\"font\":\"Segoe UI 9\"}", //$NON-NLS-1$
            UiScreenshotTool.written("C:/images/p.png", 720, 920, Rendering.of(4630, "Windows 11 10.0", 96, "default", "default", "Segoe UI 9"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        assertEquals("the rendering could not be read", ", written in full size (720x920 pixels) to C:/images/p.png", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.written("C:/images/p.png", 720, 920, null)); //$NON-NLS-1$
    }

    /**
     * An image for the documentation, whose shell has not the requested size,
     * would not look like the others: it is not written.
     */
    @Test
    public void testSizeError() {
        assertEquals("The shell is 900 x 1460 instead of 900 x 3000: the screen limits its size. The image is not written: give a size, that the " //$NON-NLS-1$
            + "shell can have.", UiScreenshotTool.sizeError("The shell is 900 x 1460 instead of 900 x 3000: the screen limits its size.")); //$NON-NLS-1$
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
     * The check of ui_replay ('screenshots': 'check') compares the pixels of an
     * image with those of its file, which ImageLoader reads; a file, that is
     * missing or no image, differs, too.
     */
    @Test
    public void testCompare() throws Exception {
        ImageData image = image(0xFFFFFF);
        File file = new File(folder.getRoot(), "p.png"); //$NON-NLS-1$
        save(image, file);
        List<ImageComparison.Area> widgets = Collections.singletonList(new ImageComparison.Area(new PixelRect(0, 0, 4, 2), "label [w1]")); //$NON-NLS-1$
        assertEquals("same", UiScreenshotTool.compare(image, widgets, file)); //$NON-NLS-1$

        ImageData other = image(0xFFFFFF);
        other.setPixel(1, 0, 0x0000FF);
        other.setPixel(3, 2, 0x0000FF);
        assertEquals("differs: 2 px in x=1..3, y=0..2 - label [w1] (1 px), outside of the widgets (1 px)", //$NON-NLS-1$
            UiScreenshotTool.compare(other, widgets, file));

        assertEquals("differs: there is no file", UiScreenshotTool.compare(image, widgets, new File(folder.getRoot(), "missing.png"))); //$NON-NLS-1$ //$NON-NLS-2$
        File broken = folder.newFile("broken.png"); //$NON-NLS-1$
        Files.write(broken.toPath(), "no image".getBytes(StandardCharsets.UTF_8)); //$NON-NLS-1$
        assertTrue(UiScreenshotTool.compare(image, widgets, broken).startsWith("differs: the file cannot be read: ")); //$NON-NLS-1$
    }

    private static ImageData image(int aColor) {
        ImageData data = new ImageData(4, 3, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        for (int y = 0; y < data.height; y++) {
            for (int x = 0; x < data.width; x++) {
                data.setPixel(x, y, aColor);
            }
        }
        return data;
    }

    private static void save(ImageData anImage, File aFile) {
        ImageLoader loader = new ImageLoader();
        loader.data = new ImageData[] { anImage };
        loader.save(aFile.getPath(), SWT.IMAGE_PNG);
    }

    /**
     * The space after the last tab (plan of the size of dialogs for images):
     * the one of the call for an image of a shell for the documentation, else
     * the default; the journal keeps the one of the call, not the default of
     * the forwarding RDi.
     */
    @Test
    public void testTabGap() {
        String file = quote(new File(folder.getRoot(), "p.png").getPath()); //$NON-NLS-1$
        assertEquals(TabGap.DEFAULT, UiScreenshotTool.Request.parse(arguments("{}")).getTabGap()); //$NON-NLS-1$
        assertEquals(50, UiScreenshotTool.Request
            .parse(arguments("{\"file\":" + file + ",\"width\":800,\"height\":600}"), MarkStyle.DEFAULT, null, 50).getTabGap()); //$NON-NLS-1$ //$NON-NLS-2$

        JsonObject image = arguments("{\"shell\":\"P\",\"file\":" + file + ",\"width\":800,\"height\":600,\"tabGap\":120,\"tabGapDefault\":50}"); //$NON-NLS-1$ //$NON-NLS-2$
        UiScreenshotTool.Request request = UiScreenshotTool.Request.parse(image, MarkStyle.DEFAULT, null, 50);
        assertEquals(120, request.getTabGap());
        assertEquals("{\"shell\":\"P\",\"file\":" + file + ",\"width\":800,\"height\":600,\"tabGap\":120,\"titleBar\":\"active\"}", //$NON-NLS-1$ //$NON-NLS-2$
            UiScreenshotTool.journalArguments(image, request, false, null));

        assertEquals(1, UiScreenshotTool.Request.parse(arguments("{\"file\":" + file + ",\"width\":800,\"height\":600,\"tabGap\":1}")).getTabGap()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(300,
            UiScreenshotTool.Request.parse(arguments("{\"file\":" + file + ",\"width\":800,\"height\":600,\"tabGap\":300}")).getTabGap()); //$NON-NLS-1$ //$NON-NLS-2$
        String[][] cases = { { "{\"file\":" + file + ",\"width\":800,\"height\":600,\"tabGap\":0}", "Argument 'tabGap' must be at least 1." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"file\":" + file + ",\"width\":800,\"height\":600,\"tabGap\":301}", "Argument 'tabGap' must be at most 300." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"file\":" + file + ",\"width\":800,\"height\":600,\"tabGap\":8.5}", "Argument 'tabGap' must be an integer." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"tabGap\":80}", "Argument 'tabGap' is for the image of a shell for the documentation, with 'file' and without 'ref'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w7\",\"file\":" + file + ",\"width\":800,\"height\":600,\"tabGap\":80}", //$NON-NLS-1$ //$NON-NLS-2$
                "Argument 'tabGap' is for the image of a shell for the documentation, with 'file' and without 'ref'." } }; //$NON-NLS-1$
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
     * The default of the space after the last tab: for a step of a script the
     * one of the code, else the one, that the forwarding RDi passes, else the
     * preference of the test instance.
     */
    @Test
    public void testTabGapDefault() {
        assertEquals(TabGap.DEFAULT, UiScreenshotTool.tabGapDefault(arguments("{\"replay\":true,\"tabGapDefault\":50}"), 60)); //$NON-NLS-1$
        assertEquals(50, UiScreenshotTool.tabGapDefault(arguments("{\"tabGapDefault\":50}"), 60)); //$NON-NLS-1$
        assertEquals(60, UiScreenshotTool.tabGapDefault(arguments("{}"), 60)); //$NON-NLS-1$
        try {
            UiScreenshotTool.tabGapDefault(arguments("{\"tabGapDefault\":301}"), 60); //$NON-NLS-1$
            fail("accepted 301"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("Argument 'tabGapDefault' must be at most 300.", e.getMessage()); //$NON-NLS-1$
        }
    }

    /**
     * The input schema names 'tabGap' with its range.
     */
    @Test
    public void testTabGapInSchema() {
        JsonObject tabGap = new UiScreenshotTool().getInputSchema().getAsJsonObject("properties").getAsJsonObject("tabGap"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("integer", tabGap.get("type").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(1, tabGap.get("minimum").getAsInt()); //$NON-NLS-1$
        assertEquals(300, tabGap.get("maximum").getAsInt()); //$NON-NLS-1$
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
