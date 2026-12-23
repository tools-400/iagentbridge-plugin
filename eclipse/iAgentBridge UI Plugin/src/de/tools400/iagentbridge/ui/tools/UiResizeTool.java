/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.SashWeights;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.swt.ActionTarget;
import de.tools400.iagentbridge.ui.swt.SashMover;

/**
 * Tool 'ui_resize': changes the size of a part of a window. Currently it moves
 * a sash of a SashForm by setting the weights of the SashForm. The journal
 * records the weights, also if the agent gave a position or a movement in
 * pixels, so that a replay gives the same split at every size of the window.
 */
public class UiResizeTool extends AbstractActionTool {

    private static final String ARGUMENT_POSITION = "position"; //$NON-NLS-1$
    private static final String ARGUMENT_BY = "by"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Changes the size of a part of a window in the test instance of RDi. Currently: moves a " //$NON-NLS-1$
        + "sash (divider) of a SashForm, e.g. between the tree and the tabs of Run Configurations, by setting the weights of the SashForm; " //$NON-NLS-1$
        + "give exactly one of 'weights', 'position' or 'by'. A script records the weights, so that a replay gives the same split at every " //$NON-NLS-1$
        + "size of the window; set the size of an image with ui_screenshot after this step. Other targets are rejected." //$NON-NLS-1$
        + ACTION_SUFFIX;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"ref\":{\"type\":\"string\",\"description\":\"Reference of a sash from a snapshot, e.g. w17, or of its SashForm; the SashForm " //$NON-NLS-1$
        + "with 'position' or 'by' only, if it has one sash.\"}," //$NON-NLS-1$
        + "\"weights\":{\"type\":\"array\",\"items\":{\"type\":\"integer\"},\"description\":\"New weights of all areas of the SashForm, " //$NON-NLS-1$
        + "hidden ones included, each at least 0 and together greater than 0, e.g. [262, 738]; the snapshot shows the current ones at " //$NON-NLS-1$
        + "the sash.\"}," //$NON-NLS-1$
        + "\"position\":{\"type\":\"integer\",\"description\":\"New position of the sash in pixels from the left (top) edge of the " //$NON-NLS-1$
        + "SashForm, at its current size.\"}," //$NON-NLS-1$
        + "\"by\":{\"type\":\"integer\",\"description\":\"Movement of the sash in pixels, positive to the right (down).\"}," //$NON-NLS-1$
        + SNAPSHOT_PROPERTY + "},\"required\":[\"ref\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.RESIZE;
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

            ActionTarget given = ActionTarget.resolve(request.ref);
            SashMover mover = SashMover.of(given, request.weights == null);
            ActionTarget target = ActionTarget.of(mover.getSash());
            target.check(false);

            int[] before = mover.getWeights();
            int[] weights;
            boolean limited = false;
            if (request.weights != null) {
                SashWeights.checkCount(request.weights, mover.getAreaCount());
                weights = request.weights;
            } else {
                int by = request.position != null ? mover.byOf(request.position.intValue()) : request.by.intValue();
                int possible = mover.limit(by);
                limited = possible != by;
                weights = mover.moved(possible);
            }

            aContext.record(target, request.forJournal(weights));
            mover.setWeights(weights);

            return "Set the weights of the SashForm of " + target.describe() + " to " + SashWeights.format(mover.getWeights()) //$NON-NLS-1$ //$NON-NLS-2$
                + " (before " + SashWeights.format(before) + "): " + mover.describeSizes() + "." //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + (limited ? " The sash stopped, so that both areas next to it keep " + SashWeights.DRAG_MINIMUM + " px, like a drag does." //$NON-NLS-1$ //$NON-NLS-2$
                    : ""); //$NON-NLS-1$
        };
    }

    /**
     * The arguments of a call: the reference and exactly one of the weights,
     * the position and the movement.
     */
    static final class Request {

        private final JsonObject arguments;
        private final String ref;
        private final int[] weights;
        private final Integer position;
        private final Integer by;

        private Request(JsonObject anArguments, String aRef, int[] aWeights, Integer aPosition, Integer aBy) {
            arguments = anArguments;
            ref = aRef;
            weights = aWeights;
            position = aPosition;
            by = aBy;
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
            int[] weights = SashWeights.parse(anArguments);
            boolean hasPosition = isGiven(anArguments, ARGUMENT_POSITION);
            boolean hasBy = isGiven(anArguments, ARGUMENT_BY);
            int given = (weights == null ? 0 : 1) + (hasPosition ? 1 : 0) + (hasBy ? 1 : 0);
            if (given != 1) {
                throw new IllegalArgumentException("Give exactly one of '" + SashWeights.ARGUMENT_WEIGHTS + "', '" + ARGUMENT_POSITION + "' and '" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                    + ARGUMENT_BY + "'."); //$NON-NLS-1$
            }
            Integer position = hasPosition ? Integer.valueOf(ToolArguments.getInt(anArguments, ARGUMENT_POSITION, 0, 0)) : null;
            Integer by = hasBy ? Integer.valueOf(ToolArguments.getInt(anArguments, ARGUMENT_BY, 0, Integer.MIN_VALUE)) : null;

            return new Request(anArguments, ref, weights, position, by);
        }

        private static boolean isGiven(JsonObject anArguments, String aName) {
            JsonElement element = anArguments.get(aName);
            return element != null && !element.isJsonNull();
        }

        /**
         * Returns the arguments for the journal: always the weights, that are
         * set, in place of a position or a movement.
         *
         * @param aWeights - the weights, that are set
         * @return arguments for the journal
         */
        String forJournal(int[] aWeights) {

            JsonObject journal = new JsonObject();
            for (Map.Entry<String, JsonElement> argument : arguments.entrySet()) {
                String name = argument.getKey();
                if (!ARGUMENT_POSITION.equals(name) && !ARGUMENT_BY.equals(name) && !SashWeights.ARGUMENT_WEIGHTS.equals(name)) {
                    journal.add(name, argument.getValue());
                }
            }
            journal.add(SashWeights.ARGUMENT_WEIGHTS, SashWeights.toJson(aWeights));

            return UiArguments.forJournal(journal);
        }
    }
}
