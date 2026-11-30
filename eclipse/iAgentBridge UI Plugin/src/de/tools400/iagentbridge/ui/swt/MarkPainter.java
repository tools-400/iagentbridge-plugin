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

import de.tools400.iagentbridge.ui.model.MarkStyle;
import de.tools400.iagentbridge.ui.model.PixelRect;

/**
 * Draws the marks of an image for the documentation: frames with round corners,
 * smoothed, each in its style - by default the one, in which the developer
 * marks images by hand in Paint.net: color FF0000, a line of 2 pixels, radius
 * 10. A large radius is limited, so that the line stays within the frame
 * ({@link MarkStyle#arc}). The alpha of the image, e.g. the transparent corners
 * of a window, stays. Used in the UI thread only.
 */
public final class MarkPainter {

    private MarkPainter() {
    }

    /**
     * Draws frames into an image, each in its style.
     *
     * @param aDisplay - the display
     * @param anImage - the image, with or without alpha
     * @param aFrames - the frames in the image
     * @param aStyles - the styles of the frames, in their order, each with all
     *        its values
     * @return the image with the frames
     * @throws IllegalArgumentException if the lists differ in their size
     */
    public static ImageData draw(Display aDisplay, ImageData anImage, List<PixelRect> aFrames, List<MarkStyle> aStyles) {

        if (aFrames.size() != aStyles.size()) {
            throw new IllegalArgumentException("Each frame needs its style: " + aFrames.size() + " frames, " + aStyles.size() + " styles."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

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
            try {
                for (int i = 0; i < aFrames.size(); i++) {
                    drawFrame(gc, aFrames.get(i), aStyles.get(i));
                }
            } finally {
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

    /**
     * Draws one frame: for an image and for the preview of the page 'UI tools',
     * so that both look the same. Sets the antialiasing, the foreground and the
     * line width of the GC.
     *
     * @param aGC - the GC, e.g. of an image or of a paint event
     * @param aFrame - the frame, the outer edge of the line, in the coordinates
     *        of the GC
     * @param aStyle - the style, with all its values
     */
    public static void drawFrame(GC aGC, PixelRect aFrame, MarkStyle aStyle) {

        int rgb = aStyle.getColor().intValue();
        Color color = new Color(aGC.getDevice(), rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF);
        try {
            int lineWidth = aStyle.getLineWidth().intValue();
            int arc = aStyle.arc(aFrame.getWidth(), aFrame.getHeight());
            aGC.setAntialias(SWT.ON);
            aGC.setForeground(color);
            aGC.setLineWidth(lineWidth);
            // The line is drawn on the middle of the path: inside the frame by
            // its width.
            aGC.drawRoundRectangle(aFrame.getX() + lineWidth / 2, aFrame.getY() + lineWidth / 2, aFrame.getWidth() - lineWidth,
                aFrame.getHeight() - lineWidth, arc, arc);
        } finally {
            color.dispose();
        }
    }
}
