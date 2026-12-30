/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import de.tools400.iagentbridge.ui.launches.JavaVersions;

/**
 * The versions of Java, that check_launch compares: of JVMs, of execution
 * environments and of filters of 'osgi.ee'.
 */
public class JavaVersionsTest {

    @Test
    public void testMajor() {
        assertEquals(8, JavaVersions.major("1.8.0_351")); //$NON-NLS-1$
        assertEquals(8, JavaVersions.major("1.8")); //$NON-NLS-1$
        assertEquals(11, JavaVersions.major("11.0.2")); //$NON-NLS-1$
        assertEquals(17, JavaVersions.major("17")); //$NON-NLS-1$
        assertEquals(21, JavaVersions.major("21-ea")); //$NON-NLS-1$
        assertEquals(0, JavaVersions.major(null));
        assertEquals(0, JavaVersions.major("abc")); //$NON-NLS-1$
    }

    /**
     * The environments of Bundle-RequiredExecutionEnvironment are alternatives:
     * the lowest counts.
     */
    @Test
    public void testExecutionEnvironments() {
        assertEquals(11, JavaVersions.ofExecutionEnvironments("JavaSE-11")); //$NON-NLS-1$
        assertEquals(8, JavaVersions.ofExecutionEnvironments("JavaSE-11, JavaSE-1.8")); //$NON-NLS-1$
        assertEquals(5, JavaVersions.ofExecutionEnvironments("J2SE-1.5")); //$NON-NLS-1$
        assertEquals(0, JavaVersions.ofExecutionEnvironments("CDC-1.0/Foundation-1.0,J2SE-1.3")); //$NON-NLS-1$
        assertEquals(0, JavaVersions.ofExecutionEnvironments("OSGi/Minimum-1.2")); //$NON-NLS-1$
        assertEquals(0, JavaVersions.ofExecutionEnvironments("")); //$NON-NLS-1$
        assertEquals(0, JavaVersions.ofExecutionEnvironments(null));
    }

    @Test
    public void testFilters() {
        assertEquals(11, JavaVersions.ofFilter("(&(osgi.ee=JavaSE)(version=11))")); //$NON-NLS-1$
        assertEquals(17, JavaVersions.ofFilter("(&(osgi.ee=JavaSE)(version>=17))")); //$NON-NLS-1$
        assertEquals(8, JavaVersions.ofFilter("(|(&(osgi.ee=JavaSE)(version=11))(&(osgi.ee=JavaSE)(version=1.8)))")); //$NON-NLS-1$
        assertEquals(0, JavaVersions.ofFilter("(&(osgi.ee=OSGi/Minimum)(version=1.2))")); //$NON-NLS-1$
        assertEquals(0, JavaVersions.ofFilter("(foo=bar)")); //$NON-NLS-1$
        assertEquals(0, JavaVersions.ofFilter(null));
    }
}
