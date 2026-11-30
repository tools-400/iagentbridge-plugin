/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.preferences;

import org.eclipse.jface.preference.FieldEditor;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Spinner;

import de.tools400.iagentbridge.ui.Messages;
import de.tools400.iagentbridge.ui.model.WholeNumber;

/**
 * A field editor for a whole number of a range with a spinner, which JFace does
 * not have: the label in the first column, the spinner in the second. It
 * reports every new value as {@link #VALUE}, whether the developer clicks an
 * arrow, types or pastes, so that the page can show it at once. The spinner
 * keeps its value within the range, but its text takes any digits: a text, that
 * is no whole number of the range, makes the editor invalid with a message,
 * like the IntegerFieldEditor, else '12' in a range up to 10 would store 1
 * (review 2.1 of the change of the preview). A stored value out of the range
 * shows the default, as the preferences then use it.
 */
public class SpinnerFieldEditor extends FieldEditor {

    private final int minimum;
    private final int maximum;
    private final String errorMessage;

    private Spinner spinner;

    /** The value, that was reported last */
    private int oldValue;

    /** Whether the text of the spinner is a whole number of the range */
    private boolean valid = true;

    /**
     * Creates the field editor.
     *
     * @param aName - the name of the preference
     * @param aLabel - the text of the label
     * @param aMinimum - the smallest value
     * @param aMaximum - the largest value
     * @param aParent - the parent of the label and the spinner
     */
    public SpinnerFieldEditor(String aName, String aLabel, int aMinimum, int aMaximum, Composite aParent) {
        minimum = aMinimum;
        maximum = aMaximum;
        errorMessage = NLS.bind(Messages.Error_Whole_number_from_A_to_B, Integer.valueOf(aMinimum), Integer.valueOf(aMaximum));
        init(aName, aLabel);
        createControl(aParent);
    }

    /**
     * Returns the spinner, created on the first call.
     *
     * @param aParent - the parent of the spinner
     * @return the spinner
     */
    public Spinner getSpinnerControl(Composite aParent) {
        if (spinner == null) {
            spinner = new Spinner(aParent, SWT.BORDER);
            spinner.setFont(aParent.getFont());
            spinner.setValues(minimum, minimum, maximum, 0, 1, 10);
            spinner.addListener(SWT.Modify, anEvent -> textChanged());
            spinner.addListener(SWT.Selection, anEvent -> textChanged());
            spinner.addListener(SWT.Dispose, anEvent -> spinner = null);
        } else {
            checkParent(spinner, aParent);
        }
        return spinner;
    }

    @Override
    protected void adjustForNumColumns(int aNumColumns) {
        ((GridData)spinner.getLayoutData()).horizontalSpan = aNumColumns - 1;
    }

    @Override
    protected void doFillIntoGrid(Composite aParent, int aNumColumns) {
        getLabelControl(aParent);
        GridData layout = new GridData();
        layout.horizontalSpan = aNumColumns - 1;
        getSpinnerControl(aParent).setLayoutData(layout);
    }

    @Override
    protected void doLoad() {
        if (spinner != null) {
            IPreferenceStore store = getPreferenceStore();
            int value = store.getInt(getPreferenceName());
            show(value < minimum || value > maximum ? store.getDefaultInt(getPreferenceName()) : value);
        }
    }

    @Override
    protected void doLoadDefault() {
        if (spinner != null) {
            show(getPreferenceStore().getDefaultInt(getPreferenceName()));
        }
    }

    @Override
    protected void doStore() {
        getPreferenceStore().setValue(getPreferenceName(), spinner.getSelection());
    }

    @Override
    public int getNumberOfControls() {
        return 2;
    }

    @Override
    public boolean isValid() {
        return valid;
    }

    /**
     * Checks the text of the spinner: the page shows the message of the range
     * and blocks OK and Apply, while it is no whole number of the range.
     */
    @Override
    protected void refreshValidState() {
        boolean old = valid;
        valid = spinner == null || WholeNumber.isInRange(spinner.getText(), minimum, maximum);
        if (valid != old) {
            if (valid) {
                clearErrorMessage();
            } else {
                showErrorMessage(errorMessage);
            }
            fireStateChanged(IS_VALID, old, valid);
        }
    }

    @Override
    public void setFocus() {
        if (spinner != null) {
            spinner.setFocus();
        }
    }

    @Override
    public void setEnabled(boolean anEnabled, Composite aParent) {
        super.setEnabled(anEnabled, aParent);
        getSpinnerControl(aParent).setEnabled(anEnabled);
    }

    /**
     * Shows a loaded value: the events of the spinner find no change, and only
     * a new value is reported, without the mark of a value, that the developer
     * changed.
     */
    private void show(int aValue) {
        int old = oldValue;
        oldValue = aValue;
        spinner.setSelection(aValue);
        if (aValue != old) {
            fireValueChanged(VALUE, Integer.valueOf(old), Integer.valueOf(aValue));
        }
    }

    private void textChanged() {
        refreshValidState();
        valueChanged();
    }

    private void valueChanged() {
        if (spinner == null) {
            return;
        }
        int newValue = spinner.getSelection();
        if (newValue != oldValue) {
            setPresentsDefaultValue(false);
            fireValueChanged(VALUE, Integer.valueOf(oldValue), Integer.valueOf(newValue));
            oldValue = newValue;
        }
    }
}
