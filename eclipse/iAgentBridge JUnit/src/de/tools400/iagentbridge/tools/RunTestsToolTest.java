/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;

/**
 * The texts of run_tests, that need no launch. The test lies in the package of
 * the class, because the methods are package visible.
 */
public class RunTestsToolTest {

    /**
     * run_tests rejects a name, that several launch configurations have, e.g.
     * those of the launch projects of two versions of RDi.
     */
    @Test
    public void testSeveralConfigurations() {
        assertEquals(
            "2 launch configurations are named 'Markdown Editor JUnit': /Markdown Editor JUnit/launches/Markdown Editor JUnit.launch, " //$NON-NLS-1$
                + "local. It is not clear, which one is meant. Ask the developer to close the projects of the ones, that are not needed, or to " //$NON-NLS-1$
                + "rename one.", //$NON-NLS-1$
            RunTestsTool.severalConfigurations("Markdown Editor JUnit", //$NON-NLS-1$
                Arrays.asList("/Markdown Editor JUnit/launches/Markdown Editor JUnit.launch", "local"))); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
