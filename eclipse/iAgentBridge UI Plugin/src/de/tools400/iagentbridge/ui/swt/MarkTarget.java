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

import org.eclipse.swt.custom.CCombo;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Scrollable;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.swt.widgets.Widget;

import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.PixelRect;
import de.tools400.iagentbridge.ui.model.SnapshotWriter;

/**
 * The widget of a mark of ui_screenshot and the area, that its frame encloses:
 * the visible text or the whole control, with free pixels around it. Used in
 * the UI thread only.
 */
public final class MarkTarget {

    private final String ref;
    private final ActionTarget target;
    private final MarkArea.Area area;
    private final Integer padding;

    private MarkTarget(String aRef, ActionTarget aTarget, MarkArea.Area anArea, Integer aPadding) {
        ref = aRef;
        target = aTarget;
        area = anArea;
        padding = aPadding;
    }

    /**
     * Finds the widget of a mark: a visible control or item in the shell of the
     * image.
     *
     * @param aRef - the reference of the widget
     * @param anArea - the area, that the frame encloses, or <code>null</code>
     *        for the default of the widget
     * @param aPadding - the free pixels around the area, or <code>null</code>
     *        for the default
     * @param aShell - the shell of the image
     * @return the mark
     * @throws IllegalArgumentException if the widget is no control or item, is
     *         not visible or lies in another shell
     */
    public static MarkTarget of(String aRef, MarkArea.Area anArea, Integer aPadding, Shell aShell) {

        Widget widget = WidgetRefs.get(aRef);
        if (!(widget instanceof Control || widget instanceof TreeItem || widget instanceof TableItem)) {
            throw new IllegalArgumentException("The mark " + aRef + " is no control, tree item or row."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        ActionTarget target = ActionTarget.of(widget);
        if (!target.getControl().isVisible()) {
            throw new IllegalArgumentException("The mark " + aRef + " is not visible."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (target.getShell() != aShell) {
            throw new IllegalArgumentException("The mark " + aRef + " is not in the image: it lies in the shell " //$NON-NLS-1$ //$NON-NLS-2$
                + SnapshotWriter.quote(target.getShell().getText()) + "."); //$NON-NLS-1$
        }

        return new MarkTarget(aRef, target, anArea, aPadding);
    }

    /**
     * Returns the widget of the mark.
     *
     * @return target
     */
    public ActionTarget getTarget() {
        return target;
    }

    /**
     * Returns the area, that the frame encloses.
     *
     * @return area or <code>null</code> for the default of the widget
     */
    public MarkArea.Area getArea() {
        return area;
    }

    /**
     * Returns the free pixels between the area and the line of the frame.
     *
     * @return pixels or <code>null</code> for the default
     */
    public Integer getPadding() {
        return padding;
    }

    /**
     * Checks, that the parents of the widget show all of it (review 1.1 of
     * phase 6): else the frame would mark the widget, that lies at its place,
     * e.g. a tree item, that is scrolled out of its tree.
     *
     * @throws IllegalArgumentException if the widget or a part of it is hidden
     *         by a parent
     */
    public void checkVisible() {

        Display display = target.getWidget().getDisplay();
        String error = MarkArea.visibility(ref, pixelRect(onScreen(display, false)), parentAreas(display));
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
    }

    /**
     * Returns the frame of the mark in the image: around the visible text or
     * the whole control, with the free pixels of the mark around it.
     *
     * @param anRgb - the pixels of the image
     * @param aWidth - width of the image
     * @param aHeight - height of the image
     * @param anInside - the part of the image, in which the frame lies: the
     *        whole image, or the one inside the border of a window
     * @param anOrigin - the left upper corner of the image on the screen
     * @param aHints - gets a hint, if a field without text is framed as a whole
     * @return frame
     * @throws IllegalArgumentException if the frame lies outside of the image
     */
    public PixelRect frame(int[] anRgb, int aWidth, int aHeight, PixelRect anInside, Point anOrigin, List<String> aHints) {

        Display display = target.getWidget().getDisplay();
        MarkArea.Area kind = area == null ? MarkArea.defaultArea(target.getType()) : area;
        Rectangle whole = toImage(onScreen(display, false), anOrigin);
        PixelRect marked = pixelRect(whole);
        if (kind == MarkArea.Area.TEXT) {
            Rectangle inner = toImage(onScreen(display, true), anOrigin).intersection(new Rectangle(0, 0, aWidth, aHeight));
            PixelRect text = inner.isEmpty() ? null : MarkArea.textBounds(anRgb, aWidth, pixelRect(inner));
            if (text == null) {
                aHints.add("The mark " + ref + " shows no text: its whole control is framed."); //$NON-NLS-1$ //$NON-NLS-2$
            } else {
                marked = text;
            }
        }

        int free = padding == null ? MarkArea.DEFAULT_PADDING : padding.intValue();
        PixelRect frame = MarkArea.frame(marked, free, MarkPainter.LINE_WIDTH, anInside);
        if (frame == null) {
            throw new IllegalArgumentException("The mark " + ref + " lies outside of the image."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return frame;
    }

    /**
     * Returns the client areas of the parents of the widget on the screen, from
     * the tree or table of an item or the parent of a control up to the shell.
     */
    private List<PixelRect> parentAreas(Display aDisplay) {

        List<PixelRect> areas = new ArrayList<PixelRect>();
        Widget widget = target.getWidget();
        Composite parent;
        if (widget instanceof Shell) {
            parent = null;
        } else if (widget instanceof Control) {
            parent = ((Control)widget).getParent();
        } else {
            // The tree or the table of an item.
            parent = (Composite)target.getControl();
        }
        while (parent != null) {
            // The header comes off in the coordinates of the table or the tree,
            // then the area is mapped like the widget: with the same rounding,
            // when SWT scales by 125 or 175 % (review 3.1 of phase 6).
            PixelRect below = MarkArea.belowHeader(pixelRect(parent.getClientArea()), headerHeight(parent));
            Rectangle area = new Rectangle(below.getX(), below.getY(), below.getWidth(), below.getHeight());
            areas.add(pixelRect(aDisplay.map(parent, null, area)));
            parent = parent instanceof Shell ? null : parent.getParent();
        }
        return areas;
    }

    /**
     * Returns the height of the visible header of a table or a tree, which lies
     * in its client area; else 0.
     */
    private static int headerHeight(Composite aComposite) {
        if (aComposite instanceof Table && ((Table)aComposite).getHeaderVisible()) {
            return ((Table)aComposite).getHeaderHeight();
        }
        if (aComposite instanceof Tree && ((Tree)aComposite).getHeaderVisible()) {
            return ((Tree)aComposite).getHeaderHeight();
        }
        return 0;
    }

    /**
     * Returns the bounds of the widget on the screen: of the whole widget, or
     * of the inside, where its text is - without the border of a field, without
     * the button of a combo or a spinner, the text of an item without its icon.
     */
    private Rectangle onScreen(Display aDisplay, boolean anInside) {

        Widget widget = target.getWidget();
        if (widget instanceof TreeItem) {
            TreeItem item = (TreeItem)widget;
            return aDisplay.map(item.getParent(), null, anInside ? item.getTextBounds(0) : item.getBounds());
        }
        if (widget instanceof TableItem) {
            TableItem item = (TableItem)widget;
            return aDisplay.map(item.getParent(), null, anInside ? item.getTextBounds(0) : item.getBounds(0));
        }

        Control control = (Control)widget;
        Rectangle bounds = control instanceof Shell ? control.getBounds() : aDisplay.map(control.getParent(), null, control.getBounds());
        if (!anInside || !(control instanceof Scrollable)) {
            // A label or a link has no border: its text lies in its bounds.
            return bounds;
        }
        Rectangle client = ((Scrollable)control).getClientArea();
        Rectangle item = control instanceof Combo ? ComboArea.of((Combo)control) : null;
        if (item != null) {
            // Windows tells the area of the text without the button.
            client = item;
        }
        Point inside = control.toDisplay(client.x, client.y);
        Rectangle inner = new Rectangle(inside.x, inside.y, client.width, client.height);
        if (item == null && (control instanceof Combo || control instanceof CCombo || control instanceof Spinner)) {
            // The button of the list or of the arrows is at least as wide as
            // the field is high; the client area of a CCombo contains its
            // button (review F1.4 of phase 6).
            inner.width = Math.max(0, inner.width - inner.height);
        }
        return inner;
    }

    private static Rectangle toImage(Rectangle aScreen, Point anOrigin) {
        return new Rectangle(aScreen.x - anOrigin.x, aScreen.y - anOrigin.y, aScreen.width, aScreen.height);
    }

    private static PixelRect pixelRect(Rectangle aRectangle) {
        return new PixelRect(aRectangle.x, aRectangle.y, aRectangle.width, aRectangle.height);
    }
}
