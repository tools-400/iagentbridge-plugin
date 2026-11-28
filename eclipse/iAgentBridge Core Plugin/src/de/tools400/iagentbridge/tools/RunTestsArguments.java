/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import com.google.gson.JsonObject;

/**
 * The arguments of the tool run_tests: their names, their defaults and the
 * input schema.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
public final class RunTestsArguments {

    static final String LAUNCH = "launch"; //$NON-NLS-1$
    static final String TIMEOUT_SECONDS = "timeoutSeconds"; //$NON-NLS-1$
    static final String MAX_FAILURES = "maxFailures"; //$NON-NLS-1$

    static final int DEFAULT_TIMEOUT_SECONDS = 600;
    static final int DEFAULT_MAX_FAILURES = 20;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"launch\":{\"type\":\"string\",\"description\":\"Name of a JUnit or JUnit Plug-in Test launch configuration " //$NON-NLS-1$
        + "of RDi, as RDi shows it in Run > Run Configurations, e.g. 'iAgentBridge JUnit'.\"}," //$NON-NLS-1$
        + "\"timeoutSeconds\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"Maximum duration of the test run in " //$NON-NLS-1$
        + "seconds, from the launch to the end of the last test, including the start of the test VM. Default: 600.\"}," //$NON-NLS-1$
        + "\"maxFailures\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"Maximum number of failed tests and of ignored " //$NON-NLS-1$
        + "tests with a reason, that are returned. If there are more, truncated is true. Default: 20.\"}},\"required\":[\"launch\"]}"; //$NON-NLS-1$

    private RunTestsArguments() {
    }

    /**
     * Returns the input schema of run_tests.
     *
     * @return JSON schema of the arguments
     */
    public static JsonObject inputSchema() {
        return JsonTexts.parse(INPUT_SCHEMA).getAsJsonObject();
    }
}
