/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.forwarding;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.Hints;
import de.tools400.iagentbridge.ui.model.LaunchNames;

/**
 * Forwards a call of a UI tool from the RDi, in which the developer works, to
 * the running test instance with the UI tools, that the call names.
 */
public final class Forwarding {

    private final ForwardingClient client;
    private final Properties properties;

    /**
     * Creates the forwarding.
     *
     * @param aClient - client, that calls the test instance
     * @param aProperties - system properties with 'user.home', for the token
     *        file
     */
    public Forwarding(ForwardingClient aClient, Properties aProperties) {
        client = aClient;
        properties = aProperties;
    }

    /**
     * Forwards a call to the test instance, that the call names. A call without
     * a name is rejected also, if only one runs: it may be the one of another
     * session, after the own one ended.
     *
     * @param aRunning - the running Eclipse Applications, with and without the
     *        UI tools
     * @param aConfigurations - names of the launch configurations with
     *        '-Diagentbridge.uiTools=true', for the message, that none runs
     * @param anInstance - name of the launch configuration of the test instance
     *        or <code>null</code>
     * @param aToolName - name of the tool
     * @param anArguments - arguments of the tool
     * @return result of the tool in the test instance or an error result
     */
    public McpToolResult forward(List<TestInstance> aRunning, List<String> aConfigurations, String anInstance, String aToolName,
        JsonObject anArguments) {

        List<TestInstance> testInstances = new ArrayList<>();
        for (TestInstance running : aRunning) {
            if (running.hasUiTools()) {
                testInstances.add(running);
            }
        }
        if (testInstances.isEmpty()) {
            return McpToolResult.error(noTestInstance(aConfigurations));
        }

        List<TestInstance> named = named(testInstances, anInstance);
        if (named.isEmpty()) {
            return McpToolResult.error((anInstance == null ? "Argument 'instance' is missing: the test instance of the changed plug-in." //$NON-NLS-1$
                : "The test instance \"" + anInstance + "\" with the UI tools does not run.") + " Running: " + describe(testInstances) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + ". Use only the one of the plug-in, that you test; start_launch starts it."); //$NON-NLS-1$
        }
        if (named.size() > 1) {
            return McpToolResult.error(LaunchNames.severalRunning(anInstance, named.size()));
        }

        TestInstance instance = named.get(0);

        if (instance.getPort() == null) {
            return McpToolResult.error("The test instance " + instance.describe() //$NON-NLS-1$
                + " has no valid -Diagentbridge.port in its command line. Add it to the VM arguments of the launch configuration."); //$NON-NLS-1$
        }

        for (TestInstance other : aRunning) {
            if (other != instance && instance.getPort().equals(other.getPort())) {
                return McpToolResult.error("The instances " + describe(Arrays.asList(instance, other)) //$NON-NLS-1$
                    + " have the same port. The one, that started second, has no server, so the call could reach the wrong one. " //$NON-NLS-1$
                    + Hints.foreignLaunch("one of them")); //$NON-NLS-1$
            }
        }

        String token;
        try {
            token = token(instance, properties);
        } catch (IOException e) {
            return McpToolResult.error(Hints.after(
                "The token for the test instance " + instance.describe() + " could not be read: " //$NON-NLS-1$ //$NON-NLS-2$
                    + e.getMessage(),
                "Ask the developer to check the token file of iAgentBridge or -Diagentbridge.token of the launch configuration.")); //$NON-NLS-1$
        }

        return client.call(instance, token, aToolName, anArguments);
    }

    /**
     * Returns the token of an instance: the one of its command line, or else
     * the one of the token file.
     *
     * @param anInstance - the instance
     * @param aProperties - system properties with 'user.home', for the token
     *        file
     * @return the token
     * @throws IOException if the token file cannot be read
     */
    public static String token(TestInstance anInstance, Properties aProperties) throws IOException {
        String token = anInstance.getToken();
        return token != null ? token : TokenFile.read(aProperties);
    }

    private static List<TestInstance> named(List<TestInstance> anInstances, String aName) {
        List<TestInstance> named = new ArrayList<>();
        for (TestInstance instance : anInstances) {
            if (instance.getName().equals(aName)) {
                named.add(instance);
            }
        }
        return named;
    }

    private static String describe(List<TestInstance> anInstances) {
        StringBuilder text = new StringBuilder();
        for (TestInstance instance : anInstances) {
            text.append(text.length() == 0 ? "" : ", ").append(instance.describe()); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return text.toString();
    }

    private static String noTestInstance(List<String> aConfigurations) {

        StringBuilder message = new StringBuilder("No test instance with the UI tools is running. "); //$NON-NLS-1$
        if (aConfigurations.isEmpty()) {
            return message.append("Start an Eclipse Application with the VM arguments -Diagentbridge.uiTools=true and -Diagentbridge.port=<port>.") //$NON-NLS-1$
                .toString();
        }

        message.append("Start one of the launch configurations with -Diagentbridge.uiTools=true: "); //$NON-NLS-1$
        for (int i = 0; i < aConfigurations.size(); i++) {
            message.append(i == 0 ? "" : ", ").append('"').append(aConfigurations.get(i)).append('"'); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return message.append('.').toString();
    }
}
