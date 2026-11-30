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

import java.util.Arrays;

import org.junit.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;

import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.PixelRect;

/**
 * The area, that a red frame of ui_screenshot marks: by the kind of the widget
 * the visible text - the pixels, that stand out from the background - or the
 * whole control; and the frame around it, a few pixels away and within the
 * image.
 */
public class MarkAreaTest {

    /** An image of 200 x 100 pixels without a border. */
    private static final PixelRect IMAGE = new PixelRect(0, 0, 200, 100);

    private static final int WHITE = 0xFFFFFF;
    private static final int GRAY = 0xF0F0F0;
    private static final int TEXT = 0x202020;
    private static final int BORDER = 0x7A7A7A;

    @Test
    public void testDefaultArea() {
        for (String type : Arrays.asList("text", "combo", "ccombo", "label", "clabel", "styledtext", "link", "spinner", "item", "row", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$
            "text(FilterText)")) { //$NON-NLS-1$
            assertEquals(type, MarkArea.Area.TEXT, MarkArea.defaultArea(type));
        }
        for (String type : Arrays.asList("group", "button", "checkbox", "radio", "toggle", "table", "tree", "composite", "list", "lpex", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$
            "composite(PageBook)")) { //$NON-NLS-1$
            assertEquals(type, MarkArea.Area.CONTROL, MarkArea.defaultArea(type));
        }
    }

    @Test
    public void testParseArea() {
        assertEquals(MarkArea.Area.TEXT, MarkArea.Area.parse("text")); //$NON-NLS-1$
        assertEquals(MarkArea.Area.CONTROL, MarkArea.Area.parse("control")); //$NON-NLS-1$
        assertNull(MarkArea.Area.parse(null));
        try {
            MarkArea.Area.parse("all"); //$NON-NLS-1$
            fail("accepted: all"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("The area of a mark must be 'text' or 'control'.", e.getMessage()); //$NON-NLS-1$
        }
    }

    /**
     * A text field: white inside a border; the text is the rectangle of the
     * pixels, that differ from the most frequent color inside the border.
     */
    @Test
    public void testTextBounds() {
        int width = 12;
        int[] pixels = image(width, 6, WHITE);
        frameOf(pixels, width, 6, BORDER);
        pixels[2 * width + 3] = TEXT;
        pixels[3 * width + 7] = TEXT;
        pixels[4 * width + 5] = 0xD8D8D8; // a light pixel of the smoothing

        assertEquals(new PixelRect(3, 2, 5, 3), MarkArea.textBounds(pixels, width, new PixelRect(1, 1, 10, 4)));
    }

    /**
     * A label on the gray background of a dialog; a pixel, that differs from
     * the background by less than the tolerance, is no text.
     */
    @Test
    public void testTextBounds_tolerance() {
        int width = 8;
        int[] pixels = image(width, 3, GRAY);
        pixels[1 * width + 2] = TEXT;
        pixels[1 * width + 6] = 0xF4F4F4;

        assertEquals(new PixelRect(2, 1, 1, 1), MarkArea.textBounds(pixels, width, new PixelRect(0, 0, 8, 3)));
    }

    @Test
    public void testTextBounds_empty() {
        int width = 6;
        int[] pixels = image(width, 4, WHITE);
        frameOf(pixels, width, 4, BORDER);

        assertNull("an empty field has no text", MarkArea.textBounds(pixels, width, new PixelRect(1, 1, 4, 2))); //$NON-NLS-1$
    }

    @Test
    public void testFrame() {
        assertEquals(new PixelRect(7, 17, 16, 11), MarkArea.frame(new PixelRect(10, 20, 10, 5), 1, 2, IMAGE));
        assertEquals("clipped at the image", new PixelRect(0, 0, 9, 8), MarkArea.frame(new PixelRect(1, 2, 5, 3), 1, 2, IMAGE)); //$NON-NLS-1$
        assertEquals("clipped at the image", new PixelRect(194, 95, 6, 5), MarkArea.frame(new PixelRect(197, 98, 10, 10), 1, 2, IMAGE)); //$NON-NLS-1$
        assertNull("outside of the image", MarkArea.frame(new PixelRect(210, 20, 10, 5), 1, 2, IMAGE)); //$NON-NLS-1$
        assertEquals("the padding is free, the line lies outside of it", new PixelRect(4, 14, 22, 17), //$NON-NLS-1$
            MarkArea.frame(new PixelRect(10, 20, 10, 5), 4, 2, IMAGE));
        // Review 1.2: an area outside of the image, but nearer to it than the
        // padding and the line, has no frame - not a strip at the edge.
        assertNull("right of the image", MarkArea.frame(new PixelRect(201, 20, 10, 5), 4, 2, IMAGE)); //$NON-NLS-1$
        assertNull("left of the image", MarkArea.frame(new PixelRect(-12, 20, 10, 5), 4, 2, IMAGE)); //$NON-NLS-1$
        assertNull("below the image", MarkArea.frame(new PixelRect(10, 101, 10, 5), 50, 2, IMAGE)); //$NON-NLS-1$
    }

    /**
     * A window image with its border of 1 pixel: the frame lies inside the
     * border, so that the border stays visible (pilot images of phase 6).
     */
    @Test
    public void testFrame_insideBorder() {
        PixelRect inside = new PixelRect(1, 1, 18, 8); // image 20 x 10
        assertEquals("clipped at the border", new PixelRect(4, 1, 15, 8), MarkArea.frame(new PixelRect(10, 3, 5, 2), 4, 2, inside)); //$NON-NLS-1$
        assertNull("on the border", MarkArea.frame(new PixelRect(19, 3, 1, 2), 4, 2, inside)); //$NON-NLS-1$
    }

    /**
     * Review 1.1: the part of a widget, that its parents show. A tree item,
     * that is scrolled out of its tree, lies outside of the client area of the
     * tree, but still within the shell (ScrollCheck with SWT 4630: item at
     * y=247, the tree shows y=283 to 378).
     */
    @Test
    public void testVisiblePart() {
        PixelRect tree = new PixelRect(120, 283, 179, 96);
        PixelRect shell = new PixelRect(100, 100, 400, 400);

        assertNull("scrolled out", MarkArea.visiblePart(new PixelRect(142, 247, 43, 18), Arrays.asList(tree, shell))); //$NON-NLS-1$
        assertEquals("visible", new PixelRect(142, 300, 43, 18), MarkArea.visiblePart(new PixelRect(142, 300, 43, 18), Arrays.asList(tree, shell))); //$NON-NLS-1$
        assertEquals("partly visible", new PixelRect(142, 283, 43, 10), //$NON-NLS-1$
            MarkArea.visiblePart(new PixelRect(142, 275, 43, 18), Arrays.asList(tree, shell)));
        assertEquals("no parents", new PixelRect(1, 2, 3, 4), MarkArea.visiblePart(new PixelRect(1, 2, 3, 4), Arrays.<PixelRect> asList())); //$NON-NLS-1$
    }

    /**
     * Review 2.1: the client area of a table or a tree with a visible header
     * contains the header (VisibilityCheck with SWT 4630: table {0, 0, 179,
     * 196}, tree {0, -24, 179, 196}, header 24 pixels high); a row or an item
     * under the header is not visible.
     */
    @Test
    public void testBelowHeader() {
        assertEquals("table", new PixelRect(0, 24, 179, 172), MarkArea.belowHeader(new PixelRect(0, 0, 179, 196), 24)); //$NON-NLS-1$
        assertEquals("tree", new PixelRect(0, 0, 179, 172), MarkArea.belowHeader(new PixelRect(0, -24, 179, 196), 24)); //$NON-NLS-1$
        assertEquals("no header", new PixelRect(0, 0, 179, 196), MarkArea.belowHeader(new PixelRect(0, 0, 179, 196), 0)); //$NON-NLS-1$
        assertEquals("only the header", new PixelRect(0, 24, 179, 0), MarkArea.belowHeader(new PixelRect(0, 0, 179, 20), 24)); //$NON-NLS-1$

        // Row 9 of the check lies in the header of the table: not visible.
        assertEquals("The mark w9 is not visible in its parent, e.g. scrolled out of a tree: scroll it into view.", //$NON-NLS-1$
            MarkArea.visibility("w9", new PixelRect(4, 5, 146, 19), Arrays.asList(MarkArea.belowHeader(new PixelRect(0, 0, 179, 196), 24)))); //$NON-NLS-1$
    }

    /**
     * A mark, that its parents do not show at all, is an error; one, that they
     * show only partly, too: the agent makes the shell larger (developer
     * 29.11.2026: avoid it by a larger image, else report it), e.g. the group
     * "Debug:" of the iRPGUnit preferences, that lies under the scroll bar of
     * the page.
     */
    @Test
    public void testVisibility() {
        PixelRect tree = new PixelRect(120, 283, 179, 96);

        assertNull(MarkArea.visibility("w7", new PixelRect(142, 300, 43, 18), Arrays.asList(tree))); //$NON-NLS-1$
        assertEquals("The mark w7 is not visible in its parent, e.g. scrolled out of a tree: scroll it into view.", //$NON-NLS-1$
            MarkArea.visibility("w7", new PixelRect(142, 247, 43, 18), Arrays.asList(tree))); //$NON-NLS-1$
        assertEquals(
            "The mark w7 is only partly visible in its parent: make the shell larger with 'width' and 'height' and take the " //$NON-NLS-1$
                + "image again; if the screen does not allow it, report it.", //$NON-NLS-1$
            MarkArea.visibility("w7", new PixelRect(142, 275, 43, 18), Arrays.asList(tree))); //$NON-NLS-1$
    }

    /**
     * The free pixels between the content and the line: by default 4, as in the
     * images of the help, that were marked with Paint.net (check K2 of phase
     * 6); a mark may give another number.
     */
    @Test
    public void testPadding() {
        assertEquals(4, MarkArea.DEFAULT_PADDING);
        assertNull(MarkArea.padding(null));
        assertNull(MarkArea.padding(JsonNull.INSTANCE));
        assertEquals(Integer.valueOf(0), MarkArea.padding(new JsonPrimitive(Integer.valueOf(0))));
        assertEquals(Integer.valueOf(50), MarkArea.padding(new JsonPrimitive(Double.valueOf(50.0))));

        for (JsonElement invalid : new JsonElement[] { new JsonPrimitive(Integer.valueOf(-1)), new JsonPrimitive(Integer.valueOf(51)),
            new JsonPrimitive(Double.valueOf(2.5)), new JsonPrimitive("4"), new JsonPrimitive(Boolean.TRUE), new JsonArray() }) { //$NON-NLS-1$
            try {
                MarkArea.padding(invalid);
                fail("accepted: " + invalid); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals("The padding of a mark must be a whole number of pixels from 0 to 50.", e.getMessage()); //$NON-NLS-1$
            }
        }
    }

    private static int[] image(int aWidth, int aHeight, int aColor) {
        int[] pixels = new int[aWidth * aHeight];
        Arrays.fill(pixels, aColor);
        return pixels;
    }

    private static void frameOf(int[] aPixels, int aWidth, int aHeight, int aColor) {
        for (int x = 0; x < aWidth; x++) {
            aPixels[x] = aColor;
            aPixels[(aHeight - 1) * aWidth + x] = aColor;
        }
        for (int y = 0; y < aHeight; y++) {
            aPixels[y * aWidth] = aColor;
            aPixels[y * aWidth + aWidth - 1] = aColor;
        }
    }
}
