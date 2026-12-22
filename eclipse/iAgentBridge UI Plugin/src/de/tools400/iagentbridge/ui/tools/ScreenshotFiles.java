/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Date;

import de.tools400.iagentbridge.ui.model.TimestampedFiles;

/**
 * Saves screenshots as 'ui-&lt;time stamp&gt;.png' in a folder and keeps only
 * the newest ones there.
 */
public final class ScreenshotFiles {

    /** Number of screenshots, that the folder keeps */
    public static final int KEEP = 50;

    private static final TimestampedFiles FILES = new TimestampedFiles("ui-", ".png"); //$NON-NLS-1$ //$NON-NLS-2$

    private ScreenshotFiles() {
    }

    /**
     * Returns the folder of the screenshots: 'iagentbridge/screenshots' in the
     * folder for temporary files.
     *
     * @return folder
     */
    public static File getDirectory() {
        return TimestampedFiles.getTempFolder("screenshots"); //$NON-NLS-1$
    }

    /**
     * Saves a screenshot and deletes the oldest ones, so that the folder keeps
     * {@link #KEEP} screenshots.
     *
     * @param aDirectory - the folder
     * @param aPng - the PNG
     * @param aTime - time of the screenshot
     * @return the file
     * @throws IOException if the file cannot be written
     */
    public static File save(File aDirectory, byte[] aPng, Date aTime) throws IOException {

        Files.createDirectories(aDirectory.toPath());

        File file = FILES.next(aDirectory, aTime);
        Files.write(file.toPath(), aPng);

        FILES.keepNewest(aDirectory, KEEP);

        return file;
    }
}
