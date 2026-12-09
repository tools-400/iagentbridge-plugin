/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The arguments of ui_expect: a widget with text, value or state, or a shell,
 * that is open or gone. The test lies in the package of the tools, because the
 * request is package visible.
 */
public class UiExpectToolTest {

    @Test
    public void testWidget() {
        UiExpectTool.Request request = UiExpectTool.Request.parse(arguments("{\"ref\":\"w20\",\"text\":\"OK\",\"contains\":true}")); //$NON-NLS-1$
        assertEquals("w20", request.getRef()); //$NON-NLS-1$
        assertNull(request.getShell());
        assertNull(request.getGone());
        assertEquals("text containing \"OK\"", request.getExpectation().describe()); //$NON-NLS-1$

        request = UiExpectTool.Request.parse(arguments("{\"ref\":\"w31\",\"state\":[\"selected\",\"not disabled\"],\"value\":\"\"}")); //$NON-NLS-1$
        assertEquals("value \"\", state selected, not disabled", request.getExpectation().describe()); //$NON-NLS-1$

        request = UiExpectTool.Request.parse(arguments("{\"ref\":\"w31\",\"state\":\"selected\"}")); //$NON-NLS-1$
        assertEquals("a single state as a string, like other lists of the tools", "state selected", request.getExpectation().describe()); //$NON-NLS-1$ //$NON-NLS-2$

        request = UiExpectTool.Request.parse(arguments("{\"ref\":\"w12\",\"weights\":[237,762]}")); //$NON-NLS-1$
        assertEquals("weights 237,762", request.getExpectation().describe()); //$NON-NLS-1$
    }

    @Test
    public void testShellAndGone() {
        UiExpectTool.Request request = UiExpectTool.Request.parse(arguments("{\"shell\":\"Benutzervorgaben\"}")); //$NON-NLS-1$
        assertEquals("Benutzervorgaben", request.getShell()); //$NON-NLS-1$
        assertNull(request.getRef());

        request = UiExpectTool.Request.parse(arguments("{\"gone\":\"w17\"}")); //$NON-NLS-1$
        assertEquals("w17", request.getGone()); //$NON-NLS-1$
    }

    @Test
    public void testInvalid() {
        String[][] cases = { { "{}", "Give one of 'ref', 'shell' and 'gone'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"shell\":\"x\"}", "Give only one of 'ref', 'shell' and 'gone'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"shell\":\"x\",\"gone\":\"y\"}", "Give only one of 'ref', 'shell' and 'gone'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\"}", "Give 'text', 'value', 'state' or 'weights' with 'ref'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"shell\":\"x\",\"text\":\"y\"}", "'text', 'value', 'state', 'weights' and 'contains' belong to 'ref'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"gone\":\"x\",\"contains\":false}", "'text', 'value', 'state', 'weights' and 'contains' belong to 'ref'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"shell\":\"x\",\"weights\":[1,2]}", "'text', 'value', 'state', 'weights' and 'contains' belong to 'ref'." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"weights\":[262,-1]}", "Argument 'weights' must be an array of whole numbers of at least 0" }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"weights\":\"262,738\"}", "Argument 'weights' must be an array of whole numbers of at least 0" }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"state\":[\"enabled\"]}", "Unknown state 'enabled'. " }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"state\":1}", "Argument 'state' must be an array of strings." } }; //$NON-NLS-1$ //$NON-NLS-2$
        for (String[] invalid : cases) {
            try {
                UiExpectTool.Request.parse(arguments(invalid[0]));
                fail("accepted: " + invalid[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                if (!e.getMessage().startsWith(invalid[1])) {
                    assertEquals(invalid[0], invalid[1], e.getMessage());
                }
            }
        }
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }
}
