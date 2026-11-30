/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.Arrays;
import java.util.List;

/**
 * The image of a whole window with its title bar, that the function PrintWindow
 * of Windows draws, without SWT types: pixels as ARGB, row by row. Windows 10
 * and 11 give a window invisible borders for resizing at the left, the right
 * and the bottom, which PrintWindow draws black; Windows 11 rounds the corners
 * and draws black outside of them. They are cut off or become transparent, and
 * the visible border of one pixel, which PrintWindow draws black at the top
 * only, goes around the image. Before an image is taken, its content is
 * compared with the one, that the controls draw themselves (Control.print): a
 * white or black image of PrintWindow is not taken.
 */
public final class WindowImage {

    private static final int OPAQUE = 0xFF000000;
    private static final int RGB = 0xFFFFFF;

    /** A channel, that differs by at most this, is the same */
    private static final int TOLERANCE = 2;

    /**
     * The image is bad, if more than this part in percent of the pixels of all
     * controls differs
     */
    private static final int MAX_PERCENT_ALL = 10;

    /**
     * The image is bad, if more than this part in percent of the pixels of one
     * control differs
     */
    private static final int MAX_PERCENT_CONTROL = 50;

    private final int[] pixels;
    private final int width;
    private final int height;
    private final int left;

    /** Width of the border, that {@link #withBorder} draws around the image */
    private final int borderWidth;

    private WindowImage(int[] aPixels, int aWidth, int aHeight, int aLeft, int aBorderWidth) {
        pixels = aPixels;
        width = aWidth;
        height = aHeight;
        left = aLeft;
        borderWidth = aBorderWidth;
    }

    /**
     * Creates the image of a window.
     *
     * @param aPixels - the pixels as ARGB, row by row; they are not copied
     * @param aWidth - width
     * @param aHeight - height
     * @return image
     */
    public static WindowImage of(int[] aPixels, int aWidth, int aHeight) {
        return new WindowImage(aPixels, aWidth, aHeight, 0, 0);
    }

    /**
     * Cuts off the invisible borders: at the left and the right the columns,
     * that are black below the title bar - PrintWindow draws the title bar over
     * the whole width -, and at the bottom the rows, that are all black; at
     * most the width of the border. The columns are cut off in every row.
     *
     * @param aBorder - the width of the border, e.g. 8
     * @param aFromRow - the first row below the title bar, e.g. the top of the
     *        client area
     * @return the image without the borders
     */
    public WindowImage cropBorders(int aBorder, int aFromRow) {

        int cutLeft = 0;
        while (cutLeft < aBorder && cutLeft < width && isBlackColumn(cutLeft, aFromRow)) {
            cutLeft++;
        }
        int right = 0;
        while (right < aBorder && width - 1 - right > cutLeft && isBlackColumn(width - 1 - right, aFromRow)) {
            right++;
        }
        int bottom = 0;
        while (bottom < aBorder && height - 1 - bottom > 0 && isBlackRow(height - 1 - bottom, cutLeft, width - right)) {
            bottom++;
        }

        int newWidth = width - cutLeft - right;
        int newHeight = height - bottom;
        int[] cropped = new int[newWidth * newHeight];
        for (int y = 0; y < newHeight; y++) {
            System.arraycopy(pixels, y * width + cutLeft, cropped, y * newWidth, newWidth);
        }

        return new WindowImage(cropped, newWidth, newHeight, left + cutLeft, borderWidth);
    }

    /**
     * Draws the visible border of a window of Windows 11 around the image
     * (developer 30.11.2026 at the help page of iRPGUnit: "die schwarze Linie
     * an der linken Seite fehlt"): PrintWindow draws it black at the top only,
     * and {@link #cropBorders} cuts off the black columns and rows at the left,
     * the right and the bottom. One pixel in the color of the border goes
     * around: outside of the content at the left, the right and the bottom,
     * over the black line at the top. The corners are round; outside of them
     * the image is transparent.
     *
     * @param aColor - the color of the border as RGB
     * @param aRadius - the radius of the round corners; at most half of the
     *        smaller side of the image with the border is taken
     * @return the image with the border: one column wider at the left and at
     *         the right, one row higher at the bottom
     */
    public WindowImage withBorder(int aColor, int aRadius) {

        int newWidth = width + 2;
        int newHeight = height + 1;
        int border = OPAQUE | aColor & RGB;
        int[] framed = new int[newWidth * newHeight];
        Arrays.fill(framed, border);
        // The first row is the black line at the top: it becomes the border.
        for (int y = 1; y < height; y++) {
            System.arraycopy(pixels, y * width, framed, y * newWidth + 1, width);
        }
        // A small image gets smaller corners, so that no corner reaches into
        // another one (review 1.1 of the border).
        roundCorners(framed, newWidth, newHeight, Math.min(aRadius, Math.min(newWidth, newHeight) / 2), border);

        return new WindowImage(framed, newWidth, newHeight, left - 1, 1);
    }

    /**
     * Takes the pixels in the given areas from the image of the content, that
     * the controls draw themselves, where they differ by at most the tolerance:
     * Windows draws the texts of labels in an active window by 1 in a color
     * value of ClearType different than in an inactive one and than
     * Control.print (check K1b of phase 6), so that the image of a window would
     * depend on whether it is active. A pixel, that differs more, stays.
     *
     * @param aContent - the pixels of the content as RGB
     * @param aContentWidth - width of the content image
     * @param anOffsetX - left edge of the client area in this image
     * @param anOffsetY - top edge of the client area in this image
     * @param anAreas - the areas in the content image, e.g. of the labels
     * @return the image with the pixels of the content
     */
    public WindowImage takeFromContent(int[] aContent, int aContentWidth, int anOffsetX, int anOffsetY, List<PixelRect> anAreas) {

        int contentHeight = aContent.length / aContentWidth;
        int[] taken = pixels.clone();
        for (PixelRect area : anAreas) {
            int toY = Math.min(contentHeight, area.getY() + area.getHeight());
            int toX = Math.min(aContentWidth, area.getX() + area.getWidth());
            for (int y = Math.max(0, area.getY()); y < toY; y++) {
                for (int x = Math.max(0, area.getX()); x < toX; x++) {
                    int wx = anOffsetX + x;
                    int wy = anOffsetY + y;
                    if (wx < 0 || wy < 0 || wx >= width || wy >= height) {
                        continue;
                    }
                    int content = aContent[y * aContentWidth + x];
                    if (same(taken[wy * width + wx], content)) {
                        taken[wy * width + wx] = OPAQUE | (content & RGB);
                    }
                }
            }
        }

        return new WindowImage(taken, width, height, left, borderWidth);
    }

    /**
     * Compares the image of a window with the image of its content, that the
     * controls draw themselves, in the areas of the controls: the gaps between
     * them are filled with one color in the image of the content.
     *
     * @param aWindow - the pixels of the window as RGB
     * @param aWindowWidth - width of the window image
     * @param anOffsetX - left edge of the client area in the window image
     * @param anOffsetY - top edge of the client area in the window image
     * @param aContent - the pixels of the content as RGB
     * @param aContentWidth - width of the content image
     * @param aControls - the areas of the controls in the content image
     * @return <code>null</code>, if the images agree, else the reason
     */
    public static String compare(int[] aWindow, int aWindowWidth, int anOffsetX, int anOffsetY, int[] aContent, int aContentWidth,
        List<PixelRect> aControls) {

        int windowHeight = aWindow.length / aWindowWidth;
        int contentHeight = aContent.length / aContentWidth;
        long all = 0;
        long allDifferent = 0;
        String control = null;
        for (PixelRect area : aControls) {
            long pixelsOfArea = 0;
            long different = 0;
            for (int y = area.getY(); y < area.getY() + area.getHeight(); y++) {
                for (int x = area.getX(); x < area.getX() + area.getWidth(); x++) {
                    int wx = anOffsetX + x;
                    int wy = anOffsetY + y;
                    if (x < 0 || y < 0 || x >= aContentWidth || y >= contentHeight || wx < 0 || wy < 0 || wx >= aWindowWidth || wy >= windowHeight) {
                        continue;
                    }
                    pixelsOfArea++;
                    if (!same(aWindow[wy * aWindowWidth + wx], aContent[y * aContentWidth + x])) {
                        different++;
                    }
                }
            }
            all += pixelsOfArea;
            allDifferent += different;
            if (control == null && pixelsOfArea > 0 && different * 100 > pixelsOfArea * MAX_PERCENT_CONTROL) {
                control = percent(different, pixelsOfArea) + " % of the pixels of the control at " + area + " differ"; //$NON-NLS-1$ //$NON-NLS-2$
            }
        }

        String prefix = "the image of the window differs from the one of its controls: "; //$NON-NLS-1$
        if (all > 0 && allDifferent * 100 > all * MAX_PERCENT_ALL) {
            return prefix + percent(allDifferent, all) + " % of the pixels of the controls differ"; //$NON-NLS-1$
        }
        if (control != null) {
            return prefix + control;
        }

        return null;
    }

    /**
     * Returns the pixels as ARGB, row by row.
     *
     * @return pixels
     */
    public int[] getPixels() {
        return pixels;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /**
     * Returns the left edge of this image in the image of the whole window: the
     * columns, that were cut off at the left, less the column of the border; it
     * may be negative.
     *
     * @return columns
     */
    public int getLeft() {
        return left;
    }

    /**
     * Returns the part of the image inside the border, that {@link #withBorder}
     * draws: the marks of an image lie in it, so that they do not cover the
     * border.
     *
     * @return the whole image without a border
     */
    public PixelRect getInside() {
        return new PixelRect(borderWidth, borderWidth, width - 2 * borderWidth, height - 2 * borderWidth);
    }

    private boolean isBlackColumn(int aX, int aFromRow) {
        if (aFromRow >= height) {
            return false;
        }
        for (int y = Math.max(0, aFromRow); y < height; y++) {
            if ((pixels[y * width + aX] & RGB) != 0) {
                return false;
            }
        }
        return true;
    }

    private boolean isBlackRow(int aY, int aFrom, int aTo) {
        for (int x = aFrom; x < aTo; x++) {
            if ((pixels[aY * width + x] & RGB) != 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * Makes the pixels outside of the round corners transparent and draws the
     * border on their edge: around the point at the radius from each corner, a
     * pixel, whose middle lies farther than the radius, is outside, one within
     * the last pixel inside is the border.
     */
    private static void roundCorners(int[] aPixels, int aWidth, int aHeight, int aRadius, int aBorder) {

        for (int y = 0; y < aRadius; y++) {
            for (int x = 0; x < aRadius; x++) {
                double dx = aRadius - (x + 0.5);
                double dy = aRadius - (y + 0.5);
                double distance = Math.sqrt(dx * dx + dy * dy);
                int value;
                if (distance > aRadius) {
                    value = 0;
                } else if (distance > aRadius - 1) {
                    value = aBorder;
                } else {
                    continue;
                }
                aPixels[y * aWidth + x] = value;
                aPixels[y * aWidth + aWidth - 1 - x] = value;
                aPixels[(aHeight - 1 - y) * aWidth + x] = value;
                aPixels[(aHeight - 1 - y) * aWidth + aWidth - 1 - x] = value;
            }
        }
    }

    private static boolean same(int aFirst, int aSecond) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((aFirst >> shift & 0xFF) - (aSecond >> shift & 0xFF)) > TOLERANCE) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns a part in percent with at most one decimal, rounded up, so that a
     * part above a limit is not shown as the limit (review H1.1 of phase 6).
     */
    private static String percent(long aPart, long anAll) {
        long tenths = (aPart * 1000 + anAll - 1) / anAll;
        return tenths % 10 == 0 ? String.valueOf(tenths / 10) : tenths / 10 + "." + tenths % 10; //$NON-NLS-1$
    }
}
