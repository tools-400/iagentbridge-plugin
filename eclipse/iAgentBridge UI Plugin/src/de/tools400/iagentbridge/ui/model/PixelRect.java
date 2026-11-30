/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

/**
 * A rectangle of pixels in an image, without SWT types: position and size.
 */
public final class PixelRect {

    private final int x;
    private final int y;
    private final int width;
    private final int height;

    /**
     * Creates a rectangle.
     *
     * @param anX - left edge
     * @param aY - top edge
     * @param aWidth - width
     * @param aHeight - height
     */
    public PixelRect(int anX, int aY, int aWidth, int aHeight) {
        x = anX;
        y = aY;
        width = aWidth;
        height = aHeight;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /**
     * Returns this rectangle moved, e.g. into the coordinates of another
     * control.
     *
     * @param aDx - pixels to the right
     * @param aDy - pixels down
     * @return the moved rectangle
     */
    public PixelRect translate(int aDx, int aDy) {
        return new PixelRect(x + aDx, y + aDy, width, height);
    }

    @Override
    public boolean equals(Object anObject) {
        if (!(anObject instanceof PixelRect)) {
            return false;
        }
        PixelRect other = (PixelRect)anObject;
        return x == other.x && y == other.y && width == other.width && height == other.height;
    }

    @Override
    public int hashCode() {
        return ((x * 31 + y) * 31 + width) * 31 + height;
    }

    /**
     * Returns the rectangle as text, e.g. '10,20 300x40'.
     */
    @Override
    public String toString() {
        return x + "," + y + " " + width + "x" + height; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }
}
