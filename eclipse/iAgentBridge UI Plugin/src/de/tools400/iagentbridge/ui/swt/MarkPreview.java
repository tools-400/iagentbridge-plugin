/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.PaintEvent;
import org.eclipse.swt.events.PaintListener;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Shell;

import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.MarkStyle;
import de.tools400.iagentbridge.ui.model.PixelRect;

/**
 * The preview of the marks on the page 'UI tools' (plan of the preview): frames
 * around two controls of the page, in the style, that the fields of the page
 * show, drawn like the marks of an image ({@link MarkPainter#drawFrame}). One
 * control is framed as a whole, the other around its text, which is found on
 * the pixels of the control like in an image.
 * <p>
 * A control draws only in its own client area and not over its children. So the
 * frames are computed in the coordinates of the shell, limited only by its
 * client area, and drawn by paint listeners on all ancestors of the two
 * controls up to the shell and on every control below the shell, whose bounds
 * the rectangle of a frame cuts - not only the band of the line, because the
 * arc of a corner runs over the inside (reviews 1.1, 1.2 and 2.1 of the plan).
 * Over the border of a text field and over a scroll bar a paint listener cannot
 * draw; there the line is missing. A control, that is not wholly visible, e.g.
 * scrolled partly out of the page, gets no frame, as ui_screenshot rejects such
 * a mark. Used in the UI thread only.
 */
public final class MarkPreview {

    private final Control whole;
    private final Control text;
    private final Supplier<MarkStyle> style;

    private final PaintListener paintListener = this::paint;
    private final Listener controlListener = this::controlChanged;

    /**
     * The ancestors and the two controls, whose moves and sizes change the
     * frames
     */
    private final List<Control> watched = new ArrayList<Control>();

    /** The controls with the paint listener */
    private Set<Control> painted = new LinkedHashSet<Control>();

    /** The frames in the coordinates of the shell */
    private List<PixelRect> frames = Collections.emptyList();

    /** The style of the frames */
    private MarkStyle current = MarkStyle.DEFAULT;

    /** The text in the coordinates of its control, or null, if not yet found */
    private PixelRect textArea;

    private boolean on;

    /**
     * Creates the preview, switched off.
     *
     * @param aWhole - the control, that is framed as a whole
     * @param aText - the control, whose text is framed
     * @param aStyle - gives the style of the frames
     */
    public MarkPreview(Control aWhole, Control aText, Supplier<MarkStyle> aStyle) {
        whole = aWhole;
        text = aText;
        style = aStyle;
    }

    /**
     * Switches the preview on or off. Off, all frames disappear and all
     * listeners are removed, also those on composites of the dialog.
     *
     * @param anOn - <code>true</code>: on
     */
    public void setOn(boolean anOn) {
        if (on == anOn) {
            return;
        }
        on = anOn;
        if (on) {
            textArea = null;
            watch();
            update();
        } else {
            unwatch();
            clear();
        }
    }

    /**
     * Returns whether the preview is on.
     *
     * @return <code>true</code>, if on
     */
    public boolean isOn() {
        return on;
    }

    /**
     * Draws the frames again, e.g. after a value of the page changed: their
     * style, their places and the controls, that draw them.
     */
    public void update() {
        if (!on || whole.isDisposed() || text.isDisposed()) {
            return;
        }

        Shell shell = whole.getShell();
        current = style.get();
        frames = frames(shell);
        Set<Control> next = controls(shell);

        Set<Control> changed = new LinkedHashSet<Control>(painted);
        changed.addAll(next);
        for (Control control : painted) {
            if (!next.contains(control) && !control.isDisposed()) {
                control.removePaintListener(paintListener);
            }
        }
        for (Control control : next) {
            if (!painted.contains(control)) {
                control.addPaintListener(paintListener);
            }
        }
        painted = next;
        redraw(changed);
    }

    /**
     * Switches the preview off: the frames disappear, the listeners go.
     */
    public void dispose() {
        setOn(false);
    }

    private List<PixelRect> frames(Shell aShell) {

        Rectangle client = aShell.getClientArea();
        PixelRect inside = new PixelRect(client.x, client.y, client.width, client.height);
        List<PixelRect> result = new ArrayList<PixelRect>();
        for (Control target : new Control[] { whole, text }) {
            PixelRect area = areaOnShell(target, aShell);
            if (area == null || !area.equals(MarkArea.visiblePart(area, clips(target, aShell)))) {
                continue;
            }
            PixelRect frame = MarkArea.frame(area, current.getPadding().intValue(), current.getLineWidth().intValue(), inside);
            if (frame != null) {
                result.add(frame);
            }
        }

        return result;
    }

    /**
     * Returns the area of a control in the coordinates of the shell: the whole
     * control or its text.
     */
    private PixelRect areaOnShell(Control aTarget, Shell aShell) {

        Rectangle bounds = aTarget.getBounds();
        if (bounds.width <= 0 || bounds.height <= 0) {
            return null;
        }
        Rectangle onShell = aTarget.getDisplay().map(aTarget.getParent(), aShell, bounds);
        if (aTarget != text) {
            return new PixelRect(onShell.x, onShell.y, onShell.width, onShell.height);
        }
        if (textArea == null) {
            textArea = textArea(aTarget);
        }

        return textArea.translate(onShell.x, onShell.y);
    }

    /**
     * Returns the visible text of a control in its own coordinates, found on
     * its pixels like in an image, or the whole control without text.
     */
    private static PixelRect textArea(Control aTarget) {
        ImageData data = ShellPainter.paint(aTarget);
        PixelRect found = MarkArea.textBounds(ImagePixels.toRgb(data), data.width, new PixelRect(0, 0, data.width, data.height));
        if (found != null) {
            return found;
        }
        Point size = aTarget.getSize();
        return new PixelRect(0, 0, size.x, size.y);
    }

    /**
     * Returns the client areas of the ancestors of a control up to the shell,
     * in the coordinates of the shell: the control is visible, where all of
     * them show it.
     */
    private static List<PixelRect> clips(Control aTarget, Shell aShell) {
        Display display = aTarget.getDisplay();
        List<PixelRect> clips = new ArrayList<PixelRect>();
        for (Composite parent = aTarget.getParent(); parent != null; parent = parent.getParent()) {
            Rectangle client = display.map(parent, aShell, parent.getClientArea());
            clips.add(new PixelRect(client.x, client.y, client.width, client.height));
            if (parent == aShell) {
                break;
            }
        }
        return clips;
    }

    /**
     * Returns the controls, that draw the frames: the ancestors of the two
     * controls up to the shell and every control below the shell, whose bounds
     * the rectangle of a frame cuts.
     */
    private Set<Control> controls(Shell aShell) {
        Set<Control> controls = new LinkedHashSet<Control>();
        if (frames.isEmpty()) {
            return controls;
        }
        for (Control target : new Control[] { whole, text }) {
            for (Composite parent = target.getParent(); parent != null; parent = parent.getParent()) {
                controls.add(parent);
                if (parent == aShell) {
                    break;
                }
            }
        }
        addCut(aShell, aShell, controls);
        return controls;
    }

    private void addCut(Composite aParent, Shell aShell, Set<Control> aControls) {
        Display display = aParent.getDisplay();
        for (Control child : aParent.getChildren()) {
            if (!child.isVisible()) {
                continue;
            }
            Rectangle bounds = display.map(aParent, aShell, child.getBounds());
            PixelRect onShell = new PixelRect(bounds.x, bounds.y, bounds.width, bounds.height);
            boolean cut = false;
            for (PixelRect frame : frames) {
                if (MarkArea.visiblePart(onShell, Collections.singletonList(frame)) != null) {
                    cut = true;
                    break;
                }
            }
            if (cut) {
                aControls.add(child);
                if (child instanceof Composite) {
                    addCut((Composite)child, aShell, aControls);
                }
            }
        }
    }

    /**
     * Computes the frames again, when an ancestor or a control moves or changes
     * its size. A move of the shell changes no frame, as the frames are in its
     * coordinates (review 1.1 of the change).
     */
    private void controlChanged(Event anEvent) {
        if (anEvent.type == SWT.Move && anEvent.widget instanceof Shell) {
            return;
        }
        if (anEvent.type == SWT.Resize && anEvent.widget == text) {
            textArea = null;
        }
        update();
    }

    private void paint(PaintEvent anEvent) {
        if (!on || frames.isEmpty()) {
            return;
        }
        Control control = (Control)anEvent.widget;
        Point origin = control.getDisplay().map(control.getShell(), control, 0, 0);
        for (PixelRect frame : frames) {
            MarkPainter.drawFrame(anEvent.gc, frame.translate(origin.x, origin.y), current);
        }
    }

    private void watch() {
        for (Control target : new Control[] { whole, text }) {
            add(target);
            for (Composite parent = target.getParent(); parent != null; parent = parent.getParent()) {
                add(parent);
                if (parent instanceof Shell) {
                    break;
                }
            }
        }
    }

    private void add(Control aControl) {
        if (!watched.contains(aControl)) {
            watched.add(aControl);
            aControl.addListener(SWT.Move, controlListener);
            aControl.addListener(SWT.Resize, controlListener);
        }
    }

    private void unwatch() {
        for (Control control : watched) {
            if (!control.isDisposed()) {
                control.removeListener(SWT.Move, controlListener);
                control.removeListener(SWT.Resize, controlListener);
            }
        }
        watched.clear();
    }

    private void clear() {
        for (Control control : painted) {
            if (!control.isDisposed()) {
                control.removePaintListener(paintListener);
            }
        }
        Set<Control> old = painted;
        painted = new LinkedHashSet<Control>();
        frames = Collections.emptyList();
        redraw(old);
    }

    private static void redraw(Set<Control> aControls) {
        for (Control control : aControls) {
            if (!control.isDisposed()) {
                control.redraw();
            }
        }
    }
}
