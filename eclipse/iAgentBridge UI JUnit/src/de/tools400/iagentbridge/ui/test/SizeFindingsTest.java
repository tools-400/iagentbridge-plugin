/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.SizeFindings;

/**
 * The texts of the findings of the size of a shell for an image of the
 * documentation, and which findings a probe adds.
 */
public class SizeFindingsTest {

    @Test
    public void testTexts() {
        assertEquals("Tab 'Prototype' of ctabfolder [w12] is hidden: the shell must be wider.", //$NON-NLS-1$
            SizeFindings.hiddenTab("Prototype", "ctabfolder [w12]")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("text [w31] must be scrolled vertically: it shows 60 % of its content.", SizeFindings.scrolled("text [w31]", true, 60)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("tree [w20] must be scrolled horizontally: it shows 90 % of its content.", SizeFindings.scrolled("tree [w20]", false, 90)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("button \"Apply\" [w45] is only partly visible in its parent.", SizeFindings.partlyVisible("button \"Apply\" [w45]")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("button \"Apply\" [w45] lies outside of its parent.", SizeFindings.outside("button \"Apply\" [w45]")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("The text of label \"Name:\" [w50] is cut off: it needs 140 px, it has 120.", //$NON-NLS-1$
            SizeFindings.cutOff("label \"Name:\" [w50]", 140, 120)); //$NON-NLS-1$
        assertEquals("Size: nothing must be scrolled or is cut off; 80 px after the last tab.", SizeFindings.nothingHidden(Integer.valueOf(80))); //$NON-NLS-1$
        assertEquals("Size: nothing must be scrolled or is cut off.", SizeFindings.nothingHidden(null)); //$NON-NLS-1$
        assertEquals("The shell cannot be narrower than 1020 px.", SizeFindings.refused(1000, 1020).getFindings().get(0).getText()); //$NON-NLS-1$
        assertEquals("The screen limits the width of the shell to 1900 px.", SizeFindings.refused(2000, 1900).getFindings().get(0).getText()); //$NON-NLS-1$
    }

    /**
     * A finding is new, if its kind or its widget is new; the numbers of its
     * text do not count.
     */
    @Test
    public void testFirstNewFinding() {
        SizeFindings base = new SizeFindings.Builder().add("vertical", "w31", SizeFindings.scrolled("text [w31]", true, 60)).build(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        SizeFindings same = new SizeFindings.Builder().add("vertical", "w31", SizeFindings.scrolled("text [w31]", true, 40)).build(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertNull(same.firstNewFinding(base));

        SizeFindings more = new SizeFindings.Builder().add("vertical", "w31", SizeFindings.scrolled("text [w31]", true, 40)) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            .add("horizontal", "w31", SizeFindings.scrolled("text [w31]", false, 90)).build(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("text [w31] must be scrolled horizontally: it shows 90 % of its content.", more.firstNewFinding(base).getText()); //$NON-NLS-1$
        assertNull(base.firstNewFinding(more));
    }
}
