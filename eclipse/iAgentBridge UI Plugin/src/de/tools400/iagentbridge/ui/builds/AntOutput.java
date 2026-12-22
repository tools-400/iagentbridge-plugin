/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The output of an Ant build, which Ant writes into a file (option '-logfile'),
 * and its short form for the agent.
 * <p>
 * The streams of the process do not do: a task 'echo' without a level is in
 * none of those, that {@link org.eclipse.debug.core.model.IStreamsProxy}
 * offers.
 */
public final class AntOutput {

    /** Number of characters, up to which the agent gets the whole output */
    public static final int MAX_CHARACTERS = 20000;

    /** Number of lines with a warning from the part, that is left out */
    static final int MAX_WARNINGS = 50;

    private static final Pattern WARNING = Pattern.compile("warning|problem", Pattern.CASE_INSENSITIVE); //$NON-NLS-1$

    private AntOutput() {
    }

    /**
     * Reads the output of a build.
     *
     * @param aFile - file, that Ant wrote
     * @return output, with line feeds only, or an empty string, if Ant did not
     *         start and wrote no file
     * @throws IOException if the file cannot be read
     */
    public static String read(File aFile) throws IOException {

        if (!aFile.isFile()) {
            return ""; //$NON-NLS-1$
        }

        // Ant writes the file in the default character set.
        return withoutUnknownArgument(new String(Files.readAllBytes(aFile.toPath()), Charset.defaultCharset()).replace("\r\n", "\n").trim()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Removes the first line, if it is the message of RDi 9.6 about the option
     * of run_ant, that only later versions know. It would look like an error of
     * the launch configuration.
     */
    static String withoutUnknownArgument(String anOutput) {
        int end = anOutput.indexOf('\n');
        return end >= 0 && anOutput.substring(0, end).trim().endsWith(AntRun.NO_INPUT) ? anOutput.substring(end + 1) : anOutput;
    }

    /**
     * Shortens an output: a long one becomes its end and, from the part before,
     * the lines with a warning, because a script may report a problem and still
     * end successfully.
     *
     * @param anOutput - the output
     * @return the whole output or its short form
     */
    public static String shorten(String anOutput) {
        return shorten(anOutput, MAX_CHARACTERS);
    }

    static String shorten(String anOutput, int aMaxCharacters) {

        if (anOutput.length() <= aMaxCharacters) {
            return anOutput;
        }

        // The end starts with a whole line, unless it is a part of one line.
        int start = anOutput.length() - aMaxCharacters;
        int lineFeed = anOutput.indexOf('\n', start - 1);
        if (lineFeed >= 0 && lineFeed < anOutput.length() - 1) {
            start = lineFeed + 1;
        }

        String[] omitted = anOutput.substring(0, start).split("\n"); //$NON-NLS-1$
        List<String> warnings = new ArrayList<>();
        for (String line : omitted) {
            if (WARNING.matcher(line).find()) {
                warnings.add(line);
            }
        }

        StringBuilder text = new StringBuilder("[" + omitted.length + " lines left out, "); //$NON-NLS-1$ //$NON-NLS-2$
        if (warnings.isEmpty()) {
            text.append("none of them with 'warning' or 'problem']\n"); //$NON-NLS-1$
        } else {
            int shown = Math.min(warnings.size(), MAX_WARNINGS);
            text.append(warnings.size()).append(" of them with 'warning' or 'problem'"); //$NON-NLS-1$
            text.append(shown < warnings.size() ? ", the first " + shown + ":]\n" : ":]\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            for (String line : warnings.subList(0, shown)) {
                text.append(line).append('\n');
            }
            text.append("[end of the output:]\n"); //$NON-NLS-1$
        }

        return text.append(anOutput.substring(start)).toString();
    }
}
