/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * The answers, that ui_file_dialog prepared for the next file and directory
 * dialogs of the test instance, in their order, and the reports of the dialogs,
 * that took one. ui_file_dialog adds them in the thread of the server, the
 * woven open() of a dialog takes the first one in the UI thread, so every
 * method is synchronized. Without SWT types, so that a test runs it outside of
 * RDi.
 */
public final class DialogAnswers {

    /** Start of the line, that names a prepared answer */
    public static final String PREPARED = "prepared dialog answer: "; //$NON-NLS-1$

    private final List<Answer> answers = new ArrayList<>();
    private final List<String> reports = new ArrayList<>();
    private int mismatches;

    /**
     * Adds an answer for the dialog after those, that are prepared already.
     *
     * @param anAnswer - the answer
     */
    public synchronized void add(Answer anAnswer) {
        answers.add(anAnswer);
    }

    /**
     * Returns the prepared answers, that no dialog took yet.
     *
     * @return the answers in their order
     */
    public synchronized List<Answer> getPrepared() {
        return Collections.unmodifiableList(new ArrayList<>(answers));
    }

    /**
     * Forgets the prepared answers.
     *
     * @return the answers, that no dialog took, in their order
     */
    public synchronized List<Answer> clear() {
        List<Answer> cleared = new ArrayList<>(answers);
        answers.clear();
        return cleared;
    }

    /**
     * Answers a dialog with the first prepared answer, which is used up. An
     * answer of the other kind, and several files for a dialog without multiple
     * selection, cancel the dialog: the outcome then has a failure, and the
     * number of the mismatches grows. Runs in the UI thread.
     *
     * @param aRequest - what the dialog asks
     * @param anExists - tells, whether a file or a directory exists
     * @return what the dialog returns, or <code>null</code>, if no answer is
     *         prepared: then the real dialog opens
     */
    public synchronized Outcome answer(Request aRequest, Predicate<String> anExists) {

        if (answers.isEmpty()) {
            return null;
        }

        Answer answer = answers.remove(0);
        Outcome outcome;
        if (answer.getKind() != aRequest.getKind()) {
            outcome = mismatch(aRequest, answer,
                "ui_file_dialog prepared the answer '" + answer.describe() + "' for a " + answer.getKind().getText() + " dialog, but " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                    + aRequest.describe() + " came"); //$NON-NLS-1$
        } else if (answer.getPaths().size() > 1 && !aRequest.isMulti()) {
            outcome = mismatch(aRequest, answer, "ui_file_dialog prepared " + answer.getPaths().size() + " files ('" + answer.describe() //$NON-NLS-1$ //$NON-NLS-2$
                + "'), but " + aRequest.describe() + " lets choose only one"); //$NON-NLS-1$ //$NON-NLS-2$
        } else if (answer.isCancel()) {
            outcome = new Outcome(null, new String[0], null, null, null);
            reports.add(capitalize(aRequest.describe()) + " cancelled"); //$NON-NLS-1$
        } else if (aRequest.getKind() == Kind.DIRECTORY) {
            outcome = new Outcome(answer.getPaths().get(0), null, null, null, null);
            reports.add(capitalize(aRequest.describe()) + " answered with " + answer.getPaths().get(0)); //$NON-NLS-1$
        } else {
            outcome = answerFile(aRequest, answer, anExists);
        }

        return outcome;
    }

    /**
     * Answers a file dialog with one or more files of one folder: the folder
     * becomes the filter path, the first file the file name, as the real dialog
     * sets them.
     */
    private Outcome answerFile(Request aRequest, Answer anAnswer, Predicate<String> anExists) {

        List<String> paths = anAnswer.getPaths();
        String[] names = new String[paths.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = new File(paths.get(i)).getName();
        }
        String folder = new File(paths.get(0)).getParent();

        StringBuilder report = new StringBuilder(capitalize(aRequest.describe()) + " answered with " + String.join(", ", paths)); //$NON-NLS-1$ //$NON-NLS-2$
        if (aRequest.isSave()) {
            if (aRequest.isOverwrite() && anExists.test(paths.get(0))) {
                report.append(" - the real dialog would have asked first, whether to replace the existing file"); //$NON-NLS-1$
            }
        } else {
            List<String> missing = new ArrayList<>();
            for (String path : paths) {
                if (!anExists.test(path)) {
                    missing.add(path);
                }
            }
            if (!missing.isEmpty()) {
                report.append(" - warning: ").append(String.join(", ", missing)).append(missing.size() == 1 ? " does" : " do") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                    .append(" not exist"); //$NON-NLS-1$
            }
        }
        reports.add(report.toString());

        return new Outcome(paths.get(0), names, folder, names[0], null);
    }

    /**
     * Cancels a dialog, whose prepared answer does not fit.
     */
    private Outcome mismatch(Request aRequest, Answer anAnswer, String aText) {
        mismatches++;
        reports.add(capitalize(aRequest.describe()) + " cancelled: the prepared answer '" + anAnswer.describe() + "' does not fit"); //$NON-NLS-1$ //$NON-NLS-2$
        // Named so, because the next tool or the next step of a script reports
        // it, if the dialog opens after its action.
        return new Outcome(null, new String[0], null, null, aText + ". The dialog was cancelled, and the answer is used up. Check the result of " //$NON-NLS-1$
            + "the action, that opened the dialog, in a snapshot, and prepare an answer, that fits the dialog, before you repeat that action."); //$NON-NLS-1$
    }

    /**
     * Returns the reports of the dialogs, that took an answer since the last
     * call, and forgets them.
     *
     * @return one line per dialog, each ending with a line feed, or an empty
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
     * Returns the number of dialogs, that an answer of the other kind or with
     * too many files cancelled, since this object was created. An action
     * compares it before and after it runs.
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
     * The kind of a dialog and of its answer.
     */
    public enum Kind {

        FILE ("file"), //$NON-NLS-1$
        DIRECTORY ("directory"); //$NON-NLS-1$

        private final String text;

        Kind(String aText) {
            text = aText;
        }

        /**
         * Returns the text, that ui_file_dialog takes as 'dialog'.
         *
         * @return 'file' or 'directory'
         */
        public String getText() {
            return text;
        }

        /**
         * Returns the kind of a text.
         *
         * @param aText - 'file' or 'directory'
         * @return the kind
         * @throws IllegalArgumentException if the text names no kind
         */
        public static Kind parse(String aText) {
            for (Kind kind : values()) {
                if (kind.text.equals(aText)) {
                    return kind;
                }
            }
            throw new IllegalArgumentException("Argument 'dialog' must be 'file' or 'directory', not '" + aText + "'."); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * A prepared answer: the paths, that the dialog returns, or no path for
     * Cancel.
     */
    public static final class Answer {

        private final Kind kind;
        private final List<String> paths;

        private Answer(Kind aKind, List<String> aPaths) {
            kind = aKind;
            paths = aPaths;
        }

        /**
         * Returns the answer, that cancels the dialog.
         *
         * @param aKind - the kind of the dialog
         * @return the answer
         */
        public static Answer cancel(Kind aKind) {
            return new Answer(aKind, Collections.<String> emptyList());
        }

        /**
         * Returns an answer with paths. Several paths are files of one folder
         * for a file dialog with multiple selection.
         *
         * @param aKind - the kind of the dialog
         * @param aPaths - absolute paths
         * @return the answer
         * @throws IllegalArgumentException if there is no path, a path is not
         *         absolute, several paths are given for a directory dialog or
         *         lie in different folders
         */
        public static Answer of(Kind aKind, List<String> aPaths) {

            if (aPaths.isEmpty()) {
                throw new IllegalArgumentException("Give at least one path."); //$NON-NLS-1$
            }
            if (aKind == Kind.DIRECTORY && aPaths.size() > 1) {
                throw new IllegalArgumentException("A directory dialog returns one directory: give 'path', not 'paths'."); //$NON-NLS-1$
            }
            String folder = null;
            for (String path : aPaths) {
                File file = new File(path);
                if (!file.isAbsolute()) {
                    throw new IllegalArgumentException("The path '" + path + "' is not absolute."); //$NON-NLS-1$ //$NON-NLS-2$
                }
                if (file.getName().isEmpty() && aKind == Kind.FILE) {
                    throw new IllegalArgumentException("The path '" + path + "' names no file."); //$NON-NLS-1$ //$NON-NLS-2$
                }
                String parent = file.getParent();
                if (folder != null && !folder.equalsIgnoreCase(parent)) {
                    throw new IllegalArgumentException("The files of a dialog with multiple selection lie in one folder, but '" + path //$NON-NLS-1$
                        + "' does not lie in '" + folder + "'."); //$NON-NLS-1$ //$NON-NLS-2$
                }
                folder = parent;
            }

            return new Answer(aKind, Collections.unmodifiableList(new ArrayList<>(aPaths)));
        }

        public Kind getKind() {
            return kind;
        }

        /**
         * Returns the paths of the answer.
         *
         * @return the paths, empty for Cancel
         */
        public List<String> getPaths() {
            return paths;
        }

        public boolean isCancel() {
            return paths.isEmpty();
        }

        /**
         * Describes the answer, e.g. 'file C:\x\a.dmp', 'file C:\x\a.dmp,
         * C:\x\b.dmp', 'directory C:\x' or 'cancel the file dialog'.
         *
         * @return text
         */
        public String describe() {
            return isCancel() ? "cancel the " + kind.getText() + " dialog" : kind.getText() + " " + String.join(", ", paths); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }
    }

    /**
     * What a dialog asks, as its public getters return it, when it opens.
     */
    public static final class Request {

        private final Kind kind;
        private final String title;
        private final boolean save;
        private final boolean multi;
        private final String filterPath;
        private final String fileName;
        private final List<String> filterExtensions;
        private final boolean overwrite;
        private final String message;

        private Request(Kind aKind, String aTitle, boolean aSave, boolean aMulti, String aFilterPath, String aFileName,
            List<String> aFilterExtensions, boolean anOverwrite, String aMessage) {
            kind = aKind;
            title = aTitle;
            save = aSave;
            multi = aMulti;
            filterPath = aFilterPath;
            fileName = aFileName;
            filterExtensions = aFilterExtensions;
            overwrite = anOverwrite;
            message = aMessage;
        }

        /**
         * Returns the request of a file dialog.
         *
         * @param aTitle - title, or <code>null</code>
         * @param aSave - <code>true</code> for SWT.SAVE
         * @param aMulti - <code>true</code> for SWT.MULTI
         * @param aFilterPath - start folder, or <code>null</code>
         * @param aFileName - file name, or <code>null</code>
         * @param aFilterExtensions - the filters, or <code>null</code>
         * @param anOverwrite - <code>true</code>, if the real dialog asks,
         *        before it replaces a file
         * @return the request
         */
        public static Request file(String aTitle, boolean aSave, boolean aMulti, String aFilterPath, String aFileName, String[] aFilterExtensions,
            boolean anOverwrite) {
            List<String> extensions = aFilterExtensions == null ? Collections.<String> emptyList()
                : Collections.unmodifiableList(new ArrayList<>(Arrays.asList(aFilterExtensions)));
            return new Request(Kind.FILE, aTitle, aSave, aMulti, aFilterPath, aFileName, extensions, anOverwrite, null);
        }

        /**
         * Returns the request of a directory dialog.
         *
         * @param aTitle - title, or <code>null</code>
         * @param aMessage - message, or <code>null</code>
         * @param aFilterPath - start folder, or <code>null</code>
         * @return the request
         */
        public static Request directory(String aTitle, String aMessage, String aFilterPath) {
            return new Request(Kind.DIRECTORY, aTitle, false, false, aFilterPath, null, Collections.<String> emptyList(), false, aMessage);
        }

        public Kind getKind() {
            return kind;
        }

        public boolean isSave() {
            return save;
        }

        public boolean isMulti() {
            return multi;
        }

        public boolean isOverwrite() {
            return overwrite;
        }

        /**
         * Describes the request, e.g. 'file dialog "Import" (OPEN, filters
         * *.dmp, path C:\x)'.
         *
         * @return text
         */
        public String describe() {

            List<String> details = new ArrayList<>();
            if (kind == Kind.FILE) {
                details.add((save ? "SAVE" : "OPEN") + (multi ? ", MULTI" : "")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                if (!filterExtensions.isEmpty()) {
                    details.add("filters " + String.join(", ", filterExtensions)); //$NON-NLS-1$ //$NON-NLS-2$
                }
            } else if (!isEmpty(message)) {
                details.add("message \"" + message + "\""); //$NON-NLS-1$ //$NON-NLS-2$
            }
            if (!isEmpty(filterPath)) {
                details.add("path " + filterPath); //$NON-NLS-1$
            }
            if (!isEmpty(fileName)) {
                details.add("file name " + fileName); //$NON-NLS-1$
            }

            return kind.getText() + " dialog \"" + (title == null ? "" : title) + "\"" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + (details.isEmpty() ? "" : " (" + String.join(", ", details) + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }

        private static boolean isEmpty(String aText) {
            return aText == null || aText.isEmpty();
        }
    }

    /**
     * What a dialog, that took an answer, returns and sets.
     */
    public static final class Outcome {

        private final String result;
        private final String[] fileNames;
        private final String filterPath;
        private final String fileName;
        private final String failure;

        Outcome(String aResult, String[] aFileNames, String aFilterPath, String aFileName, String aFailure) {
            result = aResult;
            fileNames = aFileNames;
            filterPath = aFilterPath;
            fileName = aFileName;
            failure = aFailure;
        }

        /**
         * Returns what open() returns.
         *
         * @return the path, or <code>null</code> for Cancel
         */
        public String getResult() {
            return result;
        }

        /**
         * Returns the file names, that a file dialog returns with
         * getFileNames().
         *
         * @return the names, empty for Cancel, <code>null</code> for a
         *         directory dialog
         */
        public String[] getFileNames() {
            return fileNames == null ? null : fileNames.clone();
        }

        /**
         * Returns the folder, that a file dialog sets as its filter path.
         *
         * @return the folder, or <code>null</code>, if it stays
         */
        public String getFilterPath() {
            return filterPath;
        }

        /**
         * Returns the file name, that a file dialog sets.
         *
         * @return the name, or <code>null</code>, if it stays
         */
        public String getFileName() {
            return fileName;
        }

        /**
         * Returns why the answer did not fit the dialog.
         *
         * @return text, or <code>null</code>, if it fit
         */
        public String getFailure() {
            return failure;
        }
    }
}
