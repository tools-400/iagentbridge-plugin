/*******************************************************************************
 * Copyright (c) 2027 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.MessageBox;

import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;

/**
 * Reads a message box of SWT, as its open() shows it: the buttons and the icon
 * follow from its style like in open() of the SWT of RDi 9.6, 9.8 and 9.9. The
 * constructor keeps the sets OK, OK|CANCEL, YES|NO, YES|NO|CANCEL, RETRY|CANCEL
 * and ABORT|RETRY|IGNORE and CANCEL, YES or NO alone, and turns any other style
 * into OK; for CANCEL, YES or NO alone open() shows one button OK, too. The
 * buttons, that SWT 3.121 and later may label with setButtonLabels(), are named
 * by their constants.
 */
public final class MessageBoxes {

    private static final int[] BUTTON_VALUES = { SWT.OK, SWT.CANCEL, SWT.YES, SWT.NO, SWT.ABORT, SWT.RETRY, SWT.IGNORE };

    /**
     * The sets of buttons, as open() takes them: the last one, that the style
     * has, wins.
     */
    private static final int[][] BUTTON_SETS = { { SWT.OK, SWT.CANCEL }, { SWT.YES, SWT.NO }, { SWT.YES, SWT.NO, SWT.CANCEL },
        { SWT.RETRY, SWT.CANCEL }, { SWT.ABORT, SWT.RETRY, SWT.IGNORE } };

    /**
     * The icons, as open() takes them: the last one, that the style has, wins
     */
    private static final int[] ICON_VALUES = { SWT.ICON_ERROR, SWT.ICON_INFORMATION, SWT.ICON_QUESTION, SWT.ICON_WARNING, SWT.ICON_WORKING };

    private static final String[] ICON_NAMES = { "ICON_ERROR", "ICON_INFORMATION", "ICON_QUESTION", "ICON_WARNING", "ICON_WORKING" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$

    private MessageBoxes() {
    }

    /**
     * Returns what a message box shows. Runs in the UI thread.
     *
     * @param aBox - the box
     * @return title, message, icon and buttons
     */
    public static MessageBoxAnswers.Request request(MessageBox aBox) {
        int style = aBox.getStyle();
        return new MessageBoxAnswers.Request(aBox.getText(), aBox.getMessage(), iconOf(style), buttonsOf(style));
    }

    /**
     * Returns the buttons, that open() shows for a style.
     *
     * @param aStyle - the style of the box
     * @return the names of the constants of SWT, in the order of the box
     */
    static List<String> buttonsOf(int aStyle) {

        int[] buttons = { SWT.OK };
        for (int[] set : BUTTON_SETS) {
            int bits = 0;
            for (int button : set) {
                bits |= button;
            }
            if ((aStyle & bits) == bits) {
                buttons = set;
            }
        }

        List<String> names = new ArrayList<>();
        for (int button : buttons) {
            names.add(nameOf(button));
        }

        return names;
    }

    /**
     * Returns the icon, that open() shows for a style.
     *
     * @param aStyle - the style of the box
     * @return the name of the constant of SWT, or <code>null</code>, if the box
     *         has none
     */
    static String iconOf(int aStyle) {

        String icon = null;
        for (int i = 0; i < ICON_VALUES.length; i++) {
            if ((aStyle & ICON_VALUES[i]) != 0) {
                icon = ICON_NAMES[i];
            }
        }

        return icon;
    }

    /**
     * Returns the value, that open() returns for a button.
     *
     * @param aButton - the name of the constant of SWT, e.g. 'NO'
     * @return the constant, e.g. SWT.NO
     * @throws IllegalArgumentException if the name is none of
     *         {@link MessageBoxAnswers#BUTTONS}
     */
    public static int valueOf(String aButton) {
        int index = MessageBoxAnswers.BUTTONS.indexOf(aButton);
        if (index < 0) {
            throw new IllegalArgumentException("No button of a message box: " + aButton); //$NON-NLS-1$
        }
        return BUTTON_VALUES[index];
    }

    /**
     * Returns the name of a button.
     *
     * @param aValue - the constant of SWT, e.g. SWT.NO
     * @return the name, e.g. 'NO'
     */
    static String nameOf(int aValue) {
        for (int i = 0; i < BUTTON_VALUES.length; i++) {
            if (BUTTON_VALUES[i] == aValue) {
                return MessageBoxAnswers.BUTTONS.get(i);
            }
        }
        throw new IllegalArgumentException("No button of a message box: " + aValue); //$NON-NLS-1$
    }
}
