/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import org.eclipse.swt.widgets.Display;

/**
 * A class with a method String open(), that {@link DialogWeaverTest} changes
 * like FileDialog and DirectoryDialog: its open() becomes open$native() and
 * remembers, what the display holds under {@link DialogWeaver#OPEN_KEY}, while
 * it runs - without the window of a real dialog. The constant is copied into
 * the class, so the changed class, which a class loader, that sees only SWT,
 * defines, needs no class of iAgentBridge.
 */
public class WovenOpenProbe {

    /** What the display held under OPEN_KEY, when open() ran */
    public static Object noted;

    /** Whether open() throws an IllegalStateException */
    public static boolean failing;

    /**
     * Remembers the note and returns "native", or throws.
     *
     * @return "native"
     */
    public String open() {
        noted = Display.getCurrent().getData(DialogWeaver.OPEN_KEY);
        if (failing) {
            throw new IllegalStateException("open$native() failed"); //$NON-NLS-1$
        }
        return "native"; //$NON-NLS-1$
    }
}
