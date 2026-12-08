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
import org.eclipse.swt.custom.CLabel;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.ScrollBar;
import org.eclipse.swt.widgets.Scrollable;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;
import org.eclipse.swt.widgets.ToolBar;

import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.PixelRect;
import de.tools400.iagentbridge.ui.model.SizeFindings;
import de.tools400.iagentbridge.ui.model.TabGap;

/**
 * Checks the size of a shell for an image of the documentation (plan of the
 * size of dialogs for images): which visible control must be scrolled, which
 * one its parent shows only partly, which text of a label, a CLabel or a button
 * is cut off, which tab its folder hides, and the space after the last tab of
 * the folders. If the space is not the one asked, the shell is set to the
 * widths, that TabGap names, measured again and set back to its size, within
 * the same run of the UI thread, without drawing: the image does not change.
 * Runs in the UI thread.
 */
public final class SizeCheck {

    private final Shell shell;
    private final int tabGap;

    /** Whether the shell had another size for a while */
    private boolean probed;

    /**
     * Creates the check.
     *
     * @param aShell - the shell, that has the size of the image
     * @param aTabGap - the space asked after the last tab
     */
    public SizeCheck(Shell aShell, int aTabGap) {
        shell = aShell;
        tabGap = aTabGap;
    }

    /**
     * Checks the size of the shell and returns the hints for the result.
     *
     * @return the findings, the hint about the space after the last tab, or the
     *         hint, that nothing is hidden
     */
    public List<String> run() {

        Point size = shell.getSize();
        SizeFindings findings = measure(shell);
        List<String> hints = new ArrayList<>();
        for (SizeFindings.Finding finding : findings.getFindings()) {
            hints.add(finding.getText());
        }

        String gap;
        if (shell.getMaximized() || shell.getMinimized() || shell.getFullScreen()) {
            // setSize() would end the state, and setSize() of the old size
            // would not restore it (review 1.1).
            gap = TabGap.unchecked(findings, tabGap);
        } else {
            try {
                gap = TabGap.check(size.x, findings, tabGap, aWidth -> probe(aWidth, size.y));
            } finally {
                if (!shell.getSize().equals(size)) {
                    shell.setSize(size);
                }
            }
        }
        if (gap != null) {
            hints.add(gap);
        }
        if (hints.isEmpty()) {
            hints.add(SizeFindings.nothingHidden(findings.getGap()));
        }

        return hints;
    }

    /**
     * Returns whether the shell had another size for a while: Windows draws it
     * again then.
     *
     * @return <code>true</code> after a probe
     */
    public boolean isProbed() {
        return probed;
    }

    private SizeFindings probe(int aWidth, int aHeight) {
        probed = true;
        shell.setSize(aWidth, aHeight);
        int width = shell.getSize().x;
        if (width != aWidth) {
            return SizeFindings.refused(aWidth, width);
        }
        return measure(shell);
    }

    /**
     * Returns the findings of the shell at its current size.
     *
     * @param aShell - the shell
     * @return findings
     */
    static SizeFindings measure(Shell aShell) {
        SizeFindings.Builder findings = new SizeFindings.Builder();
        visit(aShell, false, findings);
        return findings.build();
    }

    /**
     * Checks the visible children of a composite and their children. A control,
     * that lies in a composite, that must be scrolled, is not checked for its
     * visibility: the composite is the finding.
     */
    private static void visit(Composite aParent, boolean aScrolled, SizeFindings.Builder aFindings) {

        for (Control child : aParent.getChildren()) {
            if (!child.isVisible()) {
                continue;
            }
            if (!aScrolled && !isInTabRow(aParent, child)) {
                visibility(child, aFindings);
            }
            cutOff(child, aFindings);
            boolean scrolled = scrolled(child, aFindings);
            if (child instanceof CTabFolder) {
                tabs((CTabFolder)child, aFindings);
            } else if (child instanceof TabFolder) {
                tabs((TabFolder)child, aFindings);
            }
            if (child instanceof Composite) {
                visit((Composite)child, aScrolled || scrolled, aFindings);
            }
        }
    }

    /**
     * Returns whether a control lies in the row of the tabs of its folder, not
     * in the client area: the top right, and the tool bars, that the folder
     * makes itself for the chevron and the buttons Minimize and Maximize
     * (review 1.2).
     */
    private static boolean isInTabRow(Composite aParent, Control aChild) {
        return aParent instanceof CTabFolder && (((CTabFolder)aParent).getTopRight() == aChild || aChild instanceof ToolBar);
    }

    private static void visibility(Control aControl, SizeFindings.Builder aFindings) {

        Rectangle bounds = aControl.getBounds();
        if (bounds.width <= 0 || bounds.height <= 0) {
            return;
        }
        Display display = aControl.getDisplay();
        PixelRect area = pixelRect(display.map(aControl.getParent(), null, bounds));
        List<PixelRect> clips = new ArrayList<>();
        for (Composite parent = aControl.getParent(); parent != null; parent = parent instanceof Shell ? null : parent.getParent()) {
            clips.add(pixelRect(display.map(parent, null, parent.getClientArea())));
        }

        PixelRect visible = MarkArea.visiblePart(area, clips);
        if (visible == null) {
            aFindings.add("outside", WidgetRefs.of(aControl), SizeFindings.outside(describe(aControl))); //$NON-NLS-1$
        } else if (!visible.equals(area)) {
            aFindings.add("partly", WidgetRefs.of(aControl), SizeFindings.partlyVisible(describe(aControl))); //$NON-NLS-1$
        }
    }

    private static void cutOff(Control aControl, SizeFindings.Builder aFindings) {

        String text = null;
        if (aControl instanceof Label && (aControl.getStyle() & (SWT.SEPARATOR | SWT.WRAP)) == 0 && ((Label)aControl).getImage() == null) {
            text = ((Label)aControl).getText();
        } else if (aControl instanceof CLabel) {
            text = ((CLabel)aControl).getText();
        } else if (aControl instanceof Button && (aControl.getStyle() & (SWT.ARROW | SWT.WRAP)) == 0) {
            text = ((Button)aControl).getText();
        }
        if (text == null || text.isEmpty()) {
            return;
        }

        int needed = aControl.computeSize(SWT.DEFAULT, SWT.DEFAULT, true).x;
        int has = aControl.getSize().x;
        if (needed > has) {
            aFindings.add("cut", WidgetRefs.of(aControl), SizeFindings.cutOff(describe(aControl), needed, has)); //$NON-NLS-1$
        }
    }

    /**
     * Adds a finding, if a scroll bar of the control is needed: it is visible,
     * enabled and its thumb is smaller than its range.
     *
     * @return <code>true</code>, if the control must be scrolled
     */
    private static boolean scrolled(Control aControl, SizeFindings.Builder aFindings) {

        if (!(aControl instanceof Scrollable)) {
            return false;
        }
        Scrollable scrollable = (Scrollable)aControl;
        boolean scrolled = false;
        for (boolean vertical : new boolean[] { true, false }) {
            ScrollBar bar = vertical ? scrollable.getVerticalBar() : scrollable.getHorizontalBar();
            if (bar == null || !bar.isVisible() || !bar.getEnabled()) {
                continue;
            }
            int range = bar.getMaximum() - bar.getMinimum();
            if (range > 0 && bar.getThumb() < range) {
                scrolled = true;
                aFindings.add(vertical ? "vertical" : "horizontal", WidgetRefs.of(aControl), //$NON-NLS-1$ //$NON-NLS-2$
                    SizeFindings.scrolled(describe(aControl), vertical, bar.getThumb() * 100 / range));
            }
        }

        return scrolled;
    }

    private static void tabs(CTabFolder aFolder, SizeFindings.Builder aFindings) {

        int count = aFolder.getItemCount();
        if (count == 0 || aFolder.getSingle()) {
            return;
        }
        String folder = describe(aFolder);
        boolean hidden = false;
        for (CTabItem item : aFolder.getItems()) {
            if (!item.isShowing()) {
                hidden = true;
                aFindings.add("hidden", WidgetRefs.of(item), SizeFindings.hiddenTab(WidgetRefs.itemText(item), folder)); //$NON-NLS-1$
            }
        }
        if (hidden) {
            aFindings.addGap(0, folder);
            return;
        }

        Rectangle client = aFolder.getClientArea();
        int edge = client.x + client.width;
        Rectangle last = aFolder.getItem(count - 1).getBounds();
        for (Control child : aFolder.getChildren()) {
            // The top right and the tool bar of Minimize and Maximize end the
            // row of the tabs, if they lie in it (question F1.1 of the review).
            if ((child == aFolder.getTopRight() || child instanceof ToolBar) && child.isVisible()) {
                Rectangle bounds = child.getBounds();
                if (bounds.y < last.y + last.height && bounds.y + bounds.height > last.y && bounds.x >= last.x + last.width) {
                    edge = Math.min(edge, bounds.x);
                }
            }
        }
        aFindings.addGap(edge - (last.x + last.width), folder);
    }

    private static void tabs(TabFolder aFolder, SizeFindings.Builder aFindings) {

        int count = aFolder.getItemCount();
        if (count == 0) {
            return;
        }
        String folder = describe(aFolder);
        Rectangle client = aFolder.getClientArea();
        int edge = client.x + client.width;
        for (TabItem item : aFolder.getItems()) {
            Rectangle bounds = item.getBounds();
            if (bounds.x + bounds.width > edge) {
                // Windows shows arrows instead of the tabs, that do not fit.
                aFindings.add("hidden", WidgetRefs.of(item), SizeFindings.hiddenTab(WidgetRefs.itemText(item), folder)); //$NON-NLS-1$
                aFindings.addGap(0, folder);
                return;
            }
        }
        Rectangle last = aFolder.getItem(count - 1).getBounds();
        aFindings.addGap(edge - (last.x + last.width), folder);
    }

    private static String describe(Control aControl) {
        return ActionTarget.of(aControl).describe();
    }

    private static PixelRect pixelRect(Rectangle aRectangle) {
        return new PixelRect(aRectangle.x, aRectangle.y, aRectangle.width, aRectangle.height);
    }
}
