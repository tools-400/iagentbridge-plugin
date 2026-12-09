/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * The weights of a SashForm, as ui_resize sets them, ui_expect checks them and
 * the snapshot shows them at a sash: one whole number per area of the SashForm,
 * also for a hidden one, at least 0 and together greater than 0, as
 * SashForm.setWeights() wants it. Has no SWT types, so that it can be tested
 * outside of RDi.
 */
public final class SashWeights {

    /** Name of the argument of ui_resize and ui_expect */
    public static final String ARGUMENT_WEIGHTS = "weights"; //$NON-NLS-1$

    /**
     * Smallest size of an area next to a sash, that is moved: DRAG_MINIMUM of
     * SashForm, which a drag with the mouse keeps, too
     */
    public static final int DRAG_MINIMUM = 20;

    private SashWeights() {
    }

    /**
     * Reads the argument 'weights'.
     *
     * @param anArguments - arguments of the tool
     * @return the weights or <code>null</code>, if the argument is missing
     * @throws IllegalArgumentException if it is no array of whole numbers of at
     *         least 0, or if they add up to 0 or to more than
     *         Integer.MAX_VALUE, where SashForm.setWeights() overflows
     */
    public static int[] parse(JsonObject anArguments) {

        JsonElement element = anArguments.get(ARGUMENT_WEIGHTS);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonArray() || element.getAsJsonArray().size() == 0) {
            throw invalid();
        }

        JsonArray array = element.getAsJsonArray();
        int[] weights = new int[array.size()];
        long sum = 0;
        for (int i = 0; i < weights.length; i++) {
            JsonElement weight = array.get(i);
            if (!weight.isJsonPrimitive() || !weight.getAsJsonPrimitive().isNumber()) {
                throw invalid();
            }
            double value = weight.getAsDouble();
            if (value != Math.rint(value) || value < 0 || value > Integer.MAX_VALUE) {
                throw invalid();
            }
            weights[i] = (int)value;
            sum += weights[i];
        }
        if (sum == 0) {
            throw new IllegalArgumentException("Argument '" + ARGUMENT_WEIGHTS + "' has no weight greater than 0."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (sum > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Argument '" + ARGUMENT_WEIGHTS + "' adds up to more than " + Integer.MAX_VALUE //$NON-NLS-1$ //$NON-NLS-2$
                + "; give smaller weights, e.g. in per mille as the snapshot shows them."); //$NON-NLS-1$
        }

        return weights;
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Argument '" + ARGUMENT_WEIGHTS //$NON-NLS-1$
            + "' must be an array of whole numbers of at least 0, one for each area of the SashForm, e.g. [262, 738]."); //$NON-NLS-1$
    }

    /**
     * Returns the weights as a JSON array, e.g. for the journal.
     *
     * @param aWeights - the weights
     * @return array
     */
    public static JsonArray toJson(int[] aWeights) {
        JsonArray array = new JsonArray();
        for (int weight : aWeights) {
            array.add(new JsonPrimitive(Integer.valueOf(weight)));
        }
        return array;
    }

    /**
     * Checks, that there is one weight for each area of a SashForm.
     *
     * @param aWeights - the weights
     * @param anAreas - number of the areas of the SashForm, hidden ones
     *        included
     * @throws IllegalArgumentException if the numbers differ
     */
    public static void checkCount(int[] aWeights, int anAreas) {
        if (aWeights.length != anAreas) {
            throw new IllegalArgumentException("'" + ARGUMENT_WEIGHTS + "' has " + aWeights.length + " values, but the SashForm has " + anAreas //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + " areas. Give one weight for each area, also for a hidden one, as the snapshot shows them at a sash."); //$NON-NLS-1$
        }
    }

    /**
     * Limits the movement of a sash, so that both areas next to it keep at
     * least {@link #DRAG_MINIMUM} pixels, like a drag does it. If they are
     * smaller together than twice the minimum, the sash does not move.
     *
     * @param aBeforeSize - size of the area in front of the sash in pixels
     * @param anAfterSize - size of the area behind the sash in pixels
     * @param aBy - the movement in pixels, positive to the right (down)
     * @return the movement within the limits
     */
    public static int limit(int aBeforeSize, int anAfterSize, int aBy) {

        int total = aBeforeSize + anAfterSize;
        if (total < 2 * DRAG_MINIMUM) {
            return 0;
        }

        long before = (long)aBeforeSize + aBy;
        before = Math.max(DRAG_MINIMUM, Math.min(total - DRAG_MINIMUM, before));

        return (int)(before - aBeforeSize);
    }

    /**
     * Returns the weights after moving a sash: the two areas next to it share
     * their weights in the ratio of their new sizes, like SashForm does it at
     * the end of a drag; the other areas keep theirs.
     *
     * @param aWeights - the weights of all areas
     * @param aBefore - index of the area in front of the sash
     * @param anAfter - index of the area behind the sash
     * @param aBeforeSize - size of the area in front of the sash in pixels
     * @param anAfterSize - size of the area behind the sash in pixels
     * @param aBy - the movement in pixels, within the limits of
     *        {@link #limit(int, int, int)}
     * @return the new weights: the two areas next to the sash each at least 1,
     *         the others unchanged; all unchanged, if the two areas have no
     *         pixels or weigh less than 2 together
     */
    public static int[] move(int[] aWeights, int aBefore, int anAfter, int aBeforeSize, int anAfterSize, int aBy) {

        int[] weights = aWeights.clone();
        int total = aBeforeSize + anAfterSize;
        long combined = (long)aWeights[aBefore] + aWeights[anAfter];
        if (total <= 0 || combined < 2) {
            return weights;
        }

        long before = Math.round((double)combined * (aBeforeSize + aBy) / total);
        before = Math.max(1, Math.min(combined - 1, before));
        weights[aBefore] = (int)before;
        weights[anAfter] = (int)(combined - before);

        return weights;
    }

    /**
     * Returns the weights as the snapshot and the results show them.
     *
     * @param aWeights - the weights
     * @return e.g. '237,762'
     */
    public static String format(int[] aWeights) {
        StringBuilder text = new StringBuilder();
        for (int weight : aWeights) {
            text.append(text.length() == 0 ? "" : ",").append(weight); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return text.toString();
    }
}
