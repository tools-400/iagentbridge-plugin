/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import org.eclipse.jface.util.LocalSelectionTransfer;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.DragSourceEvent;
import org.eclipse.swt.dnd.DragSourceListener;
import org.eclipse.swt.dnd.DropTarget;
import org.eclipse.swt.dnd.DropTargetEvent;
import org.eclipse.swt.dnd.DropTargetListener;
import org.eclipse.swt.dnd.FileTransfer;
import org.eclipse.swt.dnd.HTMLTransfer;
import org.eclipse.swt.dnd.ImageTransfer;
import org.eclipse.swt.dnd.RTFTransfer;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.dnd.TransferData;
import org.eclipse.swt.dnd.URLTransfer;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.ui.part.EditorInputTransfer;
import org.eclipse.ui.part.PluginTransfer;
import org.eclipse.ui.part.PluginTransferData;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import de.tools400.iagentbridge.ui.model.DropOperations;

/**
 * The data of a drop like from SWT: for every transfer, that RDi uses, and
 * every way of dragSetData - doit false, data null, valid data, data of another
 * type, and valid data, that a listener of the target reads itself with
 * nativeToJava in dragOver - the same drop once through the real DropTarget of
 * SWT and once through DragAndDrop, whose events from dragEnter to drop and
 * whose operation at the end must be the same. The real DropTarget gets its
 * package private COM callbacks DragEnter, DragOver, Drop and DragLeave with
 * the real IDataObject of the DragSource, as OLE calls them in DoDragDrop;
 * DoDragDrop itself is not called, so dragStart and dragFinished are not
 * compared. Without DragDetect and without the mouse, in a shell, that is never
 * shown. A transfer, that the test cannot create - ResourceTransfer needs a
 * workspace, the class path may lack the transfers of org.eclipse.ui.ide or, in
 * RDi 9.8, reject their signers, RDi 9.9 has no LocalSelectionTransfer of the
 * navigator - is skipped with the reason, never passed.
 */
@RunWith(Parameterized.class)
public class DragAndDropLikeSwtTest {

    private static final String SELECTION = "SEL"; //$NON-NLS-1$
    private static final String VALID = "valid data"; //$NON-NLS-1$
    private static final String READ_IN_DRAG_OVER = "read in dragOver"; //$NON-NLS-1$

    private final List<String> events = new ArrayList<>();
    private final Kind kind;
    private final String variant;
    private Display display;
    private boolean ownDisplay;
    private File file;
    private Object sourceData;
    private boolean sourceDoit;
    private Transfer readTransfer;

    /**
     * Creates the test of a transfer and a way of dragSetData.
     *
     * @param aName - the name of the case
     * @param aKind - the transfer
     * @param aVariant - the way of dragSetData
     */
    public DragAndDropLikeSwtTest(String aName, Kind aKind, String aVariant) {
        kind = aKind;
        variant = aVariant;
    }

    /**
     * The cases: every transfer with every way of dragSetData.
     *
     * @return name, transfer and way
     */
    @Parameters(name = "{0}")
    public static Collection<Object[]> cases() {
        List<Object[]> cases = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            for (String variant : new String[] { "doit false", "data null", VALID, "other type", READ_IN_DRAG_OVER }) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                if (kind.valid != null || !(VALID.equals(variant) || READ_IN_DRAG_OVER.equals(variant))) {
                    cases.add(new Object[] { kind + " / " + variant, kind, variant }); //$NON-NLS-1$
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
        file = File.createTempFile("dnd", ".txt"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @After
    public void tearDown() throws Exception {
        LocalSelectionTransfer.getTransfer().setSelection(null);
        ActionTarget.setVisibilityTest(Control::isVisible);
        file.delete();
        if (ownDisplay) {
            display.dispose();
        }
    }

    /**
     * DragAndDrop gives the target the same events and the same data, and ends
     * with the same operation, as the real DropTarget of SWT.
     */
    @Test
    public void testLikeSwt() throws Exception {
        Transfer transfer = kind.load();

        List<String> real = new ArrayList<>();
        String realOperation = drop(transfer, true, real);
        List<String> own = new ArrayList<>();
        String ownOperation = drop(transfer, false, own);

        assertEquals(real, own);
        assertEquals(realOperation, ownOperation);
    }

    /**
     * Drops once, through the real DropTarget or through DragAndDrop.
     *
     * @return the operation at the end: the effect of the real Drop, or the
     *         detail of dragFinished
     */
    private String drop(Transfer aTransfer, boolean aReal, List<String> anEvents) throws Exception {
        events.clear();
        kind.prepare();
        sourceData = data();
        sourceDoit = !"doit false".equals(variant); //$NON-NLS-1$
        readTransfer = READ_IN_DRAG_OVER.equals(variant) ? aTransfer : null;
        Shell shell = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
        try {
            shell.setBounds(-5000, -5000, 600, 400);
            Tree tree = new Tree(shell, SWT.BORDER);
            tree.setBounds(0, 0, 150, 200);
            new TreeItem(tree, SWT.NONE).setText("A"); //$NON-NLS-1$
            DragSource source = new DragSource(tree, DND.DROP_COPY | DND.DROP_MOVE);
            source.setTransfer(new Transfer[] { aTransfer });
            source.addDragListener(new Source());
            Composite area = new Composite(shell, SWT.NONE);
            area.setBounds(200, 0, 300, 200);
            DropTarget target = new DropTarget(area, DND.DROP_COPY | DND.DROP_MOVE);
            target.setTransfer(new Transfer[] { aTransfer });
            target.addDropListener(new Target());

            String operation;
            if (aReal) {
                operation = realDrop(source, target, area.toDisplay(150, 100));
            } else {
                DragAndDrop.prepare(ActionTarget.of(tree.getItem(0)), ActionTarget.of(area), null, DropOperations.DEFAULT).perform();
                operation = "no dragFinished"; //$NON-NLS-1$
                for (String event : events) {
                    if (event.startsWith("dragFinished ")) { //$NON-NLS-1$
                        operation = event.substring("dragFinished ".length()); //$NON-NLS-1$
                    }
                }
            }
            for (String event : events) {
                boolean repeated = !anEvents.isEmpty() && anEvents.get(anEvents.size() - 1).equals(event);
                if (!repeated && !event.startsWith("dragStart") && !event.startsWith("dragFinished ")) { //$NON-NLS-1$ //$NON-NLS-2$
                    anEvents.add(event);
                }
            }
            return operation;
        } finally {
            shell.dispose();
        }
    }

    private Object data() {
        if ("data null".equals(variant)) { //$NON-NLS-1$
            return null;
        }
        if ("other type".equals(variant)) { //$NON-NLS-1$
            return Integer.valueOf(42);
        }
        return kind.valid == null ? null : kind.valid.apply(file);
    }

    /**
     * Drops through the real DropTarget, like OLE within DoDragDrop: DragEnter,
     * DragOver; released with DROPEFFECT_NONE DragLeave, else Drop. The effects
     * go in and out through a pointer, as with OLE.
     *
     * @return the operation of the effect at the end
     */
    static String realDrop(DragSource aSource, DropTarget aTarget, Point aPoint) throws Exception {
        Field dataObject = DragSource.class.getDeclaredField("iDataObject"); //$NON-NLS-1$
        dataObject.setAccessible(true);
        boolean created = dataObject.get(aSource) == null;
        if (created) {
            invoke(DragSource.class, "createCOMInterfaces", aSource); //$NON-NLS-1$
        }
        Object comObject = dataObject.get(aSource);
        long pDataObject = ((Long)comObject.getClass().getMethod("getAddress").invoke(comObject)).longValue(); //$NON-NLS-1$

        Class<?> os = Class.forName("org.eclipse.swt.internal.win32.OS"); //$NON-NLS-1$
        Method toNative = os.getMethod("MoveMemory", long.class, int[].class, int.class); //$NON-NLS-1$
        Method fromNative = os.getMethod("MoveMemory", int[].class, long.class, int.class); //$NON-NLS-1$
        long pEffect = ((Number)os.getMethod("GlobalAlloc", int.class, int.class).invoke(null, Integer.valueOf(0x40), Integer.valueOf(4))) //$NON-NLS-1$
            .longValue();
        Integer sourceEffects = Integer.valueOf(DND.DROP_COPY | DND.DROP_MOVE);
        Integer keys = Integer.valueOf(0x1);
        Integer x = Integer.valueOf(aPoint.x);
        Integer y = Integer.valueOf(aPoint.y);
        Long effectPointer = Long.valueOf(pEffect);
        Integer four = Integer.valueOf(4);
        try {
            toNative.invoke(null, effectPointer, new int[] { sourceEffects.intValue() }, four);
            method("DragEnter", long.class, int.class, int.class, int.class, long.class).invoke(aTarget, Long.valueOf(pDataObject), keys, x, y, //$NON-NLS-1$
                effectPointer);
            toNative.invoke(null, effectPointer, new int[] { sourceEffects.intValue() }, four);
            method("DragOver", int.class, int.class, int.class, long.class).invoke(aTarget, keys, x, y, effectPointer); //$NON-NLS-1$
            int[] effect = new int[1];
            fromNative.invoke(null, effect, effectPointer, four);
            if (effect[0] == 0) {
                method("DragLeave").invoke(aTarget); //$NON-NLS-1$
                return DropOperations.describe(DropOperations.NONE);
            }
            toNative.invoke(null, effectPointer, new int[] { sourceEffects.intValue() }, four);
            try {
                method("Drop", long.class, int.class, int.class, int.class, long.class).invoke(aTarget, Long.valueOf(pDataObject), //$NON-NLS-1$
                    Integer.valueOf(0), x, y, effectPointer);
            } catch (InvocationTargetException e) {
                // SWT lets an exception of the conversion leave Drop: no drop.
                return DropOperations.describe(DropOperations.NONE);
            }
            fromNative.invoke(null, effect, effectPointer, four);
            return DropOperations.describe(effect[0] & (DropOperations.COPY | DropOperations.MOVE | DropOperations.LINK));
        } finally {
            os.getMethod("GlobalFree", long.class).invoke(null, effectPointer); //$NON-NLS-1$
            if (created) {
                invoke(DragSource.class, "releaseCOMInterfaces", aSource); //$NON-NLS-1$
            }
        }
    }

    private static Method method(String aName, Class<?>... aTypes) throws NoSuchMethodException {
        Method method = DropTarget.class.getDeclaredMethod(aName, aTypes);
        method.setAccessible(true);
        return method;
    }

    private static void invoke(Class<?> aClass, String aName, Object anObject) throws Exception {
        Method method = aClass.getDeclaredMethod(aName);
        method.setAccessible(true);
        method.invoke(anObject);
    }

    /**
     * Describes the data of a drop, so that a copy compares equal.
     */
    static String format(Object anObject) {
        if (anObject instanceof String[]) {
            return Arrays.toString((String[])anObject);
        }
        if (anObject instanceof ImageData) {
            return "ImageData " + ((ImageData)anObject).width + "x" + ((ImageData)anObject).height; //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (anObject instanceof PluginTransferData) {
            PluginTransferData data = (PluginTransferData)anObject;
            return "PluginTransferData " + data.getExtensionId() + " " + Arrays.toString(data.getData()); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return String.valueOf(anObject);
    }

    /**
     * The transfers, that RDi uses, with valid data, where a test can make
     * them.
     */
    enum Kind {

        TEXT (() -> TextTransfer.getInstance(), aFile -> "A"), //$NON-NLS-1$
        RTF (() -> RTFTransfer.getInstance(), aFile -> "{\\rtf1 A}"), //$NON-NLS-1$
        HTML (() -> HTMLTransfer.getInstance(), aFile -> "<b>A</b>"), //$NON-NLS-1$
        URL (() -> URLTransfer.getInstance(), aFile -> "http://example.com/"), //$NON-NLS-1$
        FILE (() -> FileTransfer.getInstance(), aFile -> new String[] { aFile.getAbsolutePath() }),
        IMAGE (() -> ImageTransfer.getInstance(), aFile -> new ImageData(2, 2, 24, new PaletteData(0xFF, 0xFF00, 0xFF0000))),
        LOCAL_SELECTION (() -> LocalSelectionTransfer.getTransfer(), aFile -> new StructuredSelection(SELECTION)),
        LOCAL_SELECTION_EMPTY (() -> LocalSelectionTransfer.getTransfer(), aFile -> new StructuredSelection(SELECTION)),
        PLUGIN (() -> PluginTransfer.getInstance(), aFile -> new PluginTransferData("x.y", new byte[] { 1, 2 })), //$NON-NLS-1$
        EDITOR_INPUT (() -> EditorInputTransfer.getInstance(), null),
        MARKER (() -> instance("org.eclipse.ui.part.MarkerTransfer"), null), //$NON-NLS-1$
        RESOURCE (() -> instance("org.eclipse.ui.part.ResourceTransfer"), null), //$NON-NLS-1$
        NAVIGATOR_LOCAL_SELECTION (
            () -> instance("org.eclipse.ui.views.navigator.LocalSelectionTransfer"), //$NON-NLS-1$
            aFile -> new StructuredSelection(SELECTION));

        private final Supplier<Transfer> transfer;
        private final Function<File, Object> valid;

        Kind(Supplier<Transfer> aTransfer, Function<File, Object> aValid) {
            transfer = aTransfer;
            valid = aValid;
        }

        /**
         * Returns the transfer, or skips the test, if it cannot create it.
         */
        Transfer load() {
            try {
                return transfer.get();
            } catch (RuntimeException | LinkageError e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                Assume.assumeTrue("The test cannot create the transfer here: " + cause, false); //$NON-NLS-1$
                return null;
            }
        }

        /**
         * Sets the selection of LocalSelectionTransfer, which its source sets
         * in dragStart.
         */
        void prepare() {
            boolean selection = this == LOCAL_SELECTION || this == NAVIGATOR_LOCAL_SELECTION;
            LocalSelectionTransfer.getTransfer().setSelection(selection ? new StructuredSelection(SELECTION) : null);
        }

        private static Transfer instance(String aClass) {
            try {
                return (Transfer)Class.forName(aClass).getMethod("getInstance").invoke(null); //$NON-NLS-1$
            } catch (InvocationTargetException e) {
                throw new IllegalStateException(e.getCause());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /**
     * Records the events of the DragSource and gives the data of the case.
     */
    private final class Source implements DragSourceListener {

        @Override
        public void dragStart(DragSourceEvent anEvent) {
            events.add("dragStart"); //$NON-NLS-1$
        }

        @Override
        public void dragSetData(DragSourceEvent anEvent) {
            events.add("dragSetData doit=" + anEvent.doit); //$NON-NLS-1$
            anEvent.data = sourceData;
            anEvent.doit = sourceDoit;
        }

        @Override
        public void dragFinished(DragSourceEvent anEvent) {
            events.add("dragFinished " + DropOperations.describe(anEvent.detail)); //$NON-NLS-1$
        }
    }

    /**
     * Records the events of the DropTarget with their operations and the data
     * of the drop.
     */
    private final class Target implements DropTargetListener {

        private String fields(DropTargetEvent anEvent) {
            return DropOperations.describe(anEvent.detail) + " of " + DropOperations.describe(anEvent.operations); //$NON-NLS-1$
        }

        @Override
        public void dragEnter(DropTargetEvent anEvent) {
            events.add("dragEnter " + fields(anEvent)); //$NON-NLS-1$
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
            if (readTransfer != null) {
                events.add("read in dragOver: " + read(anEvent)); //$NON-NLS-1$
            }
        }

        /**
         * Reads the data of the event like a listener, that calls nativeToJava
         * itself.
         */
        private String read(DropTargetEvent anEvent) {
            try {
                Method nativeToJava = Transfer.class.getDeclaredMethod("nativeToJava", TransferData.class); //$NON-NLS-1$
                nativeToJava.setAccessible(true);
                return format(nativeToJava.invoke(readTransfer, anEvent.currentDataType));
            } catch (InvocationTargetException e) {
                return "failed with " + e.getCause(); //$NON-NLS-1$
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public void dropAccept(DropTargetEvent anEvent) {
            events.add("dropAccept " + fields(anEvent)); //$NON-NLS-1$
        }

        @Override
        public void drop(DropTargetEvent anEvent) {
            events.add("drop " + fields(anEvent) + " data=" + format(anEvent.data)); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }
}
