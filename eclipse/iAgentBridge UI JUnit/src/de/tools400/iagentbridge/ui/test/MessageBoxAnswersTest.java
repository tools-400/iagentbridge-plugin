/*******************************************************************************
 * Copyright (c) 2027 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers.Answer;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers.Outcome;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers.Request;

/**
 * The answers, that ui_message_box prepares: their order, the buttons of the
 * boxes, the check of the text, the answers, that do not fit and return the
 * button, that does nothing, the description of a box and the access of two
 * threads.
 */
public class MessageBoxAnswersTest {

    private static final Request YES_NO = new Request("Perspektive anpassen", "Die Aktionsgruppe ist nicht verfuegbar.", "ICON_WARNING", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        Arrays.asList("YES", "NO")); //$NON-NLS-1$ //$NON-NLS-2$
    private static final Request ERROR = new Request("E R R O R", "Library ISPHERETST not found.", "ICON_ERROR", Arrays.asList("OK")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

    /** What the agent shall do after an answer, that did not fit */
    private static final String HINT = ", and the answer is used up. Check the result of the action, that opened the box, in a snapshot, and " //$NON-NLS-1$
        + "prepare an answer, that fits the box, before you repeat that action."; //$NON-NLS-1$

    @Test
    public void testNoAnswer() {
        MessageBoxAnswers answers = new MessageBoxAnswers();
        assertNull("the real box opens", answers.answer(YES_NO)); //$NON-NLS-1$
        assertEquals("", answers.takeReports()); //$NON-NLS-1$
        assertEquals(0, answers.getMismatches());
    }

    @Test
    public void testOrder() {
        MessageBoxAnswers answers = new MessageBoxAnswers();
        answers.add(Answer.of("no", null)); //$NON-NLS-1$
        answers.add(Answer.of("OK", "ISPHERETST")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("prepared message box answer: NO\nprepared message box answer: OK, if it shows \"ISPHERETST\"\n", //$NON-NLS-1$
            MessageBoxAnswers.describe(answers.getPrepared()));

        assertEquals("NO", answers.answer(YES_NO).getButton()); //$NON-NLS-1$
        Outcome ok = answers.answer(ERROR);
        assertEquals("OK", ok.getButton()); //$NON-NLS-1$
        assertNull(ok.getFailure());
        assertNull("no answer left", answers.answer(ERROR)); //$NON-NLS-1$

        assertEquals("Message box \"Perspektive anpassen\" (ICON_WARNING; YES, NO): \"Die Aktionsgruppe ist nicht verfuegbar.\" answered with NO\n" //$NON-NLS-1$
            + "Message box \"E R R O R\" (ICON_ERROR; OK): \"Library ISPHERETST not found.\" answered with OK\n", answers.takeReports()); //$NON-NLS-1$
        assertEquals("", answers.takeReports()); //$NON-NLS-1$
        assertEquals(0, answers.getMismatches());
    }

    /**
     * The text must be in the title or in the message, with the case of its
     * letters.
     */
    @Test
    public void testText() {
        MessageBoxAnswers answers = new MessageBoxAnswers();
        answers.add(Answer.of("YES", "anpassen")); //$NON-NLS-1$ //$NON-NLS-2$
        answers.add(Answer.of("YES", "Aktionsgruppe")); //$NON-NLS-1$ //$NON-NLS-2$
        answers.add(Answer.of("YES", "aktionsgruppe")); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("in the title", "YES", answers.answer(YES_NO).getButton()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("in the message", "YES", answers.answer(YES_NO).getButton()); //$NON-NLS-1$ //$NON-NLS-2$
        Outcome wrongCase = answers.answer(YES_NO);
        assertEquals("the case counts", "NO", wrongCase.getButton()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("ui_message_box prepared the answer 'YES, if it shows \"aktionsgruppe\"' for the next message box, but message box " //$NON-NLS-1$
            + "\"Perspektive anpassen\" (ICON_WARNING; YES, NO): \"Die Aktionsgruppe ist nicht verfuegbar.\" came, which does not show " //$NON-NLS-1$
            + "\"aktionsgruppe\" in its title or message. The box returned NO" + HINT, wrongCase.getFailure()); //$NON-NLS-1$
        assertEquals(1, answers.getMismatches());
    }

    /**
     * A button, that the box does not have, lets it return the button, that
     * does nothing: CANCEL, else NO, else ABORT, else OK. The answer is used
     * up, and the report says so.
     */
    @Test
    public void testButtonMissing() {
        MessageBoxAnswers answers = new MessageBoxAnswers();
        answers.add(Answer.of("YES", null)); //$NON-NLS-1$

        Outcome outcome = answers.answer(ERROR);
        assertEquals("OK", outcome.getButton()); //$NON-NLS-1$
        assertEquals("ui_message_box prepared the answer 'YES' for the next message box, but message box \"E R R O R\" (ICON_ERROR; OK): " //$NON-NLS-1$
            + "\"Library ISPHERETST not found.\" came, which has no button YES. The box returned OK" + HINT, outcome.getFailure()); //$NON-NLS-1$
        assertEquals("Message box \"E R R O R\" (ICON_ERROR; OK): \"Library ISPHERETST not found.\" returned OK: the prepared answer 'YES' " //$NON-NLS-1$
            + "does not fit\n", answers.takeReports()); //$NON-NLS-1$
        assertTrue(answers.getPrepared().isEmpty());
        assertEquals(1, answers.getMismatches());

        assertEquals("CANCEL", neutral("YES", "OK", "CANCEL")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("NO", neutral("OK", "YES", "NO")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("CANCEL", neutral("OK", "YES", "NO", "CANCEL")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals("CANCEL", neutral("OK", "RETRY", "CANCEL")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("ABORT", neutral("OK", "ABORT", "RETRY", "IGNORE")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals("OK", neutral("YES", "OK")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A box without title, icon and message, and a message of more than 1000
     * characters, which is cut; quotes and line breaks are escaped.
     */
    @Test
    public void testDescribe() {
        assertEquals("message box \"\" (OK)", new Request(null, null, null, Arrays.asList("OK")).describe()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("message box \"T\" (ICON_QUESTION; YES, NO, CANCEL): \"Save \\\"a\\\"?\\nReally?\"", //$NON-NLS-1$
            new Request("T", "Save \"a\"?\nReally?", "ICON_QUESTION", Arrays.asList("YES", "NO", "CANCEL")).describe()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$

        String message = String.join("", Collections.nCopies(1001, "x")); //$NON-NLS-1$ //$NON-NLS-2$
        String described = new Request("T", message, null, Arrays.asList("OK")).describe(); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("message box \"T\" (OK): \"" + message.substring(0, 1000) + "\" (cut after 1000 of 1001 characters)", described); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("message box \"T\" (OK): \"" + message.substring(1) + "\"", //$NON-NLS-1$ //$NON-NLS-2$
            new Request("T", message.substring(1), null, Arrays.asList("OK")).describe()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testClear() {
        MessageBoxAnswers answers = new MessageBoxAnswers();
        answers.add(Answer.of("NO", null)); //$NON-NLS-1$
        answers.add(Answer.of("OK", "x")); //$NON-NLS-1$ //$NON-NLS-2$

        List<Answer> cleared = answers.clear();
        assertEquals(2, cleared.size());
        assertEquals("NO", cleared.get(0).describe()); //$NON-NLS-1$
        assertEquals("OK, if it shows \"x\"", cleared.get(1).describe()); //$NON-NLS-1$
        assertTrue(answers.getPrepared().isEmpty());
        assertNull(answers.answer(ERROR));
    }

    @Test
    public void testWrongAnswers() {
        assertWrong("Argument 'button' must be one of OK, CANCEL, YES, NO, ABORT, RETRY, IGNORE, not 'JA'.", "JA", null); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("Argument 'button' must be one of OK, CANCEL, YES, NO, ABORT, RETRY, IGNORE, not 'null'.", null, null); //$NON-NLS-1$
        assertWrong("Argument 'text' must not be empty.", "OK", ""); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("IGNORE", Answer.of(" ignore ", null).getButton()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * ui_message_box adds the answers in the thread of the server, the boxes
     * take them in the UI thread: every answer is taken once, in its order.
     */
    @Test
    public void testTwoThreads() throws Exception {
        MessageBoxAnswers answers = new MessageBoxAnswers();
        int count = 1000;
        CountDownLatch start = new CountDownLatch(1);
        Thread server = new Thread(() -> {
            await(start);
            for (int i = 0; i < count; i++) {
                answers.add(Answer.of(i % 2 == 0 ? "YES" : "NO", null)); //$NON-NLS-1$ //$NON-NLS-2$
            }
        });
        List<String> taken = new ArrayList<>();
        Thread ui = new Thread(() -> {
            await(start);
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (taken.size() < count && System.nanoTime() < end) {
                Outcome outcome = answers.answer(YES_NO);
                if (outcome != null) {
                    taken.add(outcome.getButton());
                }
            }
        });
        server.start();
        ui.start();
        start.countDown();
        server.join(10000);
        ui.join(10000);

        assertEquals(count, taken.size());
        for (int i = 0; i < count; i++) {
            assertEquals(i % 2 == 0 ? "YES" : "NO", taken.get(i)); //$NON-NLS-1$ //$NON-NLS-2$
        }
        assertTrue(answers.getPrepared().isEmpty());
        assertEquals(0, answers.getMismatches());
    }

    /**
     * Returns the button, that a box with buttons returns for an answer, that
     * it does not have.
     */
    private static String neutral(String anAnswer, String... aButtons) {
        MessageBoxAnswers answers = new MessageBoxAnswers();
        answers.add(Answer.of(anAnswer, null));
        return answers.answer(new Request("T", null, null, Arrays.asList(aButtons))).getButton(); //$NON-NLS-1$
    }

    private static void await(CountDownLatch aLatch) {
        try {
            aLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void assertWrong(String aMessage, String aButton, String aText) {
        try {
            Answer.of(aButton, aText);
            fail("The answer is expected to fail: " + aButton); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals(aMessage, e.getMessage());
        }
    }
}
