/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The rules of the operations of a drag and drop, as the DropTarget of SWT
 * 3.105 to 3.125 applies them under Windows (setEventData, DragEnter, DragOver,
 * Drop), without SWT types: the values are those of DND.DROP_*, which a test
 * compares. The argument 'operation' of ui_drop stands for the keys, that a
 * user holds, while he drops.
 */
public final class DropOperations {

    /** DND.DROP_NONE */
    public static final int NONE = 0;

    /** DND.DROP_COPY */
    public static final int COPY = 1;

    /** DND.DROP_MOVE */
    public static final int MOVE = 2;

    /** DND.DROP_LINK */
    public static final int LINK = 4;

    /** DND.DROP_TARGET_MOVE */
    public static final int TARGET_MOVE = 8;

    /** DND.DROP_DEFAULT */
    public static final int DEFAULT = 16;

    /** Values of the argument 'operation' of ui_drop */
    public static final String ARGUMENT_DEFAULT = "default"; //$NON-NLS-1$
    public static final String ARGUMENT_MOVE = "move"; //$NON-NLS-1$
    public static final String ARGUMENT_COPY = "copy"; //$NON-NLS-1$
    public static final String ARGUMENT_LINK = "link"; //$NON-NLS-1$

    /** The operations, that Windows passes from the source to the target */
    private static final int OLE_OPERATIONS = COPY | MOVE | LINK;

    private DropOperations() {
    }

    /**
     * Returns the operation of the keys, that a user holds, like
     * getOperationFromKeyState of the DropTarget: no key DEFAULT, Shift MOVE,
     * Ctrl COPY, Ctrl+Shift LINK.
     *
     * @param anArgument - the argument 'operation' of ui_drop: 'default',
     *        'move', 'copy' or 'link'; <code>null</code> means 'default'
     * @return the operation of the keys
     * @throws IllegalArgumentException if the argument is no such value
     */
    public static int ofKeys(String anArgument) {

        if (anArgument == null || ARGUMENT_DEFAULT.equals(anArgument)) {
            return DEFAULT;
        } else if (ARGUMENT_MOVE.equals(anArgument)) {
            return MOVE;
        } else if (ARGUMENT_COPY.equals(anArgument)) {
            return COPY;
        } else if (ARGUMENT_LINK.equals(anArgument)) {
            return LINK;
        }

        throw new IllegalArgumentException("Argument 'operation' must be '" + ARGUMENT_DEFAULT + "' (no key), '" + ARGUMENT_MOVE //$NON-NLS-1$ //$NON-NLS-2$
            + "' (Shift), '" + ARGUMENT_COPY + "' (Ctrl) or '" + ARGUMENT_LINK + "' (Ctrl+Shift), not '" + anArgument + "'."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * Returns the operations, that the source and the target both allow: the
     * effects, that Windows passes from the styles of the DragSource, and the
     * style of the DropTarget.
     *
     * @param aSourceStyle - the style of the DragSource
     * @param aTargetStyle - the style of the DropTarget
     * @return COPY, MOVE and LINK, as far as both allow them
     */
    public static int allowed(int aSourceStyle, int aTargetStyle) {
        return ofStyle(aSourceStyle) & aTargetStyle;
    }

    /**
     * Returns the operations of the style of a DragSource or a DropTarget, that
     * Windows passes.
     *
     * @param aStyle - the style
     * @return COPY, MOVE and LINK, as far as the style has them
     */
    public static int ofStyle(int aStyle) {
        return aStyle & OLE_OPERATIONS;
    }

    /**
     * Returns the operation, that the target gets as detail in dragEnter, like
     * setEventData of the DropTarget: DEFAULT stays only, if the target has
     * DROP_DEFAULT in its style, else it becomes MOVE, if allowed; another
     * operation, that is not allowed, becomes NONE.
     *
     * @param aKeys - the operation of the keys
     * @param anAllowed - the allowed operations
     * @param aTargetStyle - the style of the DropTarget
     * @return the operation
     */
    public static int ofEvent(int aKeys, int anAllowed, int aTargetStyle) {

        if (aKeys == DEFAULT) {
            if ((aTargetStyle & DEFAULT) == 0) {
                return moveOrNone(anAllowed);
            }
            return DEFAULT;
        }

        return (aKeys & anAllowed) == 0 ? NONE : aKeys;
    }

    /**
     * Returns the detail of an event after the listeners of the target: a
     * DEFAULT, that they left, becomes MOVE, if allowed, else NONE.
     *
     * @param aDetail - the detail after the listeners
     * @param anAllowed - the allowed operations
     * @return the detail
     */
    public static int afterListeners(int aDetail, int anAllowed) {
        return aDetail == DEFAULT ? moveOrNone(anAllowed) : aDetail;
    }

    /**
     * Returns the operation, that counts after dragEnter: the detail, if one of
     * its operations is allowed, else NONE.
     *
     * @param aDetail - the detail after the listeners and
     *        {@link #afterListeners(int, int)}
     * @param anAllowed - the allowed operations
     * @return the selected operation
     */
    public static int selectedAfterEnter(int aDetail, int anAllowed) {
        return (anAllowed & aDetail) != 0 ? aDetail : NONE;
    }

    /**
     * Returns the operation, that counts after dragOver, dropAccept and drop:
     * the detail, if all its operations are allowed, else NONE.
     *
     * @param aDetail - the detail after the listeners and
     *        {@link #afterListeners(int, int)}
     * @param anAllowed - the allowed operations
     * @return the selected operation
     */
    public static int selected(int aDetail, int anAllowed) {
        return (anAllowed & aDetail) == aDetail ? aDetail : NONE;
    }

    /**
     * Describes operations for messages.
     *
     * @param anOperations - operations
     * @return e.g. 'COPY|MOVE' or 'NONE'
     */
    public static String describe(int anOperations) {

        List<String> names = new ArrayList<>();
        if ((anOperations & COPY) != 0) {
            names.add("COPY"); //$NON-NLS-1$
        }
        if ((anOperations & MOVE) != 0) {
            names.add("MOVE"); //$NON-NLS-1$
        }
        if ((anOperations & LINK) != 0) {
            names.add("LINK"); //$NON-NLS-1$
        }
        if ((anOperations & TARGET_MOVE) != 0) {
            names.add("TARGET_MOVE"); //$NON-NLS-1$
        }
        if ((anOperations & DEFAULT) != 0) {
            names.add("DEFAULT"); //$NON-NLS-1$
        }

        return names.isEmpty() ? "NONE" : String.join("|", names); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Describes the detail of an event like the constant of DND, e.g.
     * 'DROP_NONE' or 'DROP_COPY'.
     *
     * @param aDetail - the detail
     * @return text
     */
    public static String describeDetail(int aDetail) {
        return "DROP_" + describe(aDetail).replace("|", "|DROP_"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Describes the keys with their argument 'operation' of ui_drop.
     *
     * @param aKeys - the operation of the keys, see {@link #ofKeys(String)}
     * @return e.g. "'copy' (Ctrl)"
     */
    public static String describeKeys(int aKeys) {

        if (aKeys == MOVE) {
            return "'" + ARGUMENT_MOVE + "' (Shift)"; //$NON-NLS-1$ //$NON-NLS-2$
        } else if (aKeys == COPY) {
            return "'" + ARGUMENT_COPY + "' (Ctrl)"; //$NON-NLS-1$ //$NON-NLS-2$
        } else if (aKeys == LINK) {
            return "'" + ARGUMENT_LINK + "' (Ctrl+Shift)"; //$NON-NLS-1$ //$NON-NLS-2$
        }

        return "'" + ARGUMENT_DEFAULT + "' (no key)"; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Describes the arguments 'operation' of ui_drop, whose keys ask for one of
     * the operations.
     *
     * @param anOperations - operations
     * @return e.g. "'move' or 'copy'"; empty for none
     */
    public static String describeArguments(int anOperations) {

        List<String> arguments = new ArrayList<>();
        if ((anOperations & MOVE) != 0) {
            arguments.add("'" + ARGUMENT_MOVE + "'"); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if ((anOperations & COPY) != 0) {
            arguments.add("'" + ARGUMENT_COPY + "'"); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if ((anOperations & LINK) != 0) {
            arguments.add("'" + ARGUMENT_LINK + "'"); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return String.join(" or ", arguments); //$NON-NLS-1$
    }

    private static int moveOrNone(int anAllowed) {
        return (anAllowed & MOVE) != 0 ? MOVE : NONE;
    }
}
