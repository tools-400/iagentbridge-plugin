/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Which dialogs count as opened by an action. The shells lie outside of the
 * screen; a native dialog is only registered in the display, like SWT does it
 * in open(), and not shown.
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
