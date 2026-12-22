/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import org.osgi.framework.Version;

/**
 * A feature or a plug-in of an update site.
 */
public final class SiteUnit {

    /** Folder of the features of an update site */
    static final String FEATURES = "features"; //$NON-NLS-1$

    /** Folder of the plug-ins of an update site */
    static final String PLUGINS = "plugins"; //$NON-NLS-1$

    /** Last part of a version, that the build replaces, e.g. by the date */
    private static final String QUALIFIER = "qualifier"; //$NON-NLS-1$

    private final String folder;
    private final String id;
    private final Version version;

    SiteUnit(String aFolder, String anId, Version aVersion) {
        folder = aFolder;
        id = anId;
        version = aVersion;
    }

    String getFolder() {
        return folder;
    }

    String getId() {
        return id;
    }

    Version getVersion() {
        return version;
    }

    /**
     * Returns whether a reference to a unit of this ID means this version.
     *
     * @param aReference - version of the reference; 0.0.0 means the version,
     *        that is there
     * @return <code>true</code>, if it does
     */
    boolean hasVersion(Version aReference) {
        return Version.emptyVersion.equals(aReference) || version.equals(aReference);
    }

    /**
     * Returns whether a file is the jar of this unit.
     *
     * @param aFileName - name of a file in the folder of the unit
     * @return <code>true</code>, if it is
     */
    boolean isJar(String aFileName) {
        if (QUALIFIER.equals(version.getQualifier())) {
            String start = id + "_" + version.toString().substring(0, version.toString().length() - QUALIFIER.length()); //$NON-NLS-1$
            return aFileName.startsWith(start) && aFileName.endsWith(".jar"); //$NON-NLS-1$
        }
        return aFileName.equals(id + "_" + version + ".jar"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Override
    public String toString() {
        return folder + "/" + id + "_" + version; //$NON-NLS-1$ //$NON-NLS-2$
    }
}
