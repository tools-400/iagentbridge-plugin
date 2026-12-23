/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.List;

import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Item;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.swt.widgets.Widget;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.ItemPath;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.swt.ActionRejectedException;
import de.tools400.iagentbridge.ui.swt.ActionTarget;
import de.tools400.iagentbridge.ui.swt.MenuWalker;
import de.tools400.iagentbridge.ui.swt.NativeMenus;
import de.tools400.iagentbridge.ui.swt.ShellPicker;
import de.tools400.iagentbridge.ui.swt.ViewMenus;
import de.tools400.iagentbridge.ui.swt.WidgetEvents;

/**
 * Tool 'ui_menu': selects an item of the menu bar of the active shell, of the
 * context menu of a widget, of the view menu of a view or of the native menu,
 * that is open on the screen.
 */
public class UiMenuTool extends AbstractActionTool {

    private static final String DESCRIPTION = "Selects a menu item in the test instance of RDi: without 'ref' in the menu bar of the " //$NON-NLS-1$
        + "active shell, e.g. 'Window > Preferences...', with 'ref' in the context menu of that widget; a row or a tree item is selected " //$NON-NLS-1$
        + "first, like a right click does it. With 'ref' of the tool item with the locator viewMenu() (tooltip 'View Menu') in the view " //$NON-NLS-1$
        + "menu of its view, without opening a native menu. With 'nativeMenu': true in the native menu, that an action opened and that is " //$NON-NLS-1$
        + "open on the screen, e.g. the menu of a tab after ui_command 'org.eclipse.ui.window.showSystemMenu': the snapshot shows it as " //$NON-NLS-1$
        + "'native menu open', and while it is open, the other actions are refused. The texts are compared without mnemonic and " //$NON-NLS-1$
        + "shortcut; '...' at the end does not matter. Menu texts depend on the language of the test instance; ui_command does not. If " //$NON-NLS-1$
        + "a part of the path is missing, the error names the items of that menu." //$NON-NLS-1$
        + ACTION_SUFFIX;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"path\":{\"type\":\"string\",\"description\":\"Texts of the menu items, separated by '>', e.g. 'Window > Preferences...'; " //$NON-NLS-1$
        + "'\\\\>' is a '>' in a text.\"}," //$NON-NLS-1$
        + "\"ref\":{\"type\":\"string\",\"description\":\"Reference of a widget, row or tree item, whose context menu is used, or of the " //$NON-NLS-1$
        + "tool item viewMenu() of a view, whose view menu is used. Default: the menu bar of the active shell.\"}," //$NON-NLS-1$
        + "\"nativeMenu\":{\"type\":\"boolean\",\"description\":\"true: the path selects an item of the native menu, that is open on the " //$NON-NLS-1$
        + "screen; the snapshot shows it as 'native menu open'. Not with 'ref'. Default: false.\"}," //$NON-NLS-1$
        + SNAPSHOT_PROPERTY + "},\"required\":[\"path\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.MENU;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    protected JsonObject getToolSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    protected Action prepare(JsonObject anArguments) {

        String path = ToolArguments.getString(anArguments, "path"); //$NON-NLS-1$
        List<String> parts = ItemPath.parse(path);
        String ref = UiArguments.getOptionalString(anArguments, "ref"); //$NON-NLS-1$

        if (UiArguments.getBoolean(anArguments, UiArguments.ARGUMENT_NATIVE_MENU, false)) {
            if (ref != null) {
                throw new IllegalArgumentException("Give 'ref' or 'nativeMenu', not both."); //$NON-NLS-1$
            }
            return forNativeMenu(aContext -> selectInNativeMenu(aContext, path, parts));
        }

        if (ref == null) {
            return aContext -> {

                Shell shell = ShellPicker.activeShell(getDisplay());
                if (shell == null) {
                    throw new ActionRejectedException(NO_VISIBLE_SHELL);
                }
                Menu bar = shell.getMenuBar();
                if (bar == null) {
                    throw new ActionRejectedException("The active shell \"" + shell.getText() + "\" has no menu bar. Give 'ref' for a context " //$NON-NLS-1$ //$NON-NLS-2$
                        + "menu, or use ui_command."); //$NON-NLS-1$
                }
                ActionTarget.of(shell).check(false);
                aContext.record(shell, "menu", path); //$NON-NLS-1$

                MenuWalker.select(MenuWalker.find(bar, parts));

                return "Selected the menu item '" + path + "'."; //$NON-NLS-1$ //$NON-NLS-2$
            };
        }

        return aContext -> {

            ActionTarget target = ActionTarget.resolve(ref);
            Widget widget = target.getWidget();
            if (ViewMenus.isViewMenuItem(widget)) {
                return selectInViewMenu(aContext, target, path, parts);
            }
            if (!(widget instanceof TreeItem || widget instanceof TableItem || widget == target.getControl())) {
                throw new IllegalArgumentException(noContextMenuOfItsOwn(target.describe()));
            }
            target.check(false);
            aContext.record(target);

            Item item = null;
            if (widget instanceof TreeItem) {
                item = (TreeItem)widget;
                WidgetEvents.selectTreeItem((TreeItem)item, false);
            } else if (widget instanceof TableItem) {
                item = (TableItem)widget;
                WidgetEvents.selectTableItem((TableItem)item, false);
            }

            Menu popup = MenuWalker.showContextMenu(target.getControl(), item);
            MenuItem menuItem;
            try {
                menuItem = MenuWalker.find(popup, parts);
            } catch (ActionRejectedException e) {
                WidgetEvents.notify(popup, SWT.Hide, WidgetEvents.event(popup));
                throw e;
            }
            MenuWalker.select(menuItem);

            return "Selected the item '" + path + "' of the context menu of " + target.describe() + "."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        };
    }

    /**
     * Selects an item of the view menu of the view, whose tool item is the
     * target, like a click on the tool item and then on the item, but without
     * the native menu, which a click opens: the menu is rendered and filled
     * like E4 does it before it shows the menu (ViewMenus). The action is
     * recorded on the tool item, with the locator viewMenu() in the scope of
     * the tool bar of the view. Runs in the UI thread.
     */
    private static String selectInViewMenu(ActionContext aContext, ActionTarget aTarget, String aPath, List<String> aParts)
        throws ActionRejectedException {

        aTarget.check(false);
        aContext.record(aTarget);

        // Read after the part was activated, which may change the part of the
        // tool item.
        MPart part = ViewMenus.partOf(aTarget.getWidget());
        String description = aTarget.describe();
        if (part == null) {
            throw new ActionRejectedException(ViewMenus.noViewMenu(description));
        }
        String view = ViewMenus.nameOf(part);
        Menu menu = ViewMenus.show(part, description);
        MenuItem menuItem;
        try {
            menuItem = MenuWalker.find(menu, aParts);
        } catch (ActionRejectedException e) {
            WidgetEvents.notify(menu, SWT.Hide, WidgetEvents.event(menu));
            throw e;
        }
        MenuWalker.select(menuItem);
        ViewMenus.end(menu);

        return "Selected the item '" + aPath + "' of the view menu of the view \"" + view + "\"."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Selects an item of the native menu, that an action opened and that is
     * open on the screen. The action is recorded without a locator, on the
     * shell of the menu. If the item is missing, the menu stays open and gets
     * no Hide, so that another item can be selected. Runs in the UI thread.
     */
    private static String selectInNativeMenu(ActionContext aContext, String aPath, List<String> aParts) throws ActionRejectedException {

        Menu menu = NativeMenus.open(getDisplay());
        if (menu == null) {
            throw new ActionRejectedException(NO_NATIVE_MENU);
        }
        aContext.record(menu.getShell(), JournalTarget.TYPE_NATIVE_MENU, aPath);

        MenuWalker.select(MenuWalker.find(menu, aParts), menu);

        return "Selected the item '" + aPath + "' of the native menu."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the text for a widget of 'ref', that is no control, no row, no
     * tree item and no tool item of a view menu.
     *
     * @param aDescription - the description of the widget
     * @return text
     */
    static String noContextMenuOfItsOwn(String aDescription) {
        return aDescription + " has no context menu of its own. Give the reference of its control, or for the view menu of a view that of " //$NON-NLS-1$
            + "its tool item viewMenu()."; //$NON-NLS-1$
    }
}
