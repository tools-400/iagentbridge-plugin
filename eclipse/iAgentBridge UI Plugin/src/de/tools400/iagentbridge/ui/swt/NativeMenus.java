/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Menu;

/**
 * Finds and closes a native popup menu, that is open on the screen, e.g. the
 * menu of a tab, that the command org.eclipse.ui.window.showSystemMenu or the
 * key Alt+- opens, or the view menu, that Ctrl+F10 opens. The events of the UI
 * tools do not reach such a menu: ui_menu with 'nativeMenu' selects its items,
 * ui_key ESC with 'nativeMenu' closes it.
 * <p>
 * SWT has no public API, that lists the open menus. A filter of the display on
 * Show keeps the popup menus, that were shown; isVisible() tells, which one is
 * open on the screen: a menu, that MenuWalker only fills with Show, is not
 * visible (measured with the SWT of RDi 9.6, 9.8 and 9.9). The UI plug-in has
 * no activator, so the filter is added at the first query, e.g. of the first
 * snapshot or action, and stays: a menu, that opened before, is not found. Used
 * in the UI thread only.
 */
public final class NativeMenus {

    /** Key of the data of the display, that holds the filter */
    private static final String KEY = NativeMenus.class.getName();

    private NativeMenus() {
    }

    /**
     * Returns the native popup menu, that is open on the screen.
     *
     * @param aDisplay - the display or <code>null</code>, e.g. in a unit test
     * @return the menu or <code>null</code>, if none is open
     */
    public static Menu open(Display aDisplay) {

        if (aDisplay == null || aDisplay.isDisposed()) {
            return null;
        }

        for (Menu menu : watcher(aDisplay).shown()) {
            if (menu.isVisible()) {
                return menu;
            }
        }

        return null;
    }

    /**
     * Returns the items of the native popup menu, that is open on the screen.
     *
     * @param aDisplay - the display or <code>null</code>, e.g. in a unit test
     * @return the texts of its items, e.g. "'Close', 'Close Others' (disabled),
     *         'Size &gt;'", or <code>null</code>, if no native menu is open
     */
    public static String describe(Display aDisplay) {
        Menu menu = open(aDisplay);
        return menu == null ? null : MenuWalker.items(menu);
    }

    /**
     * Closes a native popup menu like ESC: setVisible(false) ends the menu of
     * the operating system, which sends Hide itself.
     *
     * @param aMenu - the menu, that is open on the screen
     * @return <code>true</code>, if no native menu is open afterwards
     */
    public static boolean close(Menu aMenu) {
        Display display = aMenu.getDisplay();
        aMenu.setVisible(false);
        return open(display) == null;
    }

    /**
     * Returns the filter of a display, and adds it at the first call.
     */
    private static Watcher watcher(Display aDisplay) {

        Object data = aDisplay.getData(KEY);
        if (data instanceof Watcher) {
            return (Watcher)data;
        }

        Watcher watcher = new Watcher();
        aDisplay.setData(KEY, watcher);
        aDisplay.addFilter(SWT.Show, watcher);

        return watcher;
    }

    /**
     * The filter on Show: keeps the popup menus, that were shown, as long as
     * they are not disposed and not collected.
     */
    private static final class Watcher implements Listener {

        private final Set<Menu> menus = Collections.newSetFromMap(new WeakHashMap<>());

        @Override
        public void handleEvent(Event anEvent) {
            if (anEvent.widget instanceof Menu && (anEvent.widget.getStyle() & SWT.POP_UP) != 0) {
                menus.add((Menu)anEvent.widget);
            }
        }

        /**
         * Returns the menus, that were shown and are not disposed, and forgets
         * the disposed ones.
         */
        List<Menu> shown() {

            List<Menu> shown = new ArrayList<>();
            for (Iterator<Menu> iterator = menus.iterator(); iterator.hasNext();) {
                Menu menu = iterator.next();
                if (menu.isDisposed()) {
                    iterator.remove();
                } else {
                    shown.add(menu);
                }
            }

            return shown;
        }
    }
}
