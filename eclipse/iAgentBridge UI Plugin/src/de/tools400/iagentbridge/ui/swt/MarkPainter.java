/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.widgets.Display;

import de.tools400.iagentbridge.ui.model.PixelRect;

/**
 * Draws the marks of an image for the documentation: red frames with round
 * corners, in the style, in which the developer marks images by hand in
 * Paint.net - color FF0000, a line of 2 pixels, corners of the size 10,
 * smoothed. The alpha of the image, e.g. the transparent corners of a window,
 * stays. Used in the UI thread only.
 */
public final class MarkPainter {

    /** Width of the line of a frame in pixels */
    public static final int LINE_WIDTH = 2;

    /** Width and height of the arc of a corner: twice the radius */
    private static final int ARC = 20;

    private MarkPainter() {
    }

    /**
     * Draws frames into an image.
     *
     * @param aDisplay - the display
     * @param anImage - the image, with or without alpha
     * @param aFrames - the frames in the image
     * @return the image with the frames
     */
    public static ImageData draw(Display aDisplay, ImageData anImage, List<PixelRect> aFrames) {

        if (aFrames.isEmpty()) {
            return anImage;
        }

        int[] argb = ImagePixels.toArgb(anImage);
        int[] opaque = new int[argb.length];
        for (int i = 0; i < argb.length; i++) {
            opaque[i] = argb[i] | 0xFF000000;
        }

        ImageData drawn;
        Image image = new Image(aDisplay, ImagePixels.fromArgb(opaque, anImage.width, anImage.height));
        try {
            GC gc = new GC(image);
            Color red = new Color(aDisplay, 255, 0, 0);
            try {
                gc.setAntialias(SWT.ON);
                gc.setForeground(red);
                gc.setLineWidth(LINE_WIDTH);
                for (PixelRect frame : aFrames) {
                    // The line is drawn on the middle of the path: inside the
                    // frame by its width.
                    gc.drawRoundRectangle(frame.getX() + LINE_WIDTH / 2, frame.getY() + LINE_WIDTH / 2, frame.getWidth() - LINE_WIDTH,
                        frame.getHeight() - LINE_WIDTH, ARC, ARC);
                }
            } finally {
                red.dispose();
                gc.dispose();
            }
            drawn = image.getImageData();
        } finally {
            image.dispose();
        }

        int[] result = ImagePixels.toRgb(drawn);
        for (int i = 0; i < result.length; i++) {
            result[i] |= argb[i] & 0xFF000000;
        }

        return ImagePixels.fromArgb(result, anImage.width, anImage.height);
    }
}
