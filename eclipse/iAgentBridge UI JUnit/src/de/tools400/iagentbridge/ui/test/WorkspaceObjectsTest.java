/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.WorkspaceObjects;

/**
 * The isolation of ui_replay compares the projects, launch configurations and
 * connections before and after a script and names the new and the missing ones.
 */
public class WorkspaceObjectsTest {

    @Test
    public void testNoDifference() {
        WorkspaceObjects before = new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("B", "A")); //$NON-NLS-1$ //$NON-NLS-2$
        WorkspaceObjects after = new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("A", "B")); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals(Collections.emptyList(), before.differences(after));
        assertEquals("sorted", Arrays.asList("A", "B"), Arrays.asList(before.getNames(WorkspaceObjects.PROJECT).toArray())); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(Collections.emptySet(), before.getNames(WorkspaceObjects.CONNECTION));
    }

    /**
     * First the new objects, then the missing ones, each kind in the order, in
     * which it was added; the names in quotes.
     */
    @Test
    public void testNewAndMissing() {
        WorkspaceObjects before = new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P")) //$NON-NLS-1$
            .add(WorkspaceObjects.LAUNCH_CONFIGURATION, Arrays.asList("L1", "L2")) //$NON-NLS-1$ //$NON-NLS-2$
            .add(WorkspaceObjects.CONNECTION, Arrays.asList("Local")); //$NON-NLS-1$
        WorkspaceObjects after = new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P", "Q \"1\"")) //$NON-NLS-1$ //$NON-NLS-2$
            .add(WorkspaceObjects.LAUNCH_CONFIGURATION, Arrays.asList("L2", "New_configuration (1)")) //$NON-NLS-1$ //$NON-NLS-2$
            .add(WorkspaceObjects.CONNECTION, Arrays.asList("DEMO400", "Local")); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals(Arrays.asList("new project \"Q \\\"1\\\"\"", "new launch configuration \"New_configuration (1)\"", //$NON-NLS-1$ //$NON-NLS-2$
            "new connection \"DEMO400\"", "missing launch configuration \"L1\""), before.differences(after)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A kind, that one of both does not have, e.g. because the connections
     * could not be read, is not compared.
     */
    @Test
    public void testKindMissingOnOneSide() {
        WorkspaceObjects before = new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P")); //$NON-NLS-1$
        WorkspaceObjects after = new WorkspaceObjects().add(WorkspaceObjects.PROJECT, Arrays.asList("P")) //$NON-NLS-1$
            .add(WorkspaceObjects.CONNECTION, Arrays.asList("DEMO400")); //$NON-NLS-1$

        assertEquals(Collections.emptyList(), before.differences(after));
        assertEquals(Collections.emptyList(), after.differences(before));
    }
}
