/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;

/**
 * The area, that a red frame of ui_screenshot marks, without SWT types: for a
 * widget, that shows a text - a text field, a combo, a label, a tree item -
 * only the visible text, the pixels, that stand out from its background; for
 * the others, e.g. a group or a button, the whole control. The frame lies a few
 * free pixels around the area, by default 4, and within the image.
 */
public final class MarkArea {

    /**
     * Free pixels between the area and the line of a frame, if a mark gives
     * none: as in the images of the help, that were marked with Paint.net
     * (check K2 of phase 6)
     */
    public static final int DEFAULT_PADDING = 4;

    /** The most free pixels between the area and the line of a frame */
    public static final int MAX_PADDING = 50;

    /**
     * What a frame encloses.
     */
    public enum Area {

        /** Only the visible text */
        TEXT ("text"), //$NON-NLS-1$

        /** The whole control */
        CONTROL ("control"); //$NON-NLS-1$

        private final String text;

        Area(String aText) {
            text = aText;
        }

        /**
         * Returns the area as an argument names it.
         *
         * @return 'text' or 'control'
         */
        public String getText() {
            return text;
        }

        /**
         * Reads the area of a mark.
         *
         * @param aText - 'text', 'control' or <code>null</code>
         * @return the area or <code>null</code> for the default of the widget
         * @throws IllegalArgumentException for another text
         */
        public static Area parse(String aText) {
            if (aText == null) {
                return null;
            }
            for (Area area : values()) {
                if (area.text.equals(aText)) {
                    return area;
                }
            }
            throw invalid();
        }

        /**
         * Reads the field 'area' of a mark.
         *
         * @param anArea - the value of the field, or <code>null</code>
         * @return area or <code>null</code>, if the mark gives none
         * @throws IllegalArgumentException if it is no string 'text' or
         *         'control'
         */
        public static Area fromJson(JsonElement anArea) {
            if (anArea == null || anArea.isJsonNull()) {
                return null;
            }
            if (!anArea.isJsonPrimitive() || !anArea.getAsJsonPrimitive().isString()) {
                throw invalid();
            }
            return parse(anArea.getAsString());
        }

        private static IllegalArgumentException invalid() {
            return new IllegalArgumentException("The area of a mark must be 'text' or 'control'."); //$NON-NLS-1$
        }
    }

    /** The types of the snapshot, whose mark encloses the visible text */
    private static final Set<String> TEXT_TYPES = new HashSet<String>(
        Arrays.asList("text", "combo", "ccombo", "label", "clabel", "styledtext", "link", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$
            "spinner", "item", "row")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

    /**
     * A pixel belongs to the text, if a channel differs from the background by
     * more than this: the smoothing of the background, e.g. a gradient, is no
     * text.
     */
    private static final int TOLERANCE = 16;

    private MarkArea() {
    }

    /**
     * Returns the area, that a mark of a widget encloses, if the mark does not
     * name one.
     *
     * @param aType - the type of the widget in the snapshot, e.g. 'text' or
     *        'text(FilterText)'
     * @return {@link Area#TEXT} for widgets, that show a text, else
     *         {@link Area#CONTROL}
     */
    public static Area defaultArea(String aType) {
        int subclass = aType.indexOf('(');
        String type = subclass < 0 ? aType : aType.substring(0, subclass);
        return TEXT_TYPES.contains(type) ? Area.TEXT : Area.CONTROL;
    }

    /**
     * Returns the rectangle of the visible text in a part of an image: of the
     * pixels, that differ from the most frequent color of that part, its
     * background.
     *
     * @param aPixels - the pixels of the image as RGB, row by row
     * @param aWidth - width of the image
     * @param anInner - the part, e.g. the inside of a text field without its
     *        border
     * @return rectangle in the image, or <code>null</code>, if no pixel stands
     *         out, e.g. in an empty field
     */
    public static PixelRect textBounds(int[] aPixels, int aWidth, PixelRect anInner) {

        int background = mostFrequent(aPixels, aWidth, anInner);
        int left = Integer.MAX_VALUE;
        int top = Integer.MAX_VALUE;
        int right = -1;
        int bottom = -1;
        for (int y = anInner.getY(); y < anInner.getY() + anInner.getHeight(); y++) {
            for (int x = anInner.getX(); x < anInner.getX() + anInner.getWidth(); x++) {
                if (differs(aPixels[y * aWidth + x], background)) {
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        if (right < 0) {
            return null;
        }

        return new PixelRect(left, top, right - left + 1, bottom - top + 1);
    }

    /**
     * Checks the field 'padding' of a mark: the free pixels between the area
     * and the line of the frame.
     *
     * @param aPadding - the value of the field, or <code>null</code>
     * @return the padding, or <code>null</code>, if the mark gives none: then
     *         {@link #DEFAULT_PADDING} holds
     * @throws IllegalArgumentException if it is no whole number from 0 to
     *         {@link #MAX_PADDING}
     */
    public static Integer padding(JsonElement aPadding) {

        if (aPadding == null || aPadding.isJsonNull()) {
            return null;
        }
        double value = Double.NaN;
        if (aPadding.isJsonPrimitive() && aPadding.getAsJsonPrimitive().isNumber()) {
            value = aPadding.getAsDouble();
        }
        if (value != Math.rint(value) || value < 0 || value > MAX_PADDING) {
            throw new IllegalArgumentException("The padding of a mark must be a whole number of pixels from 0 to " + MAX_PADDING + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return Integer.valueOf((int)value);
    }

    /**
     * Returns the part of an area, that lies within all clips, e.g. within the
     * client areas of the parents of a widget on the screen (review 1.1 of
     * phase 6): a tree item, that is scrolled out of its tree, lies outside of
     * the client area of the tree, but still within the shell.
     *
     * @param anArea - the area
     * @param aClips - the clips
     * @return the visible part or <code>null</code>, if nothing of the area is
     *         visible
     */
    public static PixelRect visiblePart(PixelRect anArea, List<PixelRect> aClips) {

        int left = anArea.getX();
        int top = anArea.getY();
        int right = left + anArea.getWidth();
        int bottom = top + anArea.getHeight();
        for (PixelRect clip : aClips) {
            left = Math.max(left, clip.getX());
            top = Math.max(top, clip.getY());
            right = Math.min(right, clip.getX() + clip.getWidth());
            bottom = Math.min(bottom, clip.getY() + clip.getHeight());
        }
        if (left >= right || top >= bottom) {
            return null;
        }

        return new PixelRect(left, top, right - left, bottom - top);
    }

    /**
     * Checks, that the parents of a widget show all of it (review 1.1 of phase
     * 6): else its frame would mark the widget at its place. A widget, that
     * they show only partly, the agent shows by a larger shell (developer
     * 29.11.2026: avoid it by a larger image, else report it); ui_screenshot
     * does not change the size by itself, so that an image keeps the size of
     * its step.
     *
     * @param aRef - the reference of the widget, for the text
     * @param anArea - the bounds of the widget on the screen
     * @param aClips - the client areas of its parents on the screen
     * @return <code>null</code>, if the parents show all of it, else the text
     *         of the error
     */
    public static String visibility(String aRef, PixelRect anArea, List<PixelRect> aClips) {

        PixelRect visible = visiblePart(anArea, aClips);
        if (visible == null) {
            return "The mark " + aRef + " is not visible in its parent, e.g. scrolled out of a tree: scroll it into view."; //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (!visible.equals(anArea)) {
            return "The mark " + aRef + " is only partly visible in its parent: make the shell larger with 'width' and 'height' and take " //$NON-NLS-1$ //$NON-NLS-2$
                + "the image again; if the screen does not allow it, report it."; //$NON-NLS-1$
        }
        return null;
    }

    /**
     * Returns the part of the client area of a table or a tree below its header
     * (review 2.1 of phase 6): the client area contains the header, but a row
     * or an item under the header is not visible.
     *
     * @param aClientArea - the client area
     * @param aHeaderHeight - the height of the header, 0 without a header
     * @return the area below the header
     */
    public static PixelRect belowHeader(PixelRect aClientArea, int aHeaderHeight) {
        int height = Math.max(0, aClientArea.getHeight() - aHeaderHeight);
        return new PixelRect(aClientArea.getX(), aClientArea.getY() + aHeaderHeight, aClientArea.getWidth(), height);
    }

    /**
     * Returns the frame around an area: the area, the free pixels around it and
     * the line, within the part of the image, in which marks lie.
     *
     * @param anArea - the area to mark
     * @param aPadding - free pixels between the area and the line
     * @param aLineWidth - width of the line
     * @param anInside - the part of the image, in which marks lie: the whole
     *        image, or the one inside the border of a window
     * @return the frame, the outer edge of the line, or <code>null</code>, if
     *         the area lies outside of that part
     */
    public static PixelRect frame(PixelRect anArea, int aPadding, int aLineWidth, PixelRect anInside) {

        int insideRight = anInside.getX() + anInside.getWidth();
        int insideBottom = anInside.getY() + anInside.getHeight();
        if (anArea.getX() >= insideRight || anArea.getY() >= insideBottom || anArea.getX() + anArea.getWidth() <= anInside.getX()
            || anArea.getY() + anArea.getHeight() <= anInside.getY()) {
            return null;
        }

        int around = aPadding + aLineWidth;
        int left = Math.max(anInside.getX(), anArea.getX() - around);
        int top = Math.max(anInside.getY(), anArea.getY() - around);
        int right = Math.min(insideRight, anArea.getX() + anArea.getWidth() + around);
        int bottom = Math.min(insideBottom, anArea.getY() + anArea.getHeight() + around);
        if (left >= right || top >= bottom) {
            return null;
        }

        return new PixelRect(left, top, right - left, bottom - top);
    }

    private static int mostFrequent(int[] aPixels, int aWidth, PixelRect aPart) {

        Map<Integer, int[]> counts = new HashMap<Integer, int[]>();
        int best = 0;
        int bestCount = -1;
        for (int y = aPart.getY(); y < aPart.getY() + aPart.getHeight(); y++) {
            for (int x = aPart.getX(); x < aPart.getX() + aPart.getWidth(); x++) {
                Integer color = Integer.valueOf(aPixels[y * aWidth + x] & 0xFFFFFF);
                int[] count = counts.get(color);
                if (count == null) {
                    count = new int[1];
                    counts.put(color, count);
                }
                count[0]++;
                if (count[0] > bestCount) {
                    best = color.intValue();
                    bestCount = count[0];
                }
            }
        }

        return best;
    }

    private static boolean differs(int aPixel, int aBackground) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((aPixel >> shift & 0xFF) - (aBackground >> shift & 0xFF)) > TOLERANCE) {
                return true;
            }
        }
        return false;
    }
}
