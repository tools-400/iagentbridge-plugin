/*******************************************************************************
 * Copyright (c) 2027 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;

/**
 * The buttons and the icon of a message box, as its open() shows them, for
 * every set of buttons, that its constructor lets pass, and for the styles,
 * that it turns into one button OK; the values of the buttons; and the function
 * of the woven open(), that answers a real box, which is made, but not opened.
 */
public class MessageBoxesTest {

    private Display display;
    private boolean ownDisplay;
    private Shell main;

    @Before
    public void setUp() {
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        main = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
    }

    @After
    public void tearDown() {
        main.dispose();
        if (ownDisplay) {
            display.dispose();
        }
    }

    /**
     * The sets of buttons of open(), in the order of the box. The style is that
     * of a box, whose constructor checked it.
     */
    @Test
    public void testButtons() {
        assertButtons(SWT.OK, "OK"); //$NON-NLS-1$
        assertButtons(SWT.OK | SWT.CANCEL, "OK", "CANCEL"); //$NON-NLS-1$ //$NON-NLS-2$
        assertButtons(SWT.YES | SWT.NO, "YES", "NO"); //$NON-NLS-1$ //$NON-NLS-2$
        assertButtons(SWT.YES | SWT.NO | SWT.CANCEL, "YES", "NO", "CANCEL"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertButtons(SWT.RETRY | SWT.CANCEL, "RETRY", "CANCEL"); //$NON-NLS-1$ //$NON-NLS-2$
        assertButtons(SWT.ABORT | SWT.RETRY | SWT.IGNORE, "ABORT", "RETRY", "IGNORE"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        // One button OK: CANCEL, YES or NO alone, no button, and the styles,
        // that the constructor makes OK.
        assertButtons(SWT.CANCEL, "OK"); //$NON-NLS-1$
        assertButtons(SWT.YES, "OK"); //$NON-NLS-1$
        assertButtons(SWT.NO, "OK"); //$NON-NLS-1$
        assertButtons(SWT.NONE, "OK"); //$NON-NLS-1$
        assertButtons(SWT.OK | SWT.YES, "OK"); //$NON-NLS-1$
        assertButtons(SWT.YES | SWT.CANCEL, "OK"); //$NON-NLS-1$
    }

    /**
     * The icon of open(): the last one of ERROR, INFORMATION, QUESTION, WARNING
     * and WORKING, that the style has.
     */
    @Test
    public void testIcon() {
        assertNull(MessageBoxes.iconOf(SWT.OK));
        assertEquals("ICON_ERROR", MessageBoxes.iconOf(SWT.ICON_ERROR | SWT.OK)); //$NON-NLS-1$
        assertEquals("ICON_INFORMATION", MessageBoxes.iconOf(SWT.ICON_INFORMATION)); //$NON-NLS-1$
        assertEquals("ICON_QUESTION", MessageBoxes.iconOf(SWT.ICON_QUESTION | SWT.YES | SWT.NO)); //$NON-NLS-1$
        assertEquals("ICON_WARNING", MessageBoxes.iconOf(SWT.ICON_WARNING | SWT.SHEET)); //$NON-NLS-1$
        assertEquals("ICON_WORKING", MessageBoxes.iconOf(SWT.ICON_WORKING)); //$NON-NLS-1$
        assertEquals("ICON_WARNING", MessageBoxes.iconOf(SWT.ICON_ERROR | SWT.ICON_WARNING)); //$NON-NLS-1$
    }

    @Test
    public void testValues() {
        int[] values = { SWT.OK, SWT.CANCEL, SWT.YES, SWT.NO, SWT.ABORT, SWT.RETRY, SWT.IGNORE };
        for (int i = 0; i < values.length; i++) {
            String name = MessageBoxAnswers.BUTTONS.get(i);
            assertEquals(name, values[i], MessageBoxes.valueOf(name));
            assertEquals(name, MessageBoxes.nameOf(values[i]));
        }
        try {
            MessageBoxes.valueOf("yes"); //$NON-NLS-1$
            fail("a name, that is no constant, is expected to fail"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("No button of a message box: yes", e.getMessage()); //$NON-NLS-1$
        }
    }

    /**
     * What a real box shows: title, message, icon and buttons; a box with
     * SWT.SHEET, which its constructor makes primary modal.
     */
    @Test
    public void testRequest() {
        MessageBox box = new MessageBox(main, SWT.SHEET | SWT.YES | SWT.NO | SWT.ICON_WARNING);
        box.setText("Perspektive anpassen"); //$NON-NLS-1$
        box.setMessage("Die Aktionsgruppe ist nicht verfuegbar."); //$NON-NLS-1$
        assertEquals("message box \"Perspektive anpassen\" (ICON_WARNING; YES, NO): \"Die Aktionsgruppe ist nicht verfuegbar.\"", //$NON-NLS-1$
            MessageBoxes.request(box).describe());

        assertEquals("message box \"\" (ICON_INFORMATION; OK)", MessageBoxes.request(new MessageBox(main)).describe()); //$NON-NLS-1$
    }

    /**
     * The function of the woven open() answers a message box with the button of
     * the first answer of ui_message_box as an Integer, the button, that does
     * nothing, for an answer, that does not fit, with a late failure, and
     * <code>null</code> without an answer: then the real box opens. The answers
     * of ui_file_dialog stay.
     */
    @Test
    public void testFunction() {
        DialogAnswers dialogs = new DialogAnswers();
        dialogs.add(DialogAnswers.Answer.cancel(DialogAnswers.Kind.FILE));
        MessageBoxAnswers boxes = new MessageBoxAnswers();
        List<String> failures = new ArrayList<>();
        DialogAnswerFunction function = new DialogAnswerFunction(dialogs, boxes, failures::add);

        MessageBox box = new MessageBox(main, SWT.YES | SWT.NO | SWT.ICON_WARNING);
        box.setText("Perspektive anpassen"); //$NON-NLS-1$
        assertNull("no answer: the real box", function.apply(box)); //$NON-NLS-1$

        boxes.add(MessageBoxAnswers.Answer.of("NO", "anpassen")); //$NON-NLS-1$ //$NON-NLS-2$
        boxes.add(MessageBoxAnswers.Answer.of("OK", null)); //$NON-NLS-1$
        assertEquals(Integer.valueOf(SWT.NO), function.apply(box));
        assertTrue(failures.isEmpty());
        assertEquals("the box has no OK", Integer.valueOf(SWT.NO), function.apply(box)); //$NON-NLS-1$
        assertEquals(1, failures.size());
        assertTrue(failures.get(0), failures.get(0).startsWith("ui_message_box prepared the answer 'OK' for the next message box, ")); //$NON-NLS-1$

        assertEquals("the answer of ui_file_dialog stays", 1, dialogs.getPrepared().size()); //$NON-NLS-1$
    }

    private void assertButtons(int aStyle, String... aButtons) {
        int style = new MessageBox(main, aStyle).getStyle();
        assertEquals("style " + aStyle, Arrays.asList(aButtons), MessageBoxes.buttonsOf(style)); //$NON-NLS-1$
    }
}
