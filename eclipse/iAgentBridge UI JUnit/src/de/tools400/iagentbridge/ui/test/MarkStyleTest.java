/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.MarkStyle;

/**
 * The style of a mark: color, line width, radius and padding, as a mark or the
 * preferences give them, the defaults in the style of Paint.NET, the order, in
 * which they apply, what the journal writes, and the arc, that keeps a large
 * radius within the frame (plan of the marks, finding 1.1 of the plan review).
 */
public class MarkStyleTest {

    @Test
    public void testDefault() {
        MarkStyle style = MarkStyle.DEFAULT;
        assertEquals(Integer.valueOf(0xFF0000), style.getColor());
        assertEquals(Integer.valueOf(2), style.getLineWidth());
        assertEquals(Integer.valueOf(10), style.getRadius());
        assertEquals(Integer.valueOf(3), style.getPadding());
        assertEquals("3, so that the frames of a group and of the note below it do not overlap on the page 'UI tools' (developer 30.11.2026)", 3, //$NON-NLS-1$
            MarkArea.DEFAULT_PADDING);
    }

    @Test
    public void testFromJson() {
        MarkStyle style = MarkStyle.fromJson(json("{\"ref\":\"w1\",\"color\":\"#0078d4\",\"lineWidth\":3,\"radius\":0,\"padding\":0}")); //$NON-NLS-1$
        assertEquals(Integer.valueOf(0x0078D4), style.getColor());
        assertEquals(Integer.valueOf(3), style.getLineWidth());
        assertEquals(Integer.valueOf(0), style.getRadius());
        assertEquals(Integer.valueOf(0), style.getPadding());

        MarkStyle none = MarkStyle.fromJson(json("{\"ref\":\"w1\",\"area\":\"text\"}")); //$NON-NLS-1$
        assertNull(none.getColor());
        assertNull(none.getLineWidth());
        assertNull(none.getRadius());
        assertNull(none.getPadding());
        assertNull("null is no value", MarkStyle.fromJson(json("{\"padding\":null}")).getPadding()); //$NON-NLS-1$

        MarkStyle limits = MarkStyle.fromJson(json("{\"lineWidth\":10,\"radius\":50,\"padding\":50.0}")); //$NON-NLS-1$
        assertEquals(Integer.valueOf(10), limits.getLineWidth());
        assertEquals(Integer.valueOf(50), limits.getRadius());
        assertEquals(Integer.valueOf(50), limits.getPadding());
    }

    @Test
    public void testFromJson_invalid() {
        String color = "The color of a mark must be a color #RRGGBB, e.g. #FF0000."; //$NON-NLS-1$
        String lineWidth = "The line width of a mark must be a whole number of pixels from 1 to 10."; //$NON-NLS-1$
        String radius = "The radius of a mark must be a whole number of pixels from 0 to 50."; //$NON-NLS-1$
        String padding = "The padding of a mark must be a whole number of pixels from 0 to 50."; //$NON-NLS-1$
        String[][] cases = { { "{\"color\":\"red\"}", color }, //$NON-NLS-1$
            { "{\"color\":\"#FF00\"}", color }, //$NON-NLS-1$
            { "{\"color\":255}", color }, //$NON-NLS-1$
            { "{\"lineWidth\":0}", lineWidth }, //$NON-NLS-1$
            { "{\"lineWidth\":11}", lineWidth }, //$NON-NLS-1$
            { "{\"lineWidth\":2.5}", lineWidth }, //$NON-NLS-1$
            { "{\"lineWidth\":\"2\"}", lineWidth }, //$NON-NLS-1$
            { "{\"radius\":-1}", radius }, //$NON-NLS-1$
            { "{\"radius\":51}", radius }, //$NON-NLS-1$
            { "{\"padding\":51}", padding }, //$NON-NLS-1$
            { "{\"padding\":-1}", padding }, //$NON-NLS-1$
            { "{\"padding\":2.5}", padding }, //$NON-NLS-1$
            { "{\"padding\":\"4\"}", padding }, //$NON-NLS-1$
            { "{\"padding\":true}", padding }, //$NON-NLS-1$
            { "{\"padding\":[]}", padding } }; //$NON-NLS-1$
        for (String[] test : cases) {
            try {
                MarkStyle.fromJson(json(test[0]));
                fail("IllegalArgumentException expected: " + test[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(test[0], test[1], e.getMessage());
            }
        }
    }

    /**
     * A value of the mark comes before the one of the fallback, e.g. the
     * preferences, and that before the default.
     */
    @Test
    public void testOrElse() {
        MarkStyle mark = MarkStyle.fromJson(json("{\"radius\":4}")); //$NON-NLS-1$
        MarkStyle preferences = MarkStyle.fromJson(json("{\"color\":\"#0078D4\",\"radius\":20}")); //$NON-NLS-1$

        MarkStyle style = mark.orElse(preferences).orElse(MarkStyle.DEFAULT);
        assertEquals(Integer.valueOf(0x0078D4), style.getColor());
        assertEquals(Integer.valueOf(2), style.getLineWidth());
        assertEquals(Integer.valueOf(4), style.getRadius());
        assertEquals(Integer.valueOf(3), style.getPadding());
    }

    /**
     * The journal writes all four values, the color as #RRGGBB in capital
     * letters, so that a script draws the same image, whatever the preferences
     * say; a step of a script gives only the values, that it has.
     */
    @Test
    public void testAddTo() {
        JsonObject mark = json("{\"scope\":\"shell(\\\"P\\\").bot()\"}"); //$NON-NLS-1$
        MarkStyle.fromJson(json("{\"color\":\"#0078d4\"}")).orElse(MarkStyle.DEFAULT).addTo(mark); //$NON-NLS-1$
        assertEquals("{\"scope\":\"shell(\\\"P\\\").bot()\",\"color\":\"#0078D4\",\"lineWidth\":2,\"radius\":10,\"padding\":3}", //$NON-NLS-1$
            mark.toString());

        JsonObject partial = new JsonObject();
        MarkStyle.fromJson(json("{\"padding\":8}")).addTo(partial); //$NON-NLS-1$
        assertEquals("{\"padding\":8}", partial.toString()); //$NON-NLS-1$
    }

    /**
     * The store of the preferences keeps a color as R,G,B like the
     * ColorFieldEditor; a value, that is no color or out of its range, falls
     * back to the default.
     */
    @Test
    public void testPreferences() {
        assertEquals("255,0,0", MarkStyle.rgbText(0xFF0000)); //$NON-NLS-1$
        assertEquals("0,120,212", MarkStyle.rgbText(0x0078D4)); //$NON-NLS-1$
        assertEquals(Integer.valueOf(0x0078D4), MarkStyle.parseRgbText(" 0, 120 ,212")); //$NON-NLS-1$
        assertNull(MarkStyle.parseRgbText("256,0,0")); //$NON-NLS-1$
        assertNull(MarkStyle.parseRgbText(null));

        MarkStyle style = MarkStyle.fromPreferences("0,120,212", 3, 4, 6); //$NON-NLS-1$
        assertEquals(Integer.valueOf(0x0078D4), style.getColor());
        assertEquals(Integer.valueOf(3), style.getLineWidth());
        assertEquals(Integer.valueOf(4), style.getRadius());
        assertEquals(Integer.valueOf(6), style.getPadding());

        MarkStyle wrong = MarkStyle.fromPreferences("#0078D4", 0, 51, -1); //$NON-NLS-1$
        assertEquals(MarkStyle.DEFAULT.getColor(), wrong.getColor());
        assertEquals(MarkStyle.DEFAULT.getLineWidth(), wrong.getLineWidth());
        assertEquals(MarkStyle.DEFAULT.getRadius(), wrong.getRadius());
        assertEquals(MarkStyle.DEFAULT.getPadding(), wrong.getPadding());
        assertEquals(MarkStyle.DEFAULT.getColor(), MarkStyle.fromPreferences("256,0,0", 2, 10, 4).getColor()); //$NON-NLS-1$
        assertEquals(MarkStyle.DEFAULT.getColor(), MarkStyle.fromPreferences("1,2", 2, 10, 4).getColor()); //$NON-NLS-1$
    }

    /**
     * The one place of the format #RRGGBB, the counterpart of hex(): the marks,
     * the arguments of ui_screenshot and the color of the title bar, that the
     * forwarding RDi passes, use it (hint H1.1 of the review of the title bar).
     */
    @Test
    public void testParseHex() {
        assertEquals(Integer.valueOf(0x0078D4), MarkStyle.parseHex("#0078d4")); //$NON-NLS-1$
        assertEquals(Integer.valueOf(0xFF0000), MarkStyle.parseHex(MarkStyle.hex(0xFF0000)));
        for (String invalid : new String[] { "#FFF", "FF0000", "#FF00000", "#GG0000", " #FF0000", "", null }) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$
            assertNull(String.valueOf(invalid), MarkStyle.parseHex(invalid));
        }
    }

    /**
     * The arc for GC.drawRoundRectangle: twice the radius, but at most the
     * frame less the line width less 1, so that a large radius draws a capsule
     * instead of an ellipse, which leaves the frame and cuts the area (plan
     * review 1.1, measured with SWT of RDi 9.6, 9.8 and 9.9).
     */
    @Test
    public void testArc() {
        assertEquals("radius 10 at a large frame", 20, MarkStyle.DEFAULT.arc(200, 100)); //$NON-NLS-1$
        MarkStyle large = MarkStyle.fromJson(json("{\"radius\":50}")).orElse(MarkStyle.DEFAULT); //$NON-NLS-1$
        assertEquals("radius 50 at a line of text: the height of the frame less line width less 1", 24, large.arc(112, 27)); //$NON-NLS-1$
        assertEquals("the smaller side", 24, large.arc(27, 112)); //$NON-NLS-1$
        MarkStyle square = MarkStyle.fromJson(json("{\"radius\":0}")).orElse(MarkStyle.DEFAULT); //$NON-NLS-1$
        assertEquals(0, square.arc(112, 27));
        MarkStyle thick = MarkStyle.fromJson(json("{\"lineWidth\":10}")).orElse(MarkStyle.DEFAULT); //$NON-NLS-1$
        assertEquals("never negative", 0, thick.arc(10, 10)); //$NON-NLS-1$
    }

    private static JsonObject json(String aText) {
        return new JsonParser().parse(aText).getAsJsonObject();
    }
}
