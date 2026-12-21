/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.ui.model.ReplayRunner;
import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.Scope;

/**
 * The arguments of ui_replay and the scripts, that it reads: one file, or all
 * files *.json of a folder by name. The test lies in the package of the tools,
 * because the request is package visible.
 */
public class UiReplayToolTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testArguments() {
        UiReplayTool.Request request = UiReplayTool.Request.parse(arguments("{\"file\":" + quote(folder.getRoot().getPath()) + "}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(folder.getRoot(), request.getFile());
        assertEquals(10, request.getWaitSeconds());
        assertEquals(50, request.getTimeoutSeconds());
        assertEquals("images only on request", ReplayRunner.Images.SKIP, request.getImages()); //$NON-NLS-1$
        assertEquals(ReplayRunner.Images.WRITE, UiReplayTool.Request.parse(arguments("{\"file\":" + quote(folder.getRoot().getPath()) //$NON-NLS-1$
            + ",\"screenshots\":true}")).getImages()); //$NON-NLS-1$
        assertEquals(ReplayRunner.Images.SKIP, UiReplayTool.Request.parse(arguments("{\"file\":" + quote(folder.getRoot().getPath()) //$NON-NLS-1$
            + ",\"screenshots\":false}")).getImages()); //$NON-NLS-1$
        assertEquals("compare the images with their files", ReplayRunner.Images.CHECK, UiReplayTool.Request.parse(arguments("{\"file\":" //$NON-NLS-1$ //$NON-NLS-2$
            + quote(folder.getRoot().getPath()) + ",\"screenshots\":\"check\"}")).getImages()); //$NON-NLS-1$

        request = UiReplayTool.Request
            .parse(arguments("{\"file\":" + quote(folder.getRoot().getPath()) + ",\"waitSeconds\":60,\"timeoutSeconds\":600}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(60, request.getWaitSeconds());
        assertEquals(600, request.getTimeoutSeconds());
        // A step, that begins at the end of the time: its look 1 s, its action
        // 20 s, after its failure the snapshot and the closing 5 s, the
        // closing at least 2 s; 2 s for the network.
        assertEquals("the forwarding waits 30 s longer", 630000, new UiReplayTool().getForwardingTimeoutMillis( //$NON-NLS-1$
            arguments("{\"file\":" + quote(folder.getRoot().getPath()) + ",\"timeoutSeconds\":600}"))); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * The isolation is on, as soon as images are written or checked, and only
     * the argument switches it off.
     */
    @Test
    public void testIsolation() {
        String file = "{\"file\":" + quote(folder.getRoot().getPath()); //$NON-NLS-1$
        assertEquals("without images", false, UiReplayTool.Request.parse(arguments(file + "}")).isIsolation()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(true, UiReplayTool.Request.parse(arguments(file + ",\"screenshots\":true}")).isIsolation()); //$NON-NLS-1$
        assertEquals(true, UiReplayTool.Request.parse(arguments(file + ",\"screenshots\":\"check\"}")).isIsolation()); //$NON-NLS-1$
        assertEquals("the way out", false, UiReplayTool.Request.parse(arguments(file + ",\"screenshots\":true,\"isolation\":false}")).isIsolation()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(true, UiReplayTool.Request.parse(arguments(file + ",\"isolation\":true}")).isIsolation()); //$NON-NLS-1$
        assertEquals("\"isolation\": false", UiReplayTool.ISOLATION_OFF); //$NON-NLS-1$
    }

    /**
     * A look for a target, the snapshot and the closing of the dialogs wait for
     * the UI thread in whole seconds, rounded up, at least 1 s, at most 10 s.
     */
    @Test
    public void testUiSeconds() {
        long[][] cases = { { -500, 1 }, { 0, 1 }, { 1, 1 }, { 1000, 1 }, { 1001, 2 }, { 4800, 5 }, { 10000, 10 }, { 49000, 10 } };
        for (long[] millis : cases) {
            assertEquals(String.valueOf(millis[0]), millis[1], ReplayEnvironment.uiSeconds(millis[0]));
        }
    }

    /**
     * Why a look found no root: the scope is not open, or no tool item shows
     * the view menu of the view of viewMenu().
     */
    @Test
    public void testNotOpen() {
        assertEquals("shell(\"Preferences\").bot() is not open", ReplayEnvironment.notOpen(Scope.shell("Preferences"), "button(\"OK\")")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("viewById(\"v\") is not open", ReplayEnvironment.notOpen(Scope.viewToolBar("v"), "toolbarPushButton(\"Refresh\")")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(
            "the tool item viewMenu() of viewById(\"v\") is not shown - its view is not open or not the selected view of its stack, or it has no view menu now", //$NON-NLS-1$
            ReplayEnvironment.notOpen(Scope.viewToolBar("v"), " viewMenu() ")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("viewById(\"v\").bot() is not open", ReplayEnvironment.notOpen(Scope.view("v"), "viewMenu()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * The test instance has a tool for every step, that a script may have.
     */
    @Test
    public void testToolsOfTheSteps() {
        ReplayEnvironment environment = new ReplayEnvironment(null, null, "en"); //$NON-NLS-1$
        for (String tool : ReplayStep.getTools()) {
            assertTrue(tool, environment.knows(tool));
        }
    }

    /**
     * Outside of a running platform, e.g. in this test, the error log is not
     * written, and logging does not fail.
     */
    @Test
    public void testLogErrorWithoutPlatform() {
        AbstractUiTool.logError("A step of ui_replay failed unexpectedly.", new IllegalStateException("test")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testInvalidArguments() {
        String path = quote(folder.getRoot().getPath());
        String[][] cases = { { "{}", "Argument 'file' is missing." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"file\":\"ui-scripts\"}", "Argument 'file' must be an absolute path." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"file\":" + path + ",\"waitSeconds\":61}", "Argument 'waitSeconds' must be at most 60." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"file\":" + path + ",\"waitSeconds\":0}", "Argument 'waitSeconds' must be at least 1." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"file\":" + path + ",\"timeoutSeconds\":601}", "Argument 'timeoutSeconds' must be at most 600." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"file\":" + path + ",\"screenshots\":\"write\"}", "Argument 'screenshots' must be true, false or \"check\"." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"file\":" + path + ",\"screenshots\":1}", "Argument 'screenshots' must be true, false or \"check\"." }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            { "{\"file\":" + path + ",\"isolation\":\"no\"}", "Argument 'isolation' must be true or false." } }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        for (String[] invalid : cases) {
            try {
                UiReplayTool.Request.parse(arguments(invalid[0]));
                fail("accepted: " + invalid[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(invalid[0], invalid[1], e.getMessage());
            }
        }
    }

    /**
     * Only a step of ui_replay with 'screenshots': 'check' compares its image
     * with its file: 'checkImage' in another call does nothing.
     */
    @Test
    public void testImageCheck() {
        assertEquals(true, UiArguments.isImageCheck(arguments("{\"replay\":true,\"checkImage\":true}"))); //$NON-NLS-1$
        assertEquals(false, UiArguments.isImageCheck(arguments("{\"checkImage\":true}"))); //$NON-NLS-1$
        assertEquals(false, UiArguments.isImageCheck(arguments("{\"replay\":true}"))); //$NON-NLS-1$
    }

    @Test
    public void testSources_folder() throws Exception {
        write("b-second.json", "{\"b\":1}"); //$NON-NLS-1$ //$NON-NLS-2$
        write("A-first.json", "{\"a\":1}"); //$NON-NLS-1$ //$NON-NLS-2$
        write("notes.txt", "x"); //$NON-NLS-1$ //$NON-NLS-2$
        new File(folder.getRoot(), "sub.json").mkdir(); //$NON-NLS-1$

        List<ReplayRunner.Source> sources = UiReplayTool.sources(folder.getRoot());
        assertEquals(2, sources.size());
        assertEquals("by name, ignoring case", new File(folder.getRoot(), "A-first.json").getPath(), sources.get(0).getName()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"a\":1}", sources.get(0).getText()); //$NON-NLS-1$
        assertEquals(new File(folder.getRoot(), "b-second.json").getPath(), sources.get(1).getName()); //$NON-NLS-1$
    }

    @Test
    public void testSources_fileAndErrors() throws Exception {
        File file = write("ümlaut.json", "{\"description\":\"Größe\"}"); //$NON-NLS-1$ //$NON-NLS-2$
        List<ReplayRunner.Source> sources = UiReplayTool.sources(file);
        assertEquals(1, sources.size());
        assertEquals("UTF-8", "{\"description\":\"Größe\"}", sources.get(0).getText()); //$NON-NLS-1$ //$NON-NLS-2$

        File missing = new File(folder.getRoot(), "missing.json"); //$NON-NLS-1$
        try {
            UiReplayTool.sources(missing);
            fail("missing file accepted"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("There is no file or folder " + missing.getPath() + ".", e.getMessage()); //$NON-NLS-1$ //$NON-NLS-2$
        }

        File empty = folder.newFolder("empty"); //$NON-NLS-1$
        try {
            UiReplayTool.sources(empty);
            fail("empty folder accepted"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("The folder " + empty.getPath() + " has no scripts (*.json).", e.getMessage()); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    private File write(String aName, String aText) throws Exception {
        File file = new File(folder.getRoot(), aName);
        Files.write(file.toPath(), aText.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }

    private static String quote(String aText) {
        return "\"" + aText.replace("\\", "\\\\") + "\""; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }
}
