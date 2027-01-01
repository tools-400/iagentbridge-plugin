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

import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.DropTarget;
import org.eclipse.swt.dnd.DropTargetEffect;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.dnd.TransferData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Item;
import org.eclipse.swt.widgets.Scrollable;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.swt.widgets.Widget;

import de.tools400.iagentbridge.ui.model.DropOperations;

/**
 * A drag and drop in process, as ui_drop does it: the events of SWT under
 * Windows, sent with notifyListeners to the DragSource of the source and the
 * DropTarget, that takes the drop, in one runnable of the UI thread.
 * <ul>
 * <li>Never SWT.DragDetect: the DragSource would start the modal loop of
 * Windows (DoDragDrop), which drops, where the real mouse is. For the same
 * reason a control source gets no event before DragStart: StyledText calls the
 * native drag detection on MouseDown. A tree item or a table row is pressed
 * like SWTBotTreeItem.dragStart() does it, without MouseUp; an item, that is
 * not selected, is selected, a selected one keeps the selection, so that
 * several items, that ui_select selected, are dragged.</li>
 * <li>The events and their fields follow DropTarget.DragEnter, DragOver, Drop
 * and setEventData and DragSource.drag and GetData of SWT 3.105 to 3.125, not
 * the simpler ones of SWTBot: the operations of the keys, the selection of the
 * data type and the operation after each listener, no Drop after a refusal in
 * dropAccept, no DragEnd after a refusal or an exception in dragStart. After a
 * refusal in dragOver the target gets DragLeave instead of Drop, like OLE does
 * it.</li>
 * <li>A control without DropTarget passes the drop to its next parent with one,
 * like Windows: first the topmost visible and enabled child under the point,
 * then upwards up to the shell.</li>
 * <li>The target gets the data like DropTarget.Drop reads it: the transfer of
 * the target reads it through the IDataObject of the DragSource, whose GetData
 * sends DragSetData and converts the data (DndData). A transfer, that gets no
 * data, gives a Drop with DROP_NONE; an exception of the conversion ends the
 * drop with a result, that names it, because SWT sends no Drop then. The data
 * types of the events carry the IDataObject from DragEnter to Drop, like
 * setEventData sets it, so that a listener, that calls nativeToJava itself,
 * gets the data, too; a reference of the drop keeps the IDataObject alive, when
 * a listener disposes the source. Then the target gets no data and Drop with
 * DROP_NONE, like in the SWT of RDi 9.8 and 9.9; after a dispose in dragEnter
 * or dragOver the SWT of RDi 9.6 fails instead with a NullPointerException in
 * its next DragOver or Drop, which ui_drop does not copy.</li>
 * <li>An exception of a listener leaves notifyListeners in the SWT of RDi 9.6:
 * after dragStart nothing follows, like SWT; after a later listener the target
 * gets DragLeave, if it was entered and not left, and the source DragEnd, and
 * the exception leaves the drop. An exception of a listener of DragSetData
 * comes back out of the reading of the data, like one of the conversion. Since
 * the SWT of RDi 9.8 ListenerFailures holds it, notifyListeners returns, and
 * the drop goes on like in RDi.</li>
 * </ul>
 * Used in the UI thread only.
 */
public final class DragAndDrop {

    private final DragSource dragSource;
    private final Widget sourceWidget;
    private final Control sourceControl;
    private final DropTarget dropTarget;
    private final Widget targetWidget;
    private final Point point;
    private final int keys;

    private final String sourceText;
    private final String sourceControlText;
    private final String targetText;
    private final String receiverText;
    private final String relation;

    private DragAndDrop(DragSource aDragSource, ActionTarget aSource, DropTarget aDropTarget, ActionTarget aTarget, Point aPoint, int aKeys) {
        dragSource = aDragSource;
        sourceWidget = aSource.getWidget();
        sourceControl = aSource.getControl();
        dropTarget = aDropTarget;
        targetWidget = aTarget.getWidget();
        point = aPoint;
        keys = aKeys;

        sourceText = describe(aSource);
        sourceControlText = ActionTarget.of(sourceControl).describe();
        targetText = describe(aTarget);
        Control receiver = aDropTarget.getControl();
        receiverText = ActionTarget.of(receiver).describe();
        relation = relation(receiver, aTarget.getControl());
    }

    /**
     * Checks a drop before it is recorded: the source can be dragged, the point
     * lies in the visible area of the target, and a control under it or one of
     * its parents takes a drop.
     *
     * @param aSource - the source: a tree item, a table row or a control
     * @param aTarget - the target: a control, a tree item or a table row
     * @param aPoint - the point relative to the top left corner of the bounds
     *        of the target, or <code>null</code> for the middle
     * @param aKeys - the operation of the keys, see
     *        {@link DropOperations#ofKeys(String)}
     * @return the drop, that is ready
     * @throws ActionRejectedException if the drop is not possible
     */
    public static DragAndDrop prepare(ActionTarget aSource, ActionTarget aTarget, Point aPoint, int aKeys) throws ActionRejectedException {

        DndEvents.check();

        Widget source = aSource.getWidget();
        if (!(source instanceof TreeItem || source instanceof TableItem || source instanceof Control)) {
            throw new ActionRejectedException(aSource.describe() + " cannot be dragged: ui_drop drags tree items, table rows and controls."); //$NON-NLS-1$
        }
        aSource.check(false);
        DragSource dragSource = dragSourceOf(aSource.getControl());
        if (dragSource == null) {
            throw new ActionRejectedException(aSource.describe() + " cannot be dragged: " + ActionTarget.of(aSource.getControl()).describe() //$NON-NLS-1$
                + " has no drag source. Nothing was done."); //$NON-NLS-1$
        }
        if (dragSource.getTransfer() == null || dragSource.getTransfer().length == 0) {
            throw new ActionRejectedException(aSource.describe() + " cannot be dragged: the drag source of " //$NON-NLS-1$
                + ActionTarget.of(aSource.getControl()).describe() + " has no transfer types. Nothing was done."); //$NON-NLS-1$
        }
        DndData.check(dragSource);

        Widget target = aTarget.getWidget();
        if (!(target instanceof TreeItem || target instanceof TableItem || target instanceof Control)) {
            throw new ActionRejectedException(aTarget.describe() + " is no target of ui_drop: give a control, a tree item or a table row."); //$NON-NLS-1$
        }
        aTarget.check(false);

        Rectangle bounds = boundsOf(aTarget);
        Point point;
        if (aPoint == null) {
            point = new Point(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
        } else {
            if (aPoint.x >= bounds.width || aPoint.y >= bounds.height) {
                throw new ActionRejectedException("The point " + aPoint.x + ", " + aPoint.y + " lies outside of " + aTarget.describe() //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                    + ", which is " + bounds.width + " x " + bounds.height + " pixels. Nothing was done."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
            point = new Point(bounds.x + aPoint.x, bounds.y + aPoint.y);
        }
        String hidden = hiddenBy(aTarget, point);
        if (hidden != null) {
            throw new ActionRejectedException(notVisible(aTarget.describe(), hidden));
        }

        Control under = controlUnder(aTarget.getControl(), point);
        DropTarget dropTarget = dropTargetOf(under);
        if (dropTarget == null) {
            throw new ActionRejectedException(noDropTarget(ActionTarget.of(under).describe(), dropTargets(under.getShell())));
        }

        return new DragAndDrop(dragSource, aSource, dropTarget, aTarget, point, aKeys);
    }

    /**
     * Returns the text for a point, that lies outside of the visible area of a
     * parent of the target.
     *
     * @param aTarget - the description of the target
     * @param aParent - the description of the parent
     * @return text
     */
    static String notVisible(String aTarget, String aParent) {
        return "The point of the drop on " + aTarget + " lies outside of the visible area of " + aParent //$NON-NLS-1$ //$NON-NLS-2$
            + ". Make it visible first, e.g. select the item with ui_select; then take a new snapshot. Nothing was done."; //$NON-NLS-1$
    }

    /**
     * Returns the text for a drop, that no control takes.
     *
     * @param aControl - the description of the control under the point
     * @param aDropTargets - the drop targets of the shell, each with its
     *        transfer types
     * @return text
     */
    static String noDropTarget(String aControl, List<String> aDropTargets) {
        return aControl + " has no drop target, nor has any of its parents up to the shell: a drop there does nothing. " //$NON-NLS-1$
            + (aDropTargets.isEmpty() ? "The shell has no drop target." : "Drop targets in this shell: " + String.join(", ", aDropTargets) + ".") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + " Nothing was done."; //$NON-NLS-1$
    }

    /**
     * Returns the control, that takes the drop.
     *
     * @return the control of the DropTarget
     */
    public Control getReceiver() {
        return dropTarget.getControl();
    }

    /**
     * Drags the source and drops it. An exception of a listener leaves the drop
     * in the SWT of RDi 9.6; since RDi 9.8 ListenerFailures holds it, and the
     * drop goes on.
     *
     * @return what was dropped, or why nothing was dropped
     */
    public Result perform() {

        Point press = pressPoint();
        if (sourceWidget instanceof Item) {
            WidgetEvents.pressForDrag((Item)sourceWidget);
        }

        // Like DragSource.drag(): an exception of dragStart leaves without
        // DragEnd, and so does a refusal.
        Event start = DndEvents.create();
        start.x = press.x;
        start.y = press.y;
        start.doit = true;
        notify(dragSource, DND.DragStart, start);
        if (!start.doit) {
            return Result.refused(notStarted());
        }
        if (dragSource.isDisposed() || dragSource.getTransfer() == null || dragSource.getTransfer().length == 0) {
            return Result.refused("Nothing dragged: the drag source of " + sourceControlText + " has no transfer types after dragStart."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        Flow flow = new Flow();
        boolean normal = false;
        try {
            Result result = drop(flow);
            normal = true;
            return result;
        } finally {
            if (normal) {
                try {
                    dragEnd(flow.operation != DropOperations.NONE, flow.operation);
                } finally {
                    release(flow);
                }
            } else {
                cleanUp(flow);
            }
        }
    }

    /**
     * Sends the events to the target and the data of the source, from DragEnter
     * to Drop.
     */
    private Result drop(Flow aFlow) {

        int allowed = DropOperations.allowed(dragSource.getStyle(), dropTarget.getStyle());
        if (allowed == DropOperations.NONE) {
            return Result.refused(noCommonOperation());
        }
        TransferData[] types = commonTypes();
        if (types.length == 0) {
            return Result.refused(noCommonType());
        }
        // Like setEventData(): the data types carry the IDataObject of the
        // source from DragEnter to Drop.
        aFlow.dataObjectCreated = DndData.open(dragSource);
        aFlow.types = types;
        aFlow.reference = DndData.attach(dragSource, types);
        int offered = DropOperations.ofEvent(keys, allowed, dropTarget.getStyle());
        Widget item = itemAt();

        Event enter = targetEvent(types, allowed, offered, item);
        aFlow.entered = true;
        notify(dropTarget, DND.DragEnter, enter);
        int detail = DropOperations.afterListeners(enter.detail, allowed);
        boolean chosen = detail != DropOperations.NONE;
        TransferData type = select(types, DndEvents.getDataType(enter));
        int operation = type == null ? DropOperations.NONE : DropOperations.selectedAfterEnter(detail, allowed);
        int entered = operation;
        TransferData enteredType = type;

        // Always dragOver: a listener may accept there, what dragEnter refused.
        Event over = targetEvent(types, allowed, offered, item);
        DndEvents.setDataType(over, type);
        over.detail = operation;
        notify(dropTarget, DND.DragOver, over);
        detail = DropOperations.afterListeners(over.detail, allowed);
        chosen |= detail != DropOperations.NONE;
        type = select(types, DndEvents.getDataType(over));
        operation = type == null ? DropOperations.NONE : DropOperations.selected(detail, allowed);
        if (operation == DropOperations.NONE) {
            // OLE: released with DROPEFFECT_NONE, the target gets DragLeave.
            aFlow.left = true;
            dragLeave(null);
            if (offered == DropOperations.NONE && !chosen && type != null) {
                return Result.refused(keysNotAllowed(allowed));
            }
            String refusedIn = entered == DropOperations.NONE ? "dragEnter and dragOver" : "dragOver"; //$NON-NLS-1$ //$NON-NLS-2$
            int offeredThere = entered == DropOperations.NONE ? offered : entered;
            TransferData typeThere = enteredType == null ? types[0] : enteredType;
            return Result.refused(refused(refusedIn, why(type, detail, allowed), offeredThere, typeThere));
        }

        aFlow.left = true;
        dragLeave(item);

        Event accept = targetEvent(types, allowed, offered, item);
        DndEvents.setDataType(accept, type);
        accept.detail = operation;
        int accepted = operation;
        TransferData acceptedType = type;
        notify(dropTarget, DND.DropAccept, accept);
        type = select(types, DndEvents.getDataType(accept));
        operation = type == null ? DropOperations.NONE : DropOperations.selected(accept.detail, allowed);
        if (operation == DropOperations.NONE) {
            return Result.refused(refused("dropAccept", why(type, accept.detail, allowed), accepted, acceptedType)); //$NON-NLS-1$
        }

        // Like DropTarget.Drop(): the transfer of the target reads the data
        // through the IDataObject of the source, whose GetData sends
        // DragSetData and converts the data.
        Object data;
        try {
            data = DndData.read(aFlow.reference, transferOf(dropTarget.getTransfer(), type), type);
        } catch (RuntimeException e) {
            // SWT lets it leave DropTarget.Drop: no Drop.
            return Result.refused(readFailed(type, e));
        }
        if (data == null) {
            operation = DropOperations.NONE;
        }

        // The same event, like DropTarget.Drop() does it.
        accept.detail = operation;
        DndEvents.setDataType(accept, type);
        accept.data = data;
        int dropped = operation;
        notify(dropTarget, DND.Drop, accept);
        aFlow.operation = DropOperations.selected(accept.detail, allowed);

        if (data == null) {
            return Result.refused(noData(type));
        }
        if (aFlow.operation == DropOperations.NONE) {
            return Result.refused(refused("drop", why(type, accept.detail, allowed), dropped, type)); //$NON-NLS-1$
        }

        return Result.dropped(dropped(aFlow.operation, type, item));
    }

    /**
     * After an exception of a listener in the SWT of RDi 9.6: DragLeave, if the
     * target was entered and not left, and DragEnd, so that no drag image and
     * no highlighting stays. Their own failures are dropped, the first
     * exception counts.
     */
    private void cleanUp(Flow aFlow) {
        if (aFlow.entered && !aFlow.left) {
            try {
                dragLeave(null);
            } catch (RuntimeException | LinkageError e) {
                // The first exception counts.
            }
        }
        try {
            dragEnd(false, DropOperations.NONE);
        } catch (RuntimeException | LinkageError e) {
            // The first exception counts.
        }
        try {
            release(aFlow);
        } catch (RuntimeException | LinkageError e) {
            // The first exception counts.
        }
    }

    /**
     * Takes the IDataObject from the data types, gives the reference of the
     * drop back and frees the COM objects of the DragSource, if the drop
     * created them, like drag() does it after the drag in the SWT of RDi 9.8
     * and 9.9.
     */
    private void release(Flow aFlow) {
        if (aFlow.reference != null) {
            DndData.detach(aFlow.reference, aFlow.types);
            aFlow.reference = null;
            aFlow.types = null;
        }
        if (aFlow.dataObjectCreated) {
            aFlow.dataObjectCreated = false;
            DndData.close(dragSource);
        }
    }

    /**
     * Returns an event for the target, like setEventData of the DropTarget.
     */
    private Event targetEvent(TransferData[] aTypes, int anAllowed, int anOffered, Widget anItem) {
        Event event = DndEvents.create();
        event.x = point.x;
        event.y = point.y;
        DndEvents.setFeedback(event, DND.FEEDBACK_SELECT);
        DndEvents.setDataTypes(event, aTypes.clone());
        DndEvents.setDataType(event, aTypes[0]);
        event.item = anItem;
        DndEvents.setOperations(event, anAllowed);
        event.detail = anOffered;
        return event;
    }

    private void dragLeave(Widget anItem) {
        Event leave = DndEvents.create();
        leave.item = anItem;
        leave.detail = DropOperations.NONE;
        notify(dropTarget, DND.DragLeave, leave);
    }

    private void dragEnd(boolean aDoit, int anOperation) {
        Event end = DndEvents.create();
        end.doit = aDoit;
        end.detail = anOperation;
        notify(dragSource, DND.DragEnd, end);
    }

    /**
     * Sends an event, unless the DragSource or the DropTarget is disposed
     * meanwhile.
     */
    private static void notify(Widget aWidget, int aType, Event anEvent) {
        if (!aWidget.isDisposed()) {
            aWidget.notifyListeners(aType, anEvent);
        }
    }

    /**
     * Returns the data types of the source, that a transfer of the target
     * supports, in the order of the source, like the DropTarget finds them in
     * the formats of the data object of Windows.
     */
    private TransferData[] commonTypes() {
        List<TransferData> types = new ArrayList<>();
        for (Transfer transfer : dragSource.getTransfer()) {
            if (transfer == null) {
                continue;
            }
            for (TransferData type : transfer.getSupportedTypes()) {
                if (transferOf(dropTarget.getTransfer(), type) != null) {
                    types.add(type);
                }
            }
        }
        return types.toArray(new TransferData[types.size()]);
    }

    private static Transfer transferOf(Transfer[] aTransfers, TransferData aType) {
        if (aTransfers != null) {
            for (Transfer transfer : aTransfers) {
                if (transfer != null && transfer.isSupportedType(aType)) {
                    return transfer;
                }
            }
        }
        return null;
    }

    /**
     * Returns the data type, that the DropTarget selects after a listener: the
     * first allowed one of the same type as that of the event.
     */
    private static TransferData select(TransferData[] aTypes, TransferData aType) {
        for (TransferData type : aTypes) {
            if (DndEvents.sameType(type, aType)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Returns the item under the point, as the effect of the DropTarget finds
     * it, or <code>null</code>.
     */
    private Widget itemAt() {
        DropTargetEffect effect = dropTarget.getDropTargetEffect();
        return effect == null ? null : effect.getItem(point.x, point.y);
    }

    /**
     * Returns the point, at which the source is grabbed, in its control: the
     * middle of the item or of the client area of the control.
     */
    private Point pressPoint() {
        Rectangle bounds;
        if (sourceWidget instanceof TreeItem) {
            bounds = ((TreeItem)sourceWidget).getBounds();
        } else if (sourceWidget instanceof TableItem) {
            bounds = ((TableItem)sourceWidget).getBounds();
        } else {
            bounds = clientAreaOf(sourceControl);
        }
        return new Point(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
    }

    private String notStarted() {
        String text = "Nothing dragged: the drag source of " + sourceControlText + " did not start the drag (doit false in dragStart)."; //$NON-NLS-1$ //$NON-NLS-2$
        if (sourceWidget instanceof Control) {
            text += " ui_drop grabs a control in its middle; a text editor, e.g., drags only, if its selection covers the middle."; //$NON-NLS-1$
        }
        return text;
    }

    private String noCommonOperation() {
        return "Nothing dropped: the drop target of " + receiver() + " allows none of the operations of the drag source of " + sourceControlText //$NON-NLS-1$ //$NON-NLS-2$
            + " (source: " + DropOperations.describe(DropOperations.ofStyle(dragSource.getStyle())) + "; target: " //$NON-NLS-1$ //$NON-NLS-2$
            + DropOperations.describe(DropOperations.ofStyle(dropTarget.getStyle())) + ")."; //$NON-NLS-1$
    }

    private String noCommonType() {
        return "Nothing dropped: the drop target of " + receiver() + " accepts none of the transfer types of the drag source of " //$NON-NLS-1$ //$NON-NLS-2$
            + sourceControlText + " (source: " + transferNames(dragSource.getTransfer()) + "; target: " + transferNames(dropTarget.getTransfer()) //$NON-NLS-1$ //$NON-NLS-2$
            + ")."; //$NON-NLS-1$
    }

    /**
     * Returns the text for keys, whose operation source and target do not allow
     * together, when the target chose no other one. Without a key a target
     * without DROP_DEFAULT gets MOVE.
     */
    private String keysNotAllowed(int anAllowed) {
        int asked = keys == DropOperations.DEFAULT ? DropOperations.MOVE : keys;
        return "Nothing dropped: operation " + DropOperations.describeKeys(keys) + " asks for " + DropOperations.describe(asked) //$NON-NLS-1$ //$NON-NLS-2$
            + ", but the drag source of " + sourceControlText + " and the drop target of " + receiver() + " allow only " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + DropOperations.describe(anAllowed) + " together, and the target chose no other operation in dragEnter or dragOver. Try operation " //$NON-NLS-1$
            + DropOperations.describeArguments(anAllowed) + "."; //$NON-NLS-1$
    }

    private String refused(String aListener, String aWhy, int anOffered, TransferData aType) {
        return "Nothing dropped: the drop target of " + receiver() + " refused the drop in " + aListener + " (" + aWhy + ") for " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + DropOperations.describe(anOffered) + " with " + transferName(aType) + "."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String why(TransferData aType, int aDetail, int anAllowed) {
        if (aType == null) {
            return "the data type of the event is none of the common ones"; //$NON-NLS-1$
        }
        String detail = "detail " + DropOperations.describeDetail(aDetail); //$NON-NLS-1$
        return aDetail == DropOperations.NONE ? detail : detail + ", allowed: " + DropOperations.describe(anAllowed); //$NON-NLS-1$
    }

    private String noData(TransferData aType) {
        return "Nothing dropped: the drop target of " + receiver() + " got no data for " + transferName(aType) + " from the drag source of " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + sourceControlText + ", and drop with DROP_NONE."; //$NON-NLS-1$
    }

    private String readFailed(TransferData aType, RuntimeException anException) {
        return "Nothing dropped: reading the data of the drag source of " + sourceControlText + " for " + transferName(aType) + " failed with " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + anException + "; like in SWT, the drop target of " + receiver() + " got no drop."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private String dropped(int anOperation, TransferData aType, Widget anItem) {
        StringBuilder text = new StringBuilder("Dropped ").append(sourceText).append(" onto ").append(targetText); //$NON-NLS-1$ //$NON-NLS-2$
        if (relation != null) {
            text.append(": its ").append(relation).append(' ').append(receiverText).append(" took it"); //$NON-NLS-1$ //$NON-NLS-2$
        }
        text.append(" as ").append(DropOperations.describe(anOperation)).append(" with ").append(transferName(aType)); //$NON-NLS-1$ //$NON-NLS-2$
        if (anItem != null && anItem != targetWidget && !anItem.isDisposed()) {
            text.append(" at ").append(ActionTarget.of(anItem).describe()); //$NON-NLS-1$
        }
        return text.append('.').toString();
    }

    /**
     * Describes the control of the DropTarget, with its relation to the target,
     * if it is another one.
     */
    private String receiver() {
        return relation == null ? receiverText : receiverText + " (" + relation + " of " + targetText + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private String transferName(TransferData aType) {
        Transfer transfer = transferOf(dropTarget.isDisposed() ? null : dropTarget.getTransfer(), aType);
        return transfer == null ? "an unknown transfer" : transfer.getClass().getSimpleName(); //$NON-NLS-1$
    }

    private static String transferNames(Transfer[] aTransfers) {
        List<String> names = new ArrayList<>();
        if (aTransfers != null) {
            for (Transfer transfer : aTransfers) {
                if (transfer != null) {
                    names.add(transfer.getClass().getSimpleName());
                }
            }
        }
        return names.isEmpty() ? "none" : String.join(", ", names); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Describes a source or a target for the result, a tree item or a row with
     * its control, e.g. 'item "A" [w31] of tree [w30]'.
     */
    private static String describe(ActionTarget aTarget) {
        if (aTarget.getWidget() instanceof Control) {
            return aTarget.describe();
        }
        return aTarget.describe() + " of " + ActionTarget.of(aTarget.getControl()).describe(); //$NON-NLS-1$
    }

    /**
     * Returns the relation of the control, that takes the drop, to the control
     * of the target: 'parent', 'child' or <code>null</code> for the same one.
     */
    private static String relation(Control aReceiver, Control aTarget) {
        if (aReceiver == aTarget) {
            return null;
        }
        for (Control parent = aTarget.getParent(); parent != null; parent = parent.getParent()) {
            if (parent == aReceiver) {
                return "parent"; //$NON-NLS-1$
            }
        }
        return "child"; //$NON-NLS-1$
    }

    private static DragSource dragSourceOf(Control aControl) {
        Object dragSource = aControl.getData(DND.DRAG_SOURCE_KEY);
        return dragSource instanceof DragSource && !((DragSource)dragSource).isDisposed() ? (DragSource)dragSource : null;
    }

    private static DropTarget dropTargetAt(Control aControl) {
        Object dropTarget = aControl.getData(DND.DROP_TARGET_KEY);
        return dropTarget instanceof DropTarget && !((DropTarget)dropTarget).isDisposed() ? (DropTarget)dropTarget : null;
    }

    /**
     * Returns the DropTarget, that takes a drop on a control: its own, or that
     * of its next parent up to the shell, like Windows passes the drop to the
     * parent window.
     */
    private static DropTarget dropTargetOf(Control aControl) {
        for (Control control = aControl; control != null; control = control.getParent()) {
            DropTarget dropTarget = dropTargetAt(control);
            if (dropTarget != null) {
                return dropTarget;
            }
            if (control instanceof Shell) {
                break;
            }
        }
        return null;
    }

    /**
     * Returns the drop targets of a shell, each with its transfer types, e.g.
     * 'composite [w44] (PluginTransfer)'.
     */
    private static List<String> dropTargets(Shell aShell) {
        List<String> dropTargets = new ArrayList<>();
        addDropTargets(aShell, dropTargets);
        return dropTargets;
    }

    private static void addDropTargets(Control aControl, List<String> aDropTargets) {
        DropTarget dropTarget = dropTargetAt(aControl);
        if (dropTarget != null) {
            aDropTargets.add(ActionTarget.of(aControl).describe() + " (" + transferNames(dropTarget.getTransfer()) + ")"); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (aControl instanceof Composite) {
            for (Control child : ((Composite)aControl).getChildren()) {
                if (!(child instanceof Shell)) {
                    addDropTargets(child, aDropTargets);
                }
            }
        }
    }

    /**
     * Returns the control under a point, like WindowFromPoint of Windows: from
     * the control of the target downwards the topmost visible and enabled
     * child, that contains the point.
     */
    private static Control controlUnder(Control aControl, Point aPoint) {
        Control under = aControl;
        while (under instanceof Composite && clientAreaOnDisplay(under).contains(aPoint)) {
            Control child = childAt((Composite)under, aPoint);
            if (child == null) {
                break;
            }
            under = child;
        }
        return under;
    }

    /**
     * Returns the topmost child of a composite, that is visible and enabled and
     * contains a point; the children come in their order of drawing, the
     * topmost first.
     */
    private static Control childAt(Composite aComposite, Point aPoint) {
        for (Control child : aComposite.getChildren()) {
            if (child instanceof Shell || !ActionTarget.isVisible(child) || !child.isEnabled()) {
                continue;
            }
            Rectangle bounds = child.getBounds();
            Point topLeft = aComposite.toDisplay(bounds.x, bounds.y);
            if (new Rectangle(topLeft.x, topLeft.y, bounds.width, bounds.height).contains(aPoint)) {
                return child;
            }
        }
        return null;
    }

    /**
     * Returns the bounds of a target in points of the display: of an item in
     * its control, of a control in its parent.
     */
    private static Rectangle boundsOf(ActionTarget aTarget) {
        Widget widget = aTarget.getWidget();
        Control control = aTarget.getControl();
        Rectangle bounds;
        Point topLeft;
        if (widget instanceof TreeItem || widget instanceof TableItem) {
            bounds = widget instanceof TreeItem ? ((TreeItem)widget).getBounds() : ((TableItem)widget).getBounds();
            topLeft = control.toDisplay(bounds.x, bounds.y);
        } else if (control instanceof Shell) {
            return control.getBounds();
        } else {
            bounds = control.getBounds();
            topLeft = control.getParent().toDisplay(bounds.x, bounds.y);
        }
        return new Rectangle(topLeft.x, topLeft.y, bounds.width, bounds.height);
    }

    /**
     * Returns the control, whose visible area does not contain the point: the
     * control of an item, or a parent of the control.
     *
     * @return its description, or <code>null</code>, if the point is visible
     */
    private static String hiddenBy(ActionTarget aTarget, Point aPoint) {
        Control control = aTarget.getControl();
        if (aTarget.getWidget() instanceof Item && !clientAreaOnDisplay(control).contains(aPoint)) {
            return ActionTarget.of(control).describe();
        }
        if (control instanceof Shell) {
            return null;
        }
        for (Composite parent = control.getParent(); parent != null; parent = parent.getParent()) {
            if (!clientAreaOnDisplay(parent).contains(aPoint)) {
                return ActionTarget.of(parent).describe();
            }
            if (parent instanceof Shell) {
                break;
            }
        }
        return null;
    }

    private static Rectangle clientAreaOnDisplay(Control aControl) {
        Rectangle area = clientAreaOf(aControl);
        Point topLeft = aControl.toDisplay(area.x, area.y);
        return new Rectangle(topLeft.x, topLeft.y, area.width, area.height);
    }

    private static Rectangle clientAreaOf(Control aControl) {
        if (aControl instanceof Scrollable) {
            return ((Scrollable)aControl).getClientArea();
        }
        Point size = aControl.getSize();
        return new Rectangle(0, 0, size.x, size.y);
    }

    /**
     * Where the events of a drop stand, for the clean up after an exception,
     * and the operation at the end.
     */
    private static final class Flow {

        private boolean entered;
        private boolean left;
        private boolean dataObjectCreated;
        private TransferData[] types;
        private DndData.Reference reference;
        private int operation = DropOperations.NONE;
    }

    /**
     * The result of a drop: what was dropped, or why nothing was dropped.
     */
    public static final class Result {

        private final boolean dropped;
        private final String text;

        private Result(boolean aDropped, String aText) {
            dropped = aDropped;
            text = aText;
        }

        static Result dropped(String aText) {
            return new Result(true, aText);
        }

        static Result refused(String aText) {
            return new Result(false, aText);
        }

        /**
         * Returns whether the target took the drop with an operation.
         *
         * @return <code>false</code>, if nothing was dragged or dropped
         */
        public boolean isDropped() {
            return dropped;
        }

        public String getText() {
            return text;
        }
    }
}
