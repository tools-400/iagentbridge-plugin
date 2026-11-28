/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.IdentityHashMap;
import java.util.Map;

import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.ExpandItem;
import org.eclipse.swt.widgets.TabItem;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.swt.widgets.Widget;

import de.tools400.iagentbridge.ui.model.Scope;
import de.tools400.iagentbridge.ui.model.ScopeEntry;

/**
 * Finds the scope of the locator of a widget and scans each scope once. A
 * finder serves one snapshot or one action: it does not follow later changes of
 * the user interface. Used in the UI thread only.
 */
public abstract class AbstractScopeFinder {

    private final Map<Control, ScopeScanner> scanners = new IdentityHashMap<Control, ScopeScanner>();

    /**
     * Returns the scope of a widget.
     *
     * @param aWidget - a control or an item
     * @return scope or <code>null</code>, if the widget is disposed or gets no
     *         scope, like an item of the tool bar of a later view with the same
     *         scope
     */
    public Scope scopeOf(Widget aWidget) {
        Root root = rootOf(aWidget);
        return root == null ? null : root.scope;
    }

    /**
     * Returns the scanned scope of a widget.
     *
     * @param aWidget - a control or an item
     * @return scanned scope or <code>null</code>, if the widget is disposed or
     *         gets no scope, like an item of the tool bar of a later view with
     *         the same scope
     */
    public ScopeScanner scannerOf(Widget aWidget) {

        Root root = rootOf(aWidget);
        if (root == null) {
            return null;
        }

        ScopeScanner scanner = scanners.get(root.control);
        if (scanner == null) {
            scanner = ScopeScanner.scan(root.scope, root.control);
            scanners.put(root.control, scanner);
        }

        return scanner;
    }

    /**
     * Returns the entry of a widget in its scope.
     *
     * @param aWidget - a control or an item
     * @return entry or <code>null</code>, if SWTBot does not see the widget in
     *         its scope
     */
    public ScopeEntry entryOf(Widget aWidget) {
        ScopeScanner scanner = scannerOf(aWidget);
        return scanner == null ? null : scanner.entryOf(aWidget);
    }

    /**
     * Returns the scope of a widget and the control, from which SWTBot searches
     * it.
     *
     * @param aWidget - a control or an item
     * @return root or <code>null</code>, if the widget is disposed or gets no
     *         scope, like an item of the tool bar of a later view with the same
     *         scope
     */
    protected abstract Root rootOf(Widget aWidget);

    /**
     * Returns the control, that holds a widget: the control itself, or the
     * control, to which an item belongs.
     *
     * @param aWidget - a control or an item
     * @return control or <code>null</code>, if the widget is disposed
     */
    public static Control controlOf(Widget aWidget) {

        if (aWidget == null || aWidget.isDisposed()) {
            return null;
        }

        Control control;
        if (aWidget instanceof Control) {
            control = (Control)aWidget;
        } else if (aWidget instanceof CTabItem) {
            control = ((CTabItem)aWidget).getParent();
        } else if (aWidget instanceof TabItem) {
            control = ((TabItem)aWidget).getParent();
        } else if (aWidget instanceof ToolItem) {
            control = ((ToolItem)aWidget).getParent();
        } else if (aWidget instanceof TreeItem) {
            control = ((TreeItem)aWidget).getParent();
        } else if (aWidget instanceof TableItem) {
            control = ((TableItem)aWidget).getParent();
        } else if (aWidget instanceof ExpandItem) {
            control = ((ExpandItem)aWidget).getParent();
        } else {
            throw new IllegalArgumentException(aWidget.getClass().getName());
        }

        return control.isDisposed() ? null : control;
    }

    /**
     * The scope of a widget and the control, from which SWTBot searches it.
     */
    protected static final class Root {

        private final Scope scope;
        private final Control control;

        public Root(Scope aScope, Control aControl) {
            scope = aScope;
            control = aControl;
        }
    }
}
