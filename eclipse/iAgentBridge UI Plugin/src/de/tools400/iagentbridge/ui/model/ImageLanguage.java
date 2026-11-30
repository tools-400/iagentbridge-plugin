/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The language of an image for the documentation by its path, as the Eclipse
 * help finds the files of a language: in a folder 'nl' and the folder of the
 * language after it, e.g. 'nl/de/html/assets/p.png'. An image belongs to one
 * language: a test instance writes an image under 'nl/de' only, if it runs in
 * German. Other paths are free.
 */
public final class ImageLanguage {

    private static final String FOLDER_NL = "nl"; //$NON-NLS-1$

    /**
     * A folder of a language: 'de', 'de_DE', 'pt_BR', 'es_419'; two letters, so
     * that e.g. 'img' is none (review H2.5 of phase 6)
     */
    private static final Pattern LANGUAGE = Pattern.compile("[A-Za-z]{2}(_[A-Za-z0-9]{2,3})?"); //$NON-NLS-1$

    private ImageLanguage() {
    }

    /**
     * Returns the language of an image by its path.
     *
     * @param aPath - path of the image, with '/' or '\'
     * @return the language of the folder after the last folder 'nl', e.g. 'de'
     *         for 'nl/de_DE', or <code>null</code>, if the path has none
     */
    public static String of(String aPath) {
        String folder = languageFolder(aPath);
        return folder == null ? null : languageOf(folder);
    }

    /**
     * Checks, that an image belongs to the language of the test instance.
     *
     * @param aPath - path of the image
     * @param anInstanceLanguage - language of the test instance, e.g. 'de_DE'
     * @return <code>null</code>, if the path names no language or the one of
     *         the test instance, else the text of the error
     */
    public static String check(String aPath, String anInstanceLanguage) {

        String folder = languageFolder(aPath);
        if (folder == null) {
            return null;
        }
        String language = languageOf(folder);
        String instance = languageOf(anInstanceLanguage);
        if (language.equals(instance)) {
            return null;
        }

        return "The image " + aPath + " belongs to the language '" + language + "' (folder nl/" + folder + "), the test instance runs in '" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + instance + "'. Write it in a test instance with -nl " + language + "."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the folder after the last folder 'nl' of a path, that is followed
     * by a folder in the form of a language, e.g. 'de', 'de_DE' or 'pt_BR', and
     * at least the file.
     */
    private static String languageFolder(String aPath) {

        if (aPath == null) {
            return null;
        }
        String[] segments = aPath.split("[/\\\\]"); //$NON-NLS-1$
        // The last segment is the file: the folder of the language must be
        // followed by at least the file.
        for (int i = segments.length - 3; i >= 0; i--) {
            if (FOLDER_NL.equalsIgnoreCase(segments[i]) && LANGUAGE.matcher(segments[i + 1]).matches()) {
                return segments[i + 1];
            }
        }

        return null;
    }

    /**
     * Returns the language of a locale in lower case, e.g. 'de' of 'de_DE'.
     */
    private static String languageOf(String aLocale) {
        if (aLocale == null) {
            return ""; //$NON-NLS-1$
        }
        int separator = aLocale.indexOf('_');
        return (separator < 0 ? aLocale : aLocale.substring(0, separator)).toLowerCase(Locale.ROOT);
    }
}
