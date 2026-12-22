/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;

/**
 * Files with a time stamp in their names, of which a folder keeps only the
 * newest ones, e.g. 'ui-20261222-150105-123.png'.
 */
public final class TimestampedFiles {

    private static final String TEMP_FOLDER = "iagentbridge"; //$NON-NLS-1$

    private final String prefix;
    private final String suffix;

    /**
     * Creates the description of the files.
     *
     * @param aPrefix - start of the names, e.g. 'ui-'
     * @param aSuffix - end of the names, e.g. '.png'
     */
    public TimestampedFiles(String aPrefix, String aSuffix) {
        prefix = aPrefix;
        suffix = aSuffix;
    }

    /**
     * Returns a folder of iAgentBridge in the folder for temporary files.
     *
     * @param aName - name of the folder, e.g. 'screenshots'
     * @return folder, that need not exist
     */
    public static File getTempFolder(String aName) {
        return new File(new File(System.getProperty("java.io.tmpdir"), TEMP_FOLDER), aName); //$NON-NLS-1$
    }

    /**
     * Returns a file, that does not exist yet.
     *
     * @param aFolder - the folder
     * @param aTime - time for the name
     * @return the file
     */
    public File next(File aFolder, Date aTime) {

        String name = prefix + new SimpleDateFormat("yyyyMMdd-HHmmss-SSS").format(aTime); //$NON-NLS-1$
        File file = new File(aFolder, name + suffix);
        for (int i = 2; file.exists(); i++) {
            file = new File(aFolder, name + "-" + i + suffix); //$NON-NLS-1$
        }

        return file;
    }

    /**
     * Deletes the oldest files, so that the folder keeps the newest ones. The
     * names contain the time stamp, so they sort by time.
     *
     * @param aFolder - the folder
     * @param aCount - number of files to keep
     */
    public void keepNewest(File aFolder, int aCount) {

        File[] files = aFolder.listFiles((aDir, aName) -> aName.startsWith(prefix) && aName.endsWith(suffix));
        if (files == null || files.length <= aCount) {
            return;
        }

        Arrays.sort(files);
        for (int i = 0; i < files.length - aCount; i++) {
            files[i].delete();
        }
    }
}
