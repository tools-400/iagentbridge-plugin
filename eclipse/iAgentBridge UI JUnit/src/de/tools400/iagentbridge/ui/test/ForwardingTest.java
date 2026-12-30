/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Properties;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.forwarding.Forwarding;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient;
import de.tools400.iagentbridge.ui.forwarding.TestInstance;
import de.tools400.iagentbridge.ui.forwarding.TokenFile;

/**
 * The decisions of the forwarding, before it calls a test instance.
 */
public class ForwardingTest {

    private File home;
    private Properties properties;
    private Forwarding forwarding;

    @Before
    public void setUp() throws IOException {
        home = Files.createTempDirectory("iagentbridge-ui-test").toFile();
        properties = new Properties();
        properties.setProperty("user.home", home.getPath());
        forwarding = new Forwarding(new ForwardingClient(), properties);
    }

    @After
    public void tearDown() {
        File tokenFile = TokenFile.get(properties);
        tokenFile.delete();
        tokenFile.getParentFile().delete();
        home.delete();
    }

    @Test
    public void testForward_none() {

        McpToolResult result = forwarding.forward(Collections.<TestInstance> emptyList(), Arrays.asList("iAgentBridge (de)", "iAgentBridge (en)"),
            "iAgentBridge (de)", "ui_snapshot", new JsonObject());

        assertTrue(result.isError());
        assertEquals("No test instance with the UI tools is running. Start one of the launch configurations with -Diagentbridge.uiTools=true: "
            + "\"iAgentBridge (de)\", \"iAgentBridge (en)\".", result.getText());
    }

    @Test
    public void testForward_noneWithoutConfigurations() {

        McpToolResult result = forwarding.forward(Collections.<TestInstance> emptyList(), Collections.<String> emptyList(), "a", "ui_snapshot",
            new JsonObject());

        assertTrue(result.isError());
        assertTrue(result.getText(), result.getText().contains("-Diagentbridge.uiTools=true and -Diagentbridge.port=<port>"));
    }

    /**
     * Without 'instance' the only running test instance may be the one of
     * another session, so the call is rejected.
     */
    @Test
    public void testForward_withoutInstance() {

        McpToolResult one = forward(null, instance("a", "39196"));
        assertTrue(one.isError());
        assertEquals("Argument 'instance' is missing: the test instance of the changed plug-in. Running: \"a\" (port 39196). Use only the one of "
            + "the plug-in, that you test; start_launch starts it.", one.getText());

        McpToolResult several = forward(null, instance("a", "39196"), instance("b", "39396"));
        assertTrue(several.isError());
        assertTrue(several.getText(), several.getText().contains("Running: \"a\" (port 39196), \"b\" (port 39396). "));
    }

    /**
     * The own test instance ended and the one of another session runs.
     */
    @Test
    public void testForward_otherInstanceRuns() {

        McpToolResult result = forward("b", instance("a", "39196"));

        assertTrue(result.isError());
        assertEquals("The test instance \"b\" with the UI tools does not run. Running: \"a\" (port 39196). Use only the one of the plug-in, that "
            + "you test; start_launch starts it.", result.getText());
    }

    @Test
    public void testForward_selectsTheInstance() {

        // Without a token file the call ends before it is sent, with the name.
        McpToolResult result = forward("b", instance("a", "39196"), instance("b", "39396"));

        assertTrue(result.getText(), result.getText().startsWith("The token for the test instance \"b\" (port 39396) could not be read: "));
    }

    /**
     * The developer can start two instances with the same port by hand; the
     * second one has no server, also if one of them has no UI tools.
     */
    @Test
    public void testForward_samePort() {

        String expected = " have the same port. The one, that started second, has no server, so the call could reach the wrong one. Stop one of "
            + "them with stop_launch only, if you started it; otherwise ask the developer to end it.";
        McpToolResult result = forward("b", instance("a", "39196"), instance("b", "39196"));
        assertTrue(result.isError());
        assertEquals("The instances \"b\" (port 39196), \"a\" (port 39196)" + expected, result.getText());

        TestInstance withoutUiTools = TestInstance.ofCommandLine("c", "java -Diagentbridge.port=39196");
        assertEquals("The instances \"b\" (port 39196), \"c\" (port 39196)" + expected,
            forward("b", withoutUiTools, instance("b", "39196")).getText());
    }

    /**
     * Two running test instances have the same name, e.g. those of the launch
     * projects of two versions of RDi, started by hand.
     */
    @Test
    public void testForward_sameNameRunsTwice() {

        McpToolResult result = forward("a", instance("a", "39196"), instance("a", "39198"));

        assertTrue(result.isError());
        assertEquals("2 launches \"a\" run, so it is not clear, which one is meant. Ask the developer to end the ones, that are not needed, "
            + "in the view Debug: the UI tools cannot reach the RDi, in which the developer works.", result.getText());
    }

    @Test
    public void testForward_withoutUiTools() {

        McpToolResult result = forward("c", TestInstance.ofCommandLine("c", "java -Diagentbridge.port=39196"));

        assertTrue(result.getText(), result.getText().startsWith("No test instance with the UI tools is running. "));
    }

    private McpToolResult forward(String anInstance, TestInstance... aRunning) {
        return forwarding.forward(Arrays.asList(aRunning), Collections.<String> emptyList(), anInstance, "ui_snapshot", new JsonObject());
    }

    @Test
    public void testForward_noPort() {

        McpToolResult result = forwarding.forward(Arrays.asList(TestInstance.fromCommandLine("a", "java -Diagentbridge.uiTools=true")),
            Collections.<String> emptyList(), "a", "ui_snapshot", new JsonObject());

        assertTrue(result.isError());
        assertTrue(result.getText(), result.getText().startsWith("The test instance \"a\" has no valid -Diagentbridge.port"));
    }

    @Test
    public void testForward_noTokenFile() {

        McpToolResult result = forwarding.forward(Arrays.asList(instance("a", "39196")), Collections.<String> emptyList(), "a", "ui_snapshot",
            new JsonObject());

        assertTrue(result.isError());
        assertTrue(result.getText(), result.getText().startsWith("The token for the test instance \"a\" (port 39196) could not be read: "));
        assertTrue(result.getText(), result.getText()
            .endsWith(". Ask the developer to check the token file of iAgentBridge or -Diagentbridge.token of the launch configuration."));
    }

    private static TestInstance instance(String aName, String aPort) {
        return TestInstance.fromCommandLine(aName, "java -Diagentbridge.uiTools=true -Diagentbridge.port=" + aPort);
    }
}
