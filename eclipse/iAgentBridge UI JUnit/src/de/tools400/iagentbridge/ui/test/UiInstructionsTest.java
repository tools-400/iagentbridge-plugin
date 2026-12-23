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
 * after its own instructions. Claude Code reads the first 4096 characters of
 * all instructions of a server, before version 2.1.296 the first 2048. The
 * instructions of the core have a budget of 1000 characters (see
 * InstructionsBudgetTest of the core), those of the UI plug-in 3094, the rest,
 * so that both fit into 4096 with the empty line between them.
 */
public class UiInstructionsTest {

    /** The file, relative to a project of the folder 'eclipse' */
    private static final String FILE = "../iAgentBridge UI Plugin/instructions/ui-tools.txt"; //$NON-NLS-1$

    private static final int UI_BUDGET = 3094;
    private static final int CORE_BUDGET = 1000;
    private static final int OLD_CLIENT_LIMIT = 2048;

    @Test
    public void testFitsBudget() throws IOException {

        String text = read();

        assertTrue("The instructions have " + text.length() + " characters, more than " + UI_BUDGET + ".", text.length() <= UI_BUDGET); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testRulesFirst_readByOldClients() throws IOException {

        String text = read();
        int endOfRules = text.indexOf("After a UI change"); //$NON-NLS-1$

        assertTrue("The rules must come before the question and the steps.", endOfRules > 0 && endOfRules < text.indexOf("1. ")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue("The rules end at " + endOfRules + "; a client, that reads " + OLD_CLIENT_LIMIT //$NON-NLS-1$ //$NON-NLS-2$
            + " characters, would cut them after the instructions of the core.", CORE_BUDGET + 2 + endOfRules <= OLD_CLIENT_LIMIT); //$NON-NLS-1$
    }

    @Test
    public void testProductIndependent() throws IOException {

        String text = read();

        for (String name : new String[] { "iSphere", "RPGUnit", "Rapid Fire", "JCRCMDS", "IFS Projects", "iRPGFormatter", "rdi096", "3909", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$
            "3919", "iAgentBridge (de)" }) { //$NON-NLS-1$ //$NON-NLS-2$
            assertFalse("The instructions name '" + name + "'.", text.contains(name)); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * After a UI change the AI asks three questions: test, screenshots and save
     * as script.
     */
    @Test
    public void testThreeQuestions() throws IOException {

        String text = words();
        for (String question : new String[] { "test? \"Yes, this time\" / \"Yes, this session\" / \"No, not this time\" / \"No, not this session\"", //$NON-NLS-1$
            "screenshots? \"Per checked dialog\" / \"None\" / \"After every step\"", "save as script? \"Yes\" / \"No\"" }) { //$NON-NLS-1$ //$NON-NLS-2$
            assertTrue("The instructions do not ask: " + question, text.contains(question)); //$NON-NLS-1$
        }
    }

    /**
     * A script checks its precondition first and leaves the state as found; a
     * failing script is not changed without the developer; scripts in a test
     * instance, that the AI did not start, only after one question; the journal
     * is read before the test instance ends.
     */
    @Test
    public void testScripts() throws IOException {

        String text = words();
        for (String rule : new String[] { "first ui_expect the state it starts from", "leave the state as found", //$NON-NLS-1$ //$NON-NLS-2$
            "change it only when the developer agrees", "ask in one question", "before stop_launch, ui_journal", "then ui_replay it once", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            "SWTBot tests take the focus: run them only when the developer says so" }) { //$NON-NLS-1$
            assertTrue("The instructions miss: " + rule, text.contains(rule)); //$NON-NLS-1$
        }
    }

    /**
     * Several sessions test different plug-ins at the same time: only the test
     * instance of the changed plug-in is one to work with or to ask about.
     */
    @Test
    public void testOtherInstances() throws IOException {

        String text = words();
        for (String rule : new String[] { "Leave instances of other plug-ins alone", "One of this plug-in you did not start: ask in one question" }) { //$NON-NLS-1$ //$NON-NLS-2$
            assertTrue("The instructions miss: " + rule, text.contains(rule)); //$NON-NLS-1$
        }
    }

    /**
     * The JUnit Plug-in Test launch of a UI test project plays the scripts in
     * the background, without the focus, unlike SWTBot tests; asked to run the
     * scripts, the AI runs it with run_tests.
     */
    @Test
    public void testScriptRunner() throws IOException {

        String text = words();
        for (String rule : new String[] { "The JUnit Plug-in Test launch of a UI test project plays its scripts", //$NON-NLS-1$
            "in the background, without the focus (not SWTBot)", "asked to run the scripts, run_tests it" }) { //$NON-NLS-1$ //$NON-NLS-2$
            assertTrue("The instructions miss: " + rule, text.contains(rule)); //$NON-NLS-1$
        }
        assertTrue("The runner must be a rule, that old clients read.", text.indexOf("plays its scripts") < text.indexOf("After a UI change")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * A script closes a dialog with ENTER or ESC, because the texts of the
     * buttons differ between the versions of RDi, e.g. the default button of
     * the preferences is "OK" in 9.6, but has another text in 9.8 and 9.9.
     */
    @Test
    public void testScriptClosesDialogsWithKeys() throws IOException {

        String text = words();
        String rule = "close dialogs with ui_key ENTER (default button) or ESC, not by the text of a button"; //$NON-NLS-1$

        assertTrue("The instructions miss: " + rule, text.contains(rule)); //$NON-NLS-1$
    }

    /**
     * Images for the documentation and the help: in the test instance with an
     * emptied workspace of the version of this RDi, in English unless told
     * otherwise, with a script in image-scripts, that ui_replay renews after a
     * fresh start; no real names in images. A step after the others: old
     * clients need not read it.
     */
    @Test
    public void testImages() throws IOException {

        String text = words();
        for (String rule : new String[] { "8. Images (other RDi asked: say so): instance \"Images <this version> (<lang>)\", default en", //$NON-NLS-1$
            "ui_screenshot file, width, height, mark", "ui_journal to image-scripts of the file's project (none: ask)", //$NON-NLS-1$ //$NON-NLS-2$
            "Renew: restart it, then ui_replay screenshots:true", "No real host, system or user names in scripts or images - ask" }) { //$NON-NLS-1$ //$NON-NLS-2$
            assertTrue("The instructions miss: " + rule, text.contains(rule)); //$NON-NLS-1$
        }
        assertTrue("The images are the last step.", text.indexOf("8. Images") > text.indexOf("7. Revert")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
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
