/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.lang.reflect.Method;

import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.MessageBox;

import de.tools400.iagentbridge.ui.model.SnapshotWriter;

/**
 * Detects an open native dialog of the operating system, e.g. a FileDialog or a
 * MessageBox. Such a dialog is no SWT widget; a snapshot cannot read its
 * window, but the object of SWT tells its title, and that of a MessageBox its
 * message, its icon and its buttons.
 * <p>
 * SWT has no public API for it. The native dialogs of SWT, that are application
 * or system modal, register themselves in open() with the internal method
 * Display.setModalDialog(); this class reads them with Display.getModalDialog()
 * by reflection and finds none, if the method is missing. A primary modal
 * dialog, e.g. one with SWT.SHEET, which SWT makes primary modal, does not
 * register, and a DirectoryDialog of the SWT of RDi 9.8 and 9.9 never: for a
 * FileDialog, a DirectoryDialog and a MessageBox, that iAgentBridge changed,
 * the changed open() notes the dialog in the data {@link DialogWeaver#OPEN_KEY}
 * of the display, while it is open. Used in the UI thread only.
 */
public final class NativeDialogs {

    private NativeDialogs() {
    }

    /**
     * Returns the open native dialog: the one, that is registered in the
     * display, or else the one, that the changed open() noted.
     *
     * @param aDisplay - the display
     * @return the dialog, e.g. a FileDialog, whose getText() is its title, or
     *         <code>null</code>, if no native dialog is open
     */
    public static Dialog find(Display aDisplay) {

        Dialog registered = findRegistered(aDisplay);
        if (registered != null) {
            return registered;
        }

        Object noted = aDisplay.getData(DialogWeaver.OPEN_KEY);
        return noted instanceof Dialog ? (Dialog)noted : null;
    }

    /**
     * Describes a native dialog: a message box with its title, icon, buttons
     * and message, e.g. 'message box "Error" (ICON_ERROR; OK): "..."', another
     * dialog with its title in quotes.
     *
     * @param aDialog - the dialog
     * @return the description, or <code>null</code> for a dialog, that is no
     *         message box and has no title
     */
    public static String describe(Dialog aDialog) {

        if (aDialog instanceof MessageBox) {
            return MessageBoxes.request((MessageBox)aDialog).describe();
        }

        String title = titleOf(aDialog);
        return title == null ? null : SnapshotWriter.quote(title);
    }

    /**
     * Returns the title of a native dialog.
     *
     * @param aDialog - the dialog
     * @return its title or <code>null</code>, if it has none: many dialogs
     *         leave it to Windows, e.g. the directory dialog of the wizard
     *         Existing Projects
     */
    static String titleOf(Dialog aDialog) {
        String title = aDialog.getText();
        return title == null || title.isEmpty() ? null : title;
    }

    private static Dialog findRegistered(Display aDisplay) {
        try {
            Method method = Display.class.getDeclaredMethod("getModalDialog"); //$NON-NLS-1$
            method.setAccessible(true);
            Object dialog = method.invoke(aDisplay);
            return dialog instanceof Dialog ? (Dialog)dialog : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
