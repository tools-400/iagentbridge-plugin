/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.lang.reflect.Field;

import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Control;

/**
 * The area of a combo, in which Windows draws its text, without the button of
 * the list: the function GetComboBoxInfo of Windows, called by reflection
 * through the internal class OS of SWT, like WindowPainter does (check K2 of
 * phase 6: the button of a combo is wider than the combo is high). Used in the
 * UI thread only.
 */
public final class ComboArea {

    private static final String OS_CLASS = "org.eclipse.swt.internal.win32.OS"; //$NON-NLS-1$
    private static final String INFO_CLASS = "org.eclipse.swt.internal.win32.COMBOBOXINFO"; //$NON-NLS-1$

    private ComboArea() {
    }

    /**
     * Returns the area of the text of a combo.
     *
     * @param aCombo - the combo
     * @return the area in the coordinates of the combo, or <code>null</code>,
     *         if Windows does not tell it, e.g. on another platform
     */
    public static Rectangle of(Combo aCombo) {
        try {
            Class<?> infoClass = Class.forName(INFO_CLASS);
            Object info = infoClass.getConstructor().newInstance();
            infoClass.getField("cbSize").setInt(info, infoClass.getField("sizeof").getInt(null)); //$NON-NLS-1$ //$NON-NLS-2$
            long handle = ((Number)Control.class.getField("handle").get(aCombo)).longValue(); //$NON-NLS-1$
            Object done = Class.forName(OS_CLASS).getMethod("GetComboBoxInfo", long.class, infoClass).invoke(null, Long.valueOf(handle), info); //$NON-NLS-1$
            if (!Boolean.TRUE.equals(done)) {
                return null;
            }
            int left = value(infoClass, info, "itemLeft"); //$NON-NLS-1$
            int top = value(infoClass, info, "itemTop"); //$NON-NLS-1$
            return new Rectangle(left, top, value(infoClass, info, "itemRight") - left, value(infoClass, info, "itemBottom") - top); //$NON-NLS-1$ //$NON-NLS-2$
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static int value(Class<?> anInfoClass, Object anInfo, String aName) throws ReflectiveOperationException {
        Field field = anInfoClass.getField(aName);
        return field.getInt(anInfo);
    }
}
