/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * State of the workbench at the top of a snapshot: active shell, focus,
 * perspective, views, editors, shells, an open native dialog, an open native
 * menu and the answers, that ui_file_dialog and ui_message_box prepared. It has
 * no SWT types, so that the text of the snapshot can be tested outside of RDi.
 */
public final class WorkbenchState {

    private String activeShell;
    private String focus;
    private String perspectiveLabel;
    private String perspectiveId;
    private String activePart;
    private final List<Part> views = new ArrayList<>();
    private final List<Part> editors = new ArrayList<>();
    private final List<WidgetNode> shells = new ArrayList<>();
    private String nativeDialog;
    private boolean nativeDialogOpen;
    private String nativeMessageBox;
    private String nativeMenu;
    private List<DialogAnswers.Answer> preparedDialogAnswers = Collections.emptyList();
    private List<MessageBoxAnswers.Answer> preparedMessageBoxAnswers = Collections.emptyList();

    /**
     * Sets the title of the shell, that the operating system shows as active,
     * or <code>null</code>, if RDi is not in the foreground.
     */
    public void setActiveShell(String aTitle) {
        activeShell = aTitle;
    }

    /**
     * Sets the control with the focus, e.g. 'text [w12]', or <code>null</code>.
     */
    public void setFocus(String aFocus) {
        focus = aFocus;
    }

    public void setPerspective(String aLabel, String anId) {
        perspectiveLabel = aLabel;
        perspectiveId = anId;
    }

    public void setActivePart(String aName) {
        activePart = aName;
    }

    public void addView(String aTitle, String anId) {
        views.add(new Part(aTitle, anId, false));
    }

    public void addEditor(String aTitle, boolean aDirty) {
        editors.add(new Part(aTitle, null, aDirty));
    }

    /**
     * Adds a visible shell, as a node with title, reference and flags.
     */
    public void addShell(WidgetNode aShell) {
        shells.add(aShell);
    }

    /**
     * Records an open native dialog of the operating system, e.g. a file
     * dialog, which the snapshot cannot read.
     *
     * @param aTitle - title of the dialog or <code>null</code>, if it is not
     *        known
     */
    public void setNativeDialog(String aTitle) {
        nativeDialogOpen = true;
        nativeDialog = aTitle;
    }

    /**
     * Records an open native message box, which the snapshot reads by the
     * object of SWT.
     *
     * @param aDescription - the description of the box, e.g. 'message box
     *        "Error" (ICON_ERROR; OK): "..."'
     */
    public void setNativeMessageBox(String aDescription) {
        nativeDialogOpen = true;
        nativeMessageBox = aDescription;
    }

    public String getActiveShell() {
        return activeShell;
    }

    public String getFocus() {
        return focus;
    }

    public String getPerspectiveLabel() {
        return perspectiveLabel;
    }

    public String getPerspectiveId() {
        return perspectiveId;
    }

    public String getActivePart() {
        return activePart;
    }

    public List<Part> getViews() {
        return Collections.unmodifiableList(views);
    }

    public List<Part> getEditors() {
        return Collections.unmodifiableList(editors);
    }

    public List<WidgetNode> getShells() {
        return Collections.unmodifiableList(shells);
    }

    public boolean isNativeDialogOpen() {
        return nativeDialogOpen;
    }

    public String getNativeDialog() {
        return nativeDialog;
    }

    /**
     * Returns the description of the open native message box.
     *
     * @return text or <code>null</code>, if the open native dialog, if any, is
     *         no message box
     */
    public String getNativeMessageBox() {
        return nativeMessageBox;
    }

    /**
     * Records the answers, that ui_file_dialog prepared for the next file and
     * directory dialogs.
     *
     * @param anAnswers - the answers in their order
     */
    public void setPreparedDialogAnswers(List<DialogAnswers.Answer> anAnswers) {
        preparedDialogAnswers = Collections.unmodifiableList(new ArrayList<>(anAnswers));
    }

    public List<DialogAnswers.Answer> getPreparedDialogAnswers() {
        return preparedDialogAnswers;
    }

    /**
     * Records the answers, that ui_message_box prepared for the next message
     * boxes.
     *
     * @param anAnswers - the answers in their order
     */
    public void setPreparedMessageBoxAnswers(List<MessageBoxAnswers.Answer> anAnswers) {
        preparedMessageBoxAnswers = Collections.unmodifiableList(new ArrayList<>(anAnswers));
    }

    public List<MessageBoxAnswers.Answer> getPreparedMessageBoxAnswers() {
        return preparedMessageBoxAnswers;
    }

    /**
     * Records an open native menu, e.g. the menu of a tab, that an action
     * opened.
     *
     * @param anItems - the texts of its items, e.g. "'Close', 'Size &gt;'", or
     *        <code>null</code>, if no native menu is open
     */
    public void setNativeMenu(String anItems) {
        nativeMenu = anItems;
    }

    /**
     * Returns the items of the open native menu.
     *
     * @return the texts of its items or <code>null</code>, if no native menu is
     *         open
     */
    public String getNativeMenu() {
        return nativeMenu;
    }

    /**
     * A view or an editor of the workbench page.
     */
    public static final class Part {

        private final String title;
        private final String id;
        private final boolean dirty;

        private Part(String aTitle, String anId, boolean aDirty) {
            title = aTitle;
            id = anId;
            dirty = aDirty;
        }

        public String getTitle() {
            return title;
        }

        /**
         * Returns the ID of a view.
         *
         * @return ID or <code>null</code> for an editor
         */
        public String getId() {
            return id;
        }

        /**
         * Returns whether an editor has unsaved changes.
         *
         * @return <code>true</code>, if the editor is dirty
         */
        public boolean isDirty() {
            return dirty;
        }
    }
}
