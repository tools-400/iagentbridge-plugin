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

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * The instructions of the UI plug-in for the AI agent, that the server returns
 * after its own instructions. Every session loads them, so they are short: the
 * purpose, the rules, that always hold, and the pointer to ui_guide, which has
 * the workflow, see UiGuideTest. Claude Code reads the first 4096 characters of
 * all instructions of a server, before version 2.1.296 the first 2048. The
 * instructions of the core have a budget of 600 characters (see
 * InstructionsBudgetTest of the core), those of the UI plug-in 1400, so that
 * both fit also into 2048 with the empty line between them.
 */
public class UiInstructionsTest {

    /** The file, relative to a project of the folder 'eclipse' */
    private static final String FILE = "../iAgentBridge UI Plugin/instructions/ui-tools.txt"; //$NON-NLS-1$

    private static final int UI_BUDGET = 1400;

    @Test
    public void testFitsBudget() throws IOException {

        String text = read();

        assertTrue("The instructions have " + text.length() + " characters, more than " + UI_BUDGET + ".", text.length() <= UI_BUDGET); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * The instructions name the tool with the workflow and all of its topics.
     */
    @Test
    public void testNamesTheGuide() throws IOException {

        String text = words();

        assertTrue("The instructions do not say, when to call ui_guide.", //$NON-NLS-1$
            text.contains("Call ui_guide before the first of these calls in a session")); //$NON-NLS-1$
        for (String topic : UiGuideTest.TOPICS) {
            assertTrue("The instructions do not name the topic " + topic + ".", text.matches(".*Topics: [^.]*\\b" + topic + "\\b.*")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }
    }

    /**
     * What must not happen, also if the agent does not read the guide.
     */
    @Test
    public void testRules() throws IOException {

        String text = words();
        for (String rule : new String[] { "Never test in the RDi the developer works in", //$NON-NLS-1$
            "The developer handles sign-on, passwords and native dialogs", "ui_file_dialog answers them before the action", //$NON-NLS-1$ //$NON-NLS-2$
            "ui_message_box answers them before the action", //$NON-NLS-1$
            "Never confirm \"New Token\"/\"Neues Token\"", //$NON-NLS-1$
            "Ask before you delete or change data on the IBM i", "SWTBot tests take the focus: run them only when the developer says so", //$NON-NLS-1$ //$NON-NLS-2$
            "Leave test instances alone that you did not start" }) { //$NON-NLS-1$
            assertTrue("The instructions miss: " + rule, text.contains(rule)); //$NON-NLS-1$
        }
    }

    @Test
    public void testProductIndependent() throws IOException {

        String text = read();

        for (String name : new String[] { "iSphere", "RPGUnit", "Rapid Fire", "JCRCMDS", "IFS Projects", "iRPGFormatter", "rdi096", "3909", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$
            "3919", "iAgentBridge (de)" }) { //$NON-NLS-1$ //$NON-NLS-2$
            assertFalse("The instructions name '" + name + "'.", text.contains(name)); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    @Test
    public void testLineLength() throws IOException {

        for (String line : read().split("\n")) { //$NON-NLS-1$
            assertTrue("The line is longer than 100 characters: " + line, line.length() <= 100); //$NON-NLS-1$
        }
    }

    @Test
    public void testAscii() throws IOException {

        String text = read();

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            assertTrue("Character " + (int)c + " at " + i + " is not ASCII.", c == '\n' || c >= ' ' && c < 127); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
    }

    /**
     * Returns the instructions with one blank for every run of white space, so
     * that a sentence is found across a line break.
     */
    private static String words() throws IOException {
        return read().replaceAll("\\s+", " "); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Reads the instructions like the core: UTF-8, line ends as '\n', without
     * the white space at the start and the end.
     */
    private static String read() throws IOException {

        byte[] bytes = Files.readAllBytes(new File(FILE).toPath());
        return new String(bytes, StandardCharsets.UTF_8).replace("\r\n", "\n").replace('\r', '\n').trim(); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
