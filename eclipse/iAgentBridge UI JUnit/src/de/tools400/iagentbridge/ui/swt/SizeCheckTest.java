/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.ToolBar;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * The check of the size of a shell for an image of the documentation with real
 * widgets: a folder with three tabs, a text with a vertical scroll bar and a
 * label, in a shell of 300 and of 800 pixels. The shell lies outside of the
 * screen and is not activated; it gets its size back after the probes.
 */
public class SizeCheckTest {

    private Display display;
    private boolean ownDisplay;
    private Shell shell;
    private CTabFolder folder;

    @Before
    public void setUp() {
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        shell = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
        shell.setLayout(new GridLayout());

        folder = new CTabFolder(shell, SWT.BORDER);
        folder.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        Text text = new Text(folder, SWT.MULTI | SWT.V_SCROLL | SWT.BORDER);
        StringBuilder lines = new StringBuilder();
        for (int i = 1; i <= 40; i++) {
            lines.append("line ").append(i).append('\n'); //$NON-NLS-1$
        }
        text.setText(lines.toString());
        for (String tab : new String[] { "Arguments of the program", "Environment of the program", "Common settings" }) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            CTabItem item = new CTabItem(folder, SWT.NONE);
            item.setText(tab);
            item.setControl(text);
        }
        folder.setSelection(0);

        Label label = new Label(shell, SWT.NONE);
        label.setText("A label with a long text, that needs more than three hundred pixels of width."); //$NON-NLS-1$
        // It shrinks with the shell, so that its text is cut off.
        label.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        shell.setLocation(-5000, -5000);
        shell.setVisible(true);
    }

    @After
    public void tearDown() {
        shell.dispose();
        if (ownDisplay) {
            display.dispose();
        }
    }

    @Test
    public void testNarrow() {
        shell.setSize(300, 200);
        List<String> hints = new SizeCheck(shell, 80).run();

        assertTrue(hints.toString(), contains(hints, "is hidden: the shell must be wider.")); //$NON-NLS-1$
        assertTrue(hints.toString(), contains(hints, "must be scrolled vertically")); //$NON-NLS-1$
        assertTrue(hints.toString(), contains(hints, "label \"A label with a long text, that needs more than three hundred pixels of width.\"")); //$NON-NLS-1$
        assertTrue(hints.toString(), contains(hints, "is cut off")); //$NON-NLS-1$
        assertFalse("the chevron of the folder is no finding: " + hints, contains(hints, "toolbar")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(new Point(300, 200), shell.getSize());
    }

    /**
     * Review 1.2 and question F1.1: the tool bar of the buttons Minimize and
     * Maximize lies outside of the client area of the folder: no finding. With
     * tabs high enough it lies in their row and ends it: the space ends before
     * it.
     */
    @Test
    public void testMinMaxButtons() {
        folder.setMinimizeVisible(true);
        folder.setMaximizeVisible(true);
        folder.setTabHeight(30);
        shell.setSize(800, 200);
        shell.layout(true, true);

        ToolBar buttons = null;
        for (Control child : folder.getChildren()) {
            if (child instanceof ToolBar && child.isVisible()) {
                buttons = (ToolBar)child;
            }
        }
        assertNotNull("the tool bar of Minimize and Maximize", buttons); //$NON-NLS-1$
        Rectangle last = folder.getItem(2).getBounds();
        Rectangle bar = buttons.getBounds();
        assertTrue("in the row of the tabs: " + bar + ", " + last, bar.y < last.y + last.height && bar.y + bar.height > last.y); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Integer.valueOf(bar.x - (last.x + last.width)), SizeCheck.measure(shell).getGap());

        List<String> hints = new SizeCheck(shell, 80).run();
        assertFalse(hints.toString(), contains(hints, "lies outside")); //$NON-NLS-1$
    }

    /**
     * Review 1.1: a maximized shell stays maximized at its place; no width is
     * tried.
     */
    @Test
    public void testMaximized() {
        shell.setMaximized(true);
        Rectangle bounds = shell.getBounds();
        SizeCheck check = new SizeCheck(shell, 80);
        List<String> hints = check.run();

        assertTrue("maximized", shell.getMaximized()); //$NON-NLS-1$
        assertEquals(bounds, shell.getBounds());
        assertFalse(check.isProbed());
        assertTrue(hints.toString(), contains(hints, "the shell is maximized, minimized or full screen, so no width is tried")); //$NON-NLS-1$
    }

    @Test
    public void testWide() {
        shell.setSize(800, 200);
        SizeCheck check = new SizeCheck(shell, 80);
        List<String> hints = check.run();

        assertFalse(hints.toString(), contains(hints, "is hidden")); //$NON-NLS-1$
        assertFalse(hints.toString(), contains(hints, "is cut off")); //$NON-NLS-1$
        assertTrue(hints.toString(), contains(hints, "must be scrolled vertically")); //$NON-NLS-1$
        assertTrue(hints.toString(), contains(hints, "before the edge of its folder instead of 80: ")); //$NON-NLS-1$
        assertTrue(check.isProbed());
        assertEquals("the size of the image", new Point(800, 200), shell.getSize()); //$NON-NLS-1$
    }

    private static boolean contains(List<String> aHints, String aPart) {
        for (String hint : aHints) {
            if (hint.contains(aPart)) {
                return true;
            }
        }
        return false;
    }
}
