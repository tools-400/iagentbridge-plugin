/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.Scope;

/**
 * Of several parts with an equal scope, e.g. two editors of files with the same
 * name, only the first one in the order of the references of the pages has the
 * scope, as SWTBot's viewById and editorByTitle take the first match. The test
 * lies in the package of the class, because it calls its package visible class;
 * no workbench, no widget and no display is needed.
 */
public class WorkbenchScopeFinderTest {

    private static final Scope SAME = Scope.editor("same.txt"); //$NON-NLS-1$
    private static final Scope OTHER = Scope.editor("other.txt"); //$NON-NLS-1$
    private static final Scope VIEW = Scope.view("org.eclipse.ui.console.ConsoleView"); //$NON-NLS-1$

    /**
     * The object, that has the scope of an object, is the object itself: the
     * root, that findRoot returns for the scope of a widget, holds the widget.
     */
    @Test
    public void testFirstObjectOfAScope() {
        WorkbenchScopeFinder.ScopeOwners<String> parts = new WorkbenchScopeFinder.ScopeOwners<String>();
        parts.add("A", SAME); //$NON-NLS-1$
        parts.add("B", SAME); //$NON-NLS-1$
        parts.add("C", OTHER); //$NON-NLS-1$
        parts.add("A", SAME); //$NON-NLS-1$

        for (String part : new String[] { "A", "B", "C" }) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            Scope scope = parts.scopeOf(part);
            if (scope != null) {
                assertEquals("owner of " + scope + ", the scope of " + part, part, parts.ownerOf(scope)); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }
        assertEquals(SAME, parts.scopeOf("A")); //$NON-NLS-1$
        assertFalse(parts.isLater("A")); //$NON-NLS-1$
        assertNull("the later part gets workbench()", parts.scopeOf("B")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(parts.isLater("B")); //$NON-NLS-1$
        assertEquals(OTHER, parts.scopeOf("C")); //$NON-NLS-1$
        assertEquals("C", parts.ownerOf(OTHER)); //$NON-NLS-1$
        assertNull(parts.scopeOf("D")); //$NON-NLS-1$
        assertFalse(parts.isLater("D")); //$NON-NLS-1$
    }

    /**
     * SWTBot finds a reference, whose part is not created, all the same: its
     * scope means no other part.
     */
    @Test
    public void testReferenceWithoutObject() {
        WorkbenchScopeFinder.ScopeOwners<String> parts = new WorkbenchScopeFinder.ScopeOwners<String>();
        parts.add(null, VIEW);
        parts.add("B", VIEW); //$NON-NLS-1$

        assertNull(parts.ownerOf(VIEW));
        assertNull(parts.scopeOf("B")); //$NON-NLS-1$
        assertTrue(parts.isLater("B")); //$NON-NLS-1$
    }
}
