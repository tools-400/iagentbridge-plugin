/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.After;
import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpDispatcher;
import de.tools400.iagentbridge.mcp.McpHttpServer;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.forwarding.TestInstance;
import de.tools400.iagentbridge.ui.launches.Identity;

/**
 * Who answers at the port of a launch: Identity against a real McpHttpServer,
 * whose tool workspace_info returns a workspace.
 */
public class IdentityTest {

    private static final String TOKEN = "identity-token"; //$NON-NLS-1$
    private static final String WORKSPACE = "C:\\workspaces\\runtime-test"; //$NON-NLS-1$

    private McpHttpServer server;

    @After
    public void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    public void testSameOrOtherWorkspace() throws IOException {
        start();
        assertEquals(Identity.Result.SAME, Identity.check(instance("iAgentBridge (de)"), WORKSPACE.toLowerCase())); //$NON-NLS-1$
        assertEquals(Identity.Result.OTHER, Identity.check(instance("iAgentBridge (de)"), "C:\\workspaces\\other")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testBraceInTheName() throws IOException {
        start();
        // The answer starts with the line 'Test instance "Test {de}" (port
        // N):'.
        assertEquals(Identity.Result.SAME, Identity.check(instance("Test {de}"), WORKSPACE)); //$NON-NLS-1$
    }

    @Test
    public void testWithoutLocation() throws IOException {
        start();
        // The workspace of the launch configuration is not known.
        assertEquals(Identity.Result.UNKNOWN, Identity.check(instance("iAgentBridge (de)"), null)); //$NON-NLS-1$
    }

    @Test
    public void testNoAnswer() throws IOException {
        start();
        TestInstance instance = instance("iAgentBridge (de)"); //$NON-NLS-1$
        server.stop();
        server = null;
        assertEquals(Identity.Result.NO_ANSWER, Identity.check(instance, WORKSPACE));
    }

    /**
     * Another server rejects the token of the command line: its server has this
     * very token.
     */
    @Test
    public void testRejectedTokenOfTheCommandLine() throws IOException {
        start();
        TestInstance instance = TestInstance.fromCommandLine("iAgentBridge (de)", //$NON-NLS-1$
            "java -Diagentbridge.uiTools=true -Diagentbridge.port=" + server.getPort() + " -Diagentbridge.token=other"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Identity.Result.OTHER, Identity.check(instance, WORKSPACE));
    }

    /**
     * The server rejects the token of the token file: 'New Token' may have
     * replaced it after the start of the instance, which is no other process.
     */
    @Test
    public void testRejectedTokenOfTheTokenFile() throws IOException {
        start();
        assertEquals(Identity.Result.REJECTED, checkWithTokenFile(server.getPort()));
    }

    /**
     * Another program at the port answers with another status than 401: it is
     * another process, also for an instance without a token on its command
     * line.
     */
    @Test
    public void testOtherProgram() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            Thread answerer = new Thread(() -> answerNotFound(socket), "answer"); //$NON-NLS-1$
            answerer.setDaemon(true);
            answerer.start();
            assertEquals(Identity.Result.OTHER, checkWithTokenFile(socket.getLocalPort()));
        }
    }

    /**
     * Checks an instance without a token on its command line, that reads the
     * token file of a home directory of its own: never the one of the user.
     */
    private static Identity.Result checkWithTokenFile(int aPort) throws IOException {

        TestInstance instance = TestInstance.fromCommandLine("iAgentBridge (de)", //$NON-NLS-1$
            "java -Diagentbridge.uiTools=true -Diagentbridge.port=" + aPort); //$NON-NLS-1$
        File home = Files.createTempDirectory("identity-home").toFile(); //$NON-NLS-1$
        File tokenFile = new File(new File(home, ".iagentbridge"), "token"); //$NON-NLS-1$ //$NON-NLS-2$
        tokenFile.getParentFile().mkdirs();
        Files.write(tokenFile.toPath(), "token-after-new-token".getBytes(StandardCharsets.US_ASCII)); //$NON-NLS-1$
        String userHome = System.getProperty("user.home"); //$NON-NLS-1$
        System.setProperty("user.home", home.getPath()); //$NON-NLS-1$
        try {
            return Identity.check(instance, WORKSPACE);
        } finally {
            System.setProperty("user.home", userHome); //$NON-NLS-1$
            tokenFile.delete();
            tokenFile.getParentFile().delete();
            home.delete();
        }
    }

    /**
     * Accepts one connection, reads the request and answers like a web server,
     * that does not know the path.
     */
    private static void answerNotFound(ServerSocket aSocket) {
        try (Socket connection = aSocket.accept()) {
            InputStream in = connection.getInputStream();
            StringBuilder head = new StringBuilder();
            int c;
            while (!head.toString().endsWith("\r\n\r\n") && (c = in.read()) != -1) { //$NON-NLS-1$
                head.append((char)c);
            }
            Matcher length = Pattern.compile("(?i)content-length: *(\\d+)").matcher(head); //$NON-NLS-1$
            for (int remaining = length.find() ? Integer.parseInt(length.group(1)) : 0; remaining > 0 && in.read() != -1; remaining--) {
                // Skips the body of the call.
            }
            OutputStream out = connection.getOutputStream();
            String answer = "HTTP/1.1 404 Not Found\r\nContent-Length: 9\r\nConnection: close\r\n\r\nNot Found"; //$NON-NLS-1$
            out.write(answer.getBytes(StandardCharsets.US_ASCII));
            out.flush();
        } catch (IOException e) {
            // The test fails on the result.
        }
    }

    private void start() throws IOException {
        server = new McpHttpServer(new McpDispatcher("test-server", "1.0", null, Arrays.<IMcpTool> asList(new WorkspaceInfo())), TOKEN); //$NON-NLS-1$ //$NON-NLS-2$
        server.start(0);
    }

    private TestInstance instance(String aName) {
        return TestInstance.fromCommandLine(aName,
            "java -Diagentbridge.uiTools=true -Diagentbridge.port=" + server.getPort() + " -Diagentbridge.token=" + TOKEN); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Answers like the tool workspace_info of the core.
     */
    private static final class WorkspaceInfo implements IMcpTool {

        @Override
        public String getName() {
            return "workspace_info"; //$NON-NLS-1$
        }

        @Override
        public String getDescription() {
            return "Test tool workspace_info"; //$NON-NLS-1$
        }

        @Override
        public JsonObject getInputSchema() {
            return new JsonParser().parse("{\"type\":\"object\",\"properties\":{}}").getAsJsonObject(); //$NON-NLS-1$
        }

        @Override
        public McpToolResult execute(JsonObject anArguments) {
            JsonObject answer = new JsonObject();
            answer.addProperty("product", "IBM Rational Developer for i"); //$NON-NLS-1$ //$NON-NLS-2$
            answer.addProperty("workspace", WORKSPACE); //$NON-NLS-1$
            return McpToolResult.success(answer.toString());
        }
    }
}
