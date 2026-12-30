/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assume.assumeTrue;

/**
 * Tells, whether a plain JUnit test can load the classes of the package
 * org.eclipse.core.runtime. Java loads the classes of one package only from
 * jars with the same signers. Since its fix pack 9.8.0.5 RDi 9.8 has an
 * org.eclipse.core.runtime, that IBM signed, but org.eclipse.equinox.common,
 * which has classes of the same package, is signed by the Eclipse Foundation: a
 * test, that loads org.eclipse.core.runtime.Plugin, e.g. through DebugPlugin,
 * ends with a SecurityException there. In RDi and in a JUnit Plug-in Test every
 * bundle has a class loader of its own, so there is no conflict.
 */
public final class SignedPackages {

    private SignedPackages() {
    }

    /**
     * Skips the current test, if the classes of org.eclipse.core.runtime have
     * different signers on the class path.
     */
    public static void assumeCoreRuntimeLoadable() {
        String conflict = conflict();
        assumeTrue("The classes of org.eclipse.core.runtime have different signers on the class path, e.g. in RDi 9.8, " //$NON-NLS-1$
            + "so a plain JUnit test cannot load them: " + conflict, conflict == null); //$NON-NLS-1$
    }

    /**
     * Loads a class of org.eclipse.equinox.common and one of
     * org.eclipse.core.runtime. A class, that is missing, is no conflict: the
     * test fails, as it would without this check.
     */
    private static String conflict() {
        ClassLoader loader = SignedPackages.class.getClassLoader();
        try {
            Class.forName("org.eclipse.core.runtime.IProgressMonitor", false, loader); //$NON-NLS-1$
            Class.forName("org.eclipse.core.runtime.Plugin", false, loader); //$NON-NLS-1$
            return null;
        } catch (SecurityException e) {
            return e.getMessage();
        } catch (ClassNotFoundException e) {
            return null;
        }
    }
}
