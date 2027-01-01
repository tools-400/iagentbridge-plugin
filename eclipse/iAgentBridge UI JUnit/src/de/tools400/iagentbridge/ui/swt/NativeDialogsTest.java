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
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;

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
 * Which native dialog counts as open: the one, that is registered in the
 * display, like SWT does it in open(), before the one, that the changed open()
 * of a FileDialog or a MessageBox noted; and how it is described. The dialogs
 * are made, but not shown.
 */
public class NativeDialogsTest {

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
        main = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
    }

    @After
    public void tearDown() throws Exception {
        register(null);
        display.setData(DialogWeaver.OPEN_KEY, null);
        main.dispose();
        if (ownDisplay) {
            display.dispose();
        }
    }

    @Test
    public void testNone() {
        assertNull(NativeDialogs.find(display));
    }

    /**
     * A dialog, that SWT does not register, e.g. one with SWT.SHEET, is found
     * by its note.
     */
    @Test
    public void testNoted() {
        FileDialog dialog = new FileDialog(main, SWT.SAVE | SWT.SHEET);
        display.setData(DialogWeaver.OPEN_KEY, dialog);
        assertTrue(NativeDialogs.find(display) == dialog);
    }

    /**
     * A registered dialog comes first: it opened later, in the event loop of
     * the noted one.
     */
    @Test
    public void testRegisteredFirst() throws Exception {
        MessageBox registered = new MessageBox(main);
        register(registered);
        display.setData(DialogWeaver.OPEN_KEY, new FileDialog(main, SWT.SAVE | SWT.SHEET));
        assertTrue(NativeDialogs.find(display) == registered);
    }

    /**
     * Data in the key, that is no dialog, is none.
     */
    @Test
    public void testNoDialogNoted() {
        display.setData(DialogWeaver.OPEN_KEY, "no dialog"); //$NON-NLS-1$
        assertNull(NativeDialogs.find(display));
    }

    /**
     * A dialog without title, which leaves it to Windows, has none.
     */
    @Test
    public void testTitleOf() {
        FileDialog dialog = new FileDialog(main, SWT.SAVE | SWT.SHEET);
        assertNull(NativeDialogs.titleOf(dialog));

        dialog.setText("Save As"); //$NON-NLS-1$
        assertEquals("Save As", NativeDialogs.titleOf(dialog)); //$NON-NLS-1$
    }

    /**
     * A message box is described with its title, icon, buttons and message, a
     * registered one and one with SWT.SHEET, that the changed open() noted;
     * another dialog with its title.
     */
    @Test
    public void testDescribe() throws Exception {

        MessageBox registered = new MessageBox(main, SWT.ICON_ERROR);
        registered.setText("E R R O R"); //$NON-NLS-1$
        registered.setMessage("Library ISPHERETST not found."); //$NON-NLS-1$
        register(registered);
        assertEquals("message box \"E R R O R\" (ICON_ERROR; OK): \"Library ISPHERETST not found.\"", //$NON-NLS-1$
            NativeDialogs.describe(NativeDialogs.find(display)));

        register(null);
        MessageBox sheet = new MessageBox(main, SWT.SHEET | SWT.YES | SWT.NO | SWT.ICON_WARNING);
        sheet.setText("Customize Perspective"); //$NON-NLS-1$
        display.setData(DialogWeaver.OPEN_KEY, sheet);
        assertEquals("message box \"Customize Perspective\" (ICON_WARNING; YES, NO)", NativeDialogs.describe(NativeDialogs.find(display))); //$NON-NLS-1$

        FileDialog dialog = new FileDialog(main, SWT.SAVE | SWT.SHEET);
        assertNull("no title", NativeDialogs.describe(dialog)); //$NON-NLS-1$
        dialog.setText("Save \"a\""); //$NON-NLS-1$
        assertEquals("\"Save \\\"a\\\"\"", NativeDialogs.describe(dialog)); //$NON-NLS-1$
    }

    private void register(Dialog aDialog) throws Exception {
        Method method = Display.class.getDeclaredMethod("setModalDialog", Dialog.class); //$NON-NLS-1$
        method.setAccessible(true);
        method.invoke(display, aDialog);
    }
}
