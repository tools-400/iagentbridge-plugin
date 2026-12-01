/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.Locale;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The style of the frame of a mark, without SWT types: color, line width,
 * radius of the corners and the free pixels between the area and the line. Each
 * value may be missing, e.g. in a mark, that names only some of them;
 * {@link #orElse} fills them from a fallback - the defaults, that the RDi of
 * the developer passes, the preferences of the test instance, or
 * {@link #DEFAULT}, the style of Paint.NET. A step of a script without a value
 * takes the default of the code, and the journal writes all four values, so
 * that a script draws the same image, whatever the preferences say.
 */
public final class MarkStyle {

    /** Field of the color, #RRGGBB */
    public static final String FIELD_COLOR = "color"; //$NON-NLS-1$

    /** Field of the line width in pixels */
    public static final String FIELD_LINE_WIDTH = "lineWidth"; //$NON-NLS-1$

    /** Field of the radius of the corners in pixels */
    public static final String FIELD_RADIUS = "radius"; //$NON-NLS-1$

    /** Field of the free pixels between the area and the line */
    public static final String FIELD_PADDING = "padding"; //$NON-NLS-1$

    /** The thinnest line */
    public static final int MIN_LINE_WIDTH = 1;

    /** The widest line */
    public static final int MAX_LINE_WIDTH = 10;

    /** The largest radius of the corners */
    public static final int MAX_RADIUS = 50;

    /** The color of Paint.NET: red */
    public static final int DEFAULT_COLOR = 0xFF0000;

    /** The line width of Paint.NET */
    public static final int DEFAULT_LINE_WIDTH = 2;

    /** The radius of the corners of Paint.NET */
    public static final int DEFAULT_RADIUS = 10;

    /**
     * The style of Paint.NET: {@link #DEFAULT_COLOR},
     * {@link #DEFAULT_LINE_WIDTH}, {@link #DEFAULT_RADIUS} and
     * {@link MarkArea#DEFAULT_PADDING}
     */
    public static final MarkStyle DEFAULT = new MarkStyle(Integer.valueOf(DEFAULT_COLOR), Integer.valueOf(DEFAULT_LINE_WIDTH),
        Integer.valueOf(DEFAULT_RADIUS), Integer.valueOf(MarkArea.DEFAULT_PADDING));

    private static final int RGB = 0xFFFFFF;
    private static final int MAX_CHANNEL = 255;

    private final Integer color;
    private final Integer lineWidth;
    private final Integer radius;
    private final Integer padding;

    private MarkStyle(Integer aColor, Integer aLineWidth, Integer aRadius, Integer aPadding) {
        color = aColor;
        lineWidth = aLineWidth;
        radius = aRadius;
        padding = aPadding;
    }

    /**
     * Reads the style from a mark or from the defaults, that the RDi of the
     * developer passes: 'color' as #RRGGBB, 'lineWidth', 'radius' and 'padding'
     * in pixels; each may be missing.
     *
     * @param anObject - the mark
     * @return the style, with <code>null</code> for a missing value
     * @throws IllegalArgumentException if a value is wrong
     */
    public static MarkStyle fromJson(JsonObject anObject) {
        return new MarkStyle(color(anObject.get(FIELD_COLOR)), whole(anObject.get(FIELD_LINE_WIDTH), MIN_LINE_WIDTH, MAX_LINE_WIDTH, "line width"), //$NON-NLS-1$
            whole(anObject.get(FIELD_RADIUS), 0, MAX_RADIUS, "radius"), //$NON-NLS-1$
            whole(anObject.get(FIELD_PADDING), 0, MarkArea.MAX_PADDING, "padding")); //$NON-NLS-1$
    }

    /**
     * Returns the style of the preferences: the color as R,G,B, as the
     * ColorFieldEditor stores it; a value, that is no color or out of its
     * range, is the default.
     *
     * @param aColor - the color as R,G,B, e.g. 255,0,0
     * @param aLineWidth - the line width
     * @param aRadius - the radius
     * @param aPadding - the padding
     * @return the complete style
     */
    public static MarkStyle fromPreferences(String aColor, int aLineWidth, int aRadius, int aPadding) {
        Integer color = parseRgbText(aColor);
        return new MarkStyle(color == null ? DEFAULT.color : color,
            inRange(aLineWidth, MIN_LINE_WIDTH, MAX_LINE_WIDTH) ? Integer.valueOf(aLineWidth) : DEFAULT.lineWidth,
            inRange(aRadius, 0, MAX_RADIUS) ? Integer.valueOf(aRadius) : DEFAULT.radius,
            inRange(aPadding, 0, MarkArea.MAX_PADDING) ? Integer.valueOf(aPadding) : DEFAULT.padding);
    }

    /**
     * Returns a color as R,G,B, as the ColorFieldEditor stores it.
     *
     * @param aColor - the color as RGB
     * @return text, e.g. 255,0,0
     */
    public static String rgbText(int aColor) {
        return (aColor >> 16 & MAX_CHANNEL) + "," + (aColor >> 8 & MAX_CHANNEL) + "," + (aColor & MAX_CHANNEL); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns this style, with the missing values taken from another one.
     *
     * @param aFallback - the other style
     * @return the style
     */
    public MarkStyle orElse(MarkStyle aFallback) {
        return new MarkStyle(color != null ? color : aFallback.color, lineWidth != null ? lineWidth : aFallback.lineWidth,
            radius != null ? radius : aFallback.radius, padding != null ? padding : aFallback.padding);
    }

    /**
     * Adds the values, that this style has, to a mark or to the defaults: the
     * color as #RRGGBB in capital letters.
     *
     * @param anObject - the mark
     */
    public void addTo(JsonObject anObject) {
        if (color != null) {
            anObject.addProperty(FIELD_COLOR, hex(color.intValue()));
        }
        if (lineWidth != null) {
            anObject.addProperty(FIELD_LINE_WIDTH, lineWidth);
        }
        if (radius != null) {
            anObject.addProperty(FIELD_RADIUS, radius);
        }
        if (padding != null) {
            anObject.addProperty(FIELD_PADDING, padding);
        }
    }

    /**
     * Returns the width and height of the arc of a corner for
     * GC.drawRoundRectangle: twice the radius, but at most the smaller side of
     * the frame less the line width less 1. From an arc as high as the path of
     * the line, SWT draws an ellipse, whose line leaves the frame and cuts the
     * area (review 1.1 of the plan of the marks, measured with SWT of RDi 9.6,
     * 9.8 and 9.9); with the limit a large radius draws a capsule.
     *
     * @param aFrameWidth - width of the frame, the outer edge of the line
     * @param aFrameHeight - height of the frame
     * @return arc, at least 0
     */
    public int arc(int aFrameWidth, int aFrameHeight) {
        int limit = Math.min(aFrameWidth, aFrameHeight) - lineWidth.intValue() - 1;
        return Math.max(0, Math.min(2 * radius.intValue(), limit));
    }

    /**
     * Returns the color.
     *
     * @return RGB or <code>null</code>
     */
    public Integer getColor() {
        return color;
    }

    /**
     * Returns the width of the line.
     *
     * @return pixels or <code>null</code>
     */
    public Integer getLineWidth() {
        return lineWidth;
    }

    /**
     * Returns the radius of the corners.
     *
     * @return pixels or <code>null</code>
     */
    public Integer getRadius() {
        return radius;
    }

    /**
     * Returns the free pixels between the area and the line.
     *
     * @return pixels or <code>null</code>
     */
    public Integer getPadding() {
        return padding;
    }

    @Override
    public boolean equals(Object anObject) {
        if (!(anObject instanceof MarkStyle)) {
            return false;
        }
        MarkStyle other = (MarkStyle)anObject;
        return same(color, other.color) && same(lineWidth, other.lineWidth) && same(radius, other.radius) && same(padding, other.padding);
    }

    @Override
    public int hashCode() {
        return ((hash(color) * 31 + hash(lineWidth)) * 31 + hash(radius)) * 31 + hash(padding);
    }

    @Override
    public String toString() {
        JsonObject text = new JsonObject();
        addTo(text);
        return text.toString();
    }

    private static Integer color(JsonElement aColor) {
        if (aColor == null || aColor.isJsonNull()) {
            return null;
        }
        Integer color = aColor.isJsonPrimitive() && aColor.getAsJsonPrimitive().isString() ? parseHex(aColor.getAsString()) : null;
        if (color == null) {
            throw new IllegalArgumentException("The color of a mark must be a color #RRGGBB, e.g. #FF0000."); //$NON-NLS-1$
        }
        return color;
    }

    private static Integer whole(JsonElement aValue, int aMin, int aMax, String aName) {
        if (aValue == null || aValue.isJsonNull()) {
            return null;
        }
        double value = Double.NaN;
        if (aValue.isJsonPrimitive() && aValue.getAsJsonPrimitive().isNumber()) {
            value = aValue.getAsDouble();
        }
        if (value != Math.rint(value) || value < aMin || value > aMax) {
            throw new IllegalArgumentException("The " + aName + " of a mark must be a whole number of pixels from " + aMin + " to " + aMax + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }
        return Integer.valueOf((int)value);
    }

    /**
     * Returns a color, that the ColorFieldEditor stored as R,G,B.
     *
     * @param aText - the color as R,G,B, e.g. 255,0,0
     * @return color as RGB or <code>null</code>, if the text is no color
     */
    public static Integer parseRgbText(String aText) {
        if (aText == null) {
            return null;
        }
        String[] parts = aText.split(","); //$NON-NLS-1$
        if (parts.length != 3) {
            return null;
        }
        int color = 0;
        for (String part : parts) {
            int channel;
            try {
                channel = Integer.parseInt(part.trim());
            } catch (NumberFormatException e) {
                return null;
            }
            if (channel < 0 || channel > MAX_CHANNEL) {
                return null;
            }
            color = color << 8 | channel;
        }
        return Integer.valueOf(color);
    }

    private static boolean inRange(int aValue, int aMin, int aMax) {
        return aValue >= aMin && aValue <= aMax;
    }

    /**
     * Returns a color as #RRGGBB in capital letters.
     *
     * @param aColor - the color as RGB
     * @return text, e.g. #FF0000
     */
    public static String hex(int aColor) {
        return String.format(Locale.ROOT, "#%06X", Integer.valueOf(aColor & RGB)); //$NON-NLS-1$
    }

    /**
     * Returns a color, that is given as #RRGGBB, the counterpart of
     * {@link #hex(int)}: the one place of this format, which the marks, the
     * arguments of ui_screenshot and the color, that the forwarding RDi passes,
     * share.
     *
     * @param aText - the color as #RRGGBB, e.g. #FF0000 or #0078d4
     * @return color as RGB or <code>null</code>, if the text is no color
     *         #RRGGBB
     */
    public static Integer parseHex(String aText) {
        if (aText == null || !aText.matches("#[0-9A-Fa-f]{6}")) { //$NON-NLS-1$
            return null;
        }
        return Integer.valueOf(Integer.parseInt(aText.substring(1), 16));
    }

    private static boolean same(Integer aFirst, Integer aSecond) {
        return aFirst == null ? aSecond == null : aFirst.equals(aSecond);
    }

    private static int hash(Integer aValue) {
        return aValue == null ? 0 : aValue.intValue();
    }
}
