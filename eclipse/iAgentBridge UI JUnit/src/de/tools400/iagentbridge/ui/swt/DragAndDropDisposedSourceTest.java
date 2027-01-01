/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.DragSourceAdapter;
import org.eclipse.swt.dnd.DragSourceEvent;
import org.eclipse.swt.dnd.DropTarget;
import org.eclipse.swt.dnd.DropTargetEvent;
import org.eclipse.swt.dnd.DropTargetListener;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.dnd.TransferData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import de.tools400.iagentbridge.ui.model.DropOperations;

/**
 * A listener of the target disposes the source during the drop, in dragEnter,
 * dragOver, dropAccept or drop, and a listener reads the data itself with
 * nativeToJava in the same or a later event, or nobody reads: the reference of
 * the drop keeps the IDataObject alive (finding 3.1 of the review: before, a
 * read went through freed COM memory and crashed the JVM in RDi 9.8 and 9.9),
 * and the target gets the same events as from the real DropTarget of SWT. The
 * disposed source gets no dragFinished, neither from SWT nor here, so only the
 * events of the target are compared. After a dispose in dragEnter or dragOver
 * the DropTarget of RDi 9.6 fails with a NullPointerException in its next
 * DragOver or Drop, which ui_drop does not copy: those cases are skipped there
 * with the reason.
 */
@RunWith(Parameterized.class)
public class DragAndDropDisposedSourceTest {

    /** The version of SWT of RDi 9.8 (3.119) is 4950, that of RDi 9.6 4630 */
    private static final boolean SWT_OF_RDI_96 = SWT.getVersion() < 4900;

    private final List<String> events = new ArrayList<>();
    private final String disposeIn;
    private final String readIn;
    private Display display;
    private boolean ownDisplay;
    private Tree tree;

    /**
     * Creates the test of a case.
     *
     * @param aName - the name of the case
     * @param aDisposeIn - the event, in which a listener disposes the source
     * @param aReadIn - the event, in which a listener reads the data, or
     *        <code>null</code>
     */
    public DragAndDropDisposedSourceTest(String aName, String aDisposeIn, String aReadIn) {
        disposeIn = aDisposeIn;
        readIn = aReadIn;
    }

    /**
     * The cases: the source disposed in an event, the data read in the same or
     * a later one, or not read.
     *
     * @return name, event of the dispose and of the read
     */
    @Parameters(name = "{0}")
    public static Collection<Object[]> cases() {
        List<String> order = Arrays.asList("dragEnter", "dragOver", "dropAccept", "drop"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        List<Object[]> cases = new ArrayList<>();
        for (int dispose = 0; dispose < order.size(); dispose++) {
            cases.add(new Object[] { "dispose in " + order.get(dispose) + ", no read", order.get(dispose), null }); //$NON-NLS-1$ //$NON-NLS-2$
            for (int read = Math.max(dispose, 1); read < order.size(); read++) {
                if (read > dispose || "drop".equals(order.get(read))) { //$NON-NLS-1$
                    cases.add(
                        new Object[] { "dispose in " + order.get(dispose) + ", read in " + order.get(read), order.get(dispose), order.get(read) }); //$NON-NLS-1$ //$NON-NLS-2$
                }
            }
        }
        return cases;
    }

    @Before
    public void setUp() throws Exception {
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        ActionTarget.setVisibilityTest(Control::getVisible);
    }

    @After
    public void tearDown() throws Exception {
        ActionTarget.setVisibilityTest(Control::isVisible);
        if (ownDisplay) {
            display.dispose();
        }
    }

    /**
     * DragAndDrop gives the target the same events as the real DropTarget, and
     * no read goes through freed COM memory.
     */
    @Test
    public void testLikeSwt() throws Exception {
        Assume.assumeTrue(
            "RDi 9.6: after a dispose in " + disposeIn //$NON-NLS-1$
                + " the DropTarget fails with a NullPointerException in its next DragOver or Drop, which ui_drop does not copy", //$NON-NLS-1$
            !SWT_OF_RDI_96 || "dropAccept".equals(disposeIn) || "drop".equals(disposeIn)); //$NON-NLS-1$ //$NON-NLS-2$

        List<String> real = drop(true);
        List<String> own = drop(false);

        assertEquals(real, own);
    }

    /**
     * Drops once, through the real DropTarget or through DragAndDrop, and
     * returns the events of the target.
     */
    private List<String> drop(boolean aReal) throws Exception {
        events.clear();
        Shell shell = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
        try {
            shell.setBounds(-5000, -5000, 600, 400);
            tree = new Tree(shell, SWT.BORDER);
            tree.setBounds(0, 0, 150, 200);
            new TreeItem(tree, SWT.NONE).setText("A"); //$NON-NLS-1$
            DragSource source = new DragSource(tree, DND.DROP_COPY | DND.DROP_MOVE);
            source.setTransfer(new Transfer[] { TextTransfer.getInstance() });
            source.addDragListener(new DragSourceAdapter() {

                @Override
                public void dragSetData(DragSourceEvent anEvent) {
                    events.add("dragSetData"); //$NON-NLS-1$
                    anEvent.data = "A"; //$NON-NLS-1$
                }
            });
            Composite area = new Composite(shell, SWT.NONE);
            area.setBounds(200, 0, 300, 200);
            DropTarget target = new DropTarget(area, DND.DROP_COPY | DND.DROP_MOVE);
            target.setTransfer(new Transfer[] { TextTransfer.getInstance() });
            target.addDropListener(new Target());
            if (aReal) {
                DragAndDropLikeSwtTest.realDrop(source, target, area.toDisplay(150, 100));
            } else {
                DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.DEFAULT).perform();
            }
            List<String> result = new ArrayList<>();
            for (String event : events) {
                if (result.isEmpty() || !result.get(result.size() - 1).equals(event)) {
                    result.add(event);
                }
            }
            return result;
        } finally {
            shell.dispose();
        }
    }

    /**
     * Records the events of the target, disposes the source and reads the data
     * in the events of the case.
     */
    private final class Target implements DropTargetListener {

        private void hooks(String anEvent, DropTargetEvent aDropEvent) {
            if (anEvent.equals(disposeIn)) {
                events.add("dispose source in " + anEvent); //$NON-NLS-1$
                tree.dispose();
            }
            if (anEvent.equals(readIn)) {
                events.add("read in " + anEvent + ": " + read(aDropEvent)); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }

        private String read(DropTargetEvent anEvent) {
            try {
                Method nativeToJava = Transfer.class.getDeclaredMethod("nativeToJava", TransferData.class); //$NON-NLS-1$
                nativeToJava.setAccessible(true);
                return DragAndDropLikeSwtTest.format(nativeToJava.invoke(TextTransfer.getInstance(), anEvent.currentDataType));
            } catch (InvocationTargetException e) {
                return "failed with " + e.getCause(); //$NON-NLS-1$
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private String fields(DropTargetEvent anEvent) {
            return DropOperations.describe(anEvent.detail) + " of " + DropOperations.describe(anEvent.operations); //$NON-NLS-1$
        }

        @Override
        public void dragEnter(DropTargetEvent anEvent) {
            events.add("dragEnter " + fields(anEvent)); //$NON-NLS-1$
            hooks("dragEnter", anEvent); //$NON-NLS-1$
        }

        @Override
        public void dragLeave(DropTargetEvent anEvent) {
            events.add("dragLeave " + DropOperations.describe(anEvent.detail)); //$NON-NLS-1$
        }

        @Override
        public void dragOperationChanged(DropTargetEvent anEvent) {
            events.add("dragOperationChanged " + fields(anEvent)); //$NON-NLS-1$
        }

        @Override
        public void dragOver(DropTargetEvent anEvent) {
            events.add("dragOver " + fields(anEvent)); //$NON-NLS-1$
            hooks("dragOver", anEvent); //$NON-NLS-1$
        }

        @Override
        public void dropAccept(DropTargetEvent anEvent) {
            events.add("dropAccept " + fields(anEvent)); //$NON-NLS-1$
            hooks("dropAccept", anEvent); //$NON-NLS-1$
        }

        @Override
        public void drop(DropTargetEvent anEvent) {
            events.add("drop " + fields(anEvent) + " data=" + DragAndDropLikeSwtTest.format(anEvent.data)); //$NON-NLS-1$ //$NON-NLS-2$
            hooks("drop", anEvent); //$NON-NLS-1$
        }
    }
}
