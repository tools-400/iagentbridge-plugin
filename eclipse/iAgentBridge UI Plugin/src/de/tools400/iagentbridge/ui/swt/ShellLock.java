/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;

/**
 * Tells, whether a modal dialog blocks the shell of a control, so that a user
 * could not operate it. Events sent with notifyListeners would reach it anyway.
 * <ul>
 * <li>A native dialog of the operating system, e.g. a FileDialog, blocks all
 * shells. The internal method Control.isActive() of SWT does not see this for
 * the parent shell of the native dialog. A primary modal file or directory
 * dialog or message box, that SWT does not register and NativeDialogs finds by
 * its note, blocks all shells, too: whether Windows disables only its parent
 * shell, is not tested. The reason names a message box with its text.</li>
 * <li>Otherwise SWT decides with Control.isActive(), called by reflection: it
 * covers the styles APPLICATION_MODAL, SYSTEM_MODAL and PRIMARY_MODAL.
 * Shell.isEnabled() does not show the block.</li>
 * <li>If the method is missing, a shell is free, if it is the deepest visible
 * shell with APPLICATION_MODAL or SYSTEM_MODAL, or one of its descendants.</li>
 * </ul>
 * The dialog, that blocks, is the deepest visible modal shell, that is free
 * itself: the one, that a user could operate. With Control.isActive() of two
 * application modal dialogs side by side the one, that was opened last, is
 * free; without it the first one of the shells of the display. Used in the UI
 * thread only.
 */
public final class ShellLock {

    private static final int APPLICATION_OR_SYSTEM_MODAL = SWT.APPLICATION_MODAL | SWT.SYSTEM_MODAL;

    private ShellLock() {
    }

    /**
     * Returns why a control cannot be operated, because a dialog blocks it.
     *
     * @param aControl - the control
     * @return the reason or <code>null</code>, if no dialog blocks it
     */
    public static String reason(Control aControl) {

        Display display = aControl.getDisplay();
        Dialog nativeDialog = NativeDialogs.find(display);
        if (nativeDialog instanceof MessageBox) {
            return messageBoxIsOpen(NativeDialogs.describe(nativeDialog));
        }
        if (nativeDialog != null) {
            return nativeDialogIsOpen(NativeDialogs.titleOf(nativeDialog));
        }

        if (isFree(aControl)) {
            return null;
        }

        Shell blocking = blockingShell(aControl.getShell());
        return "The shell \"" + aControl.getShell().getText() + "\" is blocked by the modal dialog " //$NON-NLS-1$ //$NON-NLS-2$
            + (blocking == null ? "" : "\"" + blocking.getText() + "\" ") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "[" + (blocking == null ? "?" : WidgetRefs.of(blocking)) + "]. Operate or close the dialog first."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the reason, why an open native dialog blocks the test instance.
     *
     * @param aTitle - the title of the dialog or <code>null</code>, if it has
     *        none
     * @return reason
     */
    static String nativeDialogIsOpen(String aTitle) {
        return "The native dialog " + (aTitle == null ? "" : "\"" + aTitle + "\" ") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + "is open. It blocks the test instance, and the UI tools cannot operate it; it must be closed by hand. ui_file_dialog " //$NON-NLS-1$
            + "answers a file or directory dialog before the action, so that it does not open."; //$NON-NLS-1$
    }

    /**
     * Returns the reason, why an open native message box blocks the test
     * instance.
     *
     * @param aDescription - the description of the box, e.g. 'message box
     *        "Error" (ICON_ERROR; OK): "..."'
     * @return reason
     */
    static String messageBoxIsOpen(String aDescription) {
        return "The native " + aDescription + " is open. It blocks the test instance, and the UI tools cannot operate it; it must be closed " //$NON-NLS-1$ //$NON-NLS-2$
            + "by hand. ui_message_box answers a message box before the action, so that it does not open."; //$NON-NLS-1$
    }

    /**
     * Returns whether no modal shell blocks a control. A native dialog is left
     * to {@link #reason(Control)}.
     *
     * @param aControl - the control, e.g. a shell
     * @return <code>true</code>, if no modal shell blocks it
     */
    static boolean isFree(Control aControl) {

        Boolean active = isActive(aControl);
        if (active == null) {
            return isFreeByModalShells(aControl);
        }

        return active.booleanValue();
    }

    /**
     * Calls the internal method Control.isActive() of SWT.
     *
     * @return its result or <code>null</code>, if the method is missing
     */
    private static Boolean isActive(Control aControl) {
        try {
            Method method = Control.class.getDeclaredMethod("isActive"); //$NON-NLS-1$
            method.setAccessible(true);
            return (Boolean)method.invoke(aControl);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /**
     * The rule with public API: a shell is free, if it is the deepest visible
     * application or system modal shell, or one of its descendants, or if no
     * such shell is visible.
     */
    private static boolean isFreeByModalShells(Control aControl) {

        Shell modal = deepestModalShell(aControl.getDisplay());
        if (modal == null) {
            return true;
        }

        for (Composite shell = aControl.getShell(); shell != null; shell = shell.getParent()) {
            if (shell == modal) {
                return true;
            }
        }

        return false;
    }

    private static Shell deepestModalShell(Display aDisplay) {

        List<Shell> modal = new ArrayList<>();
        for (Shell shell : ShellPicker.visibleShells(aDisplay)) {
            if ((shell.getStyle() & APPLICATION_OR_SYSTEM_MODAL) != 0) {
                modal.add(shell);
            }
        }

        return ShellPicker.deepest(modal);
    }

    /**
     * Returns the dialog, that blocks a shell: the deepest visible modal shell,
     * that no modal shell blocks, first of those, that hang on the blocked
     * shell by a chain of modal shells, because a primary modal dialog blocks
     * only its parent. If no modal shell is free, e.g. because the last one is
     * disabled, the deepest other visible modal shell, that hangs on the
     * blocked shell or is application or system modal, again those, that hang
     * on it, first.
     */
    private static Shell blockingShell(Shell aBlocked) {

        List<Shell> modal = new ArrayList<>();
        List<Shell> modalOfBlocked = new ArrayList<>();
        List<Shell> free = new ArrayList<>();
        List<Shell> freeOfBlocked = new ArrayList<>();
        for (Shell shell : ShellPicker.visibleShells(aBlocked.getDisplay())) {
            if (shell == aBlocked || !ShellPicker.isModal(shell)) {
                continue;
            }
            boolean ofBlocked = hangsOn(shell, aBlocked);
            if (ofBlocked || (shell.getStyle() & APPLICATION_OR_SYSTEM_MODAL) != 0) {
                modal.add(shell);
            }
            if (ofBlocked) {
                modalOfBlocked.add(shell);
            }
            if (isFree(shell)) {
                free.add(shell);
                if (ofBlocked) {
                    freeOfBlocked.add(shell);
                }
            }
        }

        if (!freeOfBlocked.isEmpty()) {
            return ShellPicker.deepest(freeOfBlocked);
        }
        if (!free.isEmpty()) {
            return ShellPicker.deepest(free);
        }
        if (!modalOfBlocked.isEmpty()) {
            return ShellPicker.deepest(modalOfBlocked);
        }
        return ShellPicker.deepest(modal);
    }

    /**
     * Returns whether a shell hangs on another shell by a chain of modal
     * shells: its parent is the other shell, or a modal shell, that hangs on
     * it.
     */
    private static boolean hangsOn(Shell aShell, Shell aBlocked) {

        for (Composite parent = aShell.getParent(); parent instanceof Shell; parent = parent.getParent()) {
            if (parent == aBlocked) {
                return true;
            }
            if (!ShellPicker.isModal((Shell)parent)) {
                return false;
            }
        }

        return false;
    }
}
