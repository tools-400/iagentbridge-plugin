/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tests;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.DragSourceAdapter;
import org.eclipse.swt.dnd.DragSourceEvent;
import org.eclipse.swt.dnd.DropTarget;
import org.eclipse.swt.dnd.DropTargetAdapter;
import org.eclipse.swt.dnd.DropTargetEvent;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.ui.part.ViewPart;

/**
 * The view of the script drag-drop-de.json for ui_drop: a tree as drag source,
 * a composite, that takes drops, with the label "Drop here", that has no drop
 * target of its own, a table as drop target and the field "Result:", that shows
 * the last drop, e.g. "COPY Alpha onto the drop area". The composite takes
 * DROP_DEFAULT and makes a copy of it, the table takes copies and moves and
 * names the row under the point. Only for the JUnit runner of the scripts; the
 * test instances do not have this bundle.
 */
public class DragDropFixtureView extends ViewPart {

    /** ID of the view */
    public static final String ID = "de.tools400.iagentbridge.ui.tests.dragDropFixture"; //$NON-NLS-1$

    private Text result;

    @Override
    public void createPartControl(Composite aParent) {

        aParent.setLayout(new GridLayout(2, false));

        Tree tree = new Tree(aParent, SWT.BORDER | SWT.MULTI);
        tree.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true, 1, 2));
        for (String text : new String[] { "Alpha", "Beta", "Gamma" }) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            new TreeItem(tree, SWT.NONE).setText(text);
        }
        DragSource source = new DragSource(tree, DND.DROP_COPY | DND.DROP_MOVE);
        source.setTransfer(new Transfer[] { TextTransfer.getInstance() });
        source.addDragListener(new DragSourceAdapter() {

            @Override
            public void dragSetData(DragSourceEvent anEvent) {
                List<String> texts = new ArrayList<>();
                for (TreeItem item : tree.getSelection()) {
                    texts.add(item.getText());
                }
                anEvent.data = String.join(", ", texts); //$NON-NLS-1$
            }
        });

        Composite area = new Composite(aParent, SWT.BORDER);
        area.setLayout(new GridLayout());
        area.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        Label hint = new Label(area, SWT.NONE);
        hint.setText("Drop here"); //$NON-NLS-1$
        hint.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, true, true));
        DropTarget areaTarget = new DropTarget(area, DND.DROP_COPY | DND.DROP_MOVE | DND.DROP_DEFAULT);
        areaTarget.setTransfer(new Transfer[] { TextTransfer.getInstance() });
        areaTarget.addDropListener(new DropTargetAdapter() {

            @Override
            public void dragEnter(DropTargetEvent anEvent) {
                if (anEvent.detail == DND.DROP_DEFAULT) {
                    anEvent.detail = DND.DROP_COPY;
                }
            }

            @Override
            public void drop(DropTargetEvent anEvent) {
                show(anEvent, "the drop area"); //$NON-NLS-1$
            }
        });

        Table table = new Table(aParent, SWT.BORDER | SWT.FULL_SELECTION);
        table.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        for (String text : new String[] { "Row 1", "Row 2", "Row 3" }) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            new TableItem(table, SWT.NONE).setText(text);
        }
        DropTarget tableTarget = new DropTarget(table, DND.DROP_COPY | DND.DROP_MOVE);
        tableTarget.setTransfer(new Transfer[] { TextTransfer.getInstance() });
        tableTarget.addDropListener(new DropTargetAdapter() {

            @Override
            public void drop(DropTargetEvent anEvent) {
                show(anEvent, anEvent.item instanceof TableItem ? ((TableItem)anEvent.item).getText() : "the table"); //$NON-NLS-1$
            }
        });

        new Label(aParent, SWT.NONE).setText("Result:"); //$NON-NLS-1$
        result = new Text(aParent, SWT.BORDER | SWT.READ_ONLY);
        result.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        result.setText("none"); //$NON-NLS-1$
    }

    /**
     * Shows a drop in the field "Result:".
     */
    private void show(DropTargetEvent anEvent, String aWhere) {
        String operation = anEvent.detail == DND.DROP_COPY ? "COPY" : anEvent.detail == DND.DROP_MOVE ? "MOVE" : "detail " + anEvent.detail; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        result.setText(operation + " " + anEvent.data + " onto " + aWhere); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Override
    public void setFocus() {
        result.setFocus();
    }
}
