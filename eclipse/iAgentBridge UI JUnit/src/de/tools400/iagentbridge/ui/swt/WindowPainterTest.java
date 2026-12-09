/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The values, that the painter gives to functions of Windows: the color of a
 * title bar for DwmSetWindowAttribute (review H1.6 of phase 6), a COLORREF
 * 0x00BBGGRR, the wParam of WM_UPDATEUISTATE, that hides the keyboard cues for
 * an image and shows them again, and when the focus, that an image took away,
 * goes back. The test lies in the package of the painter, because the methods
 * are package visible; it calls no function of Windows.
 */
public class WindowPainterTest {

    /** UISF_HIDEFOCUS | UISF_HIDEACCEL */
    private static final int HIDDEN = 0x3;

    /** UISF_ACTIVE, which the image does not change */
    private static final int ACTIVE = 0x4;

    /** The field, that had the focus before the image */
    private static final long FIELD = 0x1911B6L;

    /** The dialog, that was the active window of the UI thread */
    private static final long DIALOG = 0x430CB8L;

    @Test
    public void testColorRef() {
        assertEquals(0xB0A0F0, WindowPainter.colorRef(0xF0A0B0));
        assertEquals(0x0000FF, WindowPainter.colorRef(0xFF0000));
        assertEquals(0xFFFFFF, WindowPainter.colorRef(0xFFFFFF));
    }

    /**
     * Pilot of phase 6: a key, that the developer pressed, also in another
     * window, let Windows underline the mnemonics of the buttons in one of two
     * images. UIS_SET (1) of UISF_HIDEFOCUS and UISF_HIDEACCEL in the high
     * word.
     */
    @Test
    public void testHideCues() {
        assertEquals(0x30001L, WindowPainter.hideCues());
    }

    /**
     * UIS_CLEAR (2) of the cues, that were shown before the image; none, if
     * both were hidden.
     */
    @Test
    public void testRestoreCues() {
        assertEquals("both were hidden", 0L, WindowPainter.restoreCues(HIDDEN)); //$NON-NLS-1$
        assertEquals("both were shown", 0x30002L, WindowPainter.restoreCues(0)); //$NON-NLS-1$
        assertEquals("the mnemonics were shown", 0x20002L, WindowPainter.restoreCues(0x1)); //$NON-NLS-1$
        assertEquals("the focus was shown", 0x10002L, WindowPainter.restoreCues(0x2)); //$NON-NLS-1$
        assertEquals("UISF_ACTIVE stays", 0L, WindowPainter.restoreCues(HIDDEN | ACTIVE)); //$NON-NLS-1$
        assertEquals("UISF_ACTIVE stays", 0x30002L, WindowPainter.restoreCues(ACTIVE)); //$NON-NLS-1$
    }

    /**
     * Images for the documentation are taken without the focus: the field gets
     * it back after the image, in the foreground and behind the window of
     * another program, if nothing changed since then.
     */
    @Test
    public void testGivesFocusBack() {
        assertTrue(WindowPainter.givesFocusBack(FIELD, 0, DIALOG, DIALOG));
    }

    /**
     * No window had the focus before the image, so none gets it.
     */
    @Test
    public void testGivesNoFocusWithoutOne() {
        assertFalse(WindowPainter.givesFocusBack(0, 0, DIALOG, DIALOG));
    }

    /**
     * A window got the focus after the image was taken, e.g. by a click of the
     * developer: it keeps it.
     */
    @Test
    public void testKeepsANewFocus() {
        assertFalse(WindowPainter.givesFocusBack(FIELD, FIELD + 1, DIALOG, DIALOG));
    }

    /**
     * Windows took the activation away, e.g. because another program came to
     * the front, or the dialog was closed: SetFocus would activate the dialog
     * again.
     */
    @Test
    public void testKeepsTheFocusAwayAfterAnotherActivation() {
        assertFalse("deactivated", WindowPainter.givesFocusBack(FIELD, 0, DIALOG, 0)); //$NON-NLS-1$
        assertFalse("another window", WindowPainter.givesFocusBack(FIELD, 0, DIALOG, DIALOG + 1)); //$NON-NLS-1$
    }
}
