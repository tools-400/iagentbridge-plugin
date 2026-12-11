/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * The objects of a test instance, that a script may leave behind, for the
 * isolation of ui_replay: projects, launch configurations and connections of
 * the Remote Systems, by their names. It compares the objects before and after
 * a script and names the new and the missing ones; a changed content it does
 * not see. It has no SWT types, so that it can be tested outside of RDi.
 */
public final class WorkspaceObjects {

    /** Kind of the projects of the workspace */
    public static final String PROJECT = "project"; //$NON-NLS-1$

    /** Kind of the launch configurations */
    public static final String LAUNCH_CONFIGURATION = "launch configuration"; //$NON-NLS-1$

    /** Kind of the connections of the Remote Systems */
    public static final String CONNECTION = "connection"; //$NON-NLS-1$

    /** The names per kind, the kinds in the order, in which they were added */
    private final Map<String, SortedSet<String>> names = new LinkedHashMap<>();

    /**
     * Adds the objects of a kind.
     *
     * @param aKind - the kind, e.g. {@link #PROJECT}
     * @param aNames - the names of its objects
     * @return this object
     */
    public WorkspaceObjects add(String aKind, Collection<String> aNames) {
        names.computeIfAbsent(aKind, aKey -> new TreeSet<>()).addAll(aNames);
        return this;
    }

    /**
     * Returns the names of the objects of a kind.
     *
     * @param aKind - the kind
     * @return the names, sorted; empty, if the kind was not added
     */
    public SortedSet<String> getNames(String aKind) {
        SortedSet<String> kind = names.get(aKind);
        return kind == null ? Collections.<String> emptySortedSet() : Collections.unmodifiableSortedSet(kind);
    }

    /**
     * Returns the differences to the objects after a script: first the new
     * objects, then the missing ones, each kind in its order. A kind, that is
     * missing in one of both, e.g. because the connections could not be read,
     * is not compared.
     *
     * @param anAfter - the objects after the script
     * @return e.g. 'new project "P"', 'missing launch configuration "L"'
     */
    public List<String> differences(WorkspaceObjects anAfter) {

        List<String> differences = new ArrayList<>();
        for (Map.Entry<String, SortedSet<String>> kind : names.entrySet()) {
            SortedSet<String> after = anAfter.names.get(kind.getKey());
            if (after == null) {
                continue;
            }
            for (String name : after) {
                if (!kind.getValue().contains(name)) {
                    differences.add("new " + kind.getKey() + " " + SnapshotWriter.quote(name)); //$NON-NLS-1$ //$NON-NLS-2$
                }
            }
        }
        for (Map.Entry<String, SortedSet<String>> kind : names.entrySet()) {
            SortedSet<String> after = anAfter.names.get(kind.getKey());
            if (after == null) {
                continue;
            }
            for (String name : kind.getValue()) {
                if (!after.contains(name)) {
                    differences.add("missing " + kind.getKey() + " " + SnapshotWriter.quote(name)); //$NON-NLS-1$ //$NON-NLS-2$
                }
            }
        }

        return differences;
    }
}
