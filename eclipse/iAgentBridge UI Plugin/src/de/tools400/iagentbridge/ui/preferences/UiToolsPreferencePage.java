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
import org.eclipse.jface.preference.IntegerFieldEditor;
import org.eclipse.jface.preference.RadioGroupFieldEditor;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;

import de.tools400.iagentbridge.ui.Messages;
import de.tools400.iagentbridge.ui.model.MarkArea;
import de.tools400.iagentbridge.ui.model.MarkStyle;

/**
 * Preference page 'iAgentBridge > UI tools': whether the dialogs, that an
 * action of the UI tools opens in the test instance, are put behind the other
 * windows, and the style of the marks of an image, that names no values of its
 * own.
 */
public class UiToolsPreferencePage extends FieldEditorPreferencePage implements IWorkbenchPreferencePage {

    private static final int NOTE_WIDTH = 400;
    private static final int MARGIN = 5;

    /** The group of the marks, whose layout the field editors replace */
    private Group marks;

    /** The color of the marks: its button sets the width of the numbers */
    private ColorFieldEditor color;

    /** The numbers of the marks: line width, radius, padding */
    private final List<IntegerFieldEditor> numbers = new ArrayList<IntegerFieldEditor>();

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

        addField(new RadioGroupFieldEditor(UiPreferences.DIALOGS, Messages.Label_Dialogs_of_the_test_instance, 1,
            new String[][] { { Messages.Label_Dialogs_background, UiPreferences.DIALOGS_BACKGROUND },
                { Messages.Label_Dialogs_foreground, UiPreferences.DIALOGS_FOREGROUND } },
            getFieldEditorParent(), true));

        note(getFieldEditorParent(), Messages.Note_Setting_is_forwarded);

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
        addField(integer(UiPreferences.MARK_LINE_WIDTH, Messages.Label_Line_width_pixels_colon, MarkStyle.MIN_LINE_WIDTH, MarkStyle.MAX_LINE_WIDTH));
        addField(integer(UiPreferences.MARK_RADIUS, Messages.Label_Radius_of_the_corners_pixels_colon, 0, MarkStyle.MAX_RADIUS));
        addField(integer(UiPreferences.MARK_PADDING, Messages.Label_Space_around_the_text_or_control_pixels_colon, 0, MarkArea.MAX_PADDING));
        note(marks, Messages.Note_Marks);
    }

    /**
     * Gives the group of the marks its margins again - every field editor sets
     * the layout of its parent to one without margins -, and gives the fields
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
            for (IntegerFieldEditor number : numbers) {
                Text text = number.getTextControl(marks);
                if (text.getLayoutData() instanceof GridData) {
                    GridData layout = (GridData)text.getLayoutData();
                    // The hint is the width of the text without its border.
                    layout.widthHint = width - text.computeTrim(0, 0, 0, 0).width;
                    layout.horizontalAlignment = SWT.BEGINNING;
                    layout.grabExcessHorizontalSpace = false;
                }
            }
        }
    }

    private IntegerFieldEditor integer(String aName, String aLabel, int aMin, int aMax) {
        IntegerFieldEditor editor = new IntegerFieldEditor(aName, aLabel, marks);
        editor.setValidRange(aMin, aMax);
        editor.setErrorMessage(NLS.bind(Messages.Error_Whole_number_from_A_to_B, Integer.valueOf(aMin), Integer.valueOf(aMax)));
        numbers.add(editor);
        return editor;
    }

    private static void note(Composite aParent, String aText) {
        Label note = new Label(aParent, SWT.WRAP);
        note.setText(aText);
        GridData layout = new GridData(SWT.FILL, SWT.TOP, true, false);
        layout.widthHint = NOTE_WIDTH;
        layout.horizontalSpan = 2;
        note.setLayoutData(layout);
    }
}
