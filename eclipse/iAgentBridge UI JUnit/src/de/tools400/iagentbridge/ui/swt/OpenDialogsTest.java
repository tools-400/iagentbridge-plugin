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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Which dialogs count as opened by an action. The shells lie outside of the
 * screen; a native dialog is only registered in the display, like SWT does it
 * in open(), or noted, like the open() of a FileDialog, that iAgentBridge
 * changed, does it, and not shown.
 */
public class OpenDialogsTest {

    private Display display;
    private boolean ownDisplay;
    private Shell main;

    @Before
    public void setUp() {
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        main = show(new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS));
    }

    @After
    public void tearDown() throws Exception {
        setNativeDialog(null);
        display.setData(DialogWeaver.OPEN_KEY, null);
        main.dispose();
        if (ownDisplay) {
            display.dispose();
        }
    }

    @Test
    public void testNewDialog() {

        BooleanSupplier watch = OpenDialogs.watch(display);
        assertFalse(watch.getAsBoolean());

        show(new Shell(main, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL));
        assertTrue(watch.getAsBoolean());
    }

    @Test
    public void testDialogOpenBefore() {
        show(new Shell(main, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL));
        assertFalse(OpenDialogs.watch(display).getAsBoolean());
    }

    @Test
    public void testPopup() {
        BooleanSupplier watch = OpenDialogs.watch(display);
        show(new Shell(main, SWT.ON_TOP | SWT.TOOL));
        assertFalse(watch.getAsBoolean());
    }

    @Test
    public void testNewNativeDialog() throws Exception {
        BooleanSupplier watch = OpenDialogs.watch(display);
        setNativeDialog(new MessageBox(main));
        assertTrue(watch.getAsBoolean());
    }

    /**
     * The check describes a new native dialog, e.g. a message box with its
     * text, in the UI thread; a new shell, a native dialog, that was open
     * before, and no dialog it does not describe.
     */
    @Test
    public void testDescribeNewNativeDialog() throws Exception {

        OpenDialogs.Check watch = OpenDialogs.watch(display);
        assertNull(watch.describeNativeDialog());
        show(new Shell(main, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL));
        assertTrue(watch.getAsBoolean());
        assertNull("a shell", watch.describeNativeDialog()); //$NON-NLS-1$

        MessageBox box = new MessageBox(main, SWT.ICON_ERROR);
        box.setText("E R R O R"); //$NON-NLS-1$
        box.setMessage("Library ISPHERETST not found."); //$NON-NLS-1$
        setNativeDialog(box);
        assertEquals("message box \"E R R O R\" (ICON_ERROR; OK): \"Library ISPHERETST not found.\"", watch.describeNativeDialog()); //$NON-NLS-1$
        assertNull("open before", OpenDialogs.watch(display).describeNativeDialog()); //$NON-NLS-1$
    }

    /**
     * A native dialog, that was open before the action, is none of the action;
     * another one is.
     */
    @Test
    public void testNativeDialogOpenBefore() throws Exception {

        setNativeDialog(new MessageBox(main));
        BooleanSupplier watch = OpenDialogs.watch(display);
        assertFalse(watch.getAsBoolean());

        setNativeDialog(new MessageBox(main));
        assertTrue(watch.getAsBoolean());
    }

    /**
     * A file dialog, that SWT does not register, e.g. one with SWT.SHEET,
     * counts, when the changed open() noted it, unless it was noted before.
     */
    @Test
    public void testNewSheetDialog() {

        BooleanSupplier watch = OpenDialogs.watch(display);
        display.setData(DialogWeaver.OPEN_KEY, new FileDialog(main, SWT.SAVE | SWT.SHEET));
        assertTrue(watch.getAsBoolean());

        assertFalse("noted before", OpenDialogs.watch(display).getAsBoolean()); //$NON-NLS-1$
    }

    private void setNativeDialog(Dialog aDialog) throws Exception {
        Method method = Display.class.getDeclaredMethod("setModalDialog", Dialog.class); //$NON-NLS-1$
        method.setAccessible(true);
        method.invoke(display, aDialog);
    }

    private static Shell show(Shell aShell) {
        aShell.setBounds(-5000, -5000, 200, 100);
        aShell.setVisible(true);
        return aShell;
    }
}
