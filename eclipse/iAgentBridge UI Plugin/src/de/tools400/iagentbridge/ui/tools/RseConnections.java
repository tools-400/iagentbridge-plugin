/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.rse.core.RSECorePlugin;
import org.eclipse.rse.core.model.IHost;

/**
 * The connections of the Remote Systems, for the isolation of ui_replay. The UI
 * plug-in requires the bundle org.eclipse.rse.core optionally: in an Eclipse
 * without it there are no connections to compare.
 */
final class RseConnections {

    private RseConnections() {
    }

    /**
     * Returns the names of the connections.
     *
     * @return the names, or <code>null</code>, if there is no Remote Systems or
     *         its registry is not active yet
     */
    static List<String> names() {
        try {
            return Registry.names();
        } catch (NoClassDefFoundError e) {
            // The optional bundle org.eclipse.rse.core is missing.
            return null;
        }
    }

    /**
     * Uses the classes of RSE, so that a missing bundle fails only here.
     */
    private static final class Registry {

        static List<String> names() {

            if (!RSECorePlugin.isTheSystemRegistryActive()) {
                return null;
            }
            List<String> names = new ArrayList<>();
            for (IHost host : RSECorePlugin.getTheSystemRegistry().getHosts()) {
                names.add(host.getAliasName());
            }

            return names;
        }
    }
}
