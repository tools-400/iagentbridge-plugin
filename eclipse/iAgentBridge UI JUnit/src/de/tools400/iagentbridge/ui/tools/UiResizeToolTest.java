/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The arguments of ui_resize: exactly one of 'weights', 'position' and 'by',
 * and the arguments for the journal, which always have the weights. The test
 * lies in the package of the tools, because the request is package visible.
 */
public class UiResizeToolTest {

    private static final String EXACTLY_ONE = "Give exactly one of 'weights', 'position' and 'by'."; //$NON-NLS-1$

    /**
     * The journal gets the weights, that the tool sets, in place of a position
     * or a movement in pixels, so that a replay gives the same split at every
     * size of the window; 'snapshot' does not go into the journal.
     */
    @Test
    public void testForJournal() {
        int[] weights = { 262, 738 };
        assertEquals("{\"ref\":\"w12\",\"weights\":[262,738]}", //$NON-NLS-1$
            UiResizeTool.Request.parse(arguments("{\"ref\":\"w12\",\"by\":40,\"snapshot\":false}")).forJournal(weights)); //$NON-NLS-1$
        assertEquals("{\"ref\":\"w12\",\"weights\":[262,738]}", //$NON-NLS-1$
            UiResizeTool.Request.parse(arguments("{\"ref\":\"w12\",\"position\":256}")).forJournal(weights)); //$NON-NLS-1$
        assertEquals("{\"ref\":\"w12\",\"weights\":[262,738]}", //$NON-NLS-1$
            UiResizeTool.Request.parse(arguments("{\"weights\":[262,738],\"ref\":\"w12\"}")).forJournal(weights)); //$NON-NLS-1$
    }

    @Test
    public void testValid() {
        UiResizeTool.Request.parse(arguments("{\"ref\":\"w12\",\"by\":-40}")); //$NON-NLS-1$
        UiResizeTool.Request.parse(arguments("{\"ref\":\"w12\",\"position\":0}")); //$NON-NLS-1$
        UiResizeTool.Request.parse(arguments("{\"ref\":\"w12\",\"weights\":[1,2,3],\"position\":null}")); //$NON-NLS-1$
        UiResizeTool.Request.parse(arguments("{\"ref\":\"w12\",\"weights\":[441,559,0]}")); //$NON-NLS-1$
    }

    @Test
    public void testInvalid() {
        String[][] cases = { { "{\"ref\":\"w12\"}", EXACTLY_ONE }, //$NON-NLS-1$
            { "{\"ref\":\"w12\",\"weights\":[262,738],\"by\":40}", EXACTLY_ONE }, //$NON-NLS-1$
            { "{\"ref\":\"w12\",\"position\":256,\"by\":40}", EXACTLY_ONE }, //$NON-NLS-1$
            { "{\"ref\":\"w12\",\"weights\":[262,738],\"position\":256,\"by\":40}", EXACTLY_ONE }, //$NON-NLS-1$
            { "{\"by\":40}", "Argument 'ref' " }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w12\",\"position\":-1}", "Argument 'position' must be at least 0." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w12\",\"by\":1.5}", "Argument 'by' must be an integer." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w12\",\"weights\":[262,-1]}", "Argument 'weights' must be an array of whole numbers of at least 0" }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w12\",\"weights\":[0,0]}", "Argument 'weights' has no weight greater than 0." } }; //$NON-NLS-1$ //$NON-NLS-2$
        for (String[] invalid : cases) {
            try {
                UiResizeTool.Request.parse(arguments(invalid[0]));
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
