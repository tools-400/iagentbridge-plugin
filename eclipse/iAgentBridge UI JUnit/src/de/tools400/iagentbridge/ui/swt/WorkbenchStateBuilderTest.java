/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Proxy;
import java.util.function.Supplier;

import org.eclipse.ui.IViewReference;
import org.junit.Test;

/**
 * The name of a view in a snapshot, also of a view, whose plug-in is not
 * installed. The test lies in the package of the class, because it calls a
 * package visible method; a proxy is in place of the reference, so that no
 * workbench is needed.
 */
public class WorkbenchStateBuilderTest {

    private static final String ID = "de.tools400.missing.view"; //$NON-NLS-1$

    @Test
    public void testNameOf_name() {
        assertEquals("Console", WorkbenchStateBuilder.nameOf(view(() -> "Console"))); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * ViewReference.getPartName() of Eclipse 4.6 (RDi 9.6) for a view, whose
     * plug-in is not installed.
     */
    @Test
    public void testNameOf_exceptionOfEclipse46() {
        assertEquals(ID, WorkbenchStateBuilder.nameOf(view(() -> {
            throw new NullPointerException();
        })));
    }

    /**
     * The same view in RDi 9.8 and 9.9.
     */
    @Test
    public void testNameOf_emptyName() {
        assertEquals(ID, WorkbenchStateBuilder.nameOf(view(() -> ""))); //$NON-NLS-1$
    }

    @Test
    public void testNameOf_noName() {
        assertEquals(ID, WorkbenchStateBuilder.nameOf(view(() -> null)));
    }

    /**
     * A reference of a view with the ID and the name of the test.
     */
    private static IViewReference view(Supplier<String> aName) {
        return (IViewReference)Proxy.newProxyInstance(WorkbenchStateBuilderTest.class.getClassLoader(), new Class<?>[] { IViewReference.class },
            (aProxy, aMethod, anArguments) -> "getPartName".equals(aMethod.getName()) ? aName.get() : ID); //$NON-NLS-1$
    }
}
