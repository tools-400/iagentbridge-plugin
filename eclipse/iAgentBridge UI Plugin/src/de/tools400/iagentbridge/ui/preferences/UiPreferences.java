/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.preferences;

import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.ui.preferences.ScopedPreferenceStore;

import de.tools400.iagentbridge.ui.model.MarkStyle;
import de.tools400.iagentbridge.ui.model.TabGap;

/**
 * The preferences of the UI tools.
 */
public final class UiPreferences {

    /** ID of the plug-in, the qualifier of its preferences */
    public static final String PLUGIN_ID = "de.tools400.iagentbridge.ui.plugin"; //$NON-NLS-1$

    /** Preference: where the dialogs of the test instance lie */
    public static final String DIALOGS = "dialogs"; //$NON-NLS-1$

    /** Dialogs, that an action opens, are put behind all other windows */
    public static final String DIALOGS_BACKGROUND = "background"; //$NON-NLS-1$

    /** Dialogs, that an action opens, stay on top of the other windows */
    public static final String DIALOGS_FOREGROUND = "foreground"; //$NON-NLS-1$

    /** Preference: the color of the marks of an image, R,G,B */
    public static final String MARK_COLOR = "markColor"; //$NON-NLS-1$

    /** Preference: the line width of the marks of an image */
    public static final String MARK_LINE_WIDTH = "markLineWidth"; //$NON-NLS-1$

    /** Preference: the radius of the corners of the marks of an image */
    public static final String MARK_RADIUS = "markRadius"; //$NON-NLS-1$

    /** Preference: the free pixels between the area and the line of a mark */
    public static final String MARK_PADDING = "markPadding"; //$NON-NLS-1$

    /**
     * Preference: whether the active title bar of an image has the color of
     * {@link #TITLE_BAR_COLOR}; on by default, so that the images of all
     * computers get the same title bar (developer 02.12.2026)
     */
    public static final String TITLE_BAR_OWN_COLOR = "titleBarOwnColor"; //$NON-NLS-1$

    /** Preference: the color of the active title bar of an image, R,G,B */
    public static final String TITLE_BAR_COLOR = "titleBarColor"; //$NON-NLS-1$

    /**
     * The color of the title bar, when the own color is switched on: a light
     * blue gray, the one of the images of the help (developer 02.12.2026)
     */
    public static final int DEFAULT_TITLE_BAR_COLOR = 0xEEF4F9;

    /**
     * Preference: the space after the last tab of a folder in an image for the
     * documentation, in pixels, that ui_screenshot checks (plan of the size of
     * dialogs for images)
     */
    public static final String TAB_GAP = "tabGap"; //$NON-NLS-1$

    private static ScopedPreferenceStore store;

    private UiPreferences() {
    }

    /**
     * Returns the store of the preferences of the UI tools, with their
     * defaults. There is one store only, because every store registers a
     * listener at the preferences, that stays.
     *
     * @return the store
     */
    public static synchronized IPreferenceStore getStore() {
        if (store == null) {
            store = new ScopedPreferenceStore(InstanceScope.INSTANCE, PLUGIN_ID);
            store.setDefault(DIALOGS, DIALOGS_BACKGROUND);
            store.setDefault(MARK_COLOR, MarkStyle.rgbText(MarkStyle.DEFAULT.getColor().intValue()));
            store.setDefault(MARK_LINE_WIDTH, MarkStyle.DEFAULT.getLineWidth().intValue());
            store.setDefault(MARK_RADIUS, MarkStyle.DEFAULT.getRadius().intValue());
            store.setDefault(MARK_PADDING, MarkStyle.DEFAULT.getPadding().intValue());
            store.setDefault(TITLE_BAR_OWN_COLOR, true);
            store.setDefault(TITLE_BAR_COLOR, MarkStyle.rgbText(DEFAULT_TITLE_BAR_COLOR));
            store.setDefault(TAB_GAP, TabGap.DEFAULT);
        }
        return store;
    }

    /**
     * Returns whether the dialogs, that an action opens, are put behind all
     * other windows.
     *
     * @return <code>true</code>, unless the preference says 'foreground'
     */
    public static boolean isKeepDialogsBehind() {
        return !DIALOGS_FOREGROUND.equals(getStore().getString(DIALOGS));
    }

    /**
     * Returns the style of the marks of an image, that names no values of its
     * own: color, line width, radius and padding.
     *
     * @return the style, with the default for a value, that is wrong
     */
    public static MarkStyle getMarkStyle() {
        IPreferenceStore preferences = getStore();
        return MarkStyle.fromPreferences(preferences.getString(MARK_COLOR), preferences.getInt(MARK_LINE_WIDTH), preferences.getInt(MARK_RADIUS),
            preferences.getInt(MARK_PADDING));
    }

    /**
     * Returns the color of the active title bar of an image, that names no
     * color of its own.
     *
     * @return color as RGB, the default for a stored value, that is no color,
     *         or <code>null</code> for none
     */
    public static Integer getTitleBarColor() {
        IPreferenceStore preferences = getStore();
        if (!preferences.getBoolean(TITLE_BAR_OWN_COLOR)) {
            return null;
        }
        Integer color = MarkStyle.parseRgbText(preferences.getString(TITLE_BAR_COLOR));
        return color == null ? Integer.valueOf(DEFAULT_TITLE_BAR_COLOR) : color;
    }

    /**
     * Returns the space after the last tab of a folder, that ui_screenshot
     * checks in an image for the documentation, that names none.
     *
     * @return pixels, the default for a stored value out of the range
     */
    public static int getTabGap() {
        int tabGap = getStore().getInt(TAB_GAP);
        return TabGap.isValid(tabGap) ? tabGap : TabGap.DEFAULT;
    }
}
