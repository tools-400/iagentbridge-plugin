/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge;

/**
 * Creates the commands, that register the server in an MCP client.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
public final class ClientCommands {

    /** Name of the server, if the version of RDi is not known */
    public static final String DEFAULT_SERVER_NAME = "iagentbridge"; //$NON-NLS-1$

    /**
     * Time, that Claude Code waits for a tool of the server: 15 minutes, for
     * long tools like run_tests. Without it, Claude Code ends a call after 60 s
     * (tried with Claude Code 2.1.332).
     */
    public static final int TIMEOUT_MILLIS = 900000;

    /** Home directory of the shell in PowerShell on Windows */
    private static final String WINDOWS_HOME = "$env:USERPROFILE\\"; //$NON-NLS-1$

    /** Home directory of the shell in PowerShell on Linux and macOS */
    private static final String UNIX_HOME = "$HOME/"; //$NON-NLS-1$

    private ClientCommands() {
    }

    /**
     * Suggests the name of the server in the MCP client, e.g. 'rdi096' for RDi
     * 9.6.
     *
     * @param aMajor - major version of RDi
     * @param aMinor - minor version of RDi
     * @return name of the server
     */
    public static String suggestServerName(int aMajor, int aMinor) {

        if (aMajor < 1 || aMajor > 99 || aMinor < 0 || aMinor > 9) {
            return DEFAULT_SERVER_NAME;
        }

        return String.format("rdi%02d%d", Integer.valueOf(aMajor), Integer.valueOf(aMinor)); //$NON-NLS-1$
    }

    /**
     * Creates the PowerShell command, that registers the server in Claude Code
     * for all projects of the user, with the time limit
     * {@link #TIMEOUT_MILLIS}, which 'claude mcp add' cannot set. PowerShell
     * builds the JSON of the server and passes it on stdin to 'claude mcp
     * add-json', so that no quotes of the JSON get lost on the command line of
     * Windows PowerShell 5.1. The command reads the token from the token file,
     * so that the token itself is not shown. It names the token file by the
     * home directory of the shell, e.g. "$env:USERPROFILE\.iagentbridge\token"
     * on Windows and "$HOME/.iagentbridge/token" on Linux and macOS, so that it
     * does not contain the name of the user, and by its full path only, if it
     * is not in that directory. Claude Code refuses stdin inside a Claude Code
     * session: the command runs in a PowerShell of its own.
     *
     * @param aServerName - name of the server in Claude Code
     * @param aUrl - URL of the server
     * @param aTokenFile - path of the token file or <code>null</code>, if the
     *        token is set by a system property
     * @return command
     */
    public static String createClaudeCodeCommand(String aServerName, String aUrl, TokenFilePath aTokenFile) {

        String authorization;
        if (aTokenFile == null) {
            authorization = "'Bearer <token>'"; //$NON-NLS-1$
        } else {
            authorization = "'Bearer ' + (Get-Content " + toPowerShell(aTokenFile) + ")"; //$NON-NLS-1$ //$NON-NLS-2$
        }

        return "@{type='http'; url=" + quote(aUrl) + "; headers=@{Authorization=" + authorization + "}; timeout=" + TIMEOUT_MILLIS //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + "} | ConvertTo-Json -Compress | claude mcp add-json --scope user " + aServerName + " -"; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the path of the token file as a string of PowerShell: in double
     * quotes with the variable of the home directory, which PowerShell
     * replaces, or else the full path in single quotes.
     */
    private static String toPowerShell(TokenFilePath aTokenFile) {

        if (!aTokenFile.isInHome()) {
            return quote(aTokenFile.getPath());
        }

        return "\"" + (aTokenFile.isWindows() ? WINDOWS_HOME : UNIX_HOME) + aTokenFile.getPathInHome() + "\""; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns a text as a string of PowerShell in single quotes.
     */
    private static String quote(String aText) {
        return "'" + aText.replace("'", "''") + "'"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }
}
