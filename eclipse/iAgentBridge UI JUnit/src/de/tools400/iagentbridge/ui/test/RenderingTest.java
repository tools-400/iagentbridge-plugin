/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;

import org.junit.Test;

import com.google.gson.JsonParser;

import de.tools400.iagentbridge.ui.model.Rendering;

/**
 * The rendering of a test instance, that a script with images keeps: SWT,
 * Windows, DPI, swt.autoScale, theme and dialog font. ui_replay writes the
 * images of a script only in the same rendering.
 */
public class RenderingTest {

    private static final String JSON = "{\"swt\":4950,\"os\":\"Windows 11 10.0\",\"dpi\":96,\"autoScale\":\"default\"," //$NON-NLS-1$
        + "\"theme\":\"org.eclipse.e4.ui.css.theme.e4_default\",\"font\":\"Segoe UI 9\"}"; //$NON-NLS-1$

    @Test
    public void testJson() {
        Rendering rendering = Rendering.of(4950, "Windows 11 10.0", 96, "default", "org.eclipse.e4.ui.css.theme.e4_default", "Segoe UI 9"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals(JSON, rendering.toJson().toString());

        Rendering read = Rendering.fromJson(new JsonParser().parse(JSON));
        assertEquals(JSON, read.toJson().toString());
        assertTrue(read.differences(rendering).isEmpty());
    }

    @Test
    public void testDifferences() {
        Rendering script = Rendering.fromJson(new JsonParser().parse(JSON));
        Rendering instance = Rendering.of(4630, "Windows 11 10.0", 120, "default", "org.eclipse.e4.ui.css.theme.e4_default", "Segoe UI 10"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertEquals(Arrays.asList("swt 4630 instead of 4950", "dpi 120 instead of 96", "font \"Segoe UI 10\" instead of \"Segoe UI 9\""), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            instance.differences(script));
    }

    /**
     * A value, that only one side has: e.g. a script of an older version
     * without a value, that a newer version reads.
     */
    @Test
    public void testDifferences_missingValue() {
        Rendering script = Rendering.fromJson(new JsonParser().parse("{\"swt\":4950,\"os\":\"Windows 11 10.0\",\"dpi\":96}")); //$NON-NLS-1$
        Rendering instance = Rendering.fromJson(new JsonParser().parse("{\"swt\":4950,\"dpi\":96,\"font\":\"Segoe UI 9\"}")); //$NON-NLS-1$

        assertEquals(Arrays.asList("os none instead of \"Windows 11 10.0\"", "font \"Segoe UI 9\" instead of none"), instance.differences(script)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testInvalid() {
        String[] invalid = { "[]", "\"x\"", "{\"swt\":[1]}", "{\"font\":{\"name\":\"x\"}}" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        for (String json : invalid) {
            try {
                Rendering.fromJson(new JsonParser().parse(json));
                fail("accepted: " + json); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals(json, "Field 'rendering' must be an object of single values, e.g. {\"swt\":4950,\"dpi\":96}.", e.getMessage()); //$NON-NLS-1$
            }
        }
    }
}
