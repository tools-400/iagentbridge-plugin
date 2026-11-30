/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * The color of a title bar for DwmSetWindowAttribute (review H1.6 of phase 6):
 * Windows takes a COLORREF 0x00BBGGRR. The test lies in the package of the
 * painter, because the method is package visible; it calls no function of
 * Windows.
 */
public class WindowPainterTest {

    @Test
    public void testColorRef() {
        assertEquals(0xB0A0F0, WindowPainter.colorRef(0xF0A0B0));
        assertEquals(0x0000FF, WindowPainter.colorRef(0xFF0000));
        assertEquals(0xFFFFFF, WindowPainter.colorRef(0xFFFFFF));
    }
}
