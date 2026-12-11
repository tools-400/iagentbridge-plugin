/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.swt.widgets.Widget;

import de.tools400.iagentbridge.ui.model.ImageComparison;
import de.tools400.iagentbridge.ui.model.Mnemonics;
import de.tools400.iagentbridge.ui.model.PixelRect;
import de.tools400.iagentbridge.ui.model.SnapshotWriter;

/**
 * The areas of the visible widgets of an image in its pixels, for the check of
 * ui_replay ('screenshots': 'check'): the frame of a shell - its title bar,
 * menu bar and border -, the controls, the visible rows of trees and tables and
 * the tabs of folders, each cut by the client areas of its parents, like the
 * marks of an image ({@link MarkTarget}). A parent comes before its children, a
 * widget in front after the ones behind it. Runs in the UI thread.
 */
public final class ImageWidgets {

    /** The most areas, e.g. of the rows of a large tree */
    static final int MAX_AREAS = 2000;

    /** The most characters of the text of a widget in its name */
    private static final int MAX_TEXT = 40;

    private final Display display;
    private final Point origin;
    private final List<ImageComparison.Area> areas = new ArrayList<>();

    private ImageWidgets(Display aDisplay, Point anOrigin) {
        display = aDisplay;
        origin = anOrigin;
    }

    /**
     * Returns the areas of the widgets of an image.
     *
     * @param aControl - the shell or the control of the image
     * @param anOrigin - the left upper corner of the image on the screen
     * @return the areas in the pixels of the image, a parent before its
     *         children, a widget in front after the ones behind it
     */
    public static List<ImageComparison.Area> of(Control aControl, Point anOrigin) {
        ImageWidgets widgets = new ImageWidgets(aControl.getDisplay(), anOrigin);
        widgets.addControl(aControl, null);
        return widgets.areas;
    }

    /**
     * Adds a visible control, its rows or tabs and its children.
     *
     * @param aControl - the control
     * @param aClip - the part of the screen, that its parents show, or
     *        <code>null</code> for the control of the image
     */
    private void addControl(Control aControl, Rectangle aClip) {

        if (areas.size() >= MAX_AREAS || !aControl.getVisible()) {
            return;
        }

        Rectangle bounds = aControl instanceof Shell ? aControl.getBounds() : display.map(aControl.getParent(), null, aControl.getBounds());
        Rectangle visible = aClip == null ? bounds : bounds.intersection(aClip);
        if (visible.isEmpty()) {
            return;
        }
        String type = WidgetModelBuilder.typeName(aControl);
        String text = WidgetModelBuilder.text(aControl);
        if (aControl instanceof Shell) {
            // The title bar, the menu bar and the border lie outside of its
            // client area: they are its frame.
            add(visible, aControl, "frame of " + type, text); //$NON-NLS-1$
            visible = display.map(aControl, null, ((Shell)aControl).getClientArea()).intersection(visible);
            if (visible.isEmpty()) {
                return;
            }
        }
        add(visible, aControl, type, text);

        if (aControl instanceof Tree) {
            Tree tree = (Tree)aControl;
            addTreeItems(tree, tree.getItems(), rows(tree, tree.getHeaderVisible() ? tree.getHeaderHeight() : 0, visible));
        } else if (aControl instanceof Table) {
            addTableRows((Table)aControl, visible);
        } else if (aControl instanceof TabFolder) {
            for (TabItem item : ((TabFolder)aControl).getItems()) {
                addItem(display.map(aControl, null, item.getBounds()).intersection(visible), item, "tab", Mnemonics.remove(item.getText())); //$NON-NLS-1$
            }
        } else if (aControl instanceof CTabFolder) {
            for (CTabItem item : ((CTabFolder)aControl).getItems()) {
                addItem(display.map(aControl, null, item.getBounds()).intersection(visible), item, "tab", Mnemonics.remove(item.getText())); //$NON-NLS-1$
            }
        }

        if (aControl instanceof Composite) {
            Rectangle client = display.map(aControl, null, ((Composite)aControl).getClientArea()).intersection(visible);
            Control[] children = ((Composite)aControl).getChildren();
            // The first child lies in front of the others.
            for (int i = children.length - 1; i >= 0; i--) {
                addControl(children[i], client);
            }
        }
    }

    /**
     * Adds the rows of the expanded items of a tree, that lie in the visible
     * part of its rows, in their order on the screen.
     *
     * @return <code>false</code>, if a row lies below that part: the rows after
     *         it, too
     */
    private boolean addTreeItems(Tree aTree, TreeItem[] anItems, Rectangle aRows) {

        for (TreeItem item : anItems) {
            if (areas.size() >= MAX_AREAS) {
                return false;
            }
            Rectangle row = display.map(aTree, null, fullRow(aTree, item.getBounds()));
            if (row.y >= aRows.y + aRows.height) {
                return false;
            }
            addItem(row.intersection(aRows), item, "item", item.getText()); //$NON-NLS-1$
            if (item.getExpanded() && !addTreeItems(aTree, item.getItems(), aRows)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Adds the rows of a table from the top one, that lie in the visible part
     * of its rows.
     */
    private void addTableRows(Table aTable, Rectangle aVisible) {

        Rectangle rows = rows(aTable, aTable.getHeaderVisible() ? aTable.getHeaderHeight() : 0, aVisible);
        for (int i = Math.max(0, aTable.getTopIndex()); i < aTable.getItemCount() && areas.size() < MAX_AREAS; i++) {
            TableItem item = aTable.getItem(i);
            Rectangle row = display.map(aTable, null, fullRow(aTable, item.getBounds(0)));
            if (row.y >= rows.y + rows.height) {
                return;
            }
            addItem(row.intersection(rows), item, "row", item.getText()); //$NON-NLS-1$
        }
    }

    /**
     * Returns the part of the screen, in which a tree or a table shows its
     * rows: its client area without the header, as far as it is visible.
     */
    private Rectangle rows(Composite aComposite, int aHeaderHeight, Rectangle aVisible) {
        Rectangle client = aComposite.getClientArea();
        Rectangle rows = new Rectangle(client.x, client.y + aHeaderHeight, client.width, Math.max(0, client.height - aHeaderHeight));
        return display.map(aComposite, null, rows).intersection(aVisible);
    }

    /**
     * Returns a row over the whole width of the client area of its tree or
     * table, as its selection is drawn.
     */
    private static Rectangle fullRow(Composite aComposite, Rectangle anItem) {
        Rectangle client = aComposite.getClientArea();
        return new Rectangle(client.x, anItem.y, client.width, anItem.height);
    }

    private void addItem(Rectangle aVisible, Widget anItem, String aType, String aText) {
        if (!aVisible.isEmpty() && areas.size() < MAX_AREAS) {
            add(aVisible, anItem, aType, aText);
        }
    }

    private void add(Rectangle aVisible, Widget aWidget, String aType, String aText) {

        String text = aText == null || aText.isEmpty() ? "" : " " + SnapshotWriter.quote(aText.length() > MAX_TEXT ? aText.substring(0, MAX_TEXT) + "..." : aText); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        PixelRect rect = new PixelRect(aVisible.x - origin.x, aVisible.y - origin.y, aVisible.width, aVisible.height);

        areas.add(new ImageComparison.Area(rect, aType + text + " [" + WidgetRefs.of(aWidget) + "]")); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
