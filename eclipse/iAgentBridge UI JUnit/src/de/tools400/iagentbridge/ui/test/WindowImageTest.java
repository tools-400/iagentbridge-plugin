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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.PixelRect;
import de.tools400.iagentbridge.ui.model.WindowImage;

/**
 * The image of a whole window, that PrintWindow draws (check K1 of phase 6):
 * the invisible borders for resizing are black and are cut off at the left, the
 * right and the bottom; the visible border of one pixel goes around the image,
 * with round corners, outside of which it is transparent; and the content is
 * compared with the image of Control.print, so that a white or black image is
 * not taken.
 */
public class WindowImageTest {

    private static final int OPAQUE = 0xFF000000;
    private static final int BLACK = OPAQUE;
    private static final int WHITE = OPAQUE | 0xFFFFFF;
    private static final int GRAY = OPAQUE | 0xF0F0F0;
    private static final int BORDER = 0xAAAAAA;

    /**
     * As PrintWindow draws a dialog of RDi 9.6 (test instance, check K1b of
     * phase 6): the title bar goes over the whole width, also over the
     * invisible borders; below it the borders are black. The columns of the
     * borders are found below the title bar and cut off in every row.
     */
    @Test
    public void testCropBorders() {
        // 7 x 5: the title bar in row 0 over the whole width, one black column
        // left and right below it, two black rows at the bottom.
        int width = 7;
        int[] pixels = fill(width, 5, WHITE);
        for (int x = 0; x < width; x++) {
            pixels[x] = GRAY;
            pixels[3 * width + x] = BLACK;
            pixels[4 * width + x] = BLACK;
        }
        for (int y = 1; y < 5; y++) {
            pixels[y * width] = BLACK;
            pixels[y * width + width - 1] = BLACK;
        }

        WindowImage cropped = WindowImage.of(pixels, width, 5).cropBorders(8, 1);

        assertEquals(5, cropped.getWidth());
        assertEquals(3, cropped.getHeight());
        assertEquals("one column cut off at the left", 1, cropped.getLeft()); //$NON-NLS-1$
        assertEquals("the border lies left of it", 0, cropped.withBorder(BORDER, 3).getLeft()); //$NON-NLS-1$
        List<Integer> expected = new ArrayList<Integer>(Collections.nCopies(5, Integer.valueOf(GRAY)));
        expected.addAll(Collections.nCopies(10, Integer.valueOf(WHITE)));
        assertEquals(expected, list(cropped.getPixels()));
    }

    /**
     * A column, that is not all black, belongs to the window; at most the width
     * of the border is cut off.
     */
    @Test
    public void testCropBorders_onlyBlackAndAtMostTheBorder() {
        int width = 6;
        int[] pixels = fill(width, 3, BLACK);
        pixels[1 * width + 0] = WHITE; // the left column is not all black
        pixels[1 * width + 2] = WHITE;

        WindowImage cropped = WindowImage.of(pixels, width, 3).cropBorders(2, 0);

        assertEquals("left none, right 2", 4, cropped.getWidth()); //$NON-NLS-1$
        assertEquals(0, cropped.getLeft());
        assertEquals("bottom 2 rows at most, but the second row from the bottom is not all black", 2, cropped.getHeight()); //$NON-NLS-1$
    }

    /**
     * The visible border of a window of Windows 11 (developer 30.11.2026, help
     * page of iRPGUnit: "die schwarze Linie an der linken Seite fehlt"):
     * PrintWindow draws it black at the top only; cropBorders cuts the black
     * columns and rows at the left, the right and the bottom. One pixel in the
     * color of the border goes around: outside of the content at the left, the
     * right and the bottom, over the black line at the top. The corners are
     * round; outside of them the image is transparent.
     */
    @Test
    public void testWithBorder() {
        // 8 x 5 after the crop: the black line at the top, the content below.
        int width = 8;
        int[] pixels = fill(width, 5, GRAY);
        for (int x = 0; x < width; x++) {
            pixels[x] = BLACK;
        }
        pixels[0] = OPAQUE | 0x000001; // the black corner outside of the window
        pixels[2 * width + 4] = BLACK; // content

        WindowImage framed = WindowImage.of(pixels, width, 5).withBorder(BORDER, 3);

        int newWidth = width + 2;
        assertEquals(newWidth, framed.getWidth());
        assertEquals("one row at the bottom", 6, framed.getHeight()); //$NON-NLS-1$
        assertEquals("one column at the left", -1, framed.getLeft()); //$NON-NLS-1$
        assertEquals("inside the border", new PixelRect(1, 1, 8, 4), framed.getInside()); //$NON-NLS-1$
        assertEquals("without a border", new PixelRect(0, 0, 8, 5), WindowImage.of(pixels, width, 5).getInside()); //$NON-NLS-1$
        int[] framedPixels = framed.getPixels();
        assertEquals("top", OPAQUE | BORDER, framedPixels[5]); //$NON-NLS-1$
        assertEquals("left", OPAQUE | BORDER, framedPixels[3 * newWidth]); //$NON-NLS-1$
        assertEquals("right", OPAQUE | BORDER, framedPixels[3 * newWidth + newWidth - 1]); //$NON-NLS-1$
        assertEquals("bottom", OPAQUE | BORDER, framedPixels[5 * newWidth + 5]); //$NON-NLS-1$
        assertEquals("content", GRAY, framedPixels[3 * newWidth + 4]); //$NON-NLS-1$
        assertEquals("content", BLACK, framedPixels[2 * newWidth + 5]); //$NON-NLS-1$
        // The corners: radius 3, the circle around the point 3,3 from each
        // corner; outside of it transparent, on its edge the border.
        for (int index : new int[] { 0, newWidth - 1, 5 * newWidth, 6 * newWidth - 1 }) {
            assertEquals("corner " + index, 0, framedPixels[index] >>> 24); //$NON-NLS-1$
        }
        for (int index : new int[] { newWidth + 1, 2 * newWidth - 2, 4 * newWidth + 1, 5 * newWidth - 2 }) {
            assertEquals("edge of the corner " + index, OPAQUE | BORDER, framedPixels[index]); //$NON-NLS-1$
        }
        assertEquals("inside of the corner", GRAY, framedPixels[2 * newWidth + 2]); //$NON-NLS-1$
    }

    /**
     * Review 1.1 of the border: an image, that is smaller than twice the
     * radius, gets smaller corners - no exception, no corner over another.
     */
    @Test
    public void testWithBorder_small() {
        WindowImage tiny = WindowImage.of(fill(1, 1, GRAY), 1, 1).withBorder(BORDER, 8);
        assertEquals(3, tiny.getWidth());
        assertEquals(2, tiny.getHeight());

        // 10 x 41 after the border: radius 5 instead of 8, the same pixels as
        // with the radius 5.
        int[] narrow = WindowImage.of(fill(8, 40, GRAY), 8, 40).withBorder(BORDER, 8).getPixels();
        int[] large = WindowImage.of(fill(8, 40, GRAY), 8, 40).withBorder(BORDER, 5).getPixels();
        assertEquals(list(large), list(narrow));
    }

    @Test
    public void testCompare_equalWithinTolerance() {
        int width = 10;
        int[] composed = fill(width, 10, GRAY);
        int[] printed = fill(width + 4, 12, GRAY);
        printed[(2 + 3) * (width + 4) + 2 + 3] = OPAQUE | 0xF2EEF1; // +-2

        assertNull(WindowImage.compare(printed, width + 4, 2, 2, composed, width, Arrays.asList(new PixelRect(0, 0, 10, 10))));
    }

    /**
     * Some pixels differ, e.g. the border of a text field, that Control.print
     * draws in the classic style: the image is good. A white image is not.
     */
    @Test
    public void testCompare() {
        int width = 10;
        int[] composed = fill(width, 10, GRAY);
        int[] printed = fill(width, 10, GRAY);
        // The text field: 4 of its 20 pixels, 4 of all 100.
        for (int x = 0; x < 4; x++) {
            printed[x] = WHITE;
        }
        PixelRect text = new PixelRect(0, 0, 10, 2);
        PixelRect tree = new PixelRect(0, 2, 10, 8);

        assertNull(WindowImage.compare(printed, width, 0, 0, composed, width, Arrays.asList(text, tree)));

        int[] white = fill(width, 10, WHITE);
        assertEquals("the image of the window differs from the one of its controls: 100 % of the pixels of the controls differ", //$NON-NLS-1$
            WindowImage.compare(white, width, 0, 0, composed, width, Arrays.asList(text, tree)));
    }

    /**
     * Review H1.6: the limits themselves are good - exactly 10 % of all pixels
     * and exactly half of one control; one pixel more is bad. Review H1.1: the
     * text does not round a part above the limit down to it.
     */
    @Test
    public void testCompare_limits() {
        int width = 100;
        int[] composed = fill(width, 10, GRAY);
        int[] printed = fill(width, 10, GRAY);
        List<PixelRect> all = Arrays.asList(new PixelRect(0, 0, 100, 10));
        for (int i = 0; i < 100; i++) {
            printed[i] = WHITE;
        }
        assertNull("10 %", WindowImage.compare(printed, width, 0, 0, composed, width, all)); //$NON-NLS-1$
        printed[100] = WHITE;
        assertEquals("the image of the window differs from the one of its controls: 10.1 % of the pixels of the controls differ", //$NON-NLS-1$
            WindowImage.compare(printed, width, 0, 0, composed, width, all));

        // One control of 10 pixels in a large area, that agrees.
        int[] one = fill(width, 10, GRAY);
        List<PixelRect> two = Arrays.asList(new PixelRect(0, 0, 100, 9), new PixelRect(0, 9, 10, 1));
        for (int x = 0; x < 5; x++) {
            one[9 * width + x] = WHITE;
        }
        assertNull("50 % of one control", WindowImage.compare(one, width, 0, 0, composed, width, two)); //$NON-NLS-1$
        one[9 * width + 5] = WHITE;
        assertEquals("the image of the window differs from the one of its controls: 60 % of the pixels of the control at 0,9 10x1 differ", //$NON-NLS-1$
            WindowImage.compare(one, width, 0, 0, composed, width, two));
    }

    /**
     * One control, that is missing, e.g. a tree drawn white: more than half of
     * its pixels differ, although less than a tenth of all.
     */
    @Test
    public void testCompare_oneControlMissing() {
        int width = 20;
        int[] composed = fill(width, 20, GRAY);
        int[] printed = fill(width, 20, GRAY);
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                printed[(10 + y) * width + 10 + x] = WHITE;
            }
        }

        assertEquals("the image of the window differs from the one of its controls: 100 % of the pixels of the control at 10,10 4x4 differ", //$NON-NLS-1$
            WindowImage.compare(printed, width, 0, 0, composed, width, Arrays.asList(new PixelRect(0, 0, 20, 10), new PixelRect(10, 10, 4, 4))));
    }

    /**
     * The texts of labels: Windows draws them in an active window by 1 in a
     * color value of ClearType different than in an inactive one and than
     * Control.print (check K1b of phase 6). In the areas of the labels a pixel,
     * that differs by at most the tolerance, is taken from the image of the
     * content; one, that differs more, stays.
     */
    @Test
    public void testTakeFromContent() {
        int width = 6;
        int[] window = fill(width, 5, GRAY);
        window[2 * width + 3] = OPAQUE | 0x353535;
        window[3 * width + 4] = WHITE;
        // The content: the client area, 4 x 3 at 1,1 of the window.
        int[] content = new int[4 * 3];
        Arrays.fill(content, 0xF0F0F0);
        content[1 * 4 + 2] = 0x363636; // 1 more than the window
        content[2 * 4 + 3] = 0x000000; // differs from the window by more
        content[0] = 0xF1F0F0; // outside of the areas

        WindowImage taken = WindowImage.of(window, width, 5).takeFromContent(content, 4, 1, 1,
            Arrays.asList(new PixelRect(1, 1, 2, 1), new PixelRect(3, 2, 5, 5)));

        int[] pixels = taken.getPixels();
        assertEquals("within the tolerance", OPAQUE | 0x363636, pixels[2 * width + 3]); //$NON-NLS-1$
        assertEquals("differs more", WHITE, pixels[3 * width + 4]); //$NON-NLS-1$
        assertEquals("outside of the areas", GRAY, pixels[1 * width + 1]); //$NON-NLS-1$
        assertEquals("the image itself is not changed", OPAQUE | 0x353535, window[2 * width + 3]); //$NON-NLS-1$
        int changed = 0;
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] != window[i]) {
                changed++;
            }
        }
        assertEquals(1, changed);
    }

    private static int[] fill(int aWidth, int aHeight, int aColor) {
        int[] pixels = new int[aWidth * aHeight];
        Arrays.fill(pixels, aColor);
        return pixels;
    }

    private static List<Integer> list(int[] aPixels) {
        List<Integer> list = new ArrayList<Integer>();
        for (int pixel : aPixels) {
            list.add(Integer.valueOf(pixel));
        }
        return list;
    }
}
