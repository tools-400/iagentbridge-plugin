/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.launches;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * The bundles, that a launch configuration of PDE can select: those of the
 * workspace and of the target platform, without Eclipse types. check_launch
 * reads them from PDE, if it is installed.
 */
public interface BundleCatalog {

    /** The catalog, if PDE is not installed: it knows no bundle. */
    BundleCatalog NONE = new BundleCatalog() {

        @Override
        public boolean isAvailable() {
            return false;
        }

        @Override
        public boolean exists(String anId) {
            return false;
        }

        @Override
        public List<String> required(String anId) {
            return Collections.emptyList();
        }

        @Override
        public int requiredJava(String anId) {
            return 0;
        }

        @Override
        public Set<String> workspaceBundles() {
            return Collections.emptySet();
        }
    };

    /**
     * Returns, whether the catalog knows the bundles.
     *
     * @return <code>false</code>, if PDE is not installed
     */
    boolean isAvailable();

    /**
     * Returns, whether the workspace or the target platform has a bundle.
     *
     * @param anId - its symbolic name
     * @return <code>true</code>, if one of them has it
     */
    boolean exists(String anId);

    /**
     * Returns the bundles, that a bundle requires: Require-Bundle without
     * 'resolution:=optional' and the host of a fragment.
     *
     * @param anId - its symbolic name
     * @return the symbolic names, empty for an unknown bundle
     */
    List<String> required(String anId);

    /**
     * Returns the Java, that a bundle requires.
     *
     * @param anId - its symbolic name
     * @return the major version, e.g. 11, or 0
     */
    int requiredJava(String anId);

    /**
     * Returns the plug-ins of the workspace, that a configuration with
     * 'automaticAdd' selects.
     *
     * @return their symbolic names
     */
    Set<String> workspaceBundles();
}
