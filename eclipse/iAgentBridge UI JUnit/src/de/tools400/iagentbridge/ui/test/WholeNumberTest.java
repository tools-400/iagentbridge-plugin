/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.WholeNumber;

/**
 * The text of a spinner on the page 'UI tools', as the page checks it: a whole
 * number within the range, like the IntegerFieldEditor, because the spinner
 * takes any digits, but keeps its last valid value, so that '12' in the line
 * width would store 1 (review 2.1 of the change of the preview).
 */
public class WholeNumberTest {

    @Test
    public void testIsInRange() {
        assertTrue(WholeNumber.isInRange("3", 1, 10)); //$NON-NLS-1$
        assertTrue("the minimum", WholeNumber.isInRange("1", 1, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue("the maximum", WholeNumber.isInRange("10", 1, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue("0 of a padding", WholeNumber.isInRange("0", 0, 50)); //$NON-NLS-1$ //$NON-NLS-2$

        assertFalse("above the maximum", WholeNumber.isInRange("12", 1, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("below the minimum", WholeNumber.isInRange("0", 1, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("negative", WholeNumber.isInRange("-1", 0, 50)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("empty", WholeNumber.isInRange("", 1, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("no number", WholeNumber.isInRange("abc", 1, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("blanks, like the IntegerFieldEditor", WholeNumber.isInRange(" 3", 1, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("blanks, like the IntegerFieldEditor", WholeNumber.isInRange("3 ", 1, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("too large for an int", WholeNumber.isInRange("99999999999", 0, 50)); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("no text", WholeNumber.isInRange(null, 1, 10)); //$NON-NLS-1$
    }
}
