/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The files, that Build Site writes into the folder of an update site.
 * <p>
 * Its status does not tell, whether it wrote them: with the jars or only the
 * index of an earlier build in the folder it ends without an error and writes
 * no new ones (executed in RDi 9.6, 9.8 and 9.9).
 */
public final class SiteFolder {

    private static final String[] INDEX_FILES = { "artifacts.jar", "content.jar" }; //$NON-NLS-1$ //$NON-NLS-2$

    private final File folder;

    /**
     * Creates the description of a folder.
     *
     * @param aFolder - folder with the site.xml
     */
    public SiteFolder(File aFolder) {
        folder = aFolder;
    }

    /**
     * Returns the files of an earlier build.
     *
     * @return paths relative to the folder
     */
    public List<String> getBuiltFiles() {

        List<String> files = new ArrayList<>();
        for (String name : new String[] { SiteUnit.FEATURES, SiteUnit.PLUGINS }) {
            for (File jar : jars(name)) {
                files.add(name + "/" + jar.getName()); //$NON-NLS-1$
            }
        }
        for (String name : INDEX_FILES) {
            if (new File(folder, name).isFile()) {
                files.add(name);
            }
        }

        return files;
    }

    /**
     * Returns the features and plug-ins, that a build did not write.
     *
     * @param aUnits - features and plug-ins of the update site
     * @param aStart - start of the build in milliseconds since 1970
     * @return units without a jar or with an older one
     */
    public List<SiteUnit> getMissing(Collection<SiteUnit> aUnits, long aStart) {

        List<SiteUnit> missing = new ArrayList<>();
        for (SiteUnit unit : aUnits) {
            boolean found = false;
            for (File jar : jars(unit.getFolder())) {
                found |= unit.isJar(jar.getName()) && isWrittenSince(jar, aStart);
            }
            if (!found) {
                missing.add(unit);
            }
        }

        return missing;
    }

    /**
     * Returns the classes with a compile error: Build Site packs them all the
     * same, and they fail, when they run.
     *
     * @param aTexts - texts, that the compiler puts into such a class
     * @return jars and classes, e.g. 'plugins/a_1.0.0.jar: a/B.class'
     * @throws IOException if a jar cannot be read
     */
    public List<String> getClassesWithErrors(List<String> aTexts) throws IOException {

        List<String> classes = new ArrayList<>();
        for (File jar : jars(SiteUnit.PLUGINS)) {
            try (ZipFile zip = new ZipFile(jar)) {
                for (ZipEntry entry : Collections.list(zip.entries())) {
                    if (entry.getName().endsWith(".class") && containsAny(read(zip, entry), aTexts)) { //$NON-NLS-1$
                        classes.add(SiteUnit.PLUGINS + "/" + jar.getName() + ": " + entry.getName()); //$NON-NLS-1$ //$NON-NLS-2$
                    }
                }
            }
        }

        return classes;
    }

    /**
     * Returns the archive with the messages of the compiler.
     *
     * @param aStart - start of the build in milliseconds since 1970
     * @return file, or <code>null</code>, if this build did not write it: Build
     *         Site does not write it every time
     */
    public File getLogs(long aStart) {
        File logs = new File(folder, "logs.zip"); //$NON-NLS-1$
        return logs.isFile() && isWrittenSince(logs, aStart) ? logs : null;
    }

    private static boolean containsAny(byte[] aClass, List<String> aTexts) {
        // One character per byte, so that the texts can be found like in a
        // string. A class file has its texts in UTF-8.
        String contents = new String(aClass, StandardCharsets.ISO_8859_1);
        for (String text : aTexts) {
            if (contents.contains(new String(text.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1))) {
                return true;
            }
        }
        return false;
    }

    private static byte[] read(ZipFile aZip, ZipEntry anEntry) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = aZip.getInputStream(anEntry)) {
            byte[] buffer = new byte[8192];
            for (int count = in.read(buffer); count > 0; count = in.read(buffer)) {
                bytes.write(buffer, 0, count);
            }
        }
        return bytes.toByteArray();
    }

    private static boolean isWrittenSince(File aFile, long aStart) {
        // File systems and Ant round the time to seconds.
        return aFile.lastModified() >= aStart / 1000 * 1000;
    }

    private File[] jars(String aName) {
        File[] files = new File(folder, aName).listFiles((aDir, aFileName) -> aFileName.endsWith(".jar")); //$NON-NLS-1$
        if (files == null) {
            return new File[0];
        }
        Arrays.sort(files);
        return files;
    }
}
