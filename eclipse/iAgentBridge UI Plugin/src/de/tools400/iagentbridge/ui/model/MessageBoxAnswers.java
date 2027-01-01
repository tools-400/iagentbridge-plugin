/*******************************************************************************
 * Copyright (c) 2027 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The answers, that ui_message_box prepared for the next message boxes of the
 * test instance, in their order, and the reports of the boxes, that took one.
 * The message boxes have a queue of their own, apart from the file and
 * directory dialogs: a box, that comes unexpectedly, uses up no answer of
 * ui_file_dialog. ui_message_box adds the answers in the thread of the server,
 * the woven open() of a box takes the first one in the UI thread, so every
 * method is synchronized. Without SWT types, so that a test runs it outside of
 * RDi: the buttons are the names of the constants of SWT.
 */
public final class MessageBoxAnswers {

    /** Start of the line, that names a prepared answer */
    public static final String PREPARED = "prepared message box answer: "; //$NON-NLS-1$

    /** The buttons, that a message box can return, in the order of SWT */
    public static final List<String> BUTTONS = Collections.unmodifiableList(Arrays.asList("OK", "CANCEL", "YES", "NO", "ABORT", "RETRY", "IGNORE")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$

    /**
     * The buttons, that do nothing, in the order, in which an answer, that does
     * not fit, takes them: CANCEL, else NO, else ABORT, else OK
     */
    private static final List<String> NEUTRAL_BUTTONS = Arrays.asList("CANCEL", "NO", "ABORT", "OK"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

    /** The number of characters of a message, that a description shows */
    static final int MAX_MESSAGE_LENGTH = 1000;

    private final List<Answer> answers = new ArrayList<>();
    private final List<String> reports = new ArrayList<>();
    private int mismatches;

    /**
     * Adds an answer for the message box after those, that are prepared
     * already.
     *
     * @param anAnswer - the answer
     */
    public synchronized void add(Answer anAnswer) {
        answers.add(anAnswer);
    }

    /**
     * Returns the prepared answers, that no message box took yet.
     *
     * @return the answers in their order
     */
    public synchronized List<Answer> getPrepared() {
        return Collections.unmodifiableList(new ArrayList<>(answers));
    }

    /**
     * Forgets the prepared answers.
     *
     * @return the answers, that no message box took, in their order
     */
    public synchronized List<Answer> clear() {
        List<Answer> cleared = new ArrayList<>(answers);
        answers.clear();
        return cleared;
    }

    /**
     * Answers a message box with the first prepared answer, which is used up.
     * An answer with a button, that the box does not have, or with a text, that
     * its title and its message do not show, lets the box return the button,
     * that does nothing: the outcome then has a failure, and the number of the
     * mismatches grows. Runs in the UI thread.
     *
     * @param aRequest - what the box shows
     * @return the button, that the box returns, or <code>null</code>, if no
     *         answer is prepared: then the real box opens
     */
    public synchronized Outcome answer(Request aRequest) {

        if (answers.isEmpty()) {
            return null;
        }

        Answer answer = answers.remove(0);
        String why;
        if (!aRequest.getButtons().contains(answer.getButton())) {
            why = "which has no button " + answer.getButton(); //$NON-NLS-1$
        } else if (answer.getText() != null && !aRequest.shows(answer.getText())) {
            why = "which does not show " + SnapshotWriter.quote(answer.getText()) + " in its title or message"; //$NON-NLS-1$ //$NON-NLS-2$
        } else {
            reports.add(capitalize(aRequest.describe()) + " answered with " + answer.getButton()); //$NON-NLS-1$
            return new Outcome(answer.getButton(), null);
        }

        mismatches++;
        String button = aRequest.getNeutralButton();
        reports.add(capitalize(aRequest.describe()) + " returned " + button + ": the prepared answer '" + answer.describe() + "' does not fit"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        // Named so, because the next tool or the next step of a script reports
        // it, if the box opens after its action.
        return new Outcome(button,
            "ui_message_box prepared the answer '" + answer.describe() + "' for the next message box, but " //$NON-NLS-1$ //$NON-NLS-2$
                + aRequest.describe() + " came, " + why + ". The box returned " + button //$NON-NLS-1$ //$NON-NLS-2$
                + ", and the answer is used up. Check the result of the action, that opened the box, in a snapshot, and prepare an answer, " //$NON-NLS-1$
                + "that fits the box, before you repeat that action."); //$NON-NLS-1$
    }

    /**
     * Returns the reports of the message boxes, that took an answer since the
     * last call, and forgets them.
     *
     * @return one line per box, each ending with a line feed, or an empty
     *         string
     */
    public synchronized String takeReports() {
        StringBuilder text = new StringBuilder();
        for (String report : reports) {
            text.append(report).append('\n');
        }
        reports.clear();
        return text.toString();
    }

    /**
     * Returns the number of message boxes, whose answer did not fit, since this
     * object was created. An action compares it before and after it runs.
     *
     * @return number
     */
    public synchronized int getMismatches() {
        return mismatches;
    }

    /**
     * Returns the lines, that name prepared answers, for a snapshot or a
     * result.
     *
     * @param anAnswers - the answers
     * @return one line per answer, each ending with a line feed, or an empty
     *         string
     */
    public static String describe(List<Answer> anAnswers) {
        StringBuilder text = new StringBuilder();
        for (Answer answer : anAnswers) {
            text.append(PREPARED).append(answer.describe()).append('\n');
        }
        return text.toString();
    }

    private static String capitalize(String aText) {
        return aText.isEmpty() ? aText : aText.substring(0, 1).toUpperCase(Locale.ENGLISH) + aText.substring(1);
    }

    /**
     * A prepared answer: the button, that the box returns, and optionally a
     * text, that its title or its message must show.
     */
    public static final class Answer {

        private final String button;
        private final String text;

        private Answer(String aButton, String aText) {
            button = aButton;
            text = aText;
        }

        /**
         * Returns an answer.
         *
         * @param aButton - the button, e.g. 'YES' or 'yes'
         * @param aText - a part of the title or the message, that the box must
         *        show, with the case of its letters, or <code>null</code>
         * @return the answer
         * @throws IllegalArgumentException if the button is none of
         *         {@link MessageBoxAnswers#BUTTONS} or the text is empty
         */
        public static Answer of(String aButton, String aText) {

            String button = aButton == null ? "" : aButton.trim().toUpperCase(Locale.ENGLISH); //$NON-NLS-1$
            if (!BUTTONS.contains(button)) {
                throw new IllegalArgumentException("Argument 'button' must be one of " + String.join(", ", BUTTONS) + ", not '" + aButton + "'."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            }
            if (aText != null && aText.isEmpty()) {
                throw new IllegalArgumentException("Argument 'text' must not be empty."); //$NON-NLS-1$
            }

            return new Answer(button, aText);
        }

        /**
         * Returns the button, that the box returns.
         *
         * @return name of the constant of SWT, e.g. 'YES'
         */
        public String getButton() {
            return button;
        }

        /**
         * Returns the text, that the title or the message of the box must show.
         *
         * @return text or <code>null</code>
         */
        public String getText() {
            return text;
        }

        /**
         * Describes the answer, e.g. 'YES' or 'NO, if it shows "Aktion"'.
         *
         * @return text
         */
        public String describe() {
            return text == null ? button : button + ", if it shows " + SnapshotWriter.quote(text); //$NON-NLS-1$
        }
    }

    /**
     * What a message box shows, as its public getters and its style tell it,
     * when it opens.
     */
    public static final class Request {

        private final String title;
        private final String message;
        private final String icon;
        private final List<String> buttons;

        /**
         * Creates the request of a message box.
         *
         * @param aTitle - title, or <code>null</code>
         * @param aMessage - message, or <code>null</code>
         * @param anIcon - the icon, as the name of its constant of SWT, e.g.
         *        'ICON_WARNING', or <code>null</code>, if the box has none
         * @param aButtons - the buttons in the order of the box, as the names
         *        of their constants of SWT, e.g. 'YES', 'NO'
         */
        public Request(String aTitle, String aMessage, String anIcon, List<String> aButtons) {
            title = aTitle;
            message = aMessage;
            icon = anIcon;
            buttons = Collections.unmodifiableList(new ArrayList<>(aButtons));
        }

        /**
         * Returns the buttons of the box.
         *
         * @return names of the constants of SWT, in the order of the box
         */
        public List<String> getButtons() {
            return buttons;
        }

        /**
         * Returns whether the title or the message shows a text, with the case
         * of its letters.
         *
         * @param aText - the text
         * @return <code>true</code>, if one of them contains it
         */
        boolean shows(String aText) {
            return title != null && title.contains(aText) || message != null && message.contains(aText);
        }

        /**
         * Returns the button, that does nothing: CANCEL, if the box has it,
         * else NO, else ABORT, else OK.
         *
         * @return name of the constant of SWT
         */
        String getNeutralButton() {
            for (String button : NEUTRAL_BUTTONS) {
                if (buttons.contains(button)) {
                    return button;
                }
            }
            return "OK"; //$NON-NLS-1$
        }

        /**
         * Describes the box, e.g. 'message box "Customize Perspective"
         * (ICON_WARNING; YES, NO): "..."'. A message of more than 1000
         * characters is cut.
         *
         * @return text
         */
        public String describe() {

            StringBuilder text = new StringBuilder("message box ").append(SnapshotWriter.quote(title == null ? "" : title)).append(" ("); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            if (icon != null) {
                text.append(icon).append("; "); //$NON-NLS-1$
            }
            text.append(String.join(", ", buttons)).append(')'); //$NON-NLS-1$

            if (message != null && !message.isEmpty()) {
                text.append(": "); //$NON-NLS-1$
                if (message.length() > MAX_MESSAGE_LENGTH) {
                    text.append(SnapshotWriter.quote(message.substring(0, MAX_MESSAGE_LENGTH), MAX_MESSAGE_LENGTH)).append(" (cut after ") //$NON-NLS-1$
                        .append(MAX_MESSAGE_LENGTH).append(" of ").append(message.length()).append(" characters)"); //$NON-NLS-1$ //$NON-NLS-2$
                } else {
                    text.append(SnapshotWriter.quote(message, MAX_MESSAGE_LENGTH));
                }
            }

            return text.toString();
        }
    }

    /**
     * What a message box, that took an answer, returns.
     */
    public static final class Outcome {

        private final String button;
        private final String failure;

        Outcome(String aButton, String aFailure) {
            button = aButton;
            failure = aFailure;
        }

        /**
         * Returns the button, that open() returns.
         *
         * @return name of the constant of SWT, e.g. 'NO'
         */
        public String getButton() {
            return button;
        }

        /**
         * Returns why the answer did not fit the box.
         *
         * @return text, or <code>null</code>, if it fit
         */
        public String getFailure() {
            return failure;
        }
    }
}
