/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.function.Consumer;

import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.DragSourceAdapter;
import org.eclipse.swt.dnd.DragSourceEvent;
import org.eclipse.swt.dnd.DropTarget;
import org.eclipse.swt.dnd.DropTargetAdapter;
import org.eclipse.swt.dnd.DropTargetEvent;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.swt.ActionTarget;
import de.tools400.iagentbridge.ui.swt.WidgetRefs;

/**
 * The tool ui_drop: its arguments, the arguments for the journal with the
 * target as an object, and the results of a drop, of a refusal and of a
 * listener, that failed, through execute() in a shell outside of the screen,
 * that is never shown. The test lies in the package of the tools, because it
 * calls their package visible method execute() and the request.
 */
public class UiDropToolTest {

    private static final String ONLY_RESULT = ",\"snapshot\":false,\"keepDialogsBehind\":false}"; //$NON-NLS-1$

    private Display display;
    private boolean ownDisplay;
    private Shell shell;
    private Object runtimeHandler;
    private Tree tree;
    private Composite area;
    private Label label;

    @Before
    public void setUp() throws Exception {
        AbstractUiTool.takePendingFailures();
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        runtimeHandler = getRuntimeHandler();
        shell = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
        shell.setText("DnD"); //$NON-NLS-1$
        shell.setBounds(-5000, -5000, 600, 400);
        ActionTarget.setVisibilityTest(Control::getVisible);

        tree = new Tree(shell, SWT.BORDER);
        tree.setBounds(0, 0, 150, 200);
        new TreeItem(tree, SWT.NONE).setText("A"); //$NON-NLS-1$
        DragSource source = new DragSource(tree, DND.DROP_COPY | DND.DROP_MOVE);
        source.setTransfer(new Transfer[] { TextTransfer.getInstance() });
        source.addDragListener(new DragSourceAdapter() {

            @Override
            public void dragSetData(DragSourceEvent anEvent) {
                anEvent.data = "A"; //$NON-NLS-1$
            }
        });

        area = new Composite(shell, SWT.NONE);
        area.setBounds(200, 0, 300, 200);
        label = new Label(area, SWT.NONE);
        label.setText("Drop here"); //$NON-NLS-1$
        label.setBounds(10, 10, 100, 20);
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
        AbstractUiTool.takePendingFailures();
    }

    @Test
    public void testInvalidArguments() {
        String[][] cases = { { "{\"target\":\"w2\"}", "Argument 'ref' is missing." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\"}", "Argument 'target' is missing." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"target\":\" \"}", "Argument 'target' is missing." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"target\":\"w2\",\"x\":3}", "Give both 'x' and 'y' or none." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"target\":\"w2\",\"y\":3}", "Give both 'x' and 'y' or none." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"target\":\"w2\",\"x\":-1,\"y\":3}", "Argument 'x' must be at least 0." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"target\":\"w2\",\"x\":1,\"y\":2.5}", "Argument 'y' must be an integer." }, //$NON-NLS-1$ //$NON-NLS-2$
            { "{\"ref\":\"w1\",\"target\":\"w2\",\"operation\":\"Copy\"}", "Argument 'operation' must be 'default' (no key), 'move' (Shift), " //$NON-NLS-1$ //$NON-NLS-2$
                + "'copy' (Ctrl) or 'link' (Ctrl+Shift), not 'Copy'." } }; //$NON-NLS-1$
        for (String[] invalid : cases) {
            try {
                UiDropTool.Request.parse(arguments(invalid[0]));
                fail("accepted: " + invalid[0]); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(invalid[0], invalid[1], e.getMessage());
            }
        }
        UiDropTool.Request.parse(arguments("{\"ref\":\"w1\",\"target\":\"w2\",\"x\":0,\"y\":0,\"operation\":\"link\"}")); //$NON-NLS-1$
    }

    @Test
    public void testSchema() {
        JsonObject schema = new UiDropTool().getToolSchema();
        assertEquals("[\"ref\",\"target\"]", schema.getAsJsonArray("required").toString()); //$NON-NLS-1$ //$NON-NLS-2$
        JsonArray operations = schema.getAsJsonObject("properties").getAsJsonObject("operation").getAsJsonArray("enum"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("[\"default\",\"move\",\"copy\",\"link\"]", operations.toString()); //$NON-NLS-1$
        assertEquals("ui_drop", new UiDropTool().getName()); //$NON-NLS-1$
        assertTrue(new UiDropTool().getDescription().contains("A drop into Remote Systems copies or moves objects on the IBM i.")); //$NON-NLS-1$
    }

    /**
     * The journal gets the target as an object in place of its reference; the
     * other arguments stay, 'snapshot' does not go into the journal.
     */
    @Test
    public void testForJournal() {
        JsonObject target = arguments("{\"scope\":\"shell(\\\"DnD\\\").bot()\",\"locator\":\"label(\\\"Drop here\\\")\"}"); //$NON-NLS-1$
        assertEquals(
            "{\"ref\":\"w1\",\"target\":{\"scope\":\"shell(\\\"DnD\\\").bot()\",\"locator\":\"label(\\\"Drop here\\\")\"},\"x\":3,\"y\":4," //$NON-NLS-1$
                + "\"operation\":\"copy\"}", //$NON-NLS-1$
            UiDropTool.Request.parse(arguments("{\"ref\":\"w1\",\"target\":\"w2\",\"x\":3,\"y\":4,\"operation\":\"copy\",\"snapshot\":false}")) //$NON-NLS-1$
                .forJournal(target));
    }

    /**
     * A drop on the label, whose parent takes it: the result names it, the
     * journal has the source with its locator and the target as an object.
     */
    @Test
    public void testDrop() throws Exception {
        addDropTarget(null);

        McpToolResult result = drop();

        assertFalse(result.getText(), result.isError());
        JournalEntry entry = lastEntry();
        assertEquals(
            "journal #" + entry.getNumber() + "\nDropped item \"A\" [" + ref(tree.getItem(0)) + "] of tree [" + ref(tree) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + "] onto label \"Drop here\" [" + ref(label) + "]: its parent composite [" + ref(area) + "] took it as MOVE with TextTransfer.", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            result.getText());
        assertEquals(JournalEntry.OK, entry.getResult());
        assertEquals("ui_drop", entry.getTool()); //$NON-NLS-1$
        assertEquals("tree()", entry.getLocator()); //$NON-NLS-1$
        assertEquals(
            "{\"ref\":\"" + ref(tree.getItem(0)) + "\",\"target\":{\"scope\":\"shell(\\\"DnD\\\").bot()\",\"locator\":\"label(\\\"Drop here\\\")\"}}", //$NON-NLS-1$ //$NON-NLS-2$
            entry.getArguments());
    }

    /**
     * A refused drop is an error after the journal, like ui_menu with a
     * disabled command: the step fails in ui_replay and in the JUnit runner.
     */
    @Test
    public void testRefused() throws Exception {
        addDropTarget(anEvent -> anEvent.detail = DND.DROP_NONE);

        McpToolResult result = drop();

        assertTrue(result.getText(), result.isError());
        JournalEntry entry = lastEntry();
        assertEquals(
            "journal #" + entry.getNumber() + "\nNothing dropped: the drop target of composite [" + ref(area) + "] (parent of label " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + "\"Drop here\" [" + ref(label) + "]) refused the drop in dragOver (detail DROP_NONE) for MOVE with TextTransfer.", //$NON-NLS-1$ //$NON-NLS-2$
            result.getText());
        assertTrue(entry.getResult(), entry.getResult().startsWith("de.tools400.iagentbridge.ui.swt.ActionRejectedException: Nothing dropped")); //$NON-NLS-1$
    }

    /**
     * A drop, that no control takes, is rejected before the journal: nothing
     * was done.
     */
    @Test
    public void testNoDropTarget() throws Exception {
        int entries = AbstractUiTool.getJournal().getEntries().size();

        McpToolResult result = drop();

        assertTrue(result.getText(), result.isError());
        assertTrue(result.getText(), result.getText().startsWith("label \"Drop here\" [" + ref(label) + "] has no drop target")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(entries, AbstractUiTool.getJournal().getEntries().size());
    }

    /**
     * A listener, that fails: in the SWT of RDi 9.6 the exception leaves the
     * drop and the result names it after the journal, like for every action;
     * since RDi 9.8 ListenerFailures holds it under the handler of the
     * workbench, the drop goes on, and the result says, that a listener failed.
     */
    @Test
    public void testListenerException() throws Exception {
        boolean handlerOfRdi98 = setRuntimeHandler((Consumer<RuntimeException>)anException -> {
            // Like the workbench: not thrown again.
        });
        IllegalStateException failure = new IllegalStateException("listener failed"); //$NON-NLS-1$
        addDropTarget(anEvent -> {
            throw failure;
        });

        McpToolResult result = drop();

        assertTrue(result.getText(), result.isError());
        JournalEntry entry = lastEntry();
        if (handlerOfRdi98) {
            assertTrue(result.getText(),
                result.getText().startsWith("journal #" + entry.getNumber() + "\nA listener of the action failed: " + failure)); //$NON-NLS-1$ //$NON-NLS-2$
        } else {
            assertEquals("journal #" + entry.getNumber() + "\njava.lang.IllegalStateException: listener failed", result.getText()); //$NON-NLS-1$ //$NON-NLS-2$
        }
        assertEquals(failure.toString(), entry.getResult());
    }

    private McpToolResult drop() throws Exception {
        return new UiDropTool().execute(arguments("{\"ref\":\"" + ref(tree.getItem(0)) + "\",\"target\":\"" + ref(label) + "\"" + ONLY_RESULT), null, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            Runnable::run, () -> null);
    }

    /**
     * Adds a DropTarget for text to the composite of the label, whose dragOver
     * does something, or nothing.
     */
    private void addDropTarget(Consumer<DropTargetEvent> aDragOver) {
        DropTarget dropTarget = new DropTarget(area, DND.DROP_COPY | DND.DROP_MOVE);
        dropTarget.setTransfer(new Transfer[] { TextTransfer.getInstance() });
        dropTarget.addDropListener(new DropTargetAdapter() {

            @Override
            public void dragOver(DropTargetEvent anEvent) {
                if (aDragOver != null) {
                    aDragOver.accept(anEvent);
                }
            }
        });
    }

    private static JournalEntry lastEntry() {
        List<JournalEntry> entries = AbstractUiTool.getJournal().getEntries();
        return entries.get(entries.size() - 1);
    }

    private static String ref(org.eclipse.swt.widgets.Widget aWidget) {
        return WidgetRefs.of(aWidget);
    }

    private static JsonObject arguments(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }

    private Object getRuntimeHandler() throws Exception {
        try {
            return Display.class.getMethod("getRuntimeExceptionHandler").invoke(display); //$NON-NLS-1$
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
}
