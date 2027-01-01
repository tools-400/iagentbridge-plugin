/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.io.File;
import java.util.function.Consumer;
import java.util.function.Function;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.MessageBox;

import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;

/**
 * The function in the data {@link DialogWeaver#KEY} of the display, that the
 * woven open() of FileDialog, DirectoryDialog and MessageBox calls.
 * <ul>
 * <li>A file or directory dialog: it reads, what the dialog asks, through the
 * public getters, takes the first answer of ui_file_dialog and sets the filter
 * path and the file name of a file dialog, as the real open() does. The filter
 * index, and in the SWT of RDi 9.6 the filter path of a directory dialog, keep
 * their values. An answer, that does not fit, cancels the dialog.</li>
 * <li>A message box: it reads the title, the message, the icon and the buttons
 * and takes the first answer of ui_message_box. An answer, that does not fit,
 * returns the button, that does nothing.</li>
 * </ul>
 * An answer, that does not fit, becomes a late failure. Runs in the UI thread.
 */
public final class DialogAnswerFunction implements Function<Object, Object> {

    private final DialogAnswers answers;
    private final MessageBoxAnswers messageBoxAnswers;
    private final Consumer<String> failures;

    /**
     * Creates the function.
     *
     * @param anAnswers - the prepared answers of the file and directory dialogs
     * @param aMessageBoxAnswers - the prepared answers of the message boxes
     * @param aFailures - takes the text of an answer, that did not fit its
     *        dialog, as a late failure
     */
    public DialogAnswerFunction(DialogAnswers anAnswers, MessageBoxAnswers aMessageBoxAnswers, Consumer<String> aFailures) {
        answers = anAnswers;
        messageBoxAnswers = aMessageBoxAnswers;
        failures = aFailures;
    }

    /**
     * Answers a dialog.
     *
     * @param aDialog - the FileDialog, DirectoryDialog or MessageBox, whose
     *        open() was called
     * @return <code>null</code> for the real dialog; for a file or directory
     *         dialog an Object[] {what open() returns, the file names of a file
     *         dialog}, for a message box an Integer, the button
     */
    @Override
    public Object apply(Object aDialog) {

        if (aDialog instanceof MessageBox) {
            return answer((MessageBox)aDialog);
        }

        DialogAnswers.Request request;
        if (aDialog instanceof FileDialog) {
            FileDialog dialog = (FileDialog)aDialog;
            int style = dialog.getStyle();
            request = DialogAnswers.Request.file(dialog.getText(), (style & SWT.SAVE) != 0, (style & SWT.MULTI) != 0, dialog.getFilterPath(),
                dialog.getFileName(), dialog.getFilterExtensions(), dialog.getOverwrite());
        } else if (aDialog instanceof DirectoryDialog) {
            DirectoryDialog dialog = (DirectoryDialog)aDialog;
            request = DialogAnswers.Request.directory(dialog.getText(), dialog.getMessage(), dialog.getFilterPath());
        } else {
            return null;
        }

        DialogAnswers.Outcome outcome = answers.answer(request, aPath -> new File(aPath).exists());
        if (outcome == null) {
            return null;
        }

        if (aDialog instanceof FileDialog && outcome.getFilterPath() != null) {
            ((FileDialog)aDialog).setFilterPath(outcome.getFilterPath());
            ((FileDialog)aDialog).setFileName(outcome.getFileName());
        }
        if (outcome.getFailure() != null) {
            failures.accept(outcome.getFailure());
        }

        return new Object[] { outcome.getResult(), outcome.getFileNames() };
    }

    /**
     * Answers a message box.
     *
     * @return <code>null</code> for the real box, or the button
     */
    private Integer answer(MessageBox aBox) {

        MessageBoxAnswers.Outcome outcome = messageBoxAnswers.answer(MessageBoxes.request(aBox));
        if (outcome == null) {
            return null;
        }

        if (outcome.getFailure() != null) {
            failures.accept(outcome.getFailure());
        }

        return Integer.valueOf(MessageBoxes.valueOf(outcome.getButton()));
    }
}
