/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.ImageComparison;
import de.tools400.iagentbridge.ui.model.PixelRect;

/**
 * The check of ui_replay ('screenshots': 'check') compares an image with its
 * file pixel by pixel and names the pixels, that differ, and the widgets, to
 * which they belong.
 */
public class ImageComparisonTest {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFFF0000;

    @Test
    public void testSame() {
        int[] image = pixels(4, 3, WHITE);
        assertEquals("same", ImageComparison.compare(image, 4, 3, image.clone(), 4, 3, Collections.<ImageComparison.Area> emptyList())); //$NON-NLS-1$
        assertEquals(true, ImageComparison.isSame("same")); //$NON-NLS-1$
        assertEquals(false, ImageComparison.isSame("differs: 1 px in x=0..0, y=0..0")); //$NON-NLS-1$
        assertEquals(false, ImageComparison.isSame(null));
    }

    /**
     * Two transparent pixels are the same, whatever their colors, e.g. outside
     * of the round corners of a window.
     */
    @Test
    public void testTransparent() {
        int[] image = pixels(2, 1, WHITE);
        int[] file = image.clone();
        image[0] = 0x00123456;
        file[0] = 0x00000000;
        assertEquals("same", ImageComparison.compare(image, 2, 1, file, 2, 1, Collections.<ImageComparison.Area> emptyList())); //$NON-NLS-1$

        file[0] = 0x01000000;
        assertEquals("differs: 1 px in x=0..0, y=0..0 - outside of the widgets (1 px)", //$NON-NLS-1$
            ImageComparison.compare(image, 2, 1, file, 2, 1, Collections.<ImageComparison.Area> emptyList()));
    }

    @Test
    public void testOtherSize() {
        assertEquals("differs: the image has 4 x 3 pixels, the file 5 x 3", //$NON-NLS-1$
            ImageComparison.compare(pixels(4, 3, WHITE), 4, 3, pixels(5, 3, WHITE), 5, 3, Collections.<ImageComparison.Area> emptyList()));
    }

    /**
     * A pixel belongs to the last area, that contains it: a child before its
     * parent, a widget in front before the one behind it. The widgets with the
     * most pixels come first.
     */
    @Test
    public void testWidgets() {
        List<ImageComparison.Area> areas = Arrays.asList(area(0, 0, 10, 10, "shell \"P\" [w1]"), area(2, 2, 6, 6, "tree [w2]"), //$NON-NLS-1$ //$NON-NLS-2$
            area(2, 2, 6, 1, "item \"General\" [w3]")); //$NON-NLS-1$
        int[] file = pixels(10, 10, WHITE);
        int[] image = file.clone();
        // Two pixels of the item, three of the tree, one of the shell.
        set(image, 10, RED, 2, 2, 3, 2, 2, 4, 3, 4, 4, 4, 9, 9);

        assertEquals("differs: 6 px in x=2..9, y=2..9 - tree [w2] (3 px), item \"General\" [w3] (2 px), shell \"P\" [w1] (1 px)", //$NON-NLS-1$
            ImageComparison.compare(image, 10, 10, file, 10, 10, areas));
    }

    /**
     * Areas outside of the image are cut; the result names at most five
     * widgets and the pixels outside of all of them.
     */
    @Test
    public void testManyWidgetsAndOutside() {
        List<ImageComparison.Area> areas = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            areas.add(area(i, 0, 1, 1, "button [w" + i + "]")); //$NON-NLS-1$ //$NON-NLS-2$
        }
        areas.add(area(-5, 5, 3, 50, "label [w9]")); //$NON-NLS-1$
        int[] file = pixels(8, 8, WHITE);
        int[] image = pixels(8, 8, RED);

        assertEquals("differs: 64 px in x=0..7, y=0..7 - button [w0] (1 px), button [w1] (1 px), button [w2] (1 px), button [w3] (1 px), " //$NON-NLS-1$
            + "button [w4] (1 px), 2 more widgets, outside of the widgets (57 px)", ImageComparison.compare(image, 8, 8, file, 8, 8, areas)); //$NON-NLS-1$
    }

    /**
     * Review 1.3: an area to the right of or below the image has no pixels of
     * it, also in its last row.
     */
    @Test
    public void testAreasRightAndBelowTheImage() {
        List<ImageComparison.Area> areas = Arrays.asList(area(20, 5, 5, 10, "button [w1]"), area(3, 20, 2, 2, "button [w2]"), //$NON-NLS-1$ //$NON-NLS-2$
            area(10, 9, 3, 3, "button [w3]")); //$NON-NLS-1$
        int[] file = pixels(10, 10, WHITE);
        int[] image = file.clone();
        set(image, 10, RED, 9, 9);

        assertEquals("differs: 1 px in x=9..9, y=9..9 - outside of the widgets (1 px)", ImageComparison.compare(image, 10, 10, file, 10, 10, areas)); //$NON-NLS-1$
    }

    private static ImageComparison.Area area(int anX, int aY, int aWidth, int aHeight, String aWidget) {
        return new ImageComparison.Area(new PixelRect(anX, aY, aWidth, aHeight), aWidget);
    }

    private static int[] pixels(int aWidth, int aHeight, int aColor) {
        int[] pixels = new int[aWidth * aHeight];
        Arrays.fill(pixels, aColor);
        return pixels;
    }

    /**
     * Sets the pixels at the pairs of coordinates x, y.
     */
    private static void set(int[] aPixels, int aWidth, int aColor, int... aCoordinates) {
        for (int i = 0; i < aCoordinates.length; i += 2) {
            aPixels[aCoordinates[i + 1] * aWidth + aCoordinates[i]] = aColor;
        }
    }
}
