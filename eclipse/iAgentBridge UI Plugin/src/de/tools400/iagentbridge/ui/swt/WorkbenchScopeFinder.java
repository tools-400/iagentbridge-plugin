/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.jface.action.IToolBarManager;
import org.eclipse.jface.action.ToolBarManager;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.swt.widgets.Widget;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IEditorReference;
import org.eclipse.ui.IViewPart;
import org.eclipse.ui.IViewReference;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchPart;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;

import de.tools400.iagentbridge.ui.model.LocatorBuilder;
import de.tools400.iagentbridge.ui.model.Scope;

/**
 * Finds the scope of a widget like SWTBot 3.1.0: a dialog is
 * <code>shell("…").bot()</code>; in a window of the workbench the content of a
 * view <code>viewById("…").bot()</code>, the items of the tool bar of a view
 * and the tool item of its view menu <code>viewById("…")</code>, an editor
 * <code>editorByTitle("…").bot()</code> and the rest <code>workbench()</code>.
 * <p>
 * The root of a view or an editor, from which SWTBot searches
 * (<code>getPane().getControl()</code>), is the composite, whose data
 * "modelElement" is the MPart of the part; for every control of a window the
 * nearest such composite is the root of the part, in which it lies. The tool
 * bar of a view lies outside of that root; SWTBot reaches it through the
 * ToolBarManager of the view, and the tool item of its view menu, which lies in
 * a tool bar of the part stack (ViewMenus), through its MPart. The ID of a view
 * and the name of an editor come from its reference, as SWTBot compares them
 * (tried in a test instance of RDi 9.6). Used in the UI thread only.
 * <p>
 * SWTBot's <code>viewById</code> and <code>editorByTitle</code> take the first
 * reference of the pages with that ID or name. So only the first part of a
 * scope has it, e.g. of two editors of files with the same name: the widgets of
 * a later part have the scope <code>workbench()</code>, whose index separates
 * them, and the items of the tool bar of a later view have no scope and no
 * locator. A reference, whose part is not created yet, keeps its scope all the
 * same, as SWTBot finds it.
 */
public final class WorkbenchScopeFinder extends AbstractScopeFinder {

    /**
     * Key, under which the workbench keeps the model element of a widget
     * (AbstractPartRenderer.OWNING_ME of E4)
     */
    public static final String MODEL_ELEMENT = "modelElement"; //$NON-NLS-1$

    private final Set<Shell> windows = Collections.newSetFromMap(new IdentityHashMap<Shell, Boolean>());
    private final ScopeOwners<MPart> parts = new ScopeOwners<>();
    private final ScopeOwners<ToolBar> toolBars = new ScopeOwners<>();

    /**
     * Creates the finder with the windows, views and editors of the workbench
     * as they are now.
     */
    public WorkbenchScopeFinder() {

        if (!PlatformUI.isWorkbenchRunning()) {
            return;
        }

        for (IWorkbenchWindow window : PlatformUI.getWorkbench().getWorkbenchWindows()) {
            windows.add(window.getShell());
            for (IWorkbenchPage page : window.getPages()) {
                for (IViewReference reference : page.getViewReferences()) {
                    IViewPart view = reference.getView(false);
                    parts.add(view == null ? null : modelOf(view), Scope.view(reference.getId()));
                    toolBars.add(view == null ? null : toolBarOf(view), Scope.viewToolBar(reference.getId()));
                }
                for (IEditorReference reference : page.getEditorReferences()) {
                    IEditorPart editor = reference.getEditor(false);
                    parts.add(editor == null ? null : modelOf(editor), Scope.editor(reference.getPartName()));
                }
            }
        }
    }

    private static MPart modelOf(IWorkbenchPart aPart) {
        return aPart.getSite().getService(MPart.class);
    }

    /**
     * Returns the tool bar of a view, or <code>null</code>, if it has none.
     */
    private static ToolBar toolBarOf(IViewPart aView) {
        IToolBarManager manager = aView.getViewSite().getActionBars().getToolBarManager();
        if (manager instanceof ToolBarManager) {
            ToolBar toolBar = ((ToolBarManager)manager).getControl();
            if (toolBar != null && !toolBar.isDisposed()) {
                return toolBar;
            }
        }
        return null;
    }

    /**
     * Returns whether a shell is a window of the workbench.
     *
     * @param aShell - the shell
     * @return <code>true</code> for a window of the workbench
     */
    public boolean isWindow(Shell aShell) {
        return windows.contains(aShell);
    }

    /**
     * Returns the control, from which SWTBot searches in a scope, as the
     * workbench is now: the shell of a dialog, the root of a view or an editor,
     * the tool bar of a view, or the shell of the active window of the
     * workbench.
     *
     * @param aScope - the scope
     * @return control or <code>null</code>, if the scope is not open
     */
    public Control findRoot(Scope aScope) {

        switch (aScope.getKind()) {
        case SHELL:
            for (Shell shell : ShellPicker.visibleShells(Display.getCurrent())) {
                if (!windows.contains(shell) && aScope.getArgument().equals(shell.getText())) {
                    return shell;
                }
            }
            return null;
        case WORKBENCH:
            IWorkbenchWindow active = PlatformUI.isWorkbenchRunning() ? PlatformUI.getWorkbench().getActiveWorkbenchWindow() : null;
            if (active != null) {
                return active.getShell();
            }
            return windows.isEmpty() ? null : windows.iterator().next();
        case VIEW_TOOLBAR:
            return toolBars.ownerOf(aScope);
        default:
            MPart part = parts.ownerOf(aScope);
            Object widget = part == null ? null : part.getWidget();
            return widget instanceof Control && !((Control)widget).isDisposed() ? (Control)widget : null;
        }
    }

    /**
     * Returns the control, from which a locator is resolved in a scope: for
     * <code>viewMenu()</code> in the scope of the tool bar of a view the tool
     * bar, whose tool item shows the view menu of the view now, else the root
     * of the scope.
     *
     * @param aScope - the scope
     * @param aLocator - the locator
     * @return control or <code>null</code>, if the scope is not open or no tool
     *         item shows the view menu of the view
     */
    public Control findRoot(Scope aScope, String aLocator) {

        if (aScope.getKind() != Scope.Kind.VIEW_TOOLBAR || !LocatorBuilder.isViewMenu(aLocator)) {
            return findRoot(aScope);
        }

        MPart part = parts.ownerOf(Scope.view(aScope.getArgument()));
        ToolItem item = part == null ? null : ViewMenus.itemOf(part);
        return item == null ? null : item.getParent();
    }

    /**
     * Returns the scope of a widget and the control, from which SWTBot searches
     * it. An item of the tool bar of a view, that comes after the first view
     * with the same ID, gets no scope and so no locator. The tool item of the
     * view menu of a view has the scope of the tool bar of the view, like the
     * method viewMenu() of SWTBot's view, with its own tool bar as the control,
     * also in the shell of a detached view; that of a later view or of an
     * editor has no scope.
     *
     * @param aWidget - a control or an item
     * @return root or <code>null</code>, if the widget is disposed or an item
     *         of the tool bar or the view menu of such a later view
     */
    @Override
    protected Root rootOf(Widget aWidget) {

        Control control = controlOf(aWidget);
        if (control == null) {
            return null;
        }

        // Before the shell: SWTBot finds the view menu of a detached view, too.
        MPart viewMenuPart = ViewMenus.partOf(aWidget);
        if (viewMenuPart != null) {
            Scope view = parts.scopeOf(viewMenuPart);
            return view == null || view.getKind() != Scope.Kind.VIEW ? null : new Root(Scope.viewToolBar(view.getArgument()), control);
        }

        Shell shell = control.getShell();
        if (!windows.contains(shell)) {
            return new Root(Scope.shell(shell.getText()), shell);
        }

        if (aWidget instanceof ToolItem) {
            if (toolBars.isLater(control)) {
                return null;
            }
            Scope toolBar = toolBars.scopeOf(control);
            if (toolBar != null) {
                return new Root(toolBar, control);
            }
        }

        for (Control parent = control; parent != null && parent != shell; parent = parent.getParent()) {
            Object model = parent.getData(MODEL_ELEMENT);
            if (model instanceof MPart) {
                if (parts.isLater(model)) {
                    return new Root(Scope.workbench(), shell);
                }
                Scope part = parts.scopeOf(model);
                if (part != null) {
                    return new Root(part, parent);
                }
            }
        }

        return new Root(Scope.workbench(), shell);
    }

    /**
     * The parts or the tool bars of the views with their scopes, in the order
     * of the references of the pages. Only the first reference of a scope gives
     * it to its object, as SWTBot takes the first match; a later object of the
     * same scope has none. A reference without object, e.g. a part, that is not
     * created yet, keeps its scope all the same.
     *
     * @param <T> - the type of the objects, MPart or ToolBar
     */
    static final class ScopeOwners<T> {

        private final Map<T, Scope> owners = new LinkedHashMap<>();
        private final Set<T> later = new HashSet<>();
        private final Set<Scope> taken = new HashSet<>();

        /**
         * Adds the object of the next reference with its scope.
         *
         * @param anObject - the part or the tool bar of the reference, or
         *        <code>null</code>, if it has none
         * @param aScope - the scope of the reference
         */
        void add(T anObject, Scope aScope) {
            boolean first = taken.add(aScope);
            if (anObject == null || owners.containsKey(anObject) || later.contains(anObject)) {
                return;
            }
            if (first) {
                owners.put(anObject, aScope);
            } else {
                later.add(anObject);
            }
        }

        /**
         * Returns the scope of an object.
         *
         * @param anObject - a part or a tool bar
         * @return scope or <code>null</code>, if the object is unknown or comes
         *         after the first object of its scope
         */
        Scope scopeOf(Object anObject) {
            return owners.get(anObject);
        }

        /**
         * Returns the object, that has a scope.
         *
         * @param aScope - the scope
         * @return part, tool bar or <code>null</code>
         */
        T ownerOf(Scope aScope) {
            for (Map.Entry<T, Scope> owner : owners.entrySet()) {
                if (owner.getValue().equals(aScope)) {
                    return owner.getKey();
                }
            }
            return null;
        }

        /**
         * Returns whether an object comes after the first object of its scope.
         *
         * @param anObject - a part or a tool bar
         * @return <code>true</code> for a later object of a scope
         */
        boolean isLater(Object anObject) {
            return later.contains(anObject);
        }
    }
}
