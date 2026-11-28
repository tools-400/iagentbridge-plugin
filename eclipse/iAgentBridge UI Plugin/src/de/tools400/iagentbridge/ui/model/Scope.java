/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

/**
 * The scope of a locator: the object of SWTBot 3.1.0, on which the method of
 * the locator is called, written as SWTBot code -
 * <code>shell("Preferences").bot()</code> for a dialog,
 * <code>viewById("…").bot()</code> for the content of a view,
 * <code>viewById("…")</code> for the items of the tool bar of a view, which
 * SWTBot finds with the methods of the view,
 * <code>editorByTitle("…").bot()</code> for an editor and
 * <code>workbench()</code> for the window of the workbench outside of views and
 * editors. The last one is the only form, that SWTBot does not know.
 */
public final class Scope {

    /**
     * Kind of a scope.
     */
    public enum Kind {
        SHELL,
        VIEW,
        VIEW_TOOLBAR,
        EDITOR,
        WORKBENCH
    }

    private static final String BOT = ".bot()"; //$NON-NLS-1$
    private static final String SHELL = "shell"; //$NON-NLS-1$
    private static final String VIEW_BY_ID = "viewById"; //$NON-NLS-1$
    private static final String EDITOR_BY_TITLE = "editorByTitle"; //$NON-NLS-1$
    private static final String WORKBENCH = "workbench"; //$NON-NLS-1$

    private final Kind kind;
    private final String argument;

    private Scope(Kind aKind, String anArgument) {
        kind = aKind;
        argument = anArgument;
    }

    /**
     * Returns the scope of a dialog or of another shell, that is no window of
     * the workbench.
     *
     * @param aTitle - title of the shell
     * @return scope
     */
    public static Scope shell(String aTitle) {
        return new Scope(Kind.SHELL, aTitle);
    }

    /**
     * Returns the scope of the content of a view.
     *
     * @param anId - primary ID of the view
     * @return scope
     */
    public static Scope view(String anId) {
        return new Scope(Kind.VIEW, anId);
    }

    /**
     * Returns the scope of the items of the tool bar of a view.
     *
     * @param anId - primary ID of the view
     * @return scope
     */
    public static Scope viewToolBar(String anId) {
        return new Scope(Kind.VIEW_TOOLBAR, anId);
    }

    /**
     * Returns the scope of an editor.
     *
     * @param aPartName - name of the editor, as its tab shows it without '*'
     * @return scope
     */
    public static Scope editor(String aPartName) {
        return new Scope(Kind.EDITOR, aPartName);
    }

    /**
     * Returns the scope of the window of the workbench outside of views and
     * editors.
     *
     * @return scope
     */
    public static Scope workbench() {
        return new Scope(Kind.WORKBENCH, null);
    }

    /**
     * Reads a scope from its text.
     *
     * @param aText - text of the scope, e.g. <code>viewById("…").bot()</code>
     * @return scope
     * @throws IllegalArgumentException if the text is no scope
     */
    public static Scope parse(String aText) {

        String text = aText.trim();
        boolean bot = text.endsWith(BOT);
        if (bot) {
            text = text.substring(0, text.length() - BOT.length()).trim();
        }

        LocatorBuilder.Call call;
        try {
            call = LocatorBuilder.Call.parse(text);
        } catch (IllegalArgumentException e) {
            throw invalid(aText);
        }
        if (call.index != 0) {
            throw invalid(aText);
        }

        if (SHELL.equals(call.method) && call.text != null && bot) {
            return shell(call.text);
        } else if (VIEW_BY_ID.equals(call.method) && call.text != null) {
            return bot ? view(call.text) : viewToolBar(call.text);
        } else if (EDITOR_BY_TITLE.equals(call.method) && call.text != null && bot) {
            return editor(call.text);
        } else if (WORKBENCH.equals(call.method) && call.text == null && !bot) {
            return workbench();
        }

        throw invalid(aText);
    }

    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the title of the shell, the ID of the view or the name of the
     * editor.
     *
     * @return argument or <code>null</code> for the workbench
     */
    public String getArgument() {
        return argument;
    }

    /**
     * Returns the text of the scope, as scripts and SWTBot code write it.
     *
     * @return text, e.g. <code>shell("Preferences").bot()</code>
     */
    public String getText() {
        switch (kind) {
        case SHELL:
            return LocatorBuilder.call(SHELL, argument, 0) + BOT;
        case VIEW:
            return LocatorBuilder.call(VIEW_BY_ID, argument, 0) + BOT;
        case VIEW_TOOLBAR:
            return LocatorBuilder.call(VIEW_BY_ID, argument, 0);
        case EDITOR:
            return LocatorBuilder.call(EDITOR_BY_TITLE, argument, 0) + BOT;
        default:
            return WORKBENCH + "()"; //$NON-NLS-1$
        }
    }

    @Override
    public boolean equals(Object anObject) {
        if (!(anObject instanceof Scope)) {
            return false;
        }
        Scope other = (Scope)anObject;
        return kind == other.kind && (argument == null ? other.argument == null : argument.equals(other.argument));
    }

    @Override
    public int hashCode() {
        return kind.hashCode() * 31 + (argument == null ? 0 : argument.hashCode());
    }

    @Override
    public String toString() {
        return getText();
    }

    private static IllegalArgumentException invalid(String aText) {
        return new IllegalArgumentException("'" + aText + "' is no scope of the UI tools."); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
