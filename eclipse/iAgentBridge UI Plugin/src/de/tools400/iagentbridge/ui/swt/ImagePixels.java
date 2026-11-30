/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.graphics.RGB;

/**
 * Turns the pixels of an SWT image into ints and back, so that the classes of
 * the model work on them without SWT types. ImageData needs no display.
 */
public final class ImagePixels {

    private static final int OPAQUE = 0xFF;

    private ImagePixels() {
    }

    /**
     * Returns the pixels of an image as RGB, row by row.
     *
     * @param aData - the image
     * @return pixels
     */
    public static int[] toRgb(ImageData aData) {

        int[] rgb = new int[aData.width * aData.height];
        int[] row = new int[aData.width];
        PaletteData palette = aData.palette;
        for (int y = 0; y < aData.height; y++) {
            aData.getPixels(0, y, aData.width, row, 0);
            for (int x = 0; x < aData.width; x++) {
                RGB color = palette.getRGB(row[x]);
                rgb[y * aData.width + x] = color.red << 16 | color.green << 8 | color.blue;
            }
        }

        return rgb;
    }

    /**
     * Returns the pixels of an image as ARGB, row by row; an image without
     * alpha is opaque.
     *
     * @param aData - the image
     * @return pixels
     */
    public static int[] toArgb(ImageData aData) {

        int[] argb = toRgb(aData);
        for (int y = 0; y < aData.height; y++) {
            for (int x = 0; x < aData.width; x++) {
                int alpha = aData.alphaData == null ? OPAQUE : aData.getAlpha(x, y);
                argb[y * aData.width + x] |= alpha << 24;
            }
        }

        return argb;
    }

    /**
     * Returns an image of pixels as ARGB: with alpha, if a pixel is not opaque.
     *
     * @param anArgb - the pixels, row by row
     * @param aWidth - width
     * @param aHeight - height
     * @return image of 24 bit with alpha data, if needed
     */
    public static ImageData fromArgb(int[] anArgb, int aWidth, int aHeight) {

        ImageData data = new ImageData(aWidth, aHeight, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        int[] row = new int[aWidth];
        byte[] alphas = new byte[aWidth];
        boolean opaque = true;
        for (int pixel : anArgb) {
            opaque &= pixel >>> 24 == OPAQUE;
        }
        for (int y = 0; y < aHeight; y++) {
            for (int x = 0; x < aWidth; x++) {
                int pixel = anArgb[y * aWidth + x];
                row[x] = pixel & 0xFFFFFF;
                alphas[x] = (byte)(pixel >>> 24);
            }
            data.setPixels(0, y, aWidth, row, 0);
            if (!opaque) {
                data.setAlphas(0, y, aWidth, alphas, 0);
            }
        }

        return data;
    }
}
