/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CCombo;
import org.eclipse.swt.custom.CLabel;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.DateTime;
import org.eclipse.swt.widgets.ExpandBar;
import org.eclipse.swt.widgets.ExpandItem;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Sash;
import org.eclipse.swt.widgets.Scale;
import org.eclipse.swt.widgets.Slider;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.Widget;

import com.ibm.lpex.core.LpexWindow;

import de.tools400.iagentbridge.ui.model.LocatorBuilder;
import de.tools400.iagentbridge.ui.model.Scope;
import de.tools400.iagentbridge.ui.model.ScopeEntry;

/**
 * Builds the entries of a scope for the locators, as SWTBot 3.1.0 sees it (its
 * classes Resolvable, DefaultChildrenResolver and ControlFinder, read): the
 * widgets in pre-order; a control, whose getVisible() is false, is skipped with
 * its sub tree; a CTabFolder has its items and then its top right control as
 * children, a TabFolder and an ExpandBar their items, a ToolBar its items, an
 * item its control, a composite - but a DateTime - its children. The root of
 * the scope counts as visible, so that the locators of a shell, that is not
 * open, can be checked. The tool bar of a view has the locators of the methods
 * of the view (LocatorBuilder.buildPartToolBar), the tool item of its view menu
 * <code>viewMenu()</code>. Used in the UI thread only.
 */
public final class ScopeScanner {

    private final List<ScopeEntry> entries = new ArrayList<>();
    private final List<Widget> widgets = new ArrayList<>();
    private final Map<Widget, ScopeEntry> byWidget = new IdentityHashMap<>();
    private final Scope scope;
    private final Control root;

    private ScopeScanner(Scope aScope, Control aRoot) {
        scope = aScope;
        root = aRoot;
    }

    /**
     * Scans a scope and builds the locators of its widgets.
     *
     * @param aScope - the scope
     * @param aRoot - the control, from which SWTBot searches in the scope, e.g.
     *        a shell or the tool bar of a view
     * @return the scanned scope
     */
    public static ScopeScanner scan(Scope aScope, Control aRoot) {

        ScopeScanner scanner = new ScopeScanner(aScope, aRoot);
        scanner.visit(aRoot);
        if (scanner.isPartToolBar()) {
            LocatorBuilder.buildPartToolBar(scanner.entries);
        } else {
            LocatorBuilder.build(scanner.entries);
        }

        return scanner;
    }

    public Scope getScope() {
        return scope;
    }

    /**
     * Returns the entry of a widget of the scope.
     *
     * @param aWidget - a control or an item
     * @return entry or <code>null</code>, if SWTBot does not see the widget in
     *         this scope
     */
    public ScopeEntry entryOf(Widget aWidget) {
        return byWidget.get(aWidget);
    }

    /**
     * Returns the widget, that a locator means.
     *
     * @param aLocator - the locator, e.g. <code>button("OK", 1)</code>
     * @return widget or <code>null</code>, if there is none
     * @throws IllegalArgumentException if the locator is no locator
     */
    public Widget find(String aLocator) {

        int index = isPartToolBar() ? LocatorBuilder.resolvePartToolBar(entries, aLocator) : LocatorBuilder.resolve(entries, aLocator);
        return index < 0 ? null : widgets.get(index);
    }

    private boolean isPartToolBar() {
        return scope.getKind() == Scope.Kind.VIEW_TOOLBAR;
    }

    private void visit(Widget aWidget) {

        if (aWidget == null || aWidget.isDisposed()) {
            return;
        }
        if (aWidget != root && aWidget instanceof Control && !((Control)aWidget).getVisible()) {
            return;
        }
        if (byWidget.containsKey(aWidget)) {
            return;
        }

        ScopeEntry entry = entry(aWidget, isPartToolBar());
        entries.add(entry);
        widgets.add(aWidget);
        byWidget.put(aWidget, entry);

        for (Widget child : children(aWidget)) {
            visit(child);
        }
    }

    /**
     * Returns the children of a widget like the first resolver of SWTBot, that
     * fits the class of the widget.
     */
    private static List<Widget> children(Widget aWidget) {

        List<Widget> children = new ArrayList<>();
        if (aWidget instanceof CTabFolder) {
            CTabFolder folder = (CTabFolder)aWidget;
            children.addAll(Arrays.asList(folder.getItems()));
            if (folder.getTopRight() != null) {
                children.add(folder.getTopRight());
            }
        } else if (aWidget instanceof TabFolder) {
            children.addAll(Arrays.asList(((TabFolder)aWidget).getItems()));
        } else if (aWidget instanceof ExpandBar) {
            children.addAll(Arrays.asList(((ExpandBar)aWidget).getItems()));
        } else if (aWidget instanceof ToolBar) {
            children.addAll(Arrays.asList(((ToolBar)aWidget).getItems()));
        } else if (aWidget instanceof CTabItem) {
            children.add(((CTabItem)aWidget).getControl());
        } else if (aWidget instanceof TabItem) {
            children.add(((TabItem)aWidget).getControl());
        } else if (aWidget instanceof ExpandItem) {
            children.add(((ExpandItem)aWidget).getControl());
        } else if (aWidget instanceof ToolItem) {
            children.add(((ToolItem)aWidget).getControl());
        } else if (aWidget instanceof Composite && !(aWidget instanceof DateTime)) {
            children.addAll(Arrays.asList(((Composite)aWidget).getChildren()));
        }

        return children;
    }

    /**
     * Returns the entry of a widget: its kind and family for the locators. In
     * the scope of the tool bar of a view the tool item of its view menu has
     * the family of viewMenu(); in every other scope it is a tool item like the
     * others, as SWTBot counts it there.
     */
    private static ScopeEntry entry(Widget aWidget, boolean aPartToolBar) {

        Object data = aWidget.getData(WidgetModelBuilder.SWTBOT_KEY);
        String id = data == null ? null : data.toString();

        if (aWidget instanceof Label) {
            return ScopeEntry.label(LocatorBuilder.LABEL, ((Label)aWidget).getText(), id);
        } else if (aWidget instanceof CLabel) {
            String text = ((CLabel)aWidget).getText();
            return ScopeEntry.label(LocatorBuilder.CLABEL, text == null ? "" : text, id); //$NON-NLS-1$
        } else if (aWidget instanceof Group) {
            return ScopeEntry.container(LocatorBuilder.GROUP, ((Group)aWidget).getText(), id);
        } else if (aWidget instanceof Button) {
            String family = buttonFamily(aWidget.getStyle());
            return family == null ? ScopeEntry.other(id) : ScopeEntry.target(family, ((Button)aWidget).getText(), null, id);
        } else if (aWidget instanceof Link) {
            return ScopeEntry.target(LocatorBuilder.LINK, ((Link)aWidget).getText(), null, id);
        } else if (aWidget instanceof CTabItem) {
            return ScopeEntry.target(LocatorBuilder.CTAB_ITEM, ((CTabItem)aWidget).getText(), null, id);
        } else if (aWidget instanceof TabItem) {
            return ScopeEntry.target(LocatorBuilder.TAB_ITEM, ((TabItem)aWidget).getText(), null, id);
        } else if (aWidget instanceof ToolItem) {
            ToolItem item = (ToolItem)aWidget;
            String family = aPartToolBar && ViewMenus.isViewMenuItem(item) ? LocatorBuilder.VIEW_MENU : toolItemFamily(item.getStyle());
            return family == null ? ScopeEntry.other(id) : ScopeEntry.target(family, item.getText(), item.getToolTipText(), id);
        }

        String family = fieldFamily(aWidget);
        if (family != null) {
            return ScopeEntry.target(family, null, null, id);
        }

        return aWidget instanceof Composite ? ScopeEntry.container(id) : ScopeEntry.other(id);
    }

    private static String buttonFamily(int aStyle) {
        if ((aStyle & SWT.PUSH) != 0) {
            return LocatorBuilder.BUTTON;
        } else if ((aStyle & SWT.CHECK) != 0) {
            return LocatorBuilder.CHECK_BOX;
        } else if ((aStyle & SWT.RADIO) != 0) {
            return LocatorBuilder.RADIO;
        } else if ((aStyle & SWT.TOGGLE) != 0) {
            return LocatorBuilder.TOGGLE_BUTTON;
        }
        return null;
    }

    private static String toolItemFamily(int aStyle) {
        if ((aStyle & SWT.PUSH) != 0) {
            return LocatorBuilder.TOOLBAR_BUTTON;
        } else if ((aStyle & SWT.CHECK) != 0) {
            return LocatorBuilder.TOOLBAR_TOGGLE_BUTTON;
        } else if ((aStyle & SWT.RADIO) != 0) {
            return LocatorBuilder.TOOLBAR_RADIO_BUTTON;
        } else if ((aStyle & SWT.DROP_DOWN) != 0) {
            return LocatorBuilder.TOOLBAR_DROP_DOWN_BUTTON;
        }
        return null;
    }

    /**
     * Returns the family of a field or a viewer, whose class SWTBot checks with
     * instanceof, or <code>null</code>.
     */
    private static String fieldFamily(Widget aWidget) {
        if (aWidget instanceof Text) {
            return LocatorBuilder.TEXT;
        } else if (aWidget instanceof StyledText) {
            return LocatorBuilder.STYLED_TEXT;
        } else if (aWidget instanceof Combo) {
            return LocatorBuilder.COMBO_BOX;
        } else if (aWidget instanceof CCombo) {
            return LocatorBuilder.CCOMBO_BOX;
        } else if (aWidget instanceof Spinner) {
            return LocatorBuilder.SPINNER;
        } else if (aWidget instanceof org.eclipse.swt.widgets.List) {
            return LocatorBuilder.LIST;
        } else if (aWidget instanceof Scale) {
            return LocatorBuilder.SCALE;
        } else if (aWidget instanceof Slider) {
            return LocatorBuilder.SLIDER;
        } else if (aWidget instanceof DateTime) {
            return LocatorBuilder.DATE_TIME;
        } else if (aWidget instanceof Tree) {
            return LocatorBuilder.TREE;
        } else if (aWidget instanceof Table) {
            return LocatorBuilder.TABLE;
        } else if (aWidget instanceof LpexWindow) {
            return LocatorBuilder.LPEX;
        } else if (aWidget instanceof Sash) {
            return LocatorBuilder.SASH;
        }
        return null;
    }
}
