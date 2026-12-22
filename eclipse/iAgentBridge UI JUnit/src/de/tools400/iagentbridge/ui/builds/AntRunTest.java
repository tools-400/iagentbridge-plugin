/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Checks the arguments and the output of an Ant build without RDi.
 */
public class AntRunTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testArguments() {

        File file = new File("a b.log"); //$NON-NLS-1$

        assertEquals("-noinput -logfile \"a b.log\"", AntRun.arguments("", file)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-Dx=1 -noinput -logfile \"a b.log\"", AntRun.arguments("-Dx=1", file)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testNotFound() {
        assertEquals("There is no Ant launch configuration 'x'. RDi has no Ant launch configurations.", //$NON-NLS-1$
            AntConfigurations.notFound("x", Collections.emptySet())); //$NON-NLS-1$
        assertEquals("There is no Ant launch configuration 'x'. Ant launch configurations of RDi: A Build, B Build.", //$NON-NLS-1$
            AntConfigurations.notFound("x", new TreeSet<>(Arrays.asList("B Build", "A Build")))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testCheckOfAConfiguration() {

        assertNull(check("location", "${workspace_loc:/x/build.xml}", Collections.emptyMap())); //$NON-NLS-1$ //$NON-NLS-2$

        assertRejected("' runs in a separate JRE", "org.eclipse.jdt.launching.MAIN_TYPE", "x.Main"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertRejected("\"x\" asks for a value at the start (${string_prompt:Value}), ", "arguments", "-Dx=${string_prompt:Value}"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertRejected("(${password_prompt})", "properties", Collections.singletonMap("x", "${password_prompt}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    @Test
    public void testPromptInTheValueOfAVariable() {

        Map<String, String> variables = new HashMap<>();
        variables.put("outer", "a ${inner}"); //$NON-NLS-1$ //$NON-NLS-2$
        variables.put("inner", "${string_prompt:Value}"); //$NON-NLS-1$ //$NON-NLS-2$
        variables.put("cycle", "${cycle}"); //$NON-NLS-1$ //$NON-NLS-2$
        variables.put("empty", null); //$NON-NLS-1$

        String rejected = check("arguments", "-Dx=${outer}", variables); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(rejected, rejected != null && rejected.contains("(${string_prompt:Value})")); //$NON-NLS-1$

        // The configuration does not use the variable, that asks.
        assertNull(check("arguments", "-Dx=${cycle} -Dy=${empty} -Dz=inner", variables)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static void assertRejected(String aText, String anAttribute, Object aValue) {
        String rejected = check(anAttribute, aValue, Collections.emptyMap());
        assertTrue(rejected, rejected != null && rejected.contains(aText));
    }

    private static String check(String anAttribute, Object aValue, Map<String, String> aVariables) {
        return AntConfigurations.check("x", Collections.singletonMap(anAttribute, aValue), aVariables); //$NON-NLS-1$
    }

    @Test
    public void testReadOutput() throws Exception {

        File file = folder.newFile();
        assertEquals("", AntOutput.read(new File(file.getPath() + ".missing"))); //$NON-NLS-1$ //$NON-NLS-2$

        Files.write(file.toPath(), "Unknown argument: -noinput\r\nBuildfile: x\r\n\r\nok:\r\n  \u00e4\r\n".getBytes(Charset.defaultCharset())); //$NON-NLS-1$
        assertEquals("Buildfile: x\n\nok:\n  \u00e4", AntOutput.read(file)); //$NON-NLS-1$
    }

    @Test
    public void testOnlyTheFirstLineAboutTheOptionIsRemoved() {
        assertEquals("Buildfile: x\n-noinput\nend", AntOutput.withoutUnknownArgument("Buildfile: x\n-noinput\nend")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Buildfile: x", AntOutput.withoutUnknownArgument("Buildfile: x")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testShortOutputStaysWhole() {
        assertEquals("a\nb", AntOutput.shorten("a\nb", 3)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testLongOutputKeepsItsWarnings() {

        String output = "[copy] Warning: x does not exist.\nline 1\n** Problem? Project not found\nline 2\nline 3"; //$NON-NLS-1$

        assertEquals("[3 lines left out, 2 of them with 'warning' or 'problem':]\n[copy] Warning: x does not exist.\n" //$NON-NLS-1$
            + "** Problem? Project not found\n[end of the output:]\nline 2\nline 3", AntOutput.shorten(output, 15)); //$NON-NLS-1$
    }

    @Test
    public void testLongOutputEndsWithWholeLines() {
        // The end starts exactly with a line, then in the middle of one.
        assertEquals("[2 lines left out, none of them with 'warning' or 'problem']\nccc", AntOutput.shorten("aaa\nbbb\nccc", 3)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("[2 lines left out, none of them with 'warning' or 'problem']\nccc", AntOutput.shorten("aaa\nbbb\nccc", 5)); //$NON-NLS-1$ //$NON-NLS-2$
        // A single long line is cut.
        assertEquals("[1 lines left out, none of them with 'warning' or 'problem']\ncde", AntOutput.shorten("abcde", 3)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testNumberOfWarningsIsLimited() {

        StringBuilder output = new StringBuilder();
        for (int i = 1; i <= AntOutput.MAX_WARNINGS + 1; i++) {
            output.append("warning ").append(i).append('\n'); //$NON-NLS-1$
        }

        String text = AntOutput.shorten(output + "end", 3); //$NON-NLS-1$

        assertTrue(text, text.startsWith("[51 lines left out, 51 of them with 'warning' or 'problem', the first 50:]\nwarning 1\n")); //$NON-NLS-1$
        assertTrue(text, text.contains("\nwarning 50\n[end of the output:]\nend")); //$NON-NLS-1$
        assertFalse(text, text.contains("warning 51")); //$NON-NLS-1$
    }
}
