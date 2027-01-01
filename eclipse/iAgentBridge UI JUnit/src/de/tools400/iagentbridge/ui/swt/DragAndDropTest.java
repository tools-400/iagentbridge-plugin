/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.eclipse.jface.util.LocalSelectionTransfer;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.ViewerDropAdapter;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.DragSourceEffect;
import org.eclipse.swt.dnd.DragSourceEvent;
import org.eclipse.swt.dnd.DragSourceListener;
import org.eclipse.swt.dnd.DropTarget;
import org.eclipse.swt.dnd.DropTargetEvent;
import org.eclipse.swt.dnd.DropTargetListener;
import org.eclipse.swt.dnd.FileTransfer;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.dnd.TransferData;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Item;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.swt.widgets.Widget;
import org.eclipse.ui.part.EditorInputTransfer;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import de.tools400.iagentbridge.ui.model.DropOperations;

/**
 * A drag and drop of ui_drop in a shell outside of the screen, that is never
 * shown, with the DragSource and the DropTargets of SWT: the order and the
 * fields of every event, the control, that takes a drop on a control without
 * DropTarget, the texts of every way, on which nothing is dropped, and the
 * exceptions of listeners without and with the runtime exception handler of the
 * workbench of RDi 9.8. isVisible() is false in a shell, that is never shown:
 * the visibility of ActionTarget uses getVisible() instead. The tests never
 * send SWT.DragDetect and check, that no event starts the drag loop of Windows;
 * the StyledText source has no selection, so that not even a MouseDown could
 * start it.
 */
public class DragAndDropTest {

    private static final int COPY_MOVE = DND.DROP_COPY | DND.DROP_MOVE;
    private static final int COPY_MOVE_DEFAULT = COPY_MOVE | DND.DROP_DEFAULT;

    /** The version of SWT of RDi 9.8 (3.119) is 4950, that of RDi 9.6 4630 */
    private static final boolean SWT_OF_RDI_96 = SWT.getVersion() < 4900;

    private final List<String> events = new ArrayList<>();
    private Display display;
    private boolean ownDisplay;
    private Shell shell;
    private Object runtimeHandler;

    @Before
    public void setUp() throws Exception {
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        shell = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
        shell.setText("DnD"); //$NON-NLS-1$
        shell.setBounds(-5000, -5000, 700, 500);
        ActionTarget.setVisibilityTest(Control::getVisible);
        runtimeHandler = invoke("getRuntimeExceptionHandler"); //$NON-NLS-1$
    }

    @After
    public void tearDown() throws Exception {
        if (runtimeHandler != null) {
            setRuntimeHandler(runtimeHandler);
        }
        ActionTarget.setVisibilityTest(Control::isVisible);
        shell.dispose();
        if (ownDisplay) {
            display.dispose();
        }
    }

    /**
     * A label without DropTarget passes the drop to its parent composite, like
     * Windows (D2). The events and their fields come like from SWT under
     * Windows: DragEnter with DEFAULT, which the listener turns into COPY,
     * DragLeave before DropAccept, the data between DropAccept and Drop, at the
     * point in points of the display. The item, that was not selected, is
     * selected by the press.
     */
    @Test
    public void testDropOnLabel_parentTakesIt() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        Label label = label(area, "Drop here", 10, 10); //$NON-NLS-1$
        Target target = dropTarget(area, COPY_MOVE_DEFAULT, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        target.onEnter = anEvent -> {
            if (anEvent.detail == DND.DROP_DEFAULT) {
                anEvent.detail = DND.DROP_COPY;
            }
        };
        TreeItem a = tree.getItem(0);

        DragAndDrop drop = DragAndDrop.prepare(ActionTarget.of(a), ActionTarget.of(label), null, DropOperations.DEFAULT);
        assertSame(area, drop.getReceiver());
        DragAndDrop.Result result = drop.perform();

        assertTrue(result.getText(), result.isDropped());
        assertEquals("Dropped item \"A\" [" + ref(a) + "] of tree [" + ref(tree) + "] onto label \"Drop here\" [" + ref(label) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "]: its parent composite [" + ref(area) + "] took it as COPY with TextTransfer.", result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Arrays.asList("dragStart " + middleOf(a), //$NON-NLS-1$
            "area dragEnter DEFAULT of COPY|MOVE text", //$NON-NLS-1$
            "area dragOver COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragLeave NONE", //$NON-NLS-1$
            "area dropAccept COPY of COPY|MOVE text", //$NON-NLS-1$
            "dragSetData text", //$NON-NLS-1$
            "area drop COPY of COPY|MOVE text data=A", //$NON-NLS-1$
            "dragFinished COPY doit=true"), events); //$NON-NLS-1$
        assertEquals(area.toDisplay(10 + 50, 10 + 10), target.point);
        assertEquals(Arrays.asList(a), Arrays.asList(tree.getSelection()));
    }

    /**
     * A row as target: the effect of the table names it in every event, Shift
     * (move) offers MOVE to a target without DROP_DEFAULT.
     */
    @Test
    public void testDropOnRow_withShift() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        Table table = table(200, 0, 300, 200, 3);
        dropTarget(table, COPY_MOVE, "table", TextTransfer.getInstance()); //$NON-NLS-1$
        TreeItem b = tree.getItem(1);
        TableItem r2 = table.getItem(1);

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(b), ActionTarget.of(r2), null, DropOperations.MOVE).perform();

        assertEquals("Dropped item \"B\" [" + ref(b) + "] of tree [" + ref(tree) + "] onto row \"R2\" [" + ref(r2) + "] of table [" + ref(table) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + "] as MOVE with TextTransfer.", result.getText()); //$NON-NLS-1$
        assertEquals(Arrays.asList("dragStart " + middleOf(b), //$NON-NLS-1$
            "table dragEnter MOVE of COPY|MOVE text at R2", //$NON-NLS-1$
            "table dragOver MOVE of COPY|MOVE text at R2", //$NON-NLS-1$
            "table dragLeave NONE at R2", //$NON-NLS-1$
            "table dropAccept MOVE of COPY|MOVE text at R2", //$NON-NLS-1$
            "dragSetData text", //$NON-NLS-1$
            "table drop MOVE of COPY|MOVE text at R2 data=B", //$NON-NLS-1$
            "dragFinished MOVE doit=true"), events); //$NON-NLS-1$
    }

    /**
     * A tree item as target and a table as control target: the effect names the
     * item under the point, the result names it, if it is not the target.
     */
    @Test
    public void testDropOnTreeItemAndOnTable() throws Exception {
        Table table = table(0, 0, 150, 200, 3);
        dragSource(table, COPY_MOVE);
        Tree tree = new Tree(shell, SWT.BORDER);
        tree.setBounds(200, 0, 150, 200);
        for (String text : new String[] { "X", "Y" }) { //$NON-NLS-1$ //$NON-NLS-2$
            new TreeItem(tree, SWT.NONE).setText(text);
        }
        Target target = dropTarget(tree, COPY_MOVE, "tree", TextTransfer.getInstance()); //$NON-NLS-1$
        TableItem r1 = table.getItem(0);
        TreeItem y = tree.getItem(1);

        DragAndDrop.prepare(ActionTarget.of(r1), ActionTarget.of(y), null, DropOperations.COPY).perform();
        assertSame(y, target.item);
        assertEquals("tree drop COPY of COPY|MOVE text at Y data=R1", events.get(6)); //$NON-NLS-1$

        Table other = table(400, 0, 150, 200, 3);
        Target onTable = dropTarget(other, COPY_MOVE, "other", TextTransfer.getInstance()); //$NON-NLS-1$
        Rectangle row = other.getItem(2).getBounds();
        Point point = new Point(row.x + 5, row.y + row.height / 2);
        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(r1), ActionTarget.of(other), toBounds(other, point), DropOperations.COPY)
            .perform();
        assertEquals("Dropped row \"R1\" [" + ref(r1) + "] of table [" + ref(table) + "] onto table [" + ref(other) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "] as COPY with TextTransfer at row \"R3\" [" //$NON-NLS-1$
            + ref(other.getItem(2)) + "].", result.getText()); //$NON-NLS-1$
        assertSame(other.getItem(2), onTable.item);
    }

    /**
     * A point on a child with a DropTarget of its own: the child takes the
     * drop. A disabled child does not, like in Windows: its parent takes it.
     */
    @Test
    public void testDropOnChild() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        Text text = new Text(area, SWT.BORDER);
        text.setBounds(20, 20, 100, 24);
        Text disabled = new Text(area, SWT.BORDER);
        disabled.setBounds(20, 100, 100, 24);
        disabled.setEnabled(false);
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        dropTarget(text, COPY_MOVE, "text", TextTransfer.getInstance()); //$NON-NLS-1$
        dropTarget(disabled, COPY_MOVE, "disabled", TextTransfer.getInstance()); //$NON-NLS-1$
        TreeItem a = tree.getItem(0);

        DragAndDrop drop = DragAndDrop.prepare(ActionTarget.of(a), ActionTarget.of(area), new Point(40, 30), DropOperations.COPY);
        assertSame(text, drop.getReceiver());
        assertEquals(
            "Dropped item \"A\" [" + ref(a) + "] of tree [" + ref(tree) + "] onto composite [" + ref(area) + "]: its child text [" + ref(text) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                + "] took it as COPY with TextTransfer.", //$NON-NLS-1$
            drop.perform().getText());

        assertSame(area, DragAndDrop.prepare(ActionTarget.of(a), ActionTarget.of(area), new Point(40, 110), DropOperations.COPY).getReceiver());
    }

    /**
     * The ViewerDropAdapter of JFace finds the location before, on or after the
     * item from the point of the events.
     */
    @Test
    public void testViewerDropAdapter() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        TableViewer viewer = new TableViewer(shell, SWT.BORDER);
        viewer.getTable().setBounds(200, 0, 300, 200);
        viewer.setContentProvider(ArrayContentProvider.getInstance());
        viewer.setInput(new String[] { "R1", "R2", "R3" }); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        List<String> locations = new ArrayList<>();
        viewer.addDropSupport(COPY_MOVE, new Transfer[] { TextTransfer.getInstance() }, new ViewerDropAdapter(viewer) {

            @Override
            public boolean validateDrop(Object aTarget, int anOperation, TransferData aType) {
                return true;
            }

            @Override
            public boolean performDrop(Object aData) {
                locations.add(getCurrentLocation() + " " + getCurrentTarget() + " " + aData); //$NON-NLS-1$ //$NON-NLS-2$
                return true;
            }
        });
        TableItem r2 = viewer.getTable().getItem(1);
        int height = r2.getBounds().height;

        for (int y : new int[] { 1, height / 2, height - 2 }) {
            DragAndDrop.Result result = DragAndDrop
                .prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(r2), new Point(5, y), DropOperations.COPY).perform();
            assertTrue(result.getText(), result.isDropped());
        }

        assertEquals(Arrays.asList(ViewerDropAdapter.LOCATION_BEFORE + " R2 A", ViewerDropAdapter.LOCATION_ON + " R2 A", //$NON-NLS-1$ //$NON-NLS-2$
            ViewerDropAdapter.LOCATION_AFTER + " R2 A"), locations); //$NON-NLS-1$
    }

    /**
     * A source without DragSource, a DragSource without transfer types, a point
     * outside of the target or of the visible area of the table: nothing is
     * done.
     */
    @Test
    public void testRejectedBeforeTheDrop() {
        Tree tree = sourceTree(SWT.NONE);
        Composite area = composite(200, 0, 300, 200);
        Label label = label(area, "Drop here", 10, 10); //$NON-NLS-1$
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        TreeItem a = tree.getItem(0);
        assertRejected("item \"A\" [" + ref(a) + "] cannot be dragged: tree [" + ref(tree) + "] has no drag source. Nothing was done.", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            () -> DragAndDrop.prepare(ActionTarget.of(a), ActionTarget.of(label), null, DropOperations.DEFAULT));

        DragSource withoutTransfer = new DragSource(tree, COPY_MOVE);
        assertRejected(
            "item \"A\" [" + ref(a) + "] cannot be dragged: the drag source of tree [" + ref(tree) + "] has no transfer types. Nothing was done.", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            () -> DragAndDrop.prepare(ActionTarget.of(a), ActionTarget.of(label), null, DropOperations.DEFAULT));
        withoutTransfer.setTransfer(new Transfer[] { TextTransfer.getInstance() });

        assertRejected("The point 100, 5 lies outside of label \"Drop here\" [" + ref(label) + "], which is 100 x 20 pixels. Nothing was done.", //$NON-NLS-1$ //$NON-NLS-2$
            () -> DragAndDrop.prepare(ActionTarget.of(a), ActionTarget.of(label), new Point(100, 5), DropOperations.DEFAULT));

        Table table = table(0, 250, 150, 60, 30);
        dropTarget(table, COPY_MOVE, "table", TextTransfer.getInstance()); //$NON-NLS-1$
        TableItem last = table.getItem(29);
        assertRejected(DragAndDrop.notVisible("row \"R30\" [" + ref(last) + "]", "table [" + ref(table) + "]"), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            () -> DragAndDrop.prepare(ActionTarget.of(a), ActionTarget.of(last), null, DropOperations.DEFAULT));
    }

    /**
     * A drop, that no control up to the shell takes, names the drop targets of
     * the shell.
     */
    @Test
    public void testNoDropTarget() {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        Label label = label(area, "Nothing", 10, 10); //$NON-NLS-1$
        assertRejected(DragAndDrop.noDropTarget("label \"Nothing\" [" + ref(label) + "]", new ArrayList<>()), //$NON-NLS-1$ //$NON-NLS-2$
            () -> DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(label), null, DropOperations.DEFAULT));

        Composite other = composite(200, 250, 100, 100);
        dropTarget(other, COPY_MOVE, "other", TextTransfer.getInstance(), FileTransfer.getInstance()); //$NON-NLS-1$
        assertRejected(
            "label \"Nothing\" [" + ref(label) + "] has no drop target, nor has any of its parents up to the shell: a drop there does " //$NON-NLS-1$ //$NON-NLS-2$
                + "nothing. Drop targets in this shell: composite [" + ref(other) + "] (TextTransfer, FileTransfer). Nothing was done.", //$NON-NLS-1$ //$NON-NLS-2$
            () -> DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(label), null, DropOperations.DEFAULT));
        assertTrue(events.isEmpty());
    }

    /**
     * Finding F1 of the iSphere tests: the hint label lies in a composite,
     * whose DropTarget has no transfer and only vetoes drops. Windows passes
     * the drop to it, and nothing happens: no event of the target, DragEnd with
     * DROP_NONE, and the result says why. The drag image is released.
     */
    @Test
    public void testVetoTargetWithoutTransfer() throws Exception {
        Tree tree = sourceTree(SWT.MULTI);
        DragSource dragSource = dragSource(tree, COPY_MOVE).dragSource;
        Composite mainArea = composite(200, 0, 300, 200);
        Label hint = label(mainArea, "Drag and drop sample data", 10, 10); //$NON-NLS-1$
        dropTarget(mainArea, DND.DROP_NONE, "mainArea"); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(hint), null, DropOperations.DEFAULT)
            .perform();

        assertEquals(
            "Nothing dropped: the drop target of composite [" + ref(mainArea) + "] (parent of label \"Drag and drop sample data\" [" + ref(hint) //$NON-NLS-1$ //$NON-NLS-2$
                + "]) accepts none of the transfer types of the drag source of tree [" + ref(tree) + "] (source: TextTransfer; target: none).", //$NON-NLS-1$ //$NON-NLS-2$
            result.getText());
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), "dragFinished NONE doit=false"), events); //$NON-NLS-1$ //$NON-NLS-2$
        assertReleased(dragSource);
    }

    /**
     * A target, that allows none of the operations of the source: no event of
     * the target.
     */
    @Test
    public void testNoCommonOperation() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        dropTarget(area, DND.DROP_LINK, "area", TextTransfer.getInstance()); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.DEFAULT)
            .perform();

        assertEquals("Nothing dropped: the drop target of composite [" + ref(area) + "] allows none of the operations of the drag source of tree [" //$NON-NLS-1$ //$NON-NLS-2$
            + ref(tree) + "] (source: COPY|MOVE; target: LINK).", result.getText()); //$NON-NLS-1$
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), "dragFinished NONE doit=false"), events); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A listener may refuse in dragEnter and accept in dragOver: dragOver comes
     * always.
     */
    @Test
    public void testEnterRefuses_overAccepts() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        target.onEnter = anEvent -> anEvent.detail = DND.DROP_NONE;
        target.onOver = anEvent -> anEvent.detail = DND.DROP_COPY;

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.DEFAULT)
            .perform();

        assertTrue(result.getText(), result.isDropped());
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), //$NON-NLS-1$
            "area dragEnter MOVE of COPY|MOVE text", //$NON-NLS-1$
            "area dragOver NONE of COPY|MOVE text", //$NON-NLS-1$
            "area dragLeave NONE", //$NON-NLS-1$
            "area dropAccept COPY of COPY|MOVE text", //$NON-NLS-1$
            "dragSetData text", //$NON-NLS-1$
            "area drop COPY of COPY|MOVE text data=A", //$NON-NLS-1$
            "dragFinished COPY doit=true"), events); //$NON-NLS-1$
    }

    /**
     * A refusal in dragOver: the target gets DragLeave instead of Drop, like
     * OLE does it, and the source DragEnd with DROP_NONE. The drag image is
     * released.
     */
    @Test
    public void testRefusedInDragOver() throws Exception {
        Tree tree = sourceTree(SWT.MULTI);
        DragSource dragSource = dragSource(tree, COPY_MOVE).dragSource;
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        target.onOver = anEvent -> anEvent.detail = DND.DROP_NONE;

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals(
            "Nothing dropped: the drop target of composite [" + ref(area) + "] refused the drop in dragOver (detail DROP_NONE) for COPY with " //$NON-NLS-1$ //$NON-NLS-2$
                + "TextTransfer.", //$NON-NLS-1$
            result.getText());
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), //$NON-NLS-1$
            "area dragEnter COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragOver COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragLeave NONE", //$NON-NLS-1$
            "dragFinished NONE doit=false"), events); //$NON-NLS-1$
        assertReleased(dragSource);

        events.clear();
        target.onEnter = anEvent -> anEvent.detail = DND.DROP_NONE;
        result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.DEFAULT).perform();
        assertEquals("Nothing dropped: the drop target of composite [" + ref(area) //$NON-NLS-1$
            + "] refused the drop in dragEnter and dragOver (detail DROP_NONE) for MOVE with TextTransfer.", result.getText()); //$NON-NLS-1$
    }

    /**
     * Keys, whose operation source and target do not allow together: the target
     * gets DROP_NONE and DragLeave, like from SWT, and the result names the
     * keys and the operations to try, unless the target chooses one itself.
     */
    @Test
    public void testKeysNotAllowed() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        DragSource dragSource = dragSource(tree, COPY_MOVE).dragSource;
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, DND.DROP_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals(
            "Nothing dropped: operation 'copy' (Ctrl) asks for COPY, but the drag source of tree [" + ref(tree) //$NON-NLS-1$
                + "] and the drop target of composite [" + ref(area) //$NON-NLS-1$
                + "] allow only MOVE together, and the target chose no other operation in dragEnter or dragOver. Try operation 'move'.", //$NON-NLS-1$
            result.getText());
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), //$NON-NLS-1$
            "area dragEnter NONE of MOVE text", //$NON-NLS-1$
            "area dragOver NONE of MOVE text", //$NON-NLS-1$
            "area dragLeave NONE", //$NON-NLS-1$
            "dragFinished NONE doit=false"), events); //$NON-NLS-1$
        assertReleased(dragSource);

        // Without a key a target without DROP_DEFAULT gets MOVE.
        Composite copyArea = composite(200, 250, 300, 100);
        dropTarget(copyArea, DND.DROP_COPY | DND.DROP_LINK, "copy area", TextTransfer.getInstance()); //$NON-NLS-1$
        result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(copyArea), null, DropOperations.DEFAULT).perform();
        assertEquals(
            "Nothing dropped: operation 'default' (no key) asks for MOVE, but the drag source of tree [" + ref(tree) //$NON-NLS-1$
                + "] and the drop target of composite [" + ref(copyArea) //$NON-NLS-1$
                + "] allow only COPY together, and the target chose no other operation in dragEnter or dragOver. Try operation 'copy'.", //$NON-NLS-1$
            result.getText());

        // A target, that chooses an allowed operation itself, takes the drop.
        events.clear();
        target.onEnter = anEvent -> anEvent.detail = DND.DROP_MOVE;
        result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();
        assertTrue(result.getText(), result.isDropped());
        assertEquals("dragFinished MOVE doit=true", events.get(events.size() - 1)); //$NON-NLS-1$
    }

    /**
     * A refusal in dropAccept: no data and no Drop; a refusal in drop: DragEnd
     * with DROP_NONE.
     */
    @Test
    public void testRefusedInDropAcceptAndInDrop() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        target.onAccept = anEvent -> anEvent.detail = DND.DROP_NONE;

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();
        assertEquals("Nothing dropped: the drop target of composite [" + ref(area) + "] refused the drop in dropAccept (detail DROP_NONE) for COPY " //$NON-NLS-1$ //$NON-NLS-2$
            + "with TextTransfer.", result.getText()); //$NON-NLS-1$
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), //$NON-NLS-1$
            "area dragEnter COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragOver COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragLeave NONE", //$NON-NLS-1$
            "area dropAccept COPY of COPY|MOVE text", //$NON-NLS-1$
            "dragFinished NONE doit=false"), events); //$NON-NLS-1$

        events.clear();
        target.onAccept = anEvent -> {
            // Accepted.
        };
        target.onDrop = anEvent -> anEvent.detail = DND.DROP_NONE;
        result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();
        assertEquals("Nothing dropped: the drop target of composite [" + ref(area) + "] refused the drop in drop (detail DROP_NONE) for COPY with " //$NON-NLS-1$ //$NON-NLS-2$
            + "TextTransfer.", result.getText()); //$NON-NLS-1$
        assertEquals("dragFinished NONE doit=false", events.get(events.size() - 1)); //$NON-NLS-1$
        assertEquals("area drop COPY of COPY|MOVE text data=A", events.get(events.size() - 2)); //$NON-NLS-1$
    }

    /**
     * A refusal in dragStart ends the drag without DragEnd, like SWT. In RDi
     * 9.6 the effect of a tree with SWT.MULTI may keep its drag image then,
     * like in the real RDi 9.6; since RDi 9.8 it makes none.
     */
    @Test
    public void testNotStarted() throws Exception {
        Tree tree = sourceTree(SWT.MULTI);
        Source source = dragSource(tree, COPY_MOVE);
        source.onStart = anEvent -> anEvent.doit = false;
        Composite area = composite(200, 0, 300, 200);
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals("Nothing dragged: the drag source of tree [" + ref(tree) + "] did not start the drag (doit false in dragStart).", //$NON-NLS-1$ //$NON-NLS-2$
            result.getText());
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0))), events); //$NON-NLS-1$
        assertReleasedExceptIn96(source.dragSource);
    }

    /**
     * A source, that refuses the data with doit false: the transfer gets none,
     * and the target gets Drop with DROP_NONE and no data, like from SWT, whose
     * GetData sends DragSetData again, when it fails.
     */
    @Test
    public void testDataRefused() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        Source source = dragSource(tree, COPY_MOVE);
        source.onSetData = anEvent -> anEvent.doit = false;
        Composite area = composite(200, 0, 300, 200);
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals("Nothing dropped: the drop target of composite [" + ref(area) + "] got no data for TextTransfer from the drag source of tree [" //$NON-NLS-1$ //$NON-NLS-2$
            + ref(tree) + "], and drop with DROP_NONE.", result.getText()); //$NON-NLS-1$
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), //$NON-NLS-1$
            "area dragEnter COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragOver COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragLeave NONE", //$NON-NLS-1$
            "area dropAccept COPY of COPY|MOVE text", //$NON-NLS-1$
            "dragSetData text", //$NON-NLS-1$
            "area drop NONE of COPY|MOVE text data=null", //$NON-NLS-1$
            "dragFinished NONE doit=false"), collapsed(events)); //$NON-NLS-1$
    }

    /**
     * A source, that leaves the data null: javaToNative of TextTransfer fails,
     * the exception leaves the reading of the data, and the target gets no
     * Drop, like from SWT; the source gets one DragEnd.
     */
    @Test
    public void testNoData() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        Source source = dragSource(tree, COPY_MOVE);
        source.data = () -> null;
        Composite area = composite(200, 0, 300, 200);
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals("Nothing dropped: reading the data of the drag source of tree [" + ref(tree) //$NON-NLS-1$
            + "] for TextTransfer failed with org.eclipse.swt.SWTException: Data does not have correct format for type; like in SWT, " //$NON-NLS-1$
            + "the drop target of composite [" + ref(area) + "] got no drop.", result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), //$NON-NLS-1$
            "area dragEnter COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragOver COPY of COPY|MOVE text", //$NON-NLS-1$
            "area dragLeave NONE", //$NON-NLS-1$
            "area dropAccept COPY of COPY|MOVE text", //$NON-NLS-1$
            "dragSetData text", //$NON-NLS-1$
            "dragFinished NONE doit=false"), collapsed(events)); //$NON-NLS-1$
    }

    /**
     * An exception of a listener of DragSetData without a handler of the
     * display, as in the SWT of RDi 9.6: it comes back out of the reading of
     * the data, like from SWT, and the result names it; the source gets one
     * DragEnd.
     */
    @Test
    public void testListenerExceptionInDragSetData() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        Source source = dragSource(tree, COPY_MOVE);
        source.data = () -> {
            throw new IllegalStateException("listener failed"); //$NON-NLS-1$
        };
        Composite area = composite(200, 0, 300, 200);
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals("Nothing dropped: reading the data of the drag source of tree [" + ref(tree) //$NON-NLS-1$
            + "] for TextTransfer failed with java.lang.IllegalStateException: listener failed; like in SWT, the drop target of composite [" //$NON-NLS-1$
            + ref(area) + "] got no drop.", result.getText()); //$NON-NLS-1$
        assertEquals("dragFinished NONE doit=false", events.get(events.size() - 1)); //$NON-NLS-1$
        assertEquals(1, events.stream().filter(anEvent -> anEvent.startsWith("dragFinished")).count()); //$NON-NLS-1$
    }

    /**
     * An exception of a listener of DragSetData under the handler of RDi 9.8:
     * ListenerFailures holds it, the conversion of the missing data fails then,
     * and the failure of the listener comes first.
     */
    @Test
    public void testListenerExceptionInDragSetData_withHandlerOfRdi98() throws Exception {
        Assume.assumeTrue("RDi 9.6 has no runtime exception handler", !SWT_OF_RDI_96); //$NON-NLS-1$
        Tree tree = sourceTree(SWT.NONE);
        Source source = dragSource(tree, COPY_MOVE);
        IllegalStateException failure = new IllegalStateException("listener failed"); //$NON-NLS-1$
        source.data = () -> {
            throw failure;
        };
        Composite area = composite(200, 0, 300, 200);
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$

        assertHeld(failure, DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY));
    }

    /**
     * A transfer, whose javaToNative returns without data on data null, like
     * EditorInputTransfer, with which Remote Systems drags: the target gets
     * Drop with DROP_NONE, like from SWT (finding 2.1 of the review).
     */
    @Test
    public void testSilentTransfer() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        Source source = dragSource(tree, COPY_MOVE);
        source.dragSource.setTransfer(new Transfer[] { EditorInputTransfer.getInstance() });
        source.data = () -> null;
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, COPY_MOVE, "area", EditorInputTransfer.getInstance()); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals(
            "Nothing dropped: the drop target of composite [" + ref(area) //$NON-NLS-1$
                + "] got no data for EditorInputTransfer from the drag source of tree [" + ref(tree) + "], and drop with DROP_NONE.", //$NON-NLS-1$ //$NON-NLS-2$
            result.getText());
        assertEquals("area drop NONE of COPY|MOVE other type data=null", events.get(events.size() - 2)); //$NON-NLS-1$
        assertNull(target.data);
    }

    /**
     * A listener of the target disposes the source in dragOver, and a listener
     * reads the data itself in dropAccept: the reference of the drop keeps the
     * IDataObject alive, the read gives null instead of going through freed
     * memory (finding 3.1 of the review), and the target gets Drop with
     * DROP_NONE - in every RDi, also in 9.6, whose DropTarget would fail with a
     * NullPointerException in Drop.
     */
    @Test
    public void testSourceDisposedDuringDrop() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        target.onOver = anEvent -> tree.dispose();
        target.onAccept = anEvent -> events.add("read " + nativeToJava(TextTransfer.getInstance(), anEvent.currentDataType)); //$NON-NLS-1$
        String treeRef = ref(tree);

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals("Nothing dropped: the drop target of composite [" + ref(area) + "] got no data for TextTransfer from the drag source of tree [" //$NON-NLS-1$ //$NON-NLS-2$
            + treeRef + "], and drop with DROP_NONE.", result.getText()); //$NON-NLS-1$
        assertEquals(Arrays.asList("area dropAccept COPY of COPY|MOVE text", //$NON-NLS-1$
            "read null", //$NON-NLS-1$
            "area drop NONE of COPY|MOVE text data=null"), events.subList(events.size() - 3, events.size())); //$NON-NLS-1$
    }

    /**
     * Calls the protected nativeToJava of a transfer, like a listener, that
     * reads the data itself.
     */
    private static Object nativeToJava(Transfer aTransfer, TransferData aType) {
        try {
            Method nativeToJava = Transfer.class.getDeclaredMethod("nativeToJava", TransferData.class); //$NON-NLS-1$
            nativeToJava.setAccessible(true);
            return nativeToJava.invoke(aTransfer, aType);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The COM objects of the DragSource stay as before the drop: the SWT of RDi
     * 9.6 has them from the constructor on, that of RDi 9.8 and 9.9 only during
     * a drag; a drop, that created them, frees them.
     */
    @Test
    public void testComObjectsAsBefore() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        Source source = dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        Field dataObject = DragSource.class.getDeclaredField("iDataObject"); //$NON-NLS-1$
        dataObject.setAccessible(true);
        Object before = dataObject.get(source.dragSource);
        assertEquals(SWT_OF_RDI_96, before != null);

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertTrue(result.getText(), result.isDropped());
        assertSame(before, dataObject.get(source.dragSource));
    }

    /**
     * The LocalSelectionTransfer of JFace: the target gets its selection from
     * its nativeToJava, whether the source left the data null, set another
     * object or refused with doit false; without a selection a Drop with
     * DROP_NONE.
     */
    @Test
    public void testLocalSelectionTransfer() throws Exception {
        LocalSelectionTransfer transfer = LocalSelectionTransfer.getTransfer();
        StructuredSelection selection = new StructuredSelection("A"); //$NON-NLS-1$
        try {
            Tree tree = sourceTree(SWT.NONE);
            Source source = dragSource(tree, COPY_MOVE);
            source.dragSource.setTransfer(new Transfer[] { transfer });
            source.onStart = anEvent -> transfer.setSelection(selection);
            source.data = () -> null;
            Composite area = composite(200, 0, 300, 200);
            Target target = dropTarget(area, COPY_MOVE, "area", transfer); //$NON-NLS-1$

            DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY)
                .perform();
            assertEquals("Dropped item \"A\" [" + ref(tree.getItem(0)) + "] of tree [" + ref(tree) + "] onto composite [" + ref(area) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + "] as COPY with LocalSelectionTransfer.", result.getText()); //$NON-NLS-1$
            assertSame(selection, target.data);

            source.data = () -> "other"; //$NON-NLS-1$
            target.data = null;
            result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();
            assertTrue(result.getText(), result.isDropped());
            assertSame(selection, target.data);

            // doit false, too (finding 2.2 of the review).
            source.onSetData = anEvent -> anEvent.doit = false;
            target.data = null;
            result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();
            assertTrue(result.getText(), result.isDropped());
            assertSame(selection, target.data);

            events.clear();
            source.onStart = anEvent -> transfer.setSelection(null);
            result = DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY).perform();
            assertEquals(
                "Nothing dropped: the drop target of composite [" + ref(area) //$NON-NLS-1$
                    + "] got no data for LocalSelectionTransfer from the drag source of tree [" + ref(tree) + "], and drop with DROP_NONE.", //$NON-NLS-1$ //$NON-NLS-2$
                result.getText());
            assertEquals("area drop NONE of COPY|MOVE other type data=null", events.get(events.size() - 2)); //$NON-NLS-1$
            assertEquals("dragFinished NONE doit=false", events.get(events.size() - 1)); //$NON-NLS-1$
        } finally {
            transfer.setSelection(null);
        }
    }

    /**
     * A selected item keeps the selection, so that several items, that
     * ui_select selected, are dragged; an item, that is not selected, is
     * selected like a press on it. The press has no MouseUp, and no event is
     * SWT.DragDetect. The drag image of the tree with SWT.MULTI is released.
     */
    @Test
    public void testSelectionOfTheSource() throws Exception {
        Tree tree = sourceTree(SWT.MULTI);
        DragSource dragSource = dragSource(tree, COPY_MOVE).dragSource;
        List<String> press = spy(tree, SWT.Activate, SWT.FocusIn, SWT.MouseDown, SWT.MouseUp, SWT.Selection, SWT.DragDetect);
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        TreeItem a = tree.getItem(0);
        TreeItem b = tree.getItem(1);
        TreeItem c = tree.getItem(2);
        tree.setSelection(new TreeItem[] { a, c });

        DragAndDrop.prepare(ActionTarget.of(c), ActionTarget.of(area), null, DropOperations.COPY).perform();
        assertEquals("A, C", target.data); //$NON-NLS-1$
        assertEquals(Arrays.asList(a, c), Arrays.asList(tree.getSelection()));
        assertEquals(Arrays.asList("Activate", "FocusIn", "MouseDown C"), press); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertReleased(dragSource);

        press.clear();
        DragAndDrop.prepare(ActionTarget.of(b), ActionTarget.of(area), null, DropOperations.COPY).perform();
        assertEquals("B", target.data); //$NON-NLS-1$
        assertEquals(Arrays.asList(b), Arrays.asList(tree.getSelection()));
        assertEquals(Arrays.asList("Activate", "FocusIn", "MouseDown B", "Selection B"), press); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertReleased(dragSource);
    }

    /**
     * A control source gets no event before DragStart: a MouseDown would let
     * StyledText start the drag loop of Windows with the real mouse (E1). It is
     * grabbed in the middle of its client area.
     */
    @Test
    public void testControlSource_noMouseDown() throws Exception {
        StyledText styledText = new StyledText(shell, SWT.BORDER);
        styledText.setBounds(0, 0, 150, 60);
        styledText.setText("Hello world"); //$NON-NLS-1$
        Source source = dragSource(styledText, COPY_MOVE);
        source.data = () -> "Hello"; //$NON-NLS-1$
        List<String> spied = spy(styledText, SWT.Activate, SWT.FocusIn, SWT.MouseDown, SWT.MouseUp, SWT.DragDetect);
        Composite area = composite(200, 0, 300, 200);
        dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$

        DragAndDrop.Result result = DragAndDrop.prepare(ActionTarget.of(styledText), ActionTarget.of(area), null, DropOperations.COPY).perform();

        assertEquals("Dropped styledtext [" + ref(styledText) + "] onto composite [" + ref(area) + "] as COPY with TextTransfer.", result.getText()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertTrue(spied.toString(), spied.isEmpty());
        Rectangle client = styledText.getClientArea();
        assertEquals("dragStart " + (client.x + client.width / 2) + "," + (client.y + client.height / 2), events.get(0)); //$NON-NLS-1$ //$NON-NLS-2$

        events.clear();
        source.onStart = anEvent -> anEvent.doit = false;
        result = DragAndDrop.prepare(ActionTarget.of(styledText), ActionTarget.of(area), null, DropOperations.COPY).perform();
        assertEquals("Nothing dragged: the drag source of styledtext [" + ref(styledText) + "] did not start the drag (doit false in dragStart). " //$NON-NLS-1$ //$NON-NLS-2$
            + "ui_drop grabs a control in its middle; a text editor, e.g., drags only, if its selection covers the middle.", result.getText()); //$NON-NLS-1$
        assertTrue(spied.toString(), spied.isEmpty());
    }

    /**
     * Without the runtime exception handler of the workbench of RDi 9.8 - like
     * in RDi 9.6 - the exception of a listener leaves the drop: after dragStart
     * nothing follows, like SWT; after a later listener the target gets
     * DragLeave, if it was entered and not left, and the source DragEnd exactly
     * once.
     */
    @Test
    public void testListenerException_withoutHandler() throws Exception {
        Tree tree = sourceTree(SWT.NONE);
        Source source = dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, COPY_MOVE, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        IllegalStateException failure = new IllegalStateException("listener failed"); //$NON-NLS-1$

        source.onStart = anEvent -> {
            throw failure;
        };
        assertFailsWith(failure, DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY));
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0))), events); //$NON-NLS-1$

        events.clear();
        source.onStart = anEvent -> {
            // Starts.
        };
        target.onEnter = anEvent -> {
            throw failure;
        };
        assertFailsWith(failure, DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY));
        assertEquals(Arrays.asList("dragStart " + middleOf(tree.getItem(0)), "area dragEnter COPY of COPY|MOVE text", "area dragLeave NONE", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "dragFinished NONE doit=false"), events); //$NON-NLS-1$

        events.clear();
        target.onEnter = anEvent -> {
            // Accepts.
        };
        target.onDrop = anEvent -> {
            throw failure;
        };
        assertFailsWith(failure, DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.COPY));
        assertEquals("area drop COPY of COPY|MOVE text data=A", events.get(events.size() - 2)); //$NON-NLS-1$
        assertEquals("dragFinished NONE doit=false", events.get(events.size() - 1)); //$NON-NLS-1$
        assertEquals(1, events.stream().filter(anEvent -> anEvent.startsWith("dragFinished")).count()); //$NON-NLS-1$
    }

    /**
     * With a runtime exception handler, that does not throw again, like that of
     * the workbench of RDi 9.8 and 9.9, ListenerFailures holds the exception,
     * notifyListeners returns, the detail stays as before the listener, and the
     * drop goes on like in RDi - also after an exception in dragStart. Only
     * since the SWT of RDi 9.8.
     */
    @Test
    public void testListenerException_withHandlerOfRdi98() throws Exception {
        Assume.assumeTrue("The SWT of RDi 9.6 has no runtime exception handler.", setRuntimeHandler((Consumer<RuntimeException>)anException -> { //$NON-NLS-1$
            // Like the workbench: not thrown again.
        }));
        Tree tree = sourceTree(SWT.NONE);
        Source source = dragSource(tree, COPY_MOVE);
        Composite area = composite(200, 0, 300, 200);
        Target target = dropTarget(area, COPY_MOVE_DEFAULT, "area", TextTransfer.getInstance()); //$NON-NLS-1$
        IllegalStateException failure = new IllegalStateException("listener failed"); //$NON-NLS-1$

        source.onStart = anEvent -> {
            throw failure;
        };
        target.onEnter = anEvent -> anEvent.detail = DND.DROP_COPY;
        assertHeld(failure, DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.DEFAULT));
        assertEquals("area drop COPY of COPY|MOVE text data=A", events.get(events.size() - 2)); //$NON-NLS-1$
        assertEquals("dragFinished COPY doit=true", events.get(events.size() - 1)); //$NON-NLS-1$

        events.clear();
        source.onStart = anEvent -> {
            // Starts.
        };
        target.onEnter = anEvent -> {
            anEvent.detail = DND.DROP_NONE;
            throw failure;
        };
        assertHeld(failure, DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.DEFAULT));
        assertEquals("area dragEnter DEFAULT of COPY|MOVE text", events.get(1)); //$NON-NLS-1$
        assertEquals("the detail before the listener counts", "area dragOver MOVE of COPY|MOVE text", events.get(2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("dragFinished MOVE doit=true", events.get(events.size() - 1)); //$NON-NLS-1$
    }

    private void assertFailsWith(RuntimeException aFailure, DragAndDrop aDrop) {
        try {
            aDrop.perform();
            fail("no exception"); //$NON-NLS-1$
        } catch (RuntimeException e) {
            assertSame(aFailure, e);
        }
    }

    private void assertHeld(RuntimeException aFailure, DragAndDrop aDrop) throws Exception {
        try {
            ListenerFailures.run(display, aDrop::perform);
            fail("not held"); //$NON-NLS-1$
        } catch (ListenerFailedException e) {
            assertSame(aFailure, e.getCause());
        }
    }

    private static void assertRejected(String aText, Rejectable aPrepare) {
        try {
            aPrepare.run();
            fail("not rejected: " + aText); //$NON-NLS-1$
        } catch (ActionRejectedException e) {
            assertEquals(aText, e.getMessage());
        }
    }

    /**
     * Checks, that the effect of a DragSource holds no drag image.
     */
    private static void assertReleased(DragSource aDragSource) throws Exception {
        Image image = heldImage(aDragSource);
        assertTrue("drag image not released", image == null || image.isDisposed()); //$NON-NLS-1$
    }

    /**
     * Checks, that the effect of a DragSource holds no drag image after a drag,
     * that did not start. In RDi 9.6 it may hold one, like in the real RDi 9.6,
     * until the next DragEnd; the test sends it.
     */
    private static void assertReleasedExceptIn96(DragSource aDragSource) throws Exception {
        if (!SWT_OF_RDI_96) {
            assertNull(heldImage(aDragSource));
            return;
        }
        Event end = DndEvents.create();
        end.doit = false;
        aDragSource.notifyListeners(DND.DragEnd, end);
        assertReleased(aDragSource);
    }

    private static Image heldImage(DragSource aDragSource) throws Exception {
        DragSourceEffect effect = aDragSource.getDragSourceEffect();
        Field field = effect.getClass().getDeclaredField("dragSourceImage"); //$NON-NLS-1$
        field.setAccessible(true);
        return (Image)field.get(effect);
    }

    private Tree sourceTree(int aStyle) {
        Tree tree = new Tree(shell, SWT.BORDER | aStyle);
        tree.setBounds(0, 0, 150, 200);
        for (String text : new String[] { "A", "B", "C" }) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            new TreeItem(tree, SWT.NONE).setText(text);
        }
        return tree;
    }

    private Table table(int anX, int aY, int aWidth, int aHeight, int aRows) {
        Table table = new Table(shell, SWT.BORDER | SWT.FULL_SELECTION);
        table.setBounds(anX, aY, aWidth, aHeight);
        for (int i = 1; i <= aRows; i++) {
            new TableItem(table, SWT.NONE).setText("R" + i); //$NON-NLS-1$
        }
        return table;
    }

    private Composite composite(int anX, int aY, int aWidth, int aHeight) {
        Composite composite = new Composite(shell, SWT.NONE);
        composite.setBounds(anX, aY, aWidth, aHeight);
        return composite;
    }

    private static Label label(Composite aParent, String aText, int anX, int aY) {
        Label label = new Label(aParent, SWT.NONE);
        label.setText(aText);
        label.setBounds(anX, aY, 100, 20);
        return label;
    }

    private Source dragSource(Control aControl, int aStyle) {
        DragSource dragSource = new DragSource(aControl, aStyle);
        dragSource.setTransfer(new Transfer[] { TextTransfer.getInstance() });
        Source source = new Source(dragSource, aControl);
        dragSource.addDragListener(source);
        return source;
    }

    private Target dropTarget(Control aControl, int aStyle, String aName, Transfer... aTransfers) {
        DropTarget dropTarget = new DropTarget(aControl, aStyle);
        dropTarget.setTransfer(aTransfers);
        Target target = new Target(aName);
        dropTarget.addDropListener(target);
        return target;
    }

    /**
     * Records the events of some types of a control, with the text of the item
     * of MouseDown and Selection.
     */
    private static List<String> spy(Control aControl, int... aTypes) {
        List<String> spied = new ArrayList<>();
        String[] names = { "Activate", "FocusIn", "MouseDown", "MouseUp", "Selection", "DragDetect" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$
        int[] types = { SWT.Activate, SWT.FocusIn, SWT.MouseDown, SWT.MouseUp, SWT.Selection, SWT.DragDetect };
        for (int type : aTypes) {
            for (int i = 0; i < types.length; i++) {
                if (types[i] == type) {
                    String name = names[i];
                    aControl.addListener(type,
                        anEvent -> spied.add(name + (anEvent.item instanceof Item ? " " + ((Item)anEvent.item).getText() : ""))); //$NON-NLS-1$ //$NON-NLS-2$
                }
            }
        }
        return spied;
    }

    /**
     * Returns the events without repetitions in a row: SWT sends DragSetData
     * again, when GetData fails.
     */
    private static List<String> collapsed(List<String> anEvents) {
        List<String> result = new ArrayList<>();
        for (String event : anEvents) {
            if (result.isEmpty() || !result.get(result.size() - 1).equals(event)) {
                result.add(event);
            }
        }
        return result;
    }

    /**
     * Returns the middle of a tree item in its tree, as DragStart gets it.
     */
    private static String middleOf(TreeItem anItem) {
        Rectangle bounds = anItem.getBounds();
        return (bounds.x + bounds.width / 2) + "," + (bounds.y + bounds.height / 2); //$NON-NLS-1$
    }

    /**
     * Returns a point in a control relative to the top left corner of its
     * bounds.
     */
    private static Point toBounds(Control aControl, Point aPoint) {
        Point onDisplay = aControl.toDisplay(aPoint);
        Rectangle bounds = aControl.getBounds();
        Point topLeft = aControl.getParent().toDisplay(bounds.x, bounds.y);
        return new Point(onDisplay.x - topLeft.x, onDisplay.y - topLeft.y);
    }

    private static String ref(Widget aWidget) {
        return WidgetRefs.of(aWidget);
    }

    private static String type(TransferData aType) {
        if (aType == null) {
            return "no type"; //$NON-NLS-1$
        }
        return TextTransfer.getInstance().isSupportedType(aType) ? "text" : "other type"; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String item(Widget anItem) {
        return anItem instanceof Item ? " at " + ((Item)anItem).getText() : ""; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private Object invoke(String aMethod) throws Exception {
        try {
            return Display.class.getMethod(aMethod).invoke(display);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Sets the runtime exception handler of the display.
     *
     * @return <code>false</code> in the SWT of RDi 9.6, which has none
     */
    private boolean setRuntimeHandler(Object aHandler) throws Exception {
        try {
            Display.class.getMethod("setRuntimeExceptionHandler", Consumer.class).invoke(display, aHandler); //$NON-NLS-1$
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    /**
     * Prepares a drop, that is rejected.
     */
    @FunctionalInterface
    private interface Rejectable {

        void run() throws ActionRejectedException;
    }

    /**
     * Records the events of a DragSource; the source gives the texts of the
     * selected items of a tree, or the text of another control.
     */
    private final class Source implements DragSourceListener {

        private final DragSource dragSource;
        private final Control control;
        private Consumer<DragSourceEvent> onStart = anEvent -> {
            // Starts.
        };
        private Supplier<Object> data;
        private Consumer<DragSourceEvent> onSetData = anEvent -> {
            // Gives the data.
        };

        Source(DragSource aDragSource, Control aControl) {
            dragSource = aDragSource;
            control = aControl;
            data = this::selectedText;
        }

        private Object selectedText() {
            Item[] selection;
            if (control instanceof Tree) {
                selection = ((Tree)control).getSelection();
            } else if (control instanceof Table) {
                selection = ((Table)control).getSelection();
            } else {
                return "text"; //$NON-NLS-1$
            }
            List<String> texts = new ArrayList<>();
            for (Item item : selection) {
                texts.add(item.getText());
            }
            return String.join(", ", texts); //$NON-NLS-1$
        }

        @Override
        public void dragStart(DragSourceEvent anEvent) {
            events.add("dragStart " + anEvent.x + "," + anEvent.y); //$NON-NLS-1$ //$NON-NLS-2$
            onStart.accept(anEvent);
        }

        @Override
        public void dragSetData(DragSourceEvent anEvent) {
            events.add("dragSetData " + type(anEvent.dataType)); //$NON-NLS-1$
            anEvent.data = data.get();
            onSetData.accept(anEvent);
        }

        @Override
        public void dragFinished(DragSourceEvent anEvent) {
            events.add("dragFinished " + DropOperations.describe(anEvent.detail) + " doit=" + anEvent.doit); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Records the events of a DropTarget and the point, the item and the data
     * of the last drop.
     */
    private final class Target implements DropTargetListener {

        private final String name;
        private Consumer<DropTargetEvent> onEnter = anEvent -> {
            // Accepts.
        };
        private Consumer<DropTargetEvent> onOver = anEvent -> {
            // Accepts.
        };
        private Consumer<DropTargetEvent> onAccept = anEvent -> {
            // Accepts.
        };
        private Consumer<DropTargetEvent> onDrop = anEvent -> {
            // Accepts.
        };
        private Point point;
        private Widget item;
        private Object data;

        Target(String aName) {
            name = aName;
        }

        private String fields(DropTargetEvent anEvent) {
            return DropOperations.describe(anEvent.detail) + " of " + DropOperations.describe(anEvent.operations) + " " //$NON-NLS-1$ //$NON-NLS-2$
                + type(anEvent.currentDataType) + item(anEvent.item);
        }

        @Override
        public void dragEnter(DropTargetEvent anEvent) {
            events.add(name + " dragEnter " + fields(anEvent)); //$NON-NLS-1$
            onEnter.accept(anEvent);
        }

        @Override
        public void dragLeave(DropTargetEvent anEvent) {
            events.add(name + " dragLeave " + DropOperations.describe(anEvent.detail) + item(anEvent.item)); //$NON-NLS-1$
        }

        @Override
        public void dragOperationChanged(DropTargetEvent anEvent) {
            events.add(name + " dragOperationChanged"); //$NON-NLS-1$
        }

        @Override
        public void dragOver(DropTargetEvent anEvent) {
            events.add(name + " dragOver " + fields(anEvent)); //$NON-NLS-1$
            onOver.accept(anEvent);
        }

        @Override
        public void drop(DropTargetEvent anEvent) {
            events.add(name + " drop " + fields(anEvent) + " data=" + anEvent.data); //$NON-NLS-1$ //$NON-NLS-2$
            point = new Point(anEvent.x, anEvent.y);
            item = anEvent.item;
            data = anEvent.data;
            onDrop.accept(anEvent);
        }

        @Override
        public void dropAccept(DropTargetEvent anEvent) {
            events.add(name + " dropAccept " + fields(anEvent)); //$NON-NLS-1$
            onAccept.accept(anEvent);
        }
    }
}
