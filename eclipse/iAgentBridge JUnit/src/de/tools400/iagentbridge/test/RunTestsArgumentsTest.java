/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.test;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import de.tools400.iagentbridge.tools.RunTestsArguments;

/**
 * The agent reads only the description and the input schema of run_tests: the
 * argument maxFailures limits the failed tests and the ignored tests with a
 * reason, and truncated tells, that either list was cut.
 */
public class RunTestsArgumentsTest {

    @Test
    public void testMaxFailuresNamesTheIgnoredTests() {
        String description = RunTestsArguments.inputSchema().getAsJsonObject("properties").getAsJsonObject("maxFailures").get("description")
            .getAsString();

        assertEquals("Maximum number of failed tests and of ignored tests with a reason, that are returned. If there are more, truncated is "
            + "true. Default: 20.", description);
    }
}
