/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.test;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

import org.junit.Test;

import de.tools400.iagentbridge.ClientCommands;
import de.tools400.iagentbridge.ServerSettings;
import de.tools400.iagentbridge.TokenFilePath;

public class ClientCommandsTest {

    @Test
    public void testSuggestServerName() {
        assertEquals("rdi096", ClientCommands.suggestServerName(9, 6));
        assertEquals("rdi099", ClientCommands.suggestServerName(9, 9));
        assertEquals("rdi100", ClientCommands.suggestServerName(10, 0));
    }

    @Test
    public void testSuggestServerName_unknownVersion() {
        assertEquals("iagentbridge", ClientCommands.suggestServerName(0, 0));
        assertEquals("iagentbridge", ClientCommands.suggestServerName(9, 10));
    }

    /**
     * The command gives the server a time limit of 15 minutes, so that Claude
     * Code waits for long tools like run_tests (without it, it waits 60 s).
     * PowerShell builds the JSON and passes it on stdin, so that no quotes of
     * the JSON get lost on the command line. A token file outside of the home
     * directory of the shell is named by its full path in single quotes; its
     * separator is the one of the JVM, so that the test passes on every
     * platform.
     */
    @Test
    public void testCreateClaudeCodeCommand_tokenFile() {
        assertEquals("@{type='http'; url='http://127.0.0.1:39096/mcp'; headers=@{Authorization='Bearer ' + (Get-Content "
            + "'C:\\Users\\it''s me" + File.separator + ".iagentbridge" + File.separator + "token')}; timeout=900000} | "
            + "ConvertTo-Json -Compress | claude mcp add-json --scope user rdi096 -",
            ClientCommands.createClaudeCodeCommand("rdi096", "http://127.0.0.1:39096/mcp",
                tokenFilePath("Windows 11", "C:\\Users\\it's me", Collections.<String, String> emptyMap())));
    }

    /**
     * The command names the token file by the home directory of the shell, so
     * that it does not contain the name of the user.
     */
    @Test
    public void testCreateClaudeCodeCommand_tokenFileInHome_windows() {
        assertEquals("@{type='http'; url='http://127.0.0.1:39096/mcp'; headers=@{Authorization='Bearer ' + (Get-Content "
            + "\"$env:USERPROFILE\\.iagentbridge\\token\")}; timeout=900000} | ConvertTo-Json -Compress | claude mcp add-json --scope user rdi096 -",
            ClientCommands.createClaudeCodeCommand("rdi096", "http://127.0.0.1:39096/mcp",
                tokenFilePath("Windows 11", "C:\\Users\\demo", Collections.singletonMap("USERPROFILE", "C:\\Users\\demo"))));
    }

    @Test
    public void testCreateClaudeCodeCommand_tokenFileInHome_linux() {
        assertEquals(
            "@{type='http'; url='http://127.0.0.1:39096/mcp'; headers=@{Authorization='Bearer ' + (Get-Content "
                + "\"$HOME/.iagentbridge/token\")}; timeout=900000} | ConvertTo-Json -Compress | claude mcp add-json --scope user rdi096 -",
            ClientCommands.createClaudeCodeCommand("rdi096", "http://127.0.0.1:39096/mcp",
                tokenFilePath("Linux", "/home/demo", Collections.singletonMap("HOME", "/home/demo"))));
    }

    @Test
    public void testCreateClaudeCodeCommand_tokenProperty() {
        assertEquals(
            "@{type='http'; url='http://127.0.0.1:39196/mcp'; headers=@{Authorization='Bearer <token>'}; timeout=900000} | "
                + "ConvertTo-Json -Compress | claude mcp add-json --scope user rdi096 -",
            ClientCommands.createClaudeCodeCommand("rdi096", "http://127.0.0.1:39196/mcp", null));
    }

    @Test
    public void testTimeout() {
        assertEquals(900000, ClientCommands.TIMEOUT_MILLIS);
    }

    private static TokenFilePath tokenFilePath(String anOsName, String aUserHome, Map<String, String> anEnvironment) {

        Properties properties = new Properties();
        properties.setProperty("os.name", anOsName);
        properties.setProperty("user.home", aUserHome);

        return new ServerSettings(properties, 39096).getTokenFilePath(anEnvironment);
    }
}
