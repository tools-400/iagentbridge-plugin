/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import org.eclipse.core.commands.NotEnabledException;
import org.eclipse.core.commands.NotHandledException;
import org.eclipse.core.commands.common.CommandException;

import de.tools400.iagentbridge.ui.model.Hints;

/**
 * A listener of an action failed, and the handler of the workbench took the
 * failure, so that it did not reach the action; or a command, that the action
 * executed, failed or did not run. The cause is the failure.
 */
public class ListenerFailedException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param aFailure - the failure of the listener
     */
    public ListenerFailedException(Throwable aFailure) {
        this(Hints.after("A listener of the action failed: " + aFailure, Hints.RAN_IN_PART), aFailure); //$NON-NLS-1$
    }

    private ListenerFailedException(String aMessage, Throwable aFailure) {
        super(aMessage, aFailure);
    }

    /**
     * Returns the exception for a command, that the action executed and that
     * failed or did not run, e.g. by a menu item of the workbench, that is
     * enabled, although its command is not, and that only logs the exception.
     *
     * @param aFailure - the exception of the command
     * @return the exception
     */
    static ListenerFailedException ofCommand(CommandException aFailure) {

        if (aFailure instanceof NotEnabledException || aFailure instanceof NotHandledException) {
            return new ListenerFailedException(Hints.after("The command of the action did not run: " + aFailure, Hints.SELECT_OR_ACTIVATE), aFailure); //$NON-NLS-1$
        }

        return new ListenerFailedException(Hints.after("The command of the action failed: " + aFailure, Hints.RAN_IN_PART), aFailure); //$NON-NLS-1$
    }
}
