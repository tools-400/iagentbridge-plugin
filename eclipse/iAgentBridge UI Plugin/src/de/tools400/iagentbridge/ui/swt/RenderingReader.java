/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import org.eclipse.core.runtime.Platform;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.widgets.Display;

import de.tools400.iagentbridge.ui.model.Rendering;

/**
 * Reads, how the test instance renders its user interface: the version of SWT,
 * Windows, the DPI of the display, the system property swt.autoScale, the theme
 * and the dialog font. Used in the UI thread only.
 */
public final class RenderingReader {

    private static final String PROPERTY_AUTO_SCALE = "swt.autoScale"; //$NON-NLS-1$
    private static final String THEME_NODE = "org.eclipse.e4.ui.css.swt.theme"; //$NON-NLS-1$
    private static final String THEME_KEY = "themeid"; //$NON-NLS-1$
    private static final String DEFAULT = "default"; //$NON-NLS-1$

    private RenderingReader() {
    }

    /**
     * Reads the rendering.
     *
     * @param aDisplay - the display of the test instance
     * @return rendering
     */
    public static Rendering read(Display aDisplay) {

        String os = System.getProperty("os.name") + " " + System.getProperty("os.version"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        String theme = Platform.getPreferencesService().getString(THEME_NODE, THEME_KEY, DEFAULT, null);
        FontData font = JFaceResources.getDialogFont().getFontData()[0];
        String style = ((font.getStyle() & SWT.BOLD) != 0 ? " bold" : "") + ((font.getStyle() & SWT.ITALIC) != 0 ? " italic" : ""); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        return Rendering.of(SWT.getVersion(), os, aDisplay.getDPI().x, System.getProperty(PROPERTY_AUTO_SCALE, DEFAULT), theme,
            font.getName() + " " + font.getHeight() + style); //$NON-NLS-1$
    }
}
