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

import java.util.Arrays;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.Scope;

/**
 * A step of a script becomes the arguments of its tool: 'scope', 'locator',
 * 'item' and 'row' name the target, which ui_replay finds and passes as 'ref';
 * an action returns no snapshot and is not recorded in the journal.
 */
public class ReplayStepTest {

    /**
     * ui_wait has no target: its condition says, what it waits for; ui_journal
     * never writes a scope or a locator for it.
     */
    private static final String WAIT_WITH_TARGET = "A step of ui_wait names its condition with 'shell', 'text', 'gone' or 'jobsIdle', " //$NON-NLS-1$
        + "not with 'scope' or 'locator'."; //$NON-NLS-1$

    @Test
    public void testClick() {
        ReplayStep step = ReplayStep.of(json("{\"tool\":\"ui_click\",\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"button(\\\"OK\\\")\"}")); //$NON-NLS-1$
        assertEquals("ui_click", step.getTool()); //$NON-NLS-1$
        assertEquals(Scope.shell("P"), step.getScope()); //$NON-NLS-1$
        assertEquals("button(\"OK\")", step.getLocator()); //$NON-NLS-1$
        assertNull(step.getItem());
        assertNull(step.getRow());
        assertTrue(step.isActing());
        assertEquals("{\"ref\":\"w5\",\"snapshot\":false,\"replay\":true}", step.toArguments("w5").toString()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testItemAndRow() {
        ReplayStep step = ReplayStep
            .of(json("{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"tree()\",\"item\":[\"A\",\"B\"],\"double\":true}")); //$NON-NLS-1$
        assertEquals(Arrays.asList("A", "B"), step.getItem()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("{\"double\":true,\"ref\":\"w9\",\"snapshot\":false,\"replay\":true}", step.toArguments("w9").toString()); //$NON-NLS-1$ //$NON-NLS-2$

        step = ReplayStep.of(json("{\"tool\":\"ui_check\",\"scope\":\"workbench()\",\"locator\":\"table()\",\"row\":\"Zeile 1\",\"checked\":true}")); //$NON-NLS-1$
        assertEquals("Zeile 1", step.getRow()); //$NON-NLS-1$
        assertEquals("{\"checked\":true,\"ref\":\"w3\",\"snapshot\":false,\"replay\":true}", step.toArguments("w3").toString()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testWithoutTarget() {
        ReplayStep command = ReplayStep.of(json("{\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"x\"}")); //$NON-NLS-1$
        assertNull(command.getLocator());
        assertEquals(Scope.workbench(), command.getScope());
        assertFalse(command.isActing());
        assertEquals("{\"id\":\"x\",\"snapshot\":false,\"replay\":true}", command.toArguments(null).toString()); //$NON-NLS-1$

        ReplayStep key = ReplayStep.of(json("{\"tool\":\"ui_key\",\"scope\":\"shell(\\\"P\\\").bot()\",\"keys\":\"ESC\"}")); //$NON-NLS-1$
        assertFalse("ESC without a target waits for its shell, not for 'enabled'", key.isActing()); //$NON-NLS-1$
    }

    /**
     * The steps on an open native menu have no locator: ui_replay waits for the
     * shell of their scope and passes 'nativeMenu' to the tool.
     */
    @Test
    public void testNativeMenu() {
        ReplayStep menu = ReplayStep.of(json("{\"tool\":\"ui_menu\",\"scope\":\"workbench()\",\"path\":\"Maximieren\",\"nativeMenu\":true}")); //$NON-NLS-1$
        assertNull(menu.getLocator());
        assertEquals(Scope.workbench(), menu.getScope());
        assertEquals("{\"path\":\"Maximieren\",\"nativeMenu\":true,\"snapshot\":false,\"replay\":true}", menu.toArguments(null).toString()); //$NON-NLS-1$

        ReplayStep key = ReplayStep.of(json("{\"tool\":\"ui_key\",\"scope\":\"workbench()\",\"keys\":\"ESC\",\"nativeMenu\":true}")); //$NON-NLS-1$
        assertEquals("{\"keys\":\"ESC\",\"nativeMenu\":true,\"snapshot\":false,\"replay\":true}", key.toArguments(null).toString()); //$NON-NLS-1$
    }

    @Test
    public void testChecksDoNotWaitForEnabled() {
        ReplayStep expect = ReplayStep
            .of(json("{\"tool\":\"ui_expect\",\"scope\":\"workbench()\",\"locator\":\"button(\\\"OK\\\")\",\"state\":[\"disabled\"]}")); //$NON-NLS-1$
        assertFalse(expect.isActing());
        assertEquals("checks return no snapshot argument", "{\"state\":[\"disabled\"],\"ref\":\"w1\",\"replay\":true}", //$NON-NLS-1$ //$NON-NLS-2$
            expect.toArguments("w1").toString()); //$NON-NLS-1$

        ReplayStep wait = ReplayStep.of(json("{\"tool\":\"ui_wait\",\"shell\":\"P\",\"timeoutSeconds\":5}")); //$NON-NLS-1$
        assertNull(wait.getScope());
        assertEquals("{\"shell\":\"P\",\"timeoutSeconds\":5,\"replay\":true}", wait.toArguments(null).toString()); //$NON-NLS-1$
    }

    /**
     * An image for the documentation: no snapshot, no image in the result; a
     * path relative to the script is resolved against its folder.
     */
    @Test
    public void testScreenshot() {
        ReplayStep step = ReplayStep
            .of(json("{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"P\\\").bot()\",\"file\":\"images/p.png\",\"width\":800," //$NON-NLS-1$
                + "\"height\":600}")); //$NON-NLS-1$
        assertTrue(step.isScreenshot());
        assertFalse(step.isActing());
        assertEquals("{\"file\":\"images/p.png\",\"width\":800,\"height\":600,\"returnImage\":false,\"replay\":true}", //$NON-NLS-1$
            step.toArguments(null).toString());

        String resolved = new java.io.File("scripts", "images/p.png").getPath(); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(resolved, step.resolveFile(new java.io.File("scripts")).toArguments(null).get("file").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$
        String absolute = new java.io.File("C:/docs/p.png").getPath(); //$NON-NLS-1$
        ReplayStep absoluteStep = ReplayStep.of(json("{\"tool\":\"ui_screenshot\",\"file\":" + new com.google.gson.JsonPrimitive(absolute) + "}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("an absolute path stays", absolute, //$NON-NLS-1$
            absoluteStep.resolveFile(new java.io.File("scripts")).toArguments(null).get("file").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(ReplayStep.of(json("{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"tree()\"}")).isScreenshot()); //$NON-NLS-1$
    }

    /**
     * A step of ui_file_dialog has no target: it answers the next dialog. Its
     * paths, that are relative to the script, are resolved against the folder
     * of the script.
     */
    @Test
    public void testFileDialog() {
        ReplayStep step = ReplayStep.of(json("{\"tool\":\"ui_file_dialog\",\"path\":\"data/a.dmp\"}")); //$NON-NLS-1$
        assertEquals(null, step.getScope());
        assertEquals(null, step.getLocator());
        assertFalse(step.isActing());
        assertEquals("not an action: no 'snapshot'", "{\"path\":\"data/a.dmp\",\"replay\":true}", step.toArguments(null).toString()); //$NON-NLS-1$ //$NON-NLS-2$

        java.io.File folder = new java.io.File("C:/w/ui-scripts"); //$NON-NLS-1$
        assertEquals(new java.io.File(folder, "data/a.dmp").getPath(), step.resolveFile(folder).toArguments(null).get("path").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$

        ReplayStep paths = ReplayStep.of(json("{\"tool\":\"ui_file_dialog\",\"paths\":[\"data/a.txt\",\"C:/x/b.txt\"]}")); //$NON-NLS-1$
        com.google.gson.JsonArray resolved = paths.resolveFile(folder).toArguments(null).get("paths").getAsJsonArray(); //$NON-NLS-1$
        assertEquals(new java.io.File(folder, "data/a.txt").getPath(), resolved.get(0).getAsString()); //$NON-NLS-1$
        assertEquals("an absolute path stays", "C:/x/b.txt", resolved.get(1).getAsString()); //$NON-NLS-1$ //$NON-NLS-2$

        ReplayStep absolute = ReplayStep.of(json("{\"tool\":\"ui_file_dialog\",\"path\":\"C:/x\",\"dialog\":\"directory\"}")); //$NON-NLS-1$
        assertTrue("nothing to resolve", absolute.resolveFile(folder) == absolute); //$NON-NLS-1$
        ReplayStep cancel = ReplayStep.of(json("{\"tool\":\"ui_file_dialog\",\"cancel\":true}")); //$NON-NLS-1$
        assertTrue(cancel.resolveFile(folder) == cancel);

        try {
            ReplayStep.of(json("{\"tool\":\"ui_file_dialog\",\"scope\":\"workbench()\",\"cancel\":true}")); //$NON-NLS-1$
            fail("A step of ui_file_dialog with a scope is expected to fail."); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("A step of ui_file_dialog has no 'scope' and no 'locator': it answers the next dialog.", e.getMessage()); //$NON-NLS-1$
        }
        assertTrue(ReplayStep.getTools().contains("ui_file_dialog")); //$NON-NLS-1$
    }

    /**
     * A step of ui_message_box has no target: it answers the next message box.
     * It has no file to resolve.
     */
    @Test
    public void testMessageBox() {
        ReplayStep step = ReplayStep.of(json("{\"tool\":\"ui_message_box\",\"button\":\"NO\",\"text\":\"Aktion\"}")); //$NON-NLS-1$
        assertEquals(null, step.getScope());
        assertEquals(null, step.getLocator());
        assertFalse(step.isActing());
        assertEquals("not an action: no 'snapshot'", "{\"button\":\"NO\",\"text\":\"Aktion\",\"replay\":true}", //$NON-NLS-1$ //$NON-NLS-2$
            step.toArguments(null).toString());
        assertTrue("nothing to resolve", step.resolveFile(new java.io.File("C:/w/ui-scripts")) == step); //$NON-NLS-1$ //$NON-NLS-2$

        for (String field : new String[] { "\"scope\":\"workbench()\"", "\"locator\":\"button(\\\"OK\\\")\"" }) { //$NON-NLS-1$ //$NON-NLS-2$
            try {
                ReplayStep.of(json("{\"tool\":\"ui_message_box\"," + field + ",\"button\":\"OK\"}")); //$NON-NLS-1$ //$NON-NLS-2$
                fail("A step of ui_message_box with " + field + " is expected to fail."); //$NON-NLS-1$ //$NON-NLS-2$
            } catch (IllegalArgumentException e) {
                assertEquals("A step of ui_message_box has no 'scope' and no 'locator': it answers the next message box.", e.getMessage()); //$NON-NLS-1$
            }
        }
        assertTrue(ReplayStep.getTools().contains("ui_message_box")); //$NON-NLS-1$
    }

    /**
     * ui_resize acts on a sash, which its locator names; the script has its
     * weights.
     */
    @Test
    public void testResize() {
        ReplayStep step = ReplayStep
            .of(json("{\"tool\":\"ui_resize\",\"scope\":\"shell(\\\"Run Configurations\\\").bot()\",\"locator\":\"sash()\",\"weights\":[262,738]}")); //$NON-NLS-1$
        assertEquals("sash()", step.getLocator()); //$NON-NLS-1$
        assertTrue(step.isActing());
        assertEquals("{\"weights\":[262,738],\"ref\":\"w7\",\"snapshot\":false,\"replay\":true}", step.toArguments("w7").toString()); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("a step written by hand may move the sash by pixels", "by", //$NON-NLS-1$ //$NON-NLS-2$
            ReplayStep.of(json("{\"tool\":\"ui_resize\",\"scope\":\"workbench()\",\"locator\":\"sash(1)\",\"by\":-40}")).toArguments("w8") //$NON-NLS-1$ //$NON-NLS-2$
                .entrySet().iterator().next().getKey());

        assertEquals("a weight 0, that ui_resize records for an area away from the sash", "[441,559,0]", //$NON-NLS-1$ //$NON-NLS-2$
            ReplayStep.of(json("{\"tool\":\"ui_resize\",\"scope\":\"workbench()\",\"locator\":\"sash()\",\"weights\":[441,559,0]}")) //$NON-NLS-1$
                .toArguments("w9").get("weights").toString()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A step of ui_drop names its source with scope and locator and its target
     * as an object like a mark. It is an action: ui_replay waits, until the
     * source is enabled, and calls the tool with 'snapshot': false and the
     * references of source and target.
     */
    @Test
    public void testDrop() {
        ReplayStep step = ReplayStep.of(json("{\"tool\":\"ui_drop\",\"scope\":\"viewById(\\\"v\\\").bot()\",\"locator\":\"tree()\"," //$NON-NLS-1$
            + "\"item\":[\"gfd400\",\"DSG001\"],\"target\":{\"scope\":\"editorByTitle(\\\"DSG001\\\").bot()\",\"locator\":\"table()\",\"row\":\"R1\"}," //$NON-NLS-1$
            + "\"operation\":\"copy\",\"x\":3,\"y\":4}")); //$NON-NLS-1$

        assertTrue(ReplayStep.getTools().contains("ui_drop")); //$NON-NLS-1$
        assertTrue(step.isActing());
        assertEquals(Arrays.asList("gfd400", "DSG001"), step.getItem()); //$NON-NLS-1$ //$NON-NLS-2$
        ReplayStep.Location target = step.getDropTarget();
        assertEquals("editorByTitle(\"DSG001\").bot()", target.getScope().getText()); //$NON-NLS-1$
        assertEquals("table()", target.getLocator()); //$NON-NLS-1$
        assertEquals("R1", target.getRow()); //$NON-NLS-1$
        assertNull(target.getItem());
        assertEquals("{\"operation\":\"copy\",\"x\":3,\"y\":4,\"ref\":\"w7\",\"target\":\"w9\",\"snapshot\":false,\"replay\":true}", //$NON-NLS-1$
            step.toArguments("w7", null, "w9").toString()); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull("no target of a drop in another step", //$NON-NLS-1$
            ReplayStep.of(json("{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"button(\\\"OK\\\")\"}")).getDropTarget()); //$NON-NLS-1$
    }

    @Test
    public void testDrop_invalid() {
        String source = "{\"tool\":\"ui_drop\",\"scope\":\"viewById(\\\"v\\\").bot()\",\"locator\":\"tree()\","; //$NON-NLS-1$
        String[][] cases = { { source + "\"target\":\"w44\"}", "The target of a step of ui_drop must be an object with 'scope' and 'locator'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { source + "\"operation\":\"copy\"}", "The target of a step of ui_drop must be an object with 'scope' and 'locator'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { source + "\"target\":{\"ref\":\"w44\",\"target\":\"composite\"}}", //$NON-NLS-1$
                "The target of a step of ui_drop names its widget with 'scope' and 'locator', not with 'ref'." }, //$NON-NLS-1$
            { source + "\"target\":{\"locator\":\"label(\\\"A\\\")\"}}", "The target of a step of ui_drop needs 'scope' and 'locator'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { source + "\"target\":{\"scope\":\"workbench()\",\"locator\":\"table()\",\"item\":[\"A\"],\"row\":\"B\"}}", //$NON-NLS-1$
                "Give 'item' or 'row', not both." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_drop\",\"target\":{\"scope\":\"workbench()\",\"locator\":\"table()\"}}", //$NON-NLS-1$
                "A step of ui_drop needs a 'scope' and a 'locator' of its source." } }; //$NON-NLS-1$
        for (String[] invalid : cases) {
            try {
                ReplayStep.of(json(invalid[0]));
                fail("accepted: " + invalid[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(invalid[0], invalid[1], e.getMessage());
            }
        }
    }

    @Test
    public void testDescribe() {
        assertEquals("{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"tree()\",\"item\":[\"A\"]}", //$NON-NLS-1$
            ReplayStep.of(json("{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"tree()\",\"item\":[\"A\"]}")).describe()); //$NON-NLS-1$
    }

    @Test
    public void testInvalid() {
        String[][] cases = { { "{\"tool\":\"ui_foo\"}", "Unknown tool 'ui_foo'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"tool\":\"ui_click\",\"ref\":\"w5\"}", "A step names its target with 'scope' and 'locator', not with 'ref'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"tool\":\"ui_click\",\"locator\":\"button(\\\"OK\\\")\"}", "A step with 'locator' needs a 'scope'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"tool\":\"ui_click\",\"scope\":\"shell(\\\"P\\\")\",\"locator\":\"button(\\\"OK\\\")\"}", //$NON-NLS-1$
                "'shell(\"P\")' is no scope of the UI tools." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"tree()\",\"item\":\"A\"}", //$NON-NLS-1$
                "Field 'item' must be an array of strings." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"tree()\",\"item\":[\"A\"],\"row\":\"B\"}", //$NON-NLS-1$
                "Give 'item' or 'row', not both." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"item\":[\"A\"]}", "'item' and 'row' need a 'locator'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"tool\":\"ui_snapshot\"}", "Unknown tool 'ui_snapshot'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"tool\":\"ui_click\",\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"button(\\\"OK\\\"\"}", //$NON-NLS-1$
                "'button(\"OK\"' is no locator of the UI tools." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_click\",\"scope\":\"viewById(\\\"v\\\")\",\"locator\":\"button(\\\"OK\\\")\"}", //$NON-NLS-1$
                "'button(\"OK\")' is no locator of the UI tools." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_click\",\"scope\":\"viewById(\\\"v\\\").bot()\",\"locator\":\"toolbarPushButton(\\\"Refresh\\\")\"}", //$NON-NLS-1$
                "'toolbarPushButton(\"Refresh\")' is no locator of the UI tools." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_menu\",\"scope\":\"viewById(\\\"v\\\").bot()\",\"locator\":\"viewMenu()\",\"path\":\"A\"}", //$NON-NLS-1$
                "'viewMenu()' is no locator of the UI tools." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_menu\",\"scope\":\"viewById(\\\"v\\\")\",\"locator\":\"viewMenu(\\\"View Menu\\\")\",\"path\":\"A\"}", //$NON-NLS-1$
                "'viewMenu(\"View Menu\")' is no locator of the UI tools." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_wait\",\"gone\":\"w12\"}", "'gone' names the reference w12, which a script cannot use: name the shell by its title." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"tool\":\"ui_wait\",\"scope\":\"shell(\\\"P\\\").bot()\",\"shell\":\"P\",\"timeoutSeconds\":2}", WAIT_WITH_TARGET }, //$NON-NLS-1$
            { "{\"tool\":\"ui_wait\",\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"button(\\\"OK\\\")\",\"jobsIdle\":true}", //$NON-NLS-1$
                WAIT_WITH_TARGET },
            { "{\"tool\":\"ui_wait\",\"locator\":\"button(\\\"OK\\\")\",\"shell\":\"P\"}", WAIT_WITH_TARGET }, //$NON-NLS-1$
            { "{\"tool\":\"ui_resize\",\"ref\":\"w5\",\"weights\":[1,2]}", "A step names its target with 'scope' and 'locator', not with 'ref'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"tool\":\"ui_resize\",\"scope\":\"workbench()\",\"weights\":[1,2]}", //$NON-NLS-1$
                "A step of ui_resize needs a 'scope' and a 'locator' of its sash." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_resize\",\"scope\":\"workbench()\",\"locator\":\"sash()\"}", //$NON-NLS-1$
                "A step of ui_resize gives exactly one of 'weights', 'position' and 'by'." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_resize\",\"scope\":\"workbench()\",\"locator\":\"sash()\",\"weights\":[1,2],\"by\":5}", //$NON-NLS-1$
                "A step of ui_resize gives exactly one of 'weights', 'position' and 'by'." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_resize\",\"scope\":\"workbench()\",\"locator\":\"sash()\",\"weights\":[262.5,737.5]}", //$NON-NLS-1$
                "Argument 'weights' must be an array of whole numbers of at least 0, one for each area of the SashForm, e.g. [262, 738]." }, //$NON-NLS-1$
            { "{\"tool\":\"ui_expect\",\"shell\":\" w3 \"}", //$NON-NLS-1$
                "'shell' names the reference w3, which a script cannot use: name the shell by its title." } }; //$NON-NLS-1$
        for (String[] invalid : cases) {
            try {
                ReplayStep.of(json(invalid[0]));
                fail("accepted: " + invalid[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(invalid[0], invalid[1], e.getMessage());
            }
        }
    }

    /**
     * The checks before the run accept the locators of the tool bar of a view
     * and a shell, whose title only looks like a reference.
     */
    @Test
    public void testValidTargets() {
        ReplayStep toolBar = ReplayStep
            .of(json("{\"tool\":\"ui_click\",\"scope\":\"viewById(\\\"v\\\")\",\"locator\":\"toolbarPushButton(\\\"Refresh\\\")\"}")); //$NON-NLS-1$
        assertEquals(Scope.viewToolBar("v"), toolBar.getScope()); //$NON-NLS-1$
        ReplayStep viewMenu = ReplayStep
            .of(json("{\"tool\":\"ui_menu\",\"scope\":\"viewById(\\\"v\\\")\",\"locator\":\"viewMenu()\",\"path\":\"Show > All\"}")); //$NON-NLS-1$
        assertEquals(Scope.viewToolBar("v"), viewMenu.getScope()); //$NON-NLS-1$
        assertEquals("viewMenu()", viewMenu.getLocator()); //$NON-NLS-1$
        assertEquals("Show > All", viewMenu.toArguments(null).get("path").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("tree(1)", ReplayStep.of(json("{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"tree(1)\"}")).getLocator()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("w12x", ReplayStep.of(json("{\"tool\":\"ui_wait\",\"shell\":\"w12x\"}")).toArguments(null).get("shell").getAsString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("w5", ReplayStep.of(json("{\"tool\":\"ui_type\",\"scope\":\"workbench()\",\"locator\":\"text()\",\"text\":\"w5\"}")) //$NON-NLS-1$ //$NON-NLS-2$
            .toArguments(null).get("text").getAsString()); //$NON-NLS-1$
    }

    /**
     * A step of ui_wait gets at most the time, that is left of all scripts: its
     * timeout, or the default of ui_wait, is cut; the step is described as in
     * the script.
     */
    @Test
    public void testLimitTimeout() {
        String wait30 = "{\"tool\":\"ui_wait\",\"jobsIdle\":true,\"timeoutSeconds\":30}"; //$NON-NLS-1$
        ReplayStep step = ReplayStep.of(json(wait30));
        assertTrue(step.isWait());
        ReplayStep limited = step.limitTimeout(5);
        assertEquals("{\"jobsIdle\":true,\"timeoutSeconds\":5,\"replay\":true}", limited.toArguments(null).toString()); //$NON-NLS-1$
        assertEquals(wait30, limited.describe());
        assertTrue("enough time: the same step", step.limitTimeout(30) == step); //$NON-NLS-1$

        ReplayStep withDefault = ReplayStep.of(json("{\"tool\":\"ui_wait\",\"shell\":\"P\"}")); //$NON-NLS-1$
        assertEquals("{\"shell\":\"P\",\"timeoutSeconds\":3,\"replay\":true}", withDefault.limitTimeout(3).toArguments(null).toString()); //$NON-NLS-1$
        assertTrue("the default of 10 s is shorter", withDefault.limitTimeout(11) == withDefault); //$NON-NLS-1$

        ReplayStep invalid = ReplayStep.of(json("{\"tool\":\"ui_wait\",\"shell\":\"P\",\"timeoutSeconds\":\"x\"}")); //$NON-NLS-1$
        assertTrue("ui_wait reports the wrong argument", invalid.limitTimeout(3) == invalid); //$NON-NLS-1$

        ReplayStep click = ReplayStep.of(json("{\"tool\":\"ui_click\",\"scope\":\"workbench()\",\"locator\":\"tree()\",\"timeoutSeconds\":30}")); //$NON-NLS-1$
        assertFalse(click.isWait());
        assertTrue("only ui_wait has a timeout of its own", click.limitTimeout(3) == click); //$NON-NLS-1$
    }

    /**
     * The marks of an image name their widgets by scope and locator, a tree
     * item or a row like a step; ui_replay finds them and gives the tool their
     * references.
     */
    @Test
    public void testMarks() {
        ReplayStep step = ReplayStep.of(json("{\"tool\":\"ui_screenshot\",\"scope\":\"shell(\\\"P\\\").bot()\",\"file\":\"p.png\",\"mark\":[" //$NON-NLS-1$
            + "{\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"group(\\\"Debug\\\")\"}," //$NON-NLS-1$
            + "{\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"tree()\",\"item\":[\"General\",\"Appearance\"],\"area\":\"text\",\"padding\":8}]}")); //$NON-NLS-1$

        assertEquals(2, step.getMarks().size());
        ReplayStep.Mark group = step.getMarks().get(0);
        assertEquals("shell(\"P\").bot()", group.getScope().getText()); //$NON-NLS-1$
        assertEquals("group(\"Debug\")", group.getLocator()); //$NON-NLS-1$
        assertNull(group.getItem());
        assertNull(group.getArea());
        assertNull(group.getStyle().getPadding());
        ReplayStep.Mark item = step.getMarks().get(1);
        assertEquals(Arrays.asList("General", "Appearance"), item.getItem()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("text", item.getArea()); //$NON-NLS-1$
        assertEquals(Integer.valueOf(8), item.getStyle().getPadding());

        assertEquals(
            "{\"file\":\"p.png\",\"mark\":[{\"ref\":\"w7\"},{\"ref\":\"w9\",\"area\":\"text\",\"padding\":8}],\"returnImage\":false,\"replay\":true}", //$NON-NLS-1$
            step.toArguments(null, Arrays.asList("w7", "w9")).toString()); //$NON-NLS-1$ //$NON-NLS-2$
        // The style of a mark, as the journal writes it, goes to the tool;
        // a mark without it gets the default of the code from the tool.
        ReplayStep styled = ReplayStep.of(json("{\"tool\":\"ui_screenshot\",\"file\":\"p.png\",\"mark\":[" //$NON-NLS-1$
            + "{\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"group(\\\"Debug\\\")\",\"color\":\"#0078D4\",\"lineWidth\":3,\"radius\":0,\"padding\":6}]}")); //$NON-NLS-1$
        assertEquals(Integer.valueOf(0x0078D4), styled.getMarks().get(0).getStyle().getColor());
        assertEquals("{\"file\":\"p.png\",\"mark\":[{\"ref\":\"w7\",\"color\":\"#0078D4\",\"lineWidth\":3,\"radius\":0,\"padding\":6}]," //$NON-NLS-1$
            + "\"returnImage\":false,\"replay\":true}", styled.toArguments(null, Arrays.asList("w7")).toString()); //$NON-NLS-1$ //$NON-NLS-2$
        try {
            ReplayStep.of(json("{\"tool\":\"ui_screenshot\",\"file\":\"p.png\",\"mark\":[" //$NON-NLS-1$
                + "{\"scope\":\"shell(\\\"P\\\").bot()\",\"locator\":\"group(\\\"Debug\\\")\",\"lineWidth\":11}]}")); //$NON-NLS-1$
            fail("a line width of 11 accepted"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("The line width of a mark must be a whole number of pixels from 1 to 10.", e.getMessage()); //$NON-NLS-1$
        }
        assertTrue("a step of an image without marks", //$NON-NLS-1$
            ReplayStep.of(json("{\"tool\":\"ui_screenshot\",\"file\":\"p.png\"}")).getMarks().isEmpty()); //$NON-NLS-1$
    }

    @Test
    public void testMarks_invalid() {
        String screenshot = "{\"tool\":\"ui_screenshot\",\"file\":\"p.png\",\"mark\":"; //$NON-NLS-1$
        String[][] cases = { { "\"w1\"}", "Field 'mark' must be an array of objects." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "[{\"ref\":\"w1\"}]}", "A mark names its widget with 'scope' and 'locator', not with 'ref'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "[{\"locator\":\"tree()\"}]}", "A mark needs 'scope' and 'locator'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "[{\"scope\":\"workbench()\",\"locator\":\"tree()\",\"area\":\"all\"}]}", "The area of a mark must be 'text' or 'control'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "[{\"scope\":\"workbench()\",\"locator\":\"tree()\",\"padding\":\"4\"}]}", //$NON-NLS-1$
                "The padding of a mark must be a whole number of pixels from 0 to 50." }, //$NON-NLS-1$
            { "[{\"scope\":\"workbench()\",\"locator\":\"tree()\",\"item\":\"General\"}]}", "Field 'item' must be an array of strings." } }; //$NON-NLS-1$ //$NON-NLS-2$
        for (String[] invalid : cases) {
            try {
                ReplayStep.of(json(screenshot + invalid[0]));
                fail("accepted: " + invalid[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(invalid[0], invalid[1], e.getMessage());
            }
        }
    }

    private static JsonObject json(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }
}
