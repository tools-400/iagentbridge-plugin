/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.Map;

import org.eclipse.swt.graphics.Point;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.DropOperations;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.swt.ActionRejectedException;
import de.tools400.iagentbridge.ui.swt.ActionTarget;
import de.tools400.iagentbridge.ui.swt.DragAndDrop;
import de.tools400.iagentbridge.ui.swt.ListenerFailures;
import de.tools400.iagentbridge.ui.swt.WorkbenchScopeFinder;

/**
 * Tool 'ui_drop': drags a tree item, a table row or a control onto a control, a
 * tree item or a table row and drops it there, in process, with the events of
 * SWT under Windows (see {@link DragAndDrop}). The journal records the source
 * like ui_click and the target as an object with its scope and locator, like a
 * mark of ui_screenshot. A drop, that was not dragged or not dropped, is an
 * error, so that the step fails in ui_replay and in the JUnit runner.
 */
public class UiDropTool extends AbstractActionTool {

    /** Argument: reference of the target */
    static final String ARGUMENT_TARGET = "target"; //$NON-NLS-1$

    private static final String ARGUMENT_X = "x"; //$NON-NLS-1$
    private static final String ARGUMENT_Y = "y"; //$NON-NLS-1$
    private static final String ARGUMENT_OPERATION = "operation"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Drags a tree item, a table row or a control of the test instance of RDi onto a control, a tree " //$NON-NLS-1$
        + "item or a table row and drops it there, in process: it calls the listeners of the DragSource (dragStart, dragSetData, " //$NON-NLS-1$
        + "dragFinished) and of the DropTarget (dragEnter, dragOver, dragLeave, dropAccept, drop) with the events, that SWT sends under " //$NON-NLS-1$
        + "Windows. A source item, that is not selected, is selected first; to drag several items select them with ui_select first. A " //$NON-NLS-1$
        + "control without drop target passes the drop to its next parent with one, like Windows. The result names the operation and the " //$NON-NLS-1$
        + "transfer type, or why nothing was dropped: no drag source, no drop target, no common transfer type or operation, or the target " //$NON-NLS-1$
        + "refused (DROP_NONE). A drop into Remote Systems copies or moves objects on the IBM i. The drag feedback of Windows (cursor, " //$NON-NLS-1$
        + "highlighting) is not tested." //$NON-NLS-1$
        + ACTION_SUFFIX;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"ref\":{\"type\":\"string\",\"description\":\"Reference of the source from a snapshot: a tree item, a table row or a control " //$NON-NLS-1$
        + "with a drag source, e.g. w31.\"}," //$NON-NLS-1$
        + "\"target\":{\"type\":\"string\",\"description\":\"Reference of the target from a snapshot: a control, a tree item or a table " //$NON-NLS-1$
        + "row, e.g. w46.\"}," //$NON-NLS-1$
        + "\"x\":{\"type\":\"integer\",\"minimum\":0,\"description\":\"Point of the drop in pixels from the left edge of the bounds of the " //$NON-NLS-1$
        + "target; give 'x' and 'y' or none. Default: the middle.\"}," //$NON-NLS-1$
        + "\"y\":{\"type\":\"integer\",\"minimum\":0,\"description\":\"Point of the drop in pixels from the top edge of the bounds of the " //$NON-NLS-1$
        + "target.\"}," //$NON-NLS-1$
        + "\"operation\":{\"type\":\"string\",\"enum\":[\"" + DropOperations.ARGUMENT_DEFAULT + "\",\"" + DropOperations.ARGUMENT_MOVE + "\",\"" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        + DropOperations.ARGUMENT_COPY + "\",\"" + DropOperations.ARGUMENT_LINK + "\"],\"description\":\"The keys, that are held while " //$NON-NLS-1$ //$NON-NLS-2$
        + "dropping: default (none), move (Shift), copy (Ctrl), link (Ctrl+Shift); the drop target decides the operation. Default: " //$NON-NLS-1$
        + "default.\"}," //$NON-NLS-1$
        + SNAPSHOT_PROPERTY + "},\"required\":[\"ref\",\"target\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.DROP;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    protected JsonObject getToolSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    protected Action prepare(JsonObject anArguments) {

        Request request = Request.parse(anArguments);

        return aContext -> {

            ActionTarget source = ActionTarget.resolve(request.ref);
            ActionTarget target = ActionTarget.resolve(request.target);
            DragAndDrop drop = DragAndDrop.prepare(source, target, request.point, request.keys);
            aContext.record(source, request.forJournal(target.locationOf(new WorkbenchScopeFinder())));

            // In a run of its own: a listener, that failed, comes before a
            // refusal, because since RDi 9.8 the drop goes on after it.
            DragAndDrop.Result result = ListenerFailures.run(source.getControl().getDisplay(), drop::perform);
            if (!result.isDropped()) {
                throw new ActionRejectedException(result.getText());
            }

            return result.getText();
        };
    }

    /**
     * The arguments of a call: the references of the source and the target, the
     * point and the keys.
     */
    static final class Request {

        private final JsonObject arguments;
        private final String ref;
        private final String target;
        private final Point point;
        private final int keys;

        private Request(JsonObject anArguments, String aRef, String aTarget, Point aPoint, int aKeys) {
            arguments = anArguments;
            ref = aRef;
            target = aTarget;
            point = aPoint;
            keys = aKeys;
        }

        /**
         * Reads the arguments.
         *
         * @param anArguments - arguments of the tool
         * @return the request
         * @throws IllegalArgumentException if the arguments do not fit
         */
        static Request parse(JsonObject anArguments) {

            String ref = UiArguments.getRef(anArguments);
            String target = UiArguments.getOptionalString(anArguments, ARGUMENT_TARGET);
            if (target == null) {
                throw new IllegalArgumentException("Argument '" + ARGUMENT_TARGET + "' is missing."); //$NON-NLS-1$ //$NON-NLS-2$
            }

            boolean hasX = isGiven(anArguments, ARGUMENT_X);
            boolean hasY = isGiven(anArguments, ARGUMENT_Y);
            if (hasX != hasY) {
                throw new IllegalArgumentException("Give both 'x' and 'y' or none."); //$NON-NLS-1$
            }
            Point point = hasX ? new Point(ToolArguments.getInt(anArguments, ARGUMENT_X, 0, 0), ToolArguments.getInt(anArguments, ARGUMENT_Y, 0, 0))
                : null;
            int keys = DropOperations.ofKeys(UiArguments.getOptionalString(anArguments, ARGUMENT_OPERATION));

            return new Request(anArguments, ref, target, point, keys);
        }

        private static boolean isGiven(JsonObject anArguments, String aName) {
            JsonElement element = anArguments.get(aName);
            return element != null && !element.isJsonNull();
        }

        /**
         * Returns the arguments for the journal: the target as an object with
         * its scope and locator, or its reference and type, if it has no
         * locator.
         *
         * @param aTarget - the location of the target
         * @return arguments for the journal
         */
        String forJournal(JsonObject aTarget) {

            JsonObject journal = new JsonObject();
            for (Map.Entry<String, JsonElement> argument : arguments.entrySet()) {
                journal.add(argument.getKey(), ARGUMENT_TARGET.equals(argument.getKey()) ? aTarget : argument.getValue());
            }

            return UiArguments.forJournal(journal);
        }
    }
}
