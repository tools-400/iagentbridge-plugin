/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Proxy;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.junit.Test;

import de.tools400.iagentbridge.tools.WorkspaceInfoTool.ProjectKind;

/**
 * The kinds of projects, that workspace_info tells apart, with a proxy in place
 * of a project. The test lies in the package of the tool, because it calls a
 * package visible method.
 */
public class WorkspaceInfoToolTest {

    @Test
    public void testKindOf() {
        assertEquals(ProjectKind.JAVA, WorkspaceInfoTool.kindOf(project(true, Boolean.TRUE)));
        assertEquals(ProjectKind.OTHER, WorkspaceInfoTool.kindOf(project(true, Boolean.FALSE)));
        assertEquals(ProjectKind.CLOSED, WorkspaceInfoTool.kindOf(project(false, null)));
    }

    /**
     * While another call or the developer opens or closes a project, isOpen()
     * is true, but hasNature() fails: that must not fail the whole tool, which
     * also tells start_launch and stop_launch, which instance answers.
     */
    @Test
    public void testKindOf_opensOrClosesRightNow() {
        assertEquals(ProjectKind.CLOSED, WorkspaceInfoTool.kindOf(project(true, null)));
    }

    /**
     * @param anOpen - result of isOpen()
     * @param aJava - result of hasNature(), or <code>null</code>, if it fails
     */
    private static IProject project(boolean anOpen, Boolean aJava) {
        return (IProject)Proxy.newProxyInstance(WorkspaceInfoToolTest.class.getClassLoader(), new Class<?>[] { IProject.class },
            (aProxy, aMethod, anArguments) -> {
                if ("isOpen".equals(aMethod.getName())) {
                    return Boolean.valueOf(anOpen);
                }
                if (aJava == null) {
                    throw new CoreException(new Status(IStatus.ERROR, "test", "Resource '/B' does not exist."));
                }
                return aJava;
            });
    }
}
