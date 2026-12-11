/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.jface.preference.IPreferenceNode;
import org.eclipse.jface.preference.PreferenceDialog;
import org.eclipse.ui.PlatformUI;

import de.tools400.iagentbridge.ui.model.SnapshotWriter;

/**
 * The state, that dialogs of the workbench remember across their instances, for
 * the isolation of ui_replay: the page, with which the next Preferences and the
 * next Properties open. Both are private static fields, in RDi 9.6, 9.8 and
 * 9.9; they are reset by reflection, because no API resets them. Runs in the UI
 * thread.
 */
public final class RememberedDialogState {

    /**
     * Field of PreferenceDialog with the id of the page, that was shown last
     */
    static final String PREFERENCE_FIELD = "lastPreferenceId"; //$NON-NLS-1$

    /** The class of the Properties of the workbench */
    static final String PROPERTY_DIALOG = "org.eclipse.ui.internal.dialogs.PropertyDialog"; //$NON-NLS-1$

    /** Field of PropertyDialog with the id of the page, that was shown last */
    static final String PROPERTY_FIELD = "lastPropertyId"; //$NON-NLS-1$

    private static final String PATH_SEPARATOR = " > "; //$NON-NLS-1$

    private RememberedDialogState() {
    }

    /**
     * Resets the pages, with which the next Preferences and Properties open, so
     * that they open as after a start of the test instance.
     *
     * @return what was reset, e.g. 'start page of Preferences (was "Run/Debug >
     *         Launching")'; empty, if nothing was set
     * @throws IllegalStateException if a class or a field is missing, e.g. in
     *         another RDi
     */
    public static List<String> reset() {

        List<String> resets = new ArrayList<>();
        String preference = reset(PreferenceDialog.class, PREFERENCE_FIELD);
        if (preference != null) {
            resets.add("start page of Preferences (was " + SnapshotWriter.quote(preferencePath(preference)) + ")"); //$NON-NLS-1$ //$NON-NLS-2$
        }
        String property = reset(propertyDialog(), PROPERTY_FIELD);
        if (property != null) {
            resets.add("start page of Properties (was " + SnapshotWriter.quote(property) + ")"); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return resets;
    }

    /**
     * Sets a static field to null and returns its value before.
     */
    private static String reset(Class<?> aClass, String aField) {
        try {
            Field field = aClass.getDeclaredField(aField);
            field.setAccessible(true);
            Object value = field.get(null);
            field.set(null, null);
            return (String)value;
        } catch (NoSuchFieldException | IllegalAccessException | RuntimeException e) {
            throw new IllegalStateException("The field " + aClass.getName() + "." + aField + " cannot be reset: " + e, e); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
    }

    /**
     * Returns the class of the Properties: internal, so it is loaded by the
     * class loader of the workbench.
     */
    private static Class<?> propertyDialog() {
        try {
            return PlatformUI.class.getClassLoader().loadClass(PROPERTY_DIALOG);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("The class " + PROPERTY_DIALOG + " is missing: " + e, e); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Returns the labels of a page of the Preferences from the root, e.g.
     * 'Run/Debug > Launching', or its id, if it is not found.
     */
    private static String preferencePath(String anId) {

        if (!PlatformUI.isWorkbenchRunning()) {
            return anId;
        }
        List<String> path = find(PlatformUI.getWorkbench().getPreferenceManager().getRootSubNodes(), anId);

        return path == null ? anId : String.join(PATH_SEPARATOR, path);
    }

    private static List<String> find(IPreferenceNode[] aNodes, String anId) {

        for (IPreferenceNode node : aNodes) {
            List<String> path;
            if (anId.equals(node.getId())) {
                path = new ArrayList<>();
            } else {
                path = find(node.getSubNodes(), anId);
                if (path == null) {
                    continue;
                }
            }
            path.add(0, node.getLabelText());
            return path;
        }

        return null;
    }
}
