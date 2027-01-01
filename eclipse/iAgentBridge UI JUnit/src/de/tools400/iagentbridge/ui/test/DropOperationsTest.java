/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.eclipse.swt.dnd.DND;
import org.junit.Test;

import de.tools400.iagentbridge.ui.model.DropOperations;

/**
 * The rules of the operations of a drag and drop, as the DropTarget of SWT
 * applies them under Windows: the keys, the rule of DROP_DEFAULT, the
 * operations, that source and target both allow, and the selection after
 * dragEnter (one operation allowed) and after dragOver, dropAccept and drop
 * (all operations allowed).
 */
public class DropOperationsTest {

    private static final int COPY_MOVE = DropOperations.COPY | DropOperations.MOVE;

    /**
     * The values are those of DND, so that the code without SWT types can
     * compare them with the details of the events.
     */
    @Test
    public void testValuesOfDnd() {
        assertEquals(DND.DROP_NONE, DropOperations.NONE);
        assertEquals(DND.DROP_COPY, DropOperations.COPY);
        assertEquals(DND.DROP_MOVE, DropOperations.MOVE);
        assertEquals(DND.DROP_LINK, DropOperations.LINK);
        assertEquals(DND.DROP_TARGET_MOVE, DropOperations.TARGET_MOVE);
        assertEquals(DND.DROP_DEFAULT, DropOperations.DEFAULT);
    }

    /**
     * Like getOperationFromKeyState: no key DEFAULT, Shift MOVE, Ctrl COPY,
     * Ctrl+Shift LINK.
     */
    @Test
    public void testKeys() {
        assertEquals(DropOperations.DEFAULT, DropOperations.ofKeys(null));
        assertEquals(DropOperations.DEFAULT, DropOperations.ofKeys("default")); //$NON-NLS-1$
        assertEquals(DropOperations.MOVE, DropOperations.ofKeys("move")); //$NON-NLS-1$
        assertEquals(DropOperations.COPY, DropOperations.ofKeys("copy")); //$NON-NLS-1$
        assertEquals(DropOperations.LINK, DropOperations.ofKeys("link")); //$NON-NLS-1$
        try {
            DropOperations.ofKeys("Copy"); //$NON-NLS-1$
            fail("accepted: Copy"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("Argument 'operation' must be 'default' (no key), 'move' (Shift), 'copy' (Ctrl) or 'link' (Ctrl+Shift), not 'Copy'.", //$NON-NLS-1$
                e.getMessage());
        }
    }

    /**
     * Windows passes COPY, MOVE and LINK of the style of the source; the style
     * of the target limits them. DROP_DEFAULT and DROP_TARGET_MOVE do not pass.
     */
    @Test
    public void testAllowed() {
        assertEquals(COPY_MOVE, DropOperations.allowed(DND.DROP_COPY | DND.DROP_MOVE, DND.DROP_COPY | DND.DROP_MOVE | DND.DROP_DEFAULT));
        assertEquals(DropOperations.COPY, DropOperations.allowed(DND.DROP_COPY | DND.DROP_MOVE, DND.DROP_COPY | DND.DROP_LINK));
        assertEquals(DropOperations.NONE, DropOperations.allowed(DND.DROP_COPY | DND.DROP_MOVE, DND.DROP_LINK));
        assertEquals(DropOperations.NONE, DropOperations.allowed(DND.DROP_DEFAULT | DND.DROP_TARGET_MOVE, -1));
        assertEquals(DropOperations.COPY | DropOperations.LINK, DropOperations.ofStyle(DND.DROP_COPY | DND.DROP_LINK | DND.DROP_DEFAULT));
    }

    /**
     * Like setEventData: DEFAULT stays only for a target with DROP_DEFAULT in
     * its style, else it becomes MOVE, if allowed, or NONE; another key, that
     * is not allowed, becomes NONE.
     */
    @Test
    public void testOfEvent() {
        int withDefault = DND.DROP_COPY | DND.DROP_MOVE | DND.DROP_DEFAULT;
        int withoutDefault = DND.DROP_COPY | DND.DROP_MOVE;
        assertEquals(DropOperations.DEFAULT, DropOperations.ofEvent(DropOperations.DEFAULT, COPY_MOVE, withDefault));
        assertEquals(DropOperations.MOVE, DropOperations.ofEvent(DropOperations.DEFAULT, COPY_MOVE, withoutDefault));
        assertEquals(DropOperations.NONE, DropOperations.ofEvent(DropOperations.DEFAULT, DropOperations.COPY, DND.DROP_COPY));
        assertEquals(DropOperations.COPY, DropOperations.ofEvent(DropOperations.COPY, COPY_MOVE, withoutDefault));
        assertEquals(DropOperations.NONE, DropOperations.ofEvent(DropOperations.LINK, COPY_MOVE, withoutDefault));
    }

    /**
     * After the listeners a DEFAULT becomes MOVE, if allowed, else NONE; after
     * dragEnter one allowed operation of the detail is enough, after dragOver,
     * dropAccept and drop all must be allowed.
     */
    @Test
    public void testSelection() {
        assertEquals(DropOperations.MOVE, DropOperations.afterListeners(DropOperations.DEFAULT, COPY_MOVE));
        assertEquals(DropOperations.NONE, DropOperations.afterListeners(DropOperations.DEFAULT, DropOperations.COPY));
        assertEquals(DropOperations.LINK, DropOperations.afterListeners(DropOperations.LINK, DropOperations.COPY));

        assertEquals(COPY_MOVE | DropOperations.LINK, DropOperations.selectedAfterEnter(COPY_MOVE | DropOperations.LINK, DropOperations.COPY));
        assertEquals(DropOperations.NONE, DropOperations.selectedAfterEnter(DropOperations.LINK, COPY_MOVE));
        assertEquals(DropOperations.COPY, DropOperations.selected(DropOperations.COPY, COPY_MOVE));
        assertEquals(DropOperations.NONE, DropOperations.selected(COPY_MOVE | DropOperations.LINK, COPY_MOVE));
        assertEquals(DropOperations.NONE, DropOperations.selected(DropOperations.DEFAULT, COPY_MOVE));
        assertEquals(DropOperations.NONE, DropOperations.selected(DropOperations.NONE, COPY_MOVE));
    }

    @Test
    public void testDescribe() {
        assertEquals("NONE", DropOperations.describe(DropOperations.NONE)); //$NON-NLS-1$
        assertEquals("COPY|MOVE", DropOperations.describe(COPY_MOVE)); //$NON-NLS-1$
        assertEquals("LINK|DEFAULT", DropOperations.describe(DropOperations.LINK | DropOperations.DEFAULT)); //$NON-NLS-1$
        assertEquals("DROP_NONE", DropOperations.describeDetail(DropOperations.NONE)); //$NON-NLS-1$
        assertEquals("DROP_COPY|DROP_MOVE", DropOperations.describeDetail(COPY_MOVE)); //$NON-NLS-1$
    }

    /**
     * The keys and the arguments 'operation', that the result of a drop names.
     */
    @Test
    public void testDescribeKeysAndArguments() {
        assertEquals("'default' (no key)", DropOperations.describeKeys(DropOperations.DEFAULT)); //$NON-NLS-1$
        assertEquals("'move' (Shift)", DropOperations.describeKeys(DropOperations.MOVE)); //$NON-NLS-1$
        assertEquals("'copy' (Ctrl)", DropOperations.describeKeys(DropOperations.COPY)); //$NON-NLS-1$
        assertEquals("'link' (Ctrl+Shift)", DropOperations.describeKeys(DropOperations.LINK)); //$NON-NLS-1$

        assertEquals("'move'", DropOperations.describeArguments(DropOperations.MOVE)); //$NON-NLS-1$
        assertEquals("'move' or 'copy' or 'link'", DropOperations.describeArguments(COPY_MOVE | DropOperations.LINK)); //$NON-NLS-1$
        assertEquals("", DropOperations.describeArguments(DropOperations.NONE)); //$NON-NLS-1$
    }
}
