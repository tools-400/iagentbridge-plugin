/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.preferences;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.jface.preference.ColorFieldEditor;
import org.eclipse.jface.preference.FieldEditorPreferencePage;
import org.eclipse.jface.preference.RadioGroupFieldEditor;
import org.eclipse.jface.util.PropertyChangeEvent;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;

import de.tools400.iagentbridge.ui.Messages;
import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.MarkStyle;
import de.tools400.iagentbridge.ui.swt.MarkPreview;

/**
 * Preference page 'iAgentBridge > UI tools': whether the dialogs, that an
 * action of the UI tools opens in the test instance, are put behind the other
 * windows, and the style of the marks of an image, that names no values of its
 * own, with a preview of the marks on two controls of the page, that is not
 * stored and goes off, when another page is shown.
 */
public class UiToolsPreferencePage extends FieldEditorPreferencePage implements IWorkbenchPreferencePage {

    private static final int NOTE_WIDTH = 400;
    private static final int MARGIN = 5;

    /** The group of the marks, whose layout the field editors replace */
    private Group marks;

    /** The color of the marks: its button sets the width of the numbers */
    private ColorFieldEditor color;

    /** The numbers of the marks: line width, radius, padding */
    private final List<SpinnerFieldEditor> numbers = new ArrayList<SpinnerFieldEditor>();

    /** The toggle button of the preview of the marks, not stored */
    private Button preview;

    /** The preview of the marks */
    private MarkPreview markPreview;

    /**
     * Creates the page.
     */
    public UiToolsPreferencePage() {
        super(GRID);
        setDescription(Messages.Description_preference_page);
    }

    @Override
    public void init(IWorkbench aWorkbench) {
        setPreferenceStore(UiPreferences.getStore());
    }

    @Override
    protected void createFieldEditors() {

        RadioGroupFieldEditor dialogs = new RadioGroupFieldEditor(UiPreferences.DIALOGS, Messages.Label_Dialogs_of_the_test_instance, 1,
            new String[][] { { Messages.Label_Dialogs_background, UiPreferences.DIALOGS_BACKGROUND },
                { Messages.Label_Dialogs_foreground, UiPreferences.DIALOGS_FOREGROUND } },
            getFieldEditorParent(), true);
        addField(dialogs);

        Label dialogsNote = note(getFieldEditorParent(), Messages.Note_Setting_is_forwarded);

        // The field editors of the group make the page two columns wide: the
        // note and the group span both, else the group lies beside the note
        // (review H1.1 of the plan of the marks).
        marks = new Group(getFieldEditorParent(), SWT.NONE);
        marks.setText(Messages.Label_Marks_of_images);
        GridData groupLayout = new GridData(SWT.FILL, SWT.TOP, true, false);
        groupLayout.horizontalSpan = 2;
        marks.setLayoutData(groupLayout);
        color = new ColorFieldEditor(UiPreferences.MARK_COLOR, Messages.Label_Color_colon, marks);
        addField(color);
        addField(spinner(UiPreferences.MARK_LINE_WIDTH, Messages.Label_Line_width_pixels_colon, MarkStyle.MIN_LINE_WIDTH, MarkStyle.MAX_LINE_WIDTH));
        addField(spinner(UiPreferences.MARK_RADIUS, Messages.Label_Radius_of_the_corners_pixels_colon, 0, MarkStyle.MAX_RADIUS));
        addField(spinner(UiPreferences.MARK_PADDING, Messages.Label_Space_around_the_text_or_control_pixels_colon, 0, MarkArea.MAX_PADDING));

        // The preview frames the group of the dialogs as a whole and the text
        // of its note, like the image for USAGE (plan of the preview).
        markPreview = new MarkPreview(dialogs.getRadioBoxControl(getFieldEditorParent()), dialogsNote, this::currentMarkStyle);
        preview = new Button(getFieldEditorParent(), SWT.TOGGLE);
        preview.setText(Messages.Label_Preview);
        preview.setLayoutData(new GridData());
        preview.addListener(SWT.Selection, anEvent -> markPreview.setOn(preview.getSelection()));

        note(marks, Messages.Note_Marks);
    }

    /**
     * Draws the preview again after every change of a field: a new color comes
     * as 'colorValue', not as VALUE (review 1.3 of the plan of the preview), a
     * number at every change of its spinner.
     */
    @Override
    public void propertyChange(PropertyChangeEvent anEvent) {
        super.propertyChange(anEvent);
        if (markPreview != null) {
            markPreview.update();
        }
    }

    /**
     * Draws the preview again: the color is set back without an event.
     */
    @Override
    protected void performDefaults() {
        super.performDefaults();
        if (markPreview != null) {
            markPreview.update();
        }
    }

    /**
     * Switches the preview off, when another page is shown: the dialog keeps
     * this page, and the listeners on its composites would draw over the other
     * page (review 1.4 of the plan of the preview).
     */
    @Override
    public void setVisible(boolean aVisible) {
        super.setVisible(aVisible);
        if (!aVisible && markPreview != null && markPreview.isOn()) {
            preview.setSelection(false);
            markPreview.setOn(false);
        }
    }

    @Override
    public void dispose() {
        if (markPreview != null) {
            markPreview.dispose();
        }
        super.dispose();
    }

    /**
     * Returns the style, that the fields show now, also before Apply.
     */
    private MarkStyle currentMarkStyle() {
        RGB rgb = color.getColorSelector().getColorValue();
        int value = rgb == null ? MarkStyle.DEFAULT_COLOR : rgb.red << 16 | rgb.green << 8 | rgb.blue;
        return MarkStyle.fromPreferences(MarkStyle.rgbText(value), number(0), number(1), number(2));
    }

    private int number(int anIndex) {
        return numbers.get(anIndex).getSpinnerControl(marks).getSelection();
    }

    /**
     * Gives the group of the marks its margins again - every field editor sets
     * the layout of its parent to one without margins -, and gives the spinners
     * of the numbers the width of the button of the color (developer
     * 30.11.2026: „Sieht dann besser aus.“).
     */
    @Override
    protected void adjustGridLayout() {
        super.adjustGridLayout();
        if (marks != null) {
            GridLayout layout = (GridLayout)marks.getLayout();
            layout.marginWidth = MARGIN;
            layout.marginHeight = MARGIN;
        }
        if (color != null) {
            Button button = color.getColorSelector().getButton();
            Object buttonLayout = button.getLayoutData();
            int width = buttonLayout instanceof GridData && ((GridData)buttonLayout).widthHint > 0 ? ((GridData)buttonLayout).widthHint
                : button.computeSize(SWT.DEFAULT, SWT.DEFAULT).x;
            for (SpinnerFieldEditor number : numbers) {
                Spinner spinner = number.getSpinnerControl(marks);
                if (spinner.getLayoutData() instanceof GridData) {
                    GridData layout = (GridData)spinner.getLayoutData();
                    // The hint is the width of the text of the spinner without
                    // its border and its arrows.
                    layout.widthHint = width - spinner.computeTrim(0, 0, 0, 0).width;
                    layout.horizontalAlignment = SWT.BEGINNING;
                    layout.grabExcessHorizontalSpace = false;
                }
            }
        }
    }

    private SpinnerFieldEditor spinner(String aName, String aLabel, int aMin, int aMax) {
        SpinnerFieldEditor editor = new SpinnerFieldEditor(aName, aLabel, aMin, aMax, marks);
        numbers.add(editor);
        return editor;
    }

    private static Label note(Composite aParent, String aText) {
        Label note = new Label(aParent, SWT.WRAP);
        note.setText(aText);
        GridData layout = new GridData(SWT.FILL, SWT.TOP, true, false);
        layout.widthHint = NOTE_WIDTH;
        layout.horizontalSpan = 2;
        note.setLayoutData(layout);
        return note;
    }
}
