/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

/**
 * Checks the text of a field of a whole number, as a spinner of a preference
 * page shows it: the spinner takes any digits, but keeps its last valid value,
 * so the page checks the text itself (review 2.1 of the change of the preview).
 */
public final class WholeNumber {

    private WholeNumber() {
    }

    /**
     * Returns whether a text is a whole number within a range: like the
     * IntegerFieldEditor without trimming it.
     *
     * @param aText - the text, or <code>null</code>
     * @param aMinimum - the smallest value
     * @param aMaximum - the largest value
     * @return <code>true</code>, if the text is a number from the minimum to
     *         the maximum
     */
    public static boolean isInRange(String aText, int aMinimum, int aMaximum) {
        if (aText == null) {
            return false;
        }
        try {
            int value = Integer.parseInt(aText);
            return value >= aMinimum && value <= aMaximum;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
