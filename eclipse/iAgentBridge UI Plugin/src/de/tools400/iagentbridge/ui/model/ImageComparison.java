/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Compares an image with the image of its file pixel by pixel, for the check
 * of ui_replay ('screenshots': 'check'), and names the widgets, in whose areas
 * the pixels differ. It has no SWT types, so that it can be tested outside of
 * RDi.
 */
public final class ImageComparison {

    /** The result of an image, whose pixels are those of its file */
    public static final String SAME = "same"; //$NON-NLS-1$

    /** The beginning of the result of an image, that differs from its file */
    public static final String DIFFERS = "differs"; //$NON-NLS-1$

    /** The most widgets, that the result names */
    static final int MAX_WIDGETS = 5;

    private static final int ALPHA_SHIFT = 24;

    private ImageComparison() {
    }

    /**
     * Compares the pixels of an image with those of its file. Two pixels, that
     * are both transparent, are the same, whatever their colors.
     *
     * @param anImage - the pixels of the image as ARGB, row by row
     * @param aWidth - width of the image
     * @param aHeight - height of the image
     * @param aFile - the pixels of the file as ARGB, row by row
     * @param aFileWidth - width of the file
     * @param aFileHeight - height of the file
     * @param anAreas - the areas of the widgets in the image, a parent before
     *        its children, a widget in front after the ones behind it: a pixel
     *        belongs to the last area, that contains it
     * @return {@link #SAME}, or {@link #DIFFERS} with the number of the pixels,
     *         that differ, their rectangle and the widgets, to which they
     *         belong, those with the most pixels first
     */
    public static String compare(int[] anImage, int aWidth, int aHeight, int[] aFile, int aFileWidth, int aFileHeight, List<Area> anAreas) {

        if (aWidth != aFileWidth || aHeight != aFileHeight) {
            return DIFFERS + ": the image has " + aWidth + " x " + aHeight + " pixels, the file " + aFileWidth + " x " + aFileHeight; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }

        int[] owners = owners(anAreas, aWidth, aHeight);
        int[] counts = new int[anAreas.size()];
        int outside = 0;
        int count = 0;
        int left = aWidth;
        int top = aHeight;
        int right = -1;
        int bottom = -1;
        for (int y = 0; y < aHeight; y++) {
            for (int x = 0; x < aWidth; x++) {
                int index = y * aWidth + x;
                if (isSame(anImage[index], aFile[index])) {
                    continue;
                }
                count++;
                left = Math.min(left, x);
                right = Math.max(right, x);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
                if (owners[index] < 0) {
                    outside++;
                } else {
                    counts[owners[index]]++;
                }
            }
        }

        if (count == 0) {
            return SAME;
        }

        return DIFFERS + ": " + count + " px in x=" + left + ".." + right + ", y=" + top + ".." + bottom + widgets(anAreas, counts, outside); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    }

    /**
     * Returns whether a result of {@link #compare} says, that the image is the
     * same as its file.
     *
     * @param aResult - the result
     * @return <code>true</code> for {@link #SAME}
     */
    public static boolean isSame(String aResult) {
        return SAME.equals(aResult);
    }

    private static boolean isSame(int aPixel, int anOther) {
        return aPixel == anOther || aPixel >>> ALPHA_SHIFT == 0 && anOther >>> ALPHA_SHIFT == 0;
    }

    /**
     * Returns for every pixel the index of the last area, that contains it, or
     * -1.
     */
    private static int[] owners(List<Area> anAreas, int aWidth, int aHeight) {

        int[] owners = new int[aWidth * aHeight];
        Arrays.fill(owners, -1);
        for (int i = 0; i < anAreas.size(); i++) {
            PixelRect rect = anAreas.get(i).getRect();
            // Cut to the image: an area may lie partly or wholly outside.
            int left = Math.min(aWidth, Math.max(0, rect.getX()));
            int top = Math.max(0, rect.getY());
            int right = Math.max(left, Math.min(aWidth, rect.getX() + rect.getWidth()));
            int bottom = Math.min(aHeight, rect.getY() + rect.getHeight());
            for (int y = top; y < bottom; y++) {
                Arrays.fill(owners, y * aWidth + left, y * aWidth + right, i);
            }
        }

        return owners;
    }

    /**
     * Returns the widgets with pixels, that differ, those with the most pixels
     * first, at most {@link #MAX_WIDGETS}, and the pixels outside of all
     * widgets.
     */
    private static String widgets(List<Area> anAreas, int[] aCounts, int anOutside) {

        List<Integer> named = new ArrayList<>();
        for (int i = 0; i < aCounts.length; i++) {
            if (aCounts[i] > 0) {
                named.add(Integer.valueOf(i));
            }
        }
        // Stable: of two widgets with the same number the first in the image.
        Collections.sort(named, (aFirst, aSecond) -> Integer.compare(aCounts[aSecond.intValue()], aCounts[aFirst.intValue()]));

        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(MAX_WIDGETS, named.size()); i++) {
            int index = named.get(i).intValue();
            text.append(i == 0 ? " - " : ", ").append(anAreas.get(index).getWidget()).append(" (").append(aCounts[index]).append(" px)"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }
        if (named.size() > MAX_WIDGETS) {
            int more = named.size() - MAX_WIDGETS;
            text.append(", ").append(more).append(more == 1 ? " more widget" : " more widgets"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
        if (anOutside > 0) {
            text.append(named.isEmpty() ? " - " : ", ").append("outside of the widgets (").append(anOutside).append(" px)"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }

        return text.toString();
    }

    /**
     * The area of a widget in the image: its visible part, and how the result
     * names it, e.g. 'tree [w12]'.
     */
    public static final class Area {

        private final PixelRect rect;
        private final String widget;

        /**
         * Creates the area of a widget.
         *
         * @param aRect - the visible part of the widget in the pixels of the
         *        image
         * @param aWidget - the name of the widget in the result
         */
        public Area(PixelRect aRect, String aWidget) {
            rect = aRect;
            widget = aWidget;
        }

        public PixelRect getRect() {
            return rect;
        }

        public String getWidget() {
            return widget;
        }
    }
}
