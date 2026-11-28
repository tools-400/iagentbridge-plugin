/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Widget;

import de.tools400.iagentbridge.ui.model.Scope;

/**
 * Finds the scope of a widget without the workbench: the shell of the widget.
 * For texts of a snapshot, that need no locator, and for checks of the locators
 * outside of RDi. Used in the UI thread only.
 */
public final class ShellScopeFinder extends AbstractScopeFinder {

    @Override
    protected Root rootOf(Widget aWidget) {

        Control control = controlOf(aWidget);
        if (control == null) {
            return null;
        }

        Shell shell = control.getShell();
        return new Root(Scope.shell(shell.getText()), shell);
    }
}
