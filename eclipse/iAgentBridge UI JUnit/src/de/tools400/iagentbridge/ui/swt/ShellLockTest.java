/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.lang.reflect.Method;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * A native dialog, that SWT does not register and the changed open() of a
 * FileDialog noted, e.g. one with SWT.SHEET, blocks all shells, like a
 * registered one: its parent shell and another one; the reason names it without
 * a title, if it has none, and a message box with its text. The shells lie
 * outside of the screen; the dialog is only noted or registered, not shown.
 */
public class ShellLockTest {

    private Display display;
    private boolean ownDisplay;
    private Shell main;
    private Shell other;

    @Before
    public void setUp() {
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        main = show(new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS));
        other = show(new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS));
    }

    @After
    public void tearDown() {
        display.setData(DialogWeaver.OPEN_KEY, null);
        other.dispose();
        main.dispose();
        if (ownDisplay) {
            display.dispose();
        }
    }

    @Test
    public void testNotedDialogBlocksAllShells() {

        assertNull(ShellLock.reason(main));
        assertNull(ShellLock.reason(other));

        FileDialog dialog = new FileDialog(main, SWT.SAVE | SWT.SHEET);
        dialog.setText("Save As"); //$NON-NLS-1$
        display.setData(DialogWeaver.OPEN_KEY, dialog);

        assertEquals(ShellLock.nativeDialogIsOpen("Save As"), ShellLock.reason(main)); //$NON-NLS-1$
        assertEquals(ShellLock.nativeDialogIsOpen("Save As"), ShellLock.reason(other)); //$NON-NLS-1$
    }

    /**
     * A dialog without title, e.g. the directory dialog of the wizard Existing
     * Projects, is named without one.
     */
    @Test
    public void testNativeDialogWithoutTitle() {
        display.setData(DialogWeaver.OPEN_KEY, new DirectoryDialog(main, SWT.SHEET));
        assertEquals(ShellLock.nativeDialogIsOpen(null), ShellLock.reason(main));
    }

    /**
     * The text of the reason, with and without the title of the dialog.
     */
    @Test
    public void testNativeDialogIsOpen() {
        assertEquals(
            "The native dialog \"Save As\" is open. It blocks the test instance, and the UI tools cannot operate it; " //$NON-NLS-1$
                + "it must be closed by hand. ui_file_dialog answers a file or directory dialog before the action, so that it does not open.", //$NON-NLS-1$
            ShellLock.nativeDialogIsOpen("Save As")); //$NON-NLS-1$
        assertEquals(
            "The native dialog is open. It blocks the test instance, and the UI tools cannot operate it; it must be closed " //$NON-NLS-1$
                + "by hand. ui_file_dialog answers a file or directory dialog before the action, so that it does not open.", //$NON-NLS-1$
            ShellLock.nativeDialogIsOpen(null));
    }

    /**
     * A message box blocks all shells; the reason names it with its text: a
     * registered one and one with SWT.SHEET, that the changed open() noted.
     */
    @Test
    public void testMessageBoxBlocksAllShells() throws Exception {

        MessageBox registered = new MessageBox(main, SWT.ICON_ERROR);
        registered.setText("E R R O R"); //$NON-NLS-1$
        registered.setMessage("Library ISPHERETST not found."); //$NON-NLS-1$
        setModalDialog(registered);
        try {
            String reason = ShellLock.messageBoxIsOpen("message box \"E R R O R\" (ICON_ERROR; OK): \"Library ISPHERETST not found.\""); //$NON-NLS-1$
            assertEquals(reason, ShellLock.reason(main));
            assertEquals(reason, ShellLock.reason(other));
        } finally {
            setModalDialog(null);
        }

        MessageBox sheet = new MessageBox(main, SWT.SHEET | SWT.YES | SWT.NO | SWT.ICON_WARNING);
        sheet.setText("Customize Perspective"); //$NON-NLS-1$
        sheet.setMessage("unavailable"); //$NON-NLS-1$
        display.setData(DialogWeaver.OPEN_KEY, sheet);
        assertEquals(ShellLock.messageBoxIsOpen("message box \"Customize Perspective\" (ICON_WARNING; YES, NO): \"unavailable\""), //$NON-NLS-1$
            ShellLock.reason(other));
    }

    /**
     * The text of the reason for a message box.
     */
    @Test
    public void testMessageBoxIsOpen() {
        assertEquals(
            "The native message box \"E\" (ICON_ERROR; OK): \"x\" is open. It blocks the test instance, and the UI tools cannot " //$NON-NLS-1$
                + "operate it; it must be closed by hand. ui_message_box answers a message box before the action, so that it does not open.", //$NON-NLS-1$
            ShellLock.messageBoxIsOpen("message box \"E\" (ICON_ERROR; OK): \"x\"")); //$NON-NLS-1$
    }

    private void setModalDialog(Dialog aDialog) throws Exception {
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
