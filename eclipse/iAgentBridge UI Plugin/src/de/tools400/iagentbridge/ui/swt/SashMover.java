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

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.SashForm;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Sash;
import org.eclipse.swt.widgets.Widget;

import de.tools400.iagentbridge.ui.model.SashWeights;

/**
 * Moves a sash of a SashForm by setting the weights of the SashForm with
 * setWeights(), without events: a Sash moves under Windows only in its native
 * code, which events of notifyListeners do not reach. The weights, not the
 * pixels, decide the split, so that it stays the same at every size of the
 * window. Used in the UI thread only.
 */
public final class SashMover {

    private final SashForm form;
    private final Sash sash;

    private SashMover(SashForm aForm, Sash aSash) {
        form = aForm;
        sash = aSash;
    }

    /**
     * Returns the mover of a sash of a SashForm or of the SashForm itself.
     *
     * @param aTarget - the target, a sash or a SashForm
     * @param aMove - <code>true</code>, if the sash is moved by pixels: then a
     *        SashForm must have exactly one visible sash
     * @return the mover
     * @throws IllegalArgumentException if the target is no such sash or
     *         SashForm, or the SashForm shows one area maximized
     */
    public static SashMover of(ActionTarget aTarget, boolean aMove) {

        Widget widget = aTarget.getWidget();
        SashForm form;
        if (widget instanceof Sash && ((Sash)widget).getParent() instanceof SashForm) {
            form = (SashForm)((Sash)widget).getParent();
        } else if (widget instanceof SashForm) {
            form = (SashForm)widget;
        } else if (widget instanceof Sash) {
            throw new IllegalArgumentException(aTarget.describe() + " lies in no SashForm. ui_resize works on sashes of a SashForm only."); //$NON-NLS-1$
        } else {
            throw new IllegalArgumentException(noSash(aTarget.describe()));
        }

        // A maximized area hides all sashes: this comes before counting them.
        if (form.getMaximizedControl() != null) {
            throw new IllegalArgumentException(maximized(aTarget.describe(), widget instanceof Sash));
        }
        if (widget instanceof Sash) {
            return new SashMover(form, (Sash)widget);
        }

        List<Sash> sashes = visibleSashes(form);
        if (sashes.isEmpty() || aMove && sashes.size() > 1) {
            throw new IllegalArgumentException(aTarget.describe() + " has " + sashes.size() //$NON-NLS-1$
                + " visible sashes. Give the reference of one of its sashes."); //$NON-NLS-1$
        }

        return new SashMover(form, sashes.get(0));
    }

    /**
     * Returns the text for a target, that is no sash.
     *
     * @param aDescription - the description of the target
     * @return text
     */
    static String noSash(String aDescription) {
        return "ui_resize works on sashes of a SashForm only (sash() in a snapshot); " + aDescription + " is none."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the text for a sash, whose SashForm shows one area maximized, or
     * for such a SashForm.
     *
     * @param aDescription - the description of the target
     * @param aSash - <code>true</code>, if the target is a sash, else the
     *        SashForm itself
     * @return text
     */
    static String maximized(String aDescription, boolean aSash) {
        return (aSash ? "The SashForm of " : "") + aDescription + " shows one area maximized and no sash. Restore the area first."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the weights of the SashForm of a sash, as the snapshot shows
     * them.
     *
     * @param aSash - the sash
     * @return the weights, e.g. '237,762', or <code>null</code>, if the sash
     *         lies in no SashForm
     */
    static String weightsOf(Sash aSash) {
        if (!(aSash.getParent() instanceof SashForm)) {
            return null;
        }
        return SashWeights.format(((SashForm)aSash.getParent()).getWeights());
    }

    /**
     * Returns the orientation of a sash for the snapshot.
     *
     * @param aSash - the sash
     * @return 'vertical' for a sash between areas side by side, else
     *         'horizontal'
     */
    static String orientationOf(Sash aSash) {
        return (aSash.getStyle() & SWT.VERTICAL) != 0 ? "vertical" : "horizontal"; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static List<Sash> visibleSashes(SashForm aForm) {
        List<Sash> sashes = new ArrayList<>();
        for (Control child : aForm.getChildren()) {
            if (child instanceof Sash && child.getVisible()) {
                sashes.add((Sash)child);
            }
        }
        return sashes;
    }

    /**
     * Returns the sash, that is moved: the sash itself or the first visible
     * sash of the SashForm.
     *
     * @return sash
     */
    public Sash getSash() {
        return sash;
    }

    /**
     * Returns the weights of all areas of the SashForm.
     *
     * @return weights in per mille of their sum
     */
    public int[] getWeights() {
        return form.getWeights();
    }

    /**
     * Returns the number of the areas of the SashForm, hidden ones included.
     *
     * @return number of areas
     */
    public int getAreaCount() {
        return areas().size();
    }

    /**
     * Returns the movement, that brings the sash to a position.
     *
     * @param aPosition - pixels from the left (top) edge of the SashForm
     * @return movement in pixels
     */
    public int byOf(int aPosition) {
        return aPosition - start(sash.getBounds());
    }

    /**
     * Returns the movement within the limits of SashForm: both areas next to
     * the sash keep 20 pixels.
     *
     * @param aBy - the movement in pixels, positive to the right (down)
     * @return the movement, that is possible
     */
    public int limit(int aBy) {
        Neighbours neighbours = neighbours();
        return SashWeights.limit(neighbours.beforeSize, neighbours.afterSize, aBy);
    }

    /**
     * Returns the weights after a movement of the sash.
     *
     * @param aBy - the movement within the limits of {@link #limit(int)}
     * @return the weights of all areas
     */
    public int[] moved(int aBy) {
        Neighbours neighbours = neighbours();
        return SashWeights.move(getWeights(), neighbours.before, neighbours.after, neighbours.beforeSize, neighbours.afterSize, aBy);
    }

    /**
     * Sets the weights of the SashForm, which lays out its areas at once.
     *
     * @param aWeights - one weight for each area
     */
    public void setWeights(int[] aWeights) {
        SashWeights.checkCount(aWeights, getAreaCount());
        form.setWeights(aWeights);
    }

    /**
     * Describes the sizes of the visible areas for the result, e.g. 'the areas
     * are 255 and 718 px wide at a width of 976 px'.
     *
     * @return text
     */
    public String describeSizes() {

        boolean horizontal = isHorizontal();
        StringBuilder sizes = new StringBuilder();
        List<Control> visible = new ArrayList<>();
        for (Control area : areas()) {
            if (area.getVisible()) {
                visible.add(area);
            }
        }
        for (int i = 0; i < visible.size(); i++) {
            if (i > 0) {
                sizes.append(i == visible.size() - 1 ? " and " : ", "); //$NON-NLS-1$ //$NON-NLS-2$
            }
            sizes.append(size(visible.get(i).getBounds()));
        }
        Rectangle area = form.getClientArea();
        String dimension = horizontal ? "wide" : "high"; //$NON-NLS-1$ //$NON-NLS-2$
        String extent = horizontal ? "width" : "height"; //$NON-NLS-1$ //$NON-NLS-2$

        return "the visible areas are " + sizes + " px " + dimension + " at a " + extent + " of " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + (horizontal ? area.width : area.height) + " px"; //$NON-NLS-1$
    }

    /**
     * Returns the areas of the SashForm in the order of its weights: its
     * children, that are no sashes (SashForm.getControls(false)).
     */
    private List<Control> areas() {
        List<Control> areas = new ArrayList<>();
        for (Control child : form.getChildren()) {
            if (!(child instanceof Sash)) {
                areas.add(child);
            }
        }
        return areas;
    }

    /**
     * Returns the visible areas next to the sash: the nearest one, that ends
     * before it, and the nearest one, that starts behind it.
     */
    private Neighbours neighbours() {

        Rectangle bounds = sash.getBounds();
        int start = start(bounds);
        int end = start + size(bounds);
        List<Control> areas = areas();
        int before = -1;
        int after = -1;
        for (int i = 0; i < areas.size(); i++) {
            Control area = areas.get(i);
            if (!area.getVisible()) {
                continue;
            }
            Rectangle areaBounds = area.getBounds();
            if (start(areaBounds) + size(areaBounds) <= start && (before < 0 || start(areaBounds) > start(areas.get(before).getBounds()))) {
                before = i;
            } else if (start(areaBounds) >= end && (after < 0 || start(areaBounds) < start(areas.get(after).getBounds()))) {
                after = i;
            }
        }
        if (before < 0 || after < 0) {
            throw new IllegalArgumentException("The sash [" + WidgetRefs.of(sash) + "] has no visible area on both sides."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return new Neighbours(before, after, size(areas.get(before).getBounds()), size(areas.get(after).getBounds()));
    }

    private boolean isHorizontal() {
        return form.getOrientation() == SWT.HORIZONTAL;
    }

    private int start(Rectangle aBounds) {
        return isHorizontal() ? aBounds.x : aBounds.y;
    }

    private int size(Rectangle aBounds) {
        return isHorizontal() ? aBounds.width : aBounds.height;
    }

    /**
     * The areas next to a sash: their indexes among the weights and their sizes
     * in pixels.
     */
    private static final class Neighbours {

        final int before;
        final int after;
        final int beforeSize;
        final int afterSize;

        Neighbours(int aBefore, int anAfter, int aBeforeSize, int anAfterSize) {
            before = aBefore;
            after = anAfter;
            beforeSize = aBeforeSize;
            afterSize = anAfterSize;
        }
    }
}
