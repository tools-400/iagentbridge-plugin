/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeColumn;
import org.eclipse.swt.widgets.TreeItem;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import de.tools400.iagentbridge.ui.model.ImageComparison;
import de.tools400.iagentbridge.ui.swt.ImageWidgets;

/**
 * The areas of the widgets of an image for the check of ui_replay, with real
 * widgets: a pixel, that differs, belongs to the widget in front, to the
 * visible row of a scrolled tree below its header, to a tab, and the title bar
 * to the frame of the shell. The shell lies outside of the screen and is not
 * activated.
 */
public class ImageWidgetsTest {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFFF0000;

    private Display display;
    private boolean ownDisplay;
    private Shell shell;
    private Composite back;
    private Button front;
    private Tree tree;
    private TabFolder folder;

    @Before
    public void setUp() {
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        shell = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
        shell.setText("P"); //$NON-NLS-1$

        back = new Composite(shell, SWT.NONE);
        back.setBounds(0, 0, 100, 50);
        front = new Button(shell, SWT.PUSH);
        front.setText("OK"); //$NON-NLS-1$
        front.setBounds(20, 10, 50, 20);
        front.moveAbove(back);

        tree = new Tree(shell, SWT.BORDER);
        tree.setHeaderVisible(true);
        new TreeColumn(tree, SWT.NONE).setWidth(150);
        for (int i = 0; i < 20; i++) {
            new TreeItem(tree, SWT.NONE).setText("Item " + i); //$NON-NLS-1$
        }
        tree.setBounds(0, 60, 200, 120);

        folder = new TabFolder(shell, SWT.NONE);
        for (String text : new String[] { "First", "Second" }) { //$NON-NLS-1$ //$NON-NLS-2$
            TabItem item = new TabItem(folder, SWT.NONE);
            item.setText(text);
            item.setControl(new Label(folder, SWT.NONE));
        }
        folder.setBounds(210, 60, 150, 100);

        shell.setLocation(-5000, -5000);
        shell.setSize(400, 300);
        shell.setVisible(true);
        tree.setTopItem(tree.getItem(5));
    }

    @After
    public void tearDown() {
        shell.dispose();
        if (ownDisplay) {
            display.dispose();
        }
    }

    /**
     * Review 1.1: the title bar, the menu bar and the border belong to the
     * frame of the shell, the client area to the shell itself.
     */
    @Test
    public void testFrameAndShell() {
        Point client = display.map(shell, null, 0, 0);
        assertWidget(new Point(client.x + 150, client.y - 10), "frame of shell \"P\""); //$NON-NLS-1$
        assertWidget(new Point(client.x + 380, client.y + 250), "shell \"P\""); //$NON-NLS-1$
    }

    /**
     * A pixel belongs to the control in front, not to the one behind it.
     */
    @Test
    public void testFront() {
        assertWidget(display.map(front, null, 5, 5), "button \"OK\""); //$NON-NLS-1$
        assertWidget(display.map(back, null, 90, 45), "composite"); //$NON-NLS-1$
    }

    /**
     * The rows of a tree lie below its header and begin with the top item;
     * a pixel of the header belongs to the tree.
     */
    @Test
    public void testRowsOfAScrolledTree() {
        Rectangle top = tree.getItem(5).getBounds();
        assertWidget(display.map(tree, null, top.x + 2, top.y + top.height / 2), "item \"Item 5\""); //$NON-NLS-1$
        // A row goes over the whole width of the client area, without the
        // scroll bar.
        assertWidget(display.map(tree, null, tree.getClientArea().width - 3, top.y + top.height / 2), "item \"Item 5\""); //$NON-NLS-1$
        // The client area begins with the header: in RDi 9.8 at y = -24, the
        // top row at y = 0.
        assertWidget(display.map(tree, null, 10, tree.getClientArea().y + tree.getHeaderHeight() / 2), "tree"); //$NON-NLS-1$

        List<String> names = names();
        assertTrue(names.toString(), !names.contains("item \"Item 4\"")); //$NON-NLS-1$
    }

    @Test
    public void testTabs() {
        Rectangle second = folder.getItem(1).getBounds();
        assertWidget(display.map(folder, null, second.x + second.width / 2, second.y + second.height / 2), "tab \"Second\""); //$NON-NLS-1$
    }

    /**
     * The areas come in the order, in which the last one wins: a parent before
     * its children, the child in front last.
     */
    @Test
    public void testOrder() {
        List<String> names = names();
        assertEquals("frame of shell \"P\"", names.get(0)); //$NON-NLS-1$
        assertEquals("shell \"P\"", names.get(1)); //$NON-NLS-1$
        assertTrue(names.toString(), names.indexOf("composite") < names.indexOf("button \"OK\"")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(names.toString(), names.indexOf("tree") < names.indexOf("item \"Item 5\"")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Checks, that a pixel of the image at a point of the screen belongs to a
     * widget.
     */
    private void assertWidget(Point aPoint, String aWidget) {

        Point origin = origin();
        List<ImageComparison.Area> areas = ImageWidgets.of(shell, origin);
        Rectangle bounds = shell.getBounds();
        int[] file = new int[bounds.width * bounds.height];
        Arrays.fill(file, WHITE);
        int[] image = file.clone();
        int x = aPoint.x - origin.x;
        int y = aPoint.y - origin.y;
        image[y * bounds.width + x] = RED;

        String result = ImageComparison.compare(image, bounds.width, bounds.height, file, bounds.width, bounds.height, areas);
        String prefix = "differs: 1 px in x=" + x + ".." + x + ", y=" + y + ".." + y + " - "; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        assertTrue(result, result.startsWith(prefix));
        assertTrue(result, result.substring(prefix.length()).matches(Pattern.quote(aWidget) + " \\[w[0-9]+\\] \\(1 px\\)")); //$NON-NLS-1$
    }

    /**
     * Returns the names of the areas without their references.
     */
    private List<String> names() {
        List<String> names = new ArrayList<>();
        for (ImageComparison.Area area : ImageWidgets.of(shell, origin())) {
            names.add(area.getWidget().replaceAll(" \\[w[0-9]+\\]$", "")); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return names;
    }

    /**
     * Returns the left upper corner of the image of the window, as
     * WindowPainter takes it: the corner of the bounds of the shell.
     */
    private Point origin() {
        Rectangle bounds = shell.getBounds();
        return new Point(bounds.x, bounds.y);
    }
}
