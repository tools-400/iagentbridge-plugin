/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertArrayEquals;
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

import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.DialogAnswers.Answer;
import de.tools400.iagentbridge.ui.model.DialogAnswers.Kind;
import de.tools400.iagentbridge.ui.model.DialogAnswers.Outcome;
import de.tools400.iagentbridge.ui.model.DialogAnswers.Request;

/**
 * The answers, that ui_file_dialog prepares: their order, the kind, the file
 * names of a file dialog, Cancel, the answers, that do not fit, and the access
 * of two threads.
 */
public class DialogAnswersTest {

    private static final Request OPEN = Request.file("Import", false, false, "C:\\y", null, new String[] { "*.dmp", "*.*" }, false); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final Request MULTI = Request.file("Open File", false, true, null, null, null, false); //$NON-NLS-1$
    private static final Request SAVE = Request.file("Export", true, false, null, "a.dmp", null, true); //$NON-NLS-1$ //$NON-NLS-2$
    /** What the agent shall do after an answer, that did not fit */
    private static final String HINT = " Check the result of the action, that opened the dialog, in a snapshot, and prepare an answer, that " //$NON-NLS-1$
        + "fits the dialog, before you repeat that action."; //$NON-NLS-1$

    private static final Request DIRECTORY = Request.directory("Select", "Select a folder", "C:\\y"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

    @Test
    public void testNoAnswer() {
        DialogAnswers answers = new DialogAnswers();
        assertNull("the real dialog opens", answers.answer(OPEN, aPath -> true)); //$NON-NLS-1$
        assertEquals("", answers.takeReports()); //$NON-NLS-1$
    }

    @Test
    public void testOrder() {
        DialogAnswers answers = new DialogAnswers();
        answers.add(file("C:\\x\\a.dmp")); //$NON-NLS-1$
        answers.add(Answer.of(Kind.DIRECTORY, Arrays.asList("C:\\z"))); //$NON-NLS-1$
        assertEquals("prepared dialog answer: file C:\\x\\a.dmp\nprepared dialog answer: directory C:\\z\n", //$NON-NLS-1$
            DialogAnswers.describe(answers.getPrepared()));

        Outcome first = answers.answer(OPEN, aPath -> true);
        assertEquals("C:\\x\\a.dmp", first.getResult()); //$NON-NLS-1$
        assertArrayEquals(new String[] { "a.dmp" }, first.getFileNames()); //$NON-NLS-1$
        assertEquals("C:\\x", first.getFilterPath()); //$NON-NLS-1$
        assertEquals("a.dmp", first.getFileName()); //$NON-NLS-1$
        assertNull(first.getFailure());

        Outcome second = answers.answer(DIRECTORY, aPath -> true);
        assertEquals("C:\\z", second.getResult()); //$NON-NLS-1$
        assertNull(second.getFileNames());
        assertNull(second.getFilterPath());

        assertNull(answers.answer(OPEN, aPath -> true));
        assertEquals("File dialog \"Import\" (OPEN, filters *.dmp, *.*, path C:\\y) answered with C:\\x\\a.dmp\n" //$NON-NLS-1$
            + "Directory dialog \"Select\" (message \"Select a folder\", path C:\\y) answered with C:\\z\n", answers.takeReports()); //$NON-NLS-1$
        assertEquals("taken", "", answers.takeReports()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(0, answers.getMismatches());
    }

    @Test
    public void testMultipleSelection() {
        DialogAnswers answers = new DialogAnswers();
        answers.add(Answer.of(Kind.FILE, Arrays.asList("C:\\x\\a.txt", "C:\\x\\b.txt"))); //$NON-NLS-1$ //$NON-NLS-2$

        Outcome outcome = answers.answer(MULTI, aPath -> true);
        assertEquals("C:\\x\\a.txt", outcome.getResult()); //$NON-NLS-1$
        assertArrayEquals(new String[] { "a.txt", "b.txt" }, outcome.getFileNames()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("C:\\x", outcome.getFilterPath()); //$NON-NLS-1$
        assertEquals("a.txt", outcome.getFileName()); //$NON-NLS-1$
        assertEquals("File dialog \"Open File\" (OPEN, MULTI) answered with C:\\x\\a.txt, C:\\x\\b.txt\n", answers.takeReports()); //$NON-NLS-1$
    }

    @Test
    public void testCancel() {
        DialogAnswers answers = new DialogAnswers();
        answers.add(Answer.cancel(Kind.FILE));
        answers.add(Answer.cancel(Kind.DIRECTORY));

        Outcome file = answers.answer(SAVE, aPath -> true);
        assertNull(file.getResult());
        assertArrayEquals(new String[0], file.getFileNames());
        assertNull("the filter path stays", file.getFilterPath()); //$NON-NLS-1$
        Outcome directory = answers.answer(DIRECTORY, aPath -> true);
        assertNull(directory.getResult());
        assertNull(directory.getFailure());

        assertEquals("File dialog \"Export\" (SAVE, file name a.dmp) cancelled\n" //$NON-NLS-1$
            + "Directory dialog \"Select\" (message \"Select a folder\", path C:\\y) cancelled\n", answers.takeReports()); //$NON-NLS-1$
    }

    /**
     * An answer for a file, that exists, of a save dialog, that asks before it
     * replaces a file, counts; the report says, that the real dialog would have
     * asked. An open dialog with a file, that does not exist, counts with a
     * warning, so that the paths of errors stay testable.
     */
    @Test
    public void testOverwriteAndMissingFile() {
        DialogAnswers answers = new DialogAnswers();
        answers.add(file("C:\\x\\a.dmp")); //$NON-NLS-1$
        answers.add(file("C:\\x\\a.dmp")); //$NON-NLS-1$
        answers.add(file("C:\\x\\missing.dmp")); //$NON-NLS-1$

        assertEquals("C:\\x\\a.dmp", answers.answer(SAVE, aPath -> true).getResult()); //$NON-NLS-1$
        assertEquals("C:\\x\\a.dmp", answers.answer(Request.file("Export", true, false, null, null, null, false), aPath -> true).getResult()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("C:\\x\\missing.dmp", answers.answer(OPEN, aPath -> false).getResult()); //$NON-NLS-1$

        assertEquals("File dialog \"Export\" (SAVE, file name a.dmp) answered with C:\\x\\a.dmp - the real dialog would have asked first, whether " //$NON-NLS-1$
            + "to replace the existing file\n" //$NON-NLS-1$
            + "File dialog \"Export\" (SAVE) answered with C:\\x\\a.dmp\n" //$NON-NLS-1$
            + "File dialog \"Import\" (OPEN, filters *.dmp, *.*, path C:\\y) answered with C:\\x\\missing.dmp - warning: C:\\x\\missing.dmp does not " //$NON-NLS-1$
            + "exist\n", answers.takeReports()); //$NON-NLS-1$
    }

    /**
     * An answer of the other kind cancels the dialog: it is used up, and the
     * outcome says, what was expected and what came.
     */
    @Test
    public void testOtherKind() {
        DialogAnswers answers = new DialogAnswers();
        answers.add(Answer.of(Kind.DIRECTORY, Arrays.asList("C:\\z"))); //$NON-NLS-1$
        answers.add(file("C:\\x\\a.dmp")); //$NON-NLS-1$

        Outcome file = answers.answer(OPEN, aPath -> true);
        assertNull(file.getResult());
        assertArrayEquals(new String[0], file.getFileNames());
        assertEquals("ui_file_dialog prepared the answer 'directory C:\\z' for a directory dialog, but file dialog \"Import\" (OPEN, filters " //$NON-NLS-1$
            + "*.dmp, *.*, path C:\\y) came. The dialog was cancelled, and the answer is used up." + HINT, file.getFailure()); //$NON-NLS-1$
        Outcome directory = answers.answer(DIRECTORY, aPath -> true);
        assertNull(directory.getResult());
        assertTrue(directory.getFailure(),
            directory.getFailure().startsWith("ui_file_dialog prepared the answer 'file C:\\x\\a.dmp' for a file dialog, " //$NON-NLS-1$
                + "but directory dialog \"Select\"")); //$NON-NLS-1$

        assertEquals(2, answers.getMismatches());
        assertTrue(answers.getPrepared().isEmpty());
        assertEquals("File dialog \"Import\" (OPEN, filters *.dmp, *.*, path C:\\y) cancelled: the prepared answer 'directory C:\\z' does not fit\n" //$NON-NLS-1$
            + "Directory dialog \"Select\" (message \"Select a folder\", path C:\\y) cancelled: the prepared answer 'file C:\\x\\a.dmp' does not fit\n", //$NON-NLS-1$
            answers.takeReports());
    }

    /**
     * Several files for a dialog without multiple selection cancel it, like an
     * answer of the other kind.
     */
    @Test
    public void testSeveralFilesWithoutMultipleSelection() {
        DialogAnswers answers = new DialogAnswers();
        answers.add(Answer.of(Kind.FILE, Arrays.asList("C:\\x\\a.dmp", "C:\\x\\b.dmp"))); //$NON-NLS-1$ //$NON-NLS-2$

        Outcome outcome = answers.answer(OPEN, aPath -> true);
        assertNull(outcome.getResult());
        assertEquals("ui_file_dialog prepared 2 files ('file C:\\x\\a.dmp, C:\\x\\b.dmp'), but file dialog \"Import\" (OPEN, filters *.dmp, *.*, " //$NON-NLS-1$
            + "path C:\\y) lets choose only one. The dialog was cancelled, and the answer is used up." + HINT, outcome.getFailure()); //$NON-NLS-1$
        assertEquals(1, answers.getMismatches());
    }

    @Test
    public void testClear() {
        DialogAnswers answers = new DialogAnswers();
        answers.add(file("C:\\x\\a.dmp")); //$NON-NLS-1$
        answers.add(Answer.cancel(Kind.DIRECTORY));

        List<Answer> cleared = answers.clear();
        assertEquals(2, cleared.size());
        assertEquals("file C:\\x\\a.dmp", cleared.get(0).describe()); //$NON-NLS-1$
        assertEquals("cancel the directory dialog", cleared.get(1).describe()); //$NON-NLS-1$
        assertTrue(answers.getPrepared().isEmpty());
        assertTrue("a second call finds nothing", answers.clear().isEmpty()); //$NON-NLS-1$
        assertNull(answers.answer(OPEN, aPath -> true));
    }

    /**
     * The checks of an answer, when it is prepared.
     */
    @Test
    public void testWrongAnswers() {
        assertWrong("Give at least one path.", Kind.FILE, Collections.<String> emptyList()); //$NON-NLS-1$
        assertWrong("The path 'a.dmp' is not absolute.", Kind.FILE, Arrays.asList("a.dmp")); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("A directory dialog returns one directory: give 'path', not 'paths'.", Kind.DIRECTORY, //$NON-NLS-1$
            Arrays.asList("C:\\x", "C:\\y")); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("The files of a dialog with multiple selection lie in one folder, but 'C:\\y\\b.dmp' does not lie in 'C:\\x'.", Kind.FILE, //$NON-NLS-1$
            Arrays.asList("C:\\x\\a.dmp", "C:\\y\\b.dmp")); //$NON-NLS-1$ //$NON-NLS-2$
        assertWrong("The path 'C:\\' names no file.", Kind.FILE, Arrays.asList("C:\\")); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("directory C:\\", Answer.of(Kind.DIRECTORY, Arrays.asList("C:\\")).describe()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("folders are compared without case", 2, //$NON-NLS-1$
            Answer.of(Kind.FILE, Arrays.asList("C:\\X\\a.dmp", "c:\\x\\b.dmp")).getPaths().size()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Kind.DIRECTORY, Kind.parse("directory")); //$NON-NLS-1$
        try {
            Kind.parse("folder"); //$NON-NLS-1$
            fail("A wrong kind is expected to fail."); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("Argument 'dialog' must be 'file' or 'directory', not 'folder'.", e.getMessage()); //$NON-NLS-1$
        }
    }

    /**
     * ui_file_dialog adds the answers in the thread of the server, the dialogs
     * take them in the UI thread: every answer is taken once, in its order.
     */
    @Test
    public void testTwoThreads() throws Exception {
        DialogAnswers answers = new DialogAnswers();
        int count = 1000;
        CountDownLatch start = new CountDownLatch(1);
        Thread server = new Thread(() -> {
            await(start);
            for (int i = 0; i < count; i++) {
                answers.add(file("C:\\x\\" + i + ".dmp")); //$NON-NLS-1$ //$NON-NLS-2$
            }
        });
        List<String> taken = new ArrayList<>();
        Thread ui = new Thread(() -> {
            await(start);
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (taken.size() < count && System.nanoTime() < end) {
                Outcome outcome = answers.answer(OPEN, aPath -> true);
                if (outcome != null) {
                    taken.add(outcome.getResult());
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
            assertEquals("C:\\x\\" + i + ".dmp", taken.get(i)); //$NON-NLS-1$ //$NON-NLS-2$
        }
        assertTrue(answers.getPrepared().isEmpty());
    }

    private static void await(CountDownLatch aLatch) {
        try {
            aLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Answer file(String aPath) {
        return Answer.of(Kind.FILE, Arrays.asList(aPath));
    }

    private static void assertWrong(String aMessage, Kind aKind, List<String> aPaths) {
        try {
            Answer.of(aKind, aPaths);
            fail("The answer is expected to fail: " + aPaths); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals(aMessage, e.getMessage());
        }
    }
}
