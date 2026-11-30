/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.PixelRect;

/**
 * A rectangle in pixels: moved into the coordinates of another control, as the
 * preview of the marks draws a frame of the shell in each control (plan of the
 * preview).
 */
public class PixelRectTest {

    @Test
    public void testTranslate() {
        PixelRect frame = new PixelRect(208, 63, 474, 107);
        assertEquals(new PixelRect(8, 13, 474, 107), frame.translate(-200, -50));
        assertEquals(new PixelRect(210, 60, 474, 107), frame.translate(2, -3));
        assertEquals("the same", frame, frame.translate(0, 0)); //$NON-NLS-1$
        assertEquals("unchanged", new PixelRect(208, 63, 474, 107), frame); //$NON-NLS-1$
    }

    @Test
    public void testToString() {
        assertEquals("10,20 300x40", new PixelRect(10, 20, 300, 40).toString()); //$NON-NLS-1$
    }
}
