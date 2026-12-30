/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.UiToolNames;

/**
 * The topics of ui_guide: the workflow of the UI tools for the AI agent. They
 * are files of the UI plug-in, that an agent reads, when it needs them.
 */
public class UiGuideTest {

    static final String[] TOPICS = { "test", "scripts", "images", "lpex" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

    /** The folder, relative to a project of the folder 'eclipse' */
    private static final String FOLDER = "../iAgentBridge UI Plugin/instructions/guide/"; //$NON-NLS-1$

    private static final int BUDGET = 4000;

    @Test
    public void testFilesOfTheTopics() throws IOException {

        assertEquals(TOPICS.length, new File(FOLDER).list().length);
        for (String topic : TOPICS) {
            String text = read(topic);
            assertFalse(topic + " is empty.", text.isEmpty()); //$NON-NLS-1$
            assertTrue(topic + " has " + text.length() + " characters.", text.length() <= BUDGET); //$NON-NLS-1$ //$NON-NLS-2$
            for (String line : text.split("\n")) { //$NON-NLS-1$
                assertTrue("The line is longer than 100 characters: " + line, line.length() <= 100); //$NON-NLS-1$
            }
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                assertTrue("Character " + (int)c + " of " + topic + " is not ASCII.", c == '\n' || c >= ' ' && c < 127); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
        }
    }

    @Test
    public void testProductIndependent() throws IOException {

        for (String topic : TOPICS) {
            for (String name : new String[] { "iSphere", "RPGUnit", "Rapid Fire", "JCRCMDS", "IFS Projects", "iRPGFormatter", "rdi096", "3909", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$
                "3919", "iAgentBridge (de)" }) { //$NON-NLS-1$ //$NON-NLS-2$
                assertFalse(topic + " names '" + name + "'.", read(topic).contains(name)); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }
    }

    /**
     * Every tool, that a topic names, exists.
     */
    @Test
    public void testNamesOfTheTools() throws Exception {

        List<String> names = new ArrayList<>();
        for (Field field : UiToolNames.class.getFields()) {
            names.add((String)field.get(null));
        }
        for (String topic : TOPICS) {
            Matcher matcher = Pattern.compile("\\b(?:ui|start|stop|list|check)_[a-z_]+").matcher(read(topic)); //$NON-NLS-1$
            while (matcher.find()) {
                assertTrue(topic + " names the unknown tool " + matcher.group(), names.contains(matcher.group())); //$NON-NLS-1$
            }
        }
    }

    /**
     * After a UI change the AI asks three questions, unless they are answered
     * already; told to test, it asks none.
     */
    @Test
    public void testQuestions() throws IOException {
        assertRules("test", "Test? \"Yes, this time\" / \"Yes, this session\" / \"No, not this time\" / \"No, not this session\"", //$NON-NLS-1$ //$NON-NLS-2$
            "Screenshots? \"Per checked dialog\" (default) / \"None\" / \"After every step\"", "Save as script? \"Yes\" / \"No\"", //$NON-NLS-1$ //$NON-NLS-2$
            "Leave out what the developer or the developer's instructions already answered", "Told to test, ask none of them"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Several sessions test different plug-ins at the same time: only the test
     * instance of the changed plug-in is one to work with or to ask about.
     */
    @Test
    public void testOtherInstances() throws IOException {
        assertRules("test", "An instance of another plug-in belongs to another session: leave it alone", //$NON-NLS-1$ //$NON-NLS-2$
            "An instance of this plug-in runs, but you did not start it: ask in one question"); //$NON-NLS-1$
    }

    /**
     * A script is made from the actions of the test, so its rules must be known
     * before the first one, and the journal ends with the test instance.
     */
    @Test
    public void testScriptsBeforeTheFirstAction() throws IOException {

        assertRules("test", "read the topic scripts before the first action"); //$NON-NLS-1$ //$NON-NLS-2$
        String text = words("test"); //$NON-NLS-1$
        assertTrue(text.indexOf("read the topic scripts") < text.indexOf("4. Check")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(text.indexOf("6. Save a script") < text.indexOf("7. Clean up")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A script checks its precondition first, closes dialogs with keys, because
     * the texts of the buttons differ between the versions of RDi, and leaves
     * the state as found; a failing script is not changed without the
     * developer. The JUnit Plug-in Test launch plays scripts without the focus.
     */
    @Test
    public void testScripts() throws IOException {
        assertRules("scripts", "First ui_expect the state that the script starts from", "Leave the state as you found it", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "Change it only when the developer agrees", "Before stop_launch call ui_journal", "Play the new script once with ui_replay", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "Close dialogs with ui_key ENTER (default button) or ESC, not by the text of a button", //$NON-NLS-1$
            "run its JUnit Plug-in Test launch with run_tests: it plays them in the background, without the focus", //$NON-NLS-1$
            "No real host, system or user names in a script"); //$NON-NLS-1$
    }

    /**
     * Images for the documentation and the help: in the test instance with an
     * emptied workspace of the version of this RDi, in the language of the
     * documentation, with a script, that ui_replay renews after a fresh start.
     */
    @Test
    public void testImages() throws IOException {
        assertRules("images", "\"Images <version of this RDi> (<language>)\" in the language of the documentation", //$NON-NLS-1$ //$NON-NLS-2$
            "ui_screenshot with file, width, height", //$NON-NLS-1$
            "in the folder image-scripts of the project that has the image", "restart the instance, then call ui_replay with screenshots true", //$NON-NLS-1$ //$NON-NLS-2$
            "No real host, system or user names, tokens or passwords in an image"); //$NON-NLS-1$
    }

    /**
     * An offline connection, so that RDi asks neither for a connection nor for
     * a password; the developer learns of it, and an existing connection is
     * left as it is.
     */
    @Test
    public void testLpex() throws IOException {
        assertRules("lpex", "Host dummy.invalid, name Dummy", "\"Work Offline\" in the context menu of Dummy, only once", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "If it has an IBM i connection, create none and go on with step 5", "Tell the developer that you created it"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static void assertRules(String aTopic, String... aRules) throws IOException {

        String text = words(aTopic);
        for (String rule : aRules) {
            assertTrue("The topic " + aTopic + " misses: " + rule, text.contains(rule)); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Returns a topic with one blank for every run of white space, so that a
     * sentence is found across a line break.
     */
    private static String words(String aTopic) throws IOException {
        return read(aTopic).replaceAll("\\s+", " "); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String read(String aTopic) throws IOException {

        byte[] bytes = Files.readAllBytes(new File(FOLDER + aTopic + ".txt").toPath()); //$NON-NLS-1$
        return new String(bytes, StandardCharsets.UTF_8).replace("\r\n", "\n").trim(); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
