/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import org.eclipse.e4.core.contexts.IEclipseContext;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.menu.MMenu;
import org.eclipse.e4.ui.workbench.IPresentationEngine;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.swt.widgets.Widget;

/**
 * The view menu of a view, as the StackRenderer of E4 shows it (read in RDi
 * 9.6, 9.8 and 9.9): in the top right of the part stack lies a tool bar with
 * the data "ViewMenu", whose tool item keeps the selected part of the stack
 * under the key "thePart" - only while that part has a view menu with visible
 * items. A click on it renders the menu of the part with the tag "ViewMenu"
 * with the presentation engine and shows it as a native popup menu in an event
 * loop of its own, which does not end, until the user closes the menu. The UI
 * tools render the menu in the same way, but never show it; MenuWalker lets it
 * fill itself with Show and selects its item. Used in the UI thread only.
 */
public final class ViewMenus {

    /**
     * Tag of the view menu of a part and data of the tool bar of its tool item
     * (StackRenderer.TAG_VIEW_MENU)
     */
    private static final String TAG_VIEW_MENU = "ViewMenu"; //$NON-NLS-1$

    /**
     * Key, under which the tool item keeps its part
     * (StackRenderer.THE_PART_KEY, private, read by SWTBot's WaitForViewMenu,
     * too)
     */
    private static final String THE_PART_KEY = "thePart"; //$NON-NLS-1$

    /**
     * What a click on the tool item of a view menu and the command, that shows
     * the view menu, would do: ui_menu selects the item without the native
     * menu, and SWTBot code comes of it
     */
    private static final String OPENS_NATIVE_MENU = " would open the view menu as a native menu. Select its item without it with ui_menu and "; //$NON-NLS-1$

    private ViewMenus() {
    }

    /**
     * Returns the part, whose view menu a tool item shows.
     *
     * @param aWidget - a widget or <code>null</code>
     * @return part or <code>null</code>, if the widget is no tool item of a
     *         view menu
     */
    public static MPart partOf(Widget aWidget) {

        if (!(aWidget instanceof ToolItem) || aWidget.isDisposed()) {
            return null;
        }
        ToolItem item = (ToolItem)aWidget;
        if (!TAG_VIEW_MENU.equals(item.getParent().getData())) {
            return null;
        }

        Object part = item.getData(THE_PART_KEY);
        return part instanceof MPart ? (MPart)part : null;
    }

    /**
     * Returns whether a widget is the tool item, that shows the view menu of a
     * view.
     *
     * @param aWidget - a widget or <code>null</code>
     * @return <code>true</code> for the tool item of a view menu
     */
    public static boolean isViewMenuItem(Widget aWidget) {
        return partOf(aWidget) != null;
    }

    /**
     * Returns the tool item, that shows the view menu of a part, in the shell
     * of the part, like SWTBot's WaitForViewMenu finds it.
     *
     * @param aPart - the part
     * @return tool item or <code>null</code>, if no tool item shows the view
     *         menu of the part now
     */
    public static ToolItem itemOf(MPart aPart) {

        Object widget = aPart.getWidget();
        if (!(widget instanceof Control) || ((Control)widget).isDisposed()) {
            return null;
        }

        return find(((Control)widget).getShell(), aPart);
    }

    private static ToolItem find(Composite aComposite, MPart aPart) {

        for (Control child : aComposite.getChildren()) {
            if (child instanceof ToolBar) {
                for (ToolItem item : ((ToolBar)child).getItems()) {
                    if (partOf(item) == aPart) {
                        return item;
                    }
                }
            } else if (child instanceof Composite) {
                ToolItem item = find((Composite)child, aPart);
                if (item != null) {
                    return item;
                }
            }
        }

        return null;
    }

    /**
     * Renders the view menu of a part like StackRenderer.showMenu(), but does
     * not show it, and sends it Show, so that its menu manager fills it.
     *
     * @param aPart - the part
     * @param aDescription - the description of the tool item, for messages
     * @return the view menu
     * @throws ActionRejectedException if the part has no view menu, that can be
     *         rendered
     */
    public static Menu show(MPart aPart, String aDescription) throws ActionRejectedException {

        MMenu model = viewMenu(aPart);
        Object control = aPart.getWidget();
        IEclipseContext context = aPart.getContext();
        if (model == null || !(control instanceof Control) || ((Control)control).isDisposed() || context == null) {
            throw new ActionRejectedException(noViewMenu(aDescription));
        }

        IPresentationEngine engine = context.get(IPresentationEngine.class);
        Object widget = engine == null ? null : engine.createGui(model, ((Control)control).getShell(), context);
        if (!(widget instanceof Menu) || ((Menu)widget).isDisposed()) {
            throw new ActionRejectedException(noViewMenu(aDescription));
        }

        Menu menu = (Menu)widget;
        WidgetEvents.notify(menu, SWT.Show, WidgetEvents.event(menu));

        return menu;
    }

    /**
     * Ends a view menu, whose item was selected, like StackRenderer.showMenu()
     * does it: a menu, that no menu manager keeps, is disposed.
     *
     * @param aMenu - the view menu
     */
    public static void end(Menu aMenu) {
        if (!aMenu.isDisposed() && !(aMenu.getData() instanceof MenuManager)) {
            aMenu.dispose();
        }
    }

    /**
     * Returns the name of a part for messages.
     *
     * @param aPart - the part
     * @return its label, e.g. 'Problems', or its ID
     */
    public static String nameOf(MPart aPart) {
        String label = aPart.getLocalizedLabel();
        return label == null || label.isEmpty() ? aPart.getElementId() : label;
    }

    /**
     * Returns the menu of a part with the tag of a view menu, that is to be
     * rendered, like StackRenderer.getViewMenu().
     */
    private static MMenu viewMenu(MPart aPart) {
        for (MMenu menu : aPart.getMenus()) {
            if (menu.getTags().contains(TAG_VIEW_MENU) && menu.isToBeRendered()) {
                return menu;
            }
        }
        return null;
    }

    /**
     * Returns the text for the tool item of a view menu, whose part has no view
     * menu, that can be rendered.
     *
     * @param aDescription - the description of the tool item
     * @return text
     */
    public static String noViewMenu(String aDescription) {
        return aDescription + " shows no view menu now. Take a new snapshot."; //$NON-NLS-1$
    }

    /**
     * Returns the text for a click on the tool item of a view menu, which would
     * open a native menu.
     *
     * @param aDescription - the description of the tool item
     * @return text
     */
    public static String noClick(String aDescription) {
        return aDescription + OPENS_NATIVE_MENU + "this 'ref'."; //$NON-NLS-1$
    }

    /**
     * Returns the text for the command, that shows the view menu of the active
     * view, which would open a native menu.
     *
     * @param anId - the ID of the command
     * @return text
     */
    public static String noCommand(String anId) {
        return "The command '" + anId + "'" + OPENS_NATIVE_MENU //$NON-NLS-1$ //$NON-NLS-2$
            + "the 'ref' of the tool item viewMenu() of the view, which ui_snapshot shows with 'toolItems'."; //$NON-NLS-1$
    }
}
