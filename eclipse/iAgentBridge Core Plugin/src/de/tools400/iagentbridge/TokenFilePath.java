/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge;

/**
 * Path of the token file, as the preference page shows it: relative to the home
 * directory in the notation of the platform, so that it does not show the name
 * of the user, e.g. in the images of the help:
 * <ul>
 * <li>Windows: '%USERPROFILE%\.iagentbridge\token'</li>
 * <li>Linux and macOS: '~/.iagentbridge/token'</li>
 * </ul>
 * It is relative only, if the home directory of Java ('user.home') is the one
 * of the shell (the environment variable USERPROFILE on Windows, HOME on Linux
 * and macOS), so that the shell finds the file, that RDi reads. Otherwise it is
 * the full path, e.g. if '-Duser.home' changes the home directory.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
public final class TokenFilePath {

    private static final String WINDOWS_HOME = "%USERPROFILE%\\"; //$NON-NLS-1$
    private static final String UNIX_HOME = "~/"; //$NON-NLS-1$

    private final String path;
    private final String pathInHome;
    private final boolean windows;

    /**
     * Creates the path of the token file.
     *
     * @param aPath - full path of the token file
     * @param aPathInHome - path relative to the home directory of the shell,
     *        with the separator of the platform, or <code>null</code>, if the
     *        file is not in it
     * @param aWindows - <code>true</code> on Windows
     */
    TokenFilePath(String aPath, String aPathInHome, boolean aWindows) {
        path = aPath;
        pathInHome = aPathInHome;
        windows = aWindows;
    }

    /**
     * Returns the full path of the token file.
     *
     * @return full path
     */
    public String getPath() {
        return path;
    }

    /**
     * Returns whether the token file is in the home directory of the shell.
     *
     * @return <code>true</code>, if the path is relative to the home directory
     */
    public boolean isInHome() {
        return pathInHome != null;
    }

    /**
     * Returns the path relative to the home directory of the shell, e.g.
     * '.iagentbridge\token' on Windows.
     *
     * @return relative path or <code>null</code>, if the token file is not in
     *         the home directory of the shell
     */
    public String getPathInHome() {
        return pathInHome;
    }

    /**
     * Returns whether the platform is Windows.
     *
     * @return <code>true</code> on Windows
     */
    public boolean isWindows() {
        return windows;
    }

    /**
     * Returns the path, as the preference page shows it, e.g.
     * '%USERPROFILE%\.iagentbridge\token' on Windows and
     * '~/.iagentbridge/token' on Linux and macOS.
     *
     * @return path for the user
     */
    public String getDisplayText() {

        if (!isInHome()) {
            return path;
        }

        return (windows ? WINDOWS_HOME : UNIX_HOME) + pathInHome;
    }
}
