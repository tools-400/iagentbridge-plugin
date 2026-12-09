/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.ui.model.SashWeights;

/**
 * The weights of a SashForm, as ui_resize computes them from a movement in
 * pixels, and the argument 'weights' of ui_resize and ui_expect.
 */
public class SashWeightsTest {

    /**
     * Two areas: they share their weights in the ratio of their new sizes, like
     * SashForm at the end of a drag.
     */
    @Test
    public void testMove_twoAreas() {
        // Run Configurations at 976 px: 231 px tree, 3 px sash, 742 px tabs.
        assertArrayEquals(new int[] { 270, 729 }, SashWeights.move(new int[] { 237, 762 }, 0, 1, 231, 742, 32));
        assertArrayEquals(new int[] { 204, 795 }, SashWeights.move(new int[] { 237, 762 }, 0, 1, 231, 742, -32));
        assertArrayEquals("no movement keeps the share", new int[] { 237, 762 }, SashWeights.move(new int[] { 237, 762 }, 0, 1, 231, 742, 0));
    }

    /**
     * Three areas: the area, that is not next to the sash, keeps its weight,
     * the sum stays the same.
     */
    @Test
    public void testMove_threeAreas() {
        int[] weights = SashWeights.move(new int[] { 250, 500, 250 }, 1, 2, 400, 200, 100);
        assertArrayEquals(new int[] { 250, 625, 125 }, weights);
        assertEquals(1000, weights[0] + weights[1] + weights[2]);

        assertArrayEquals("a hidden area between them keeps its weight, too", new int[] { 400, 100, 500 },
            SashWeights.move(new int[] { 300, 100, 600 }, 0, 2, 300, 600, 100));
    }

    /**
     * Each area next to the sash keeps at least one unit of weight.
     */
    @Test
    public void testMove_eachWeightAtLeastOne() {
        assertArrayEquals(new int[] { 1, 999 }, SashWeights.move(new int[] { 500, 500 }, 0, 1, 500, 500, -500));
        assertArrayEquals(new int[] { 999, 1 }, SashWeights.move(new int[] { 500, 500 }, 0, 1, 500, 500, 500));
    }

    /**
     * A movement over the edge stops 20 px before it, like a drag.
     */
    @Test
    public void testLimit() {
        assertEquals(40, SashWeights.limit(231, 742, 40));
        assertEquals(-211, SashWeights.limit(231, 742, -500));
        assertEquals(722, SashWeights.limit(231, 742, 1000));
        assertEquals(0, SashWeights.limit(231, 742, 0));
        assertEquals("no movement between areas smaller than twice the minimum", 0, SashWeights.limit(15, 20, 5));
        assertEquals("an area below the minimum is brought to it, like SashForm does", 10, SashWeights.limit(10, 100, -5));
        assertEquals(722, SashWeights.limit(231, 742, Integer.MAX_VALUE));
        assertEquals(-211, SashWeights.limit(231, 742, Integer.MIN_VALUE));
    }

    @Test
    public void testParse() {
        assertArrayEquals(new int[] { 262, 738 }, SashWeights.parse(arguments("{\"weights\":[262,738]}")));
        assertArrayEquals(new int[] { 1, 2, 3 }, SashWeights.parse(arguments("{\"weights\":[1.0,2,3]}")));
        assertArrayEquals("0 like SashForm.setWeights(), as the snapshot shows it", new int[] { 400, 600, 0 },
            SashWeights.parse(arguments("{\"weights\":[400,600,0]}")));
        assertNull(SashWeights.parse(arguments("{}")));
        assertNull(SashWeights.parse(arguments("{\"weights\":null}")));

        for (String invalid : new String[] { "[]", "[-1,2]", "[1.5,2]", "\"262,738\"", "262", "[\"1\",\"2\"]", "[1,[2]]", "[1e10,1]" }) {
            try {
                SashWeights.parse(arguments("{\"weights\":" + invalid + "}"));
                fail("accepted: " + invalid);
            } catch (IllegalArgumentException e) {
                assertEquals(invalid,
                    "Argument 'weights' must be an array of whole numbers of at least 0, one for each area of the SashForm, " + "e.g. [262, 738].",
                    e.getMessage());
            }
        }

        for (String invalid : new String[] { "[0]", "[0,0,0]" }) {
            try {
                SashWeights.parse(arguments("{\"weights\":" + invalid + "}"));
                fail("accepted: " + invalid);
            } catch (IllegalArgumentException e) {
                assertEquals(invalid, "Argument 'weights' has no weight greater than 0.", e.getMessage());
            }
        }

        // SashForm.setWeights() adds the weights up as an int, which would
        // overflow.
        assertArrayEquals(new int[] { 2147483646, 1 }, SashWeights.parse(arguments("{\"weights\":[2147483646,1]}")));
        for (String invalid : new String[] { "[2147483647,1]", "[1500000000,1500000000]" }) {
            try {
                SashWeights.parse(arguments("{\"weights\":" + invalid + "}"));
                fail("accepted: " + invalid);
            } catch (IllegalArgumentException e) {
                assertEquals(invalid,
                    "Argument 'weights' adds up to more than 2147483647; give smaller weights, e.g. in per mille as the snapshot shows them.",
                    e.getMessage());
            }
        }
    }

    @Test
    public void testCheckCount() {
        SashWeights.checkCount(new int[] { 262, 738 }, 2);
        try {
            SashWeights.checkCount(new int[] { 262, 738 }, 3);
            fail("accepted 2 weights for 3 areas");
        } catch (IllegalArgumentException e) {
            assertEquals("'weights' has 2 values, but the SashForm has 3 areas. Give one weight for each area, also for a hidden one, "
                + "as the snapshot shows them at a sash.", e.getMessage());
        }
    }

    @Test
    public void testFormatAndJson() {
        assertEquals("237,762", SashWeights.format(new int[] { 237, 762 }));
        assertEquals("1000", SashWeights.format(new int[] { 1000 }));
        assertEquals("[237,762]", SashWeights.toJson(new int[] { 237, 762 }).toString());
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }
}
