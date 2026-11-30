/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * How a test instance renders its user interface: the version of SWT, Windows,
 * the DPI of the screen, the system property swt.autoScale, the theme and the
 * dialog font. A script with images keeps the rendering, in which it was
 * recorded (field 'rendering'), and ui_replay writes its images only in the
 * same rendering, so that an image looks the same at every run.
 */
public final class Rendering {

    /** Field of a script with the rendering */
    public static final String FIELD = "rendering"; //$NON-NLS-1$

    private static final String SWT = "swt"; //$NON-NLS-1$
    private static final String OS = "os"; //$NON-NLS-1$
    private static final String DPI = "dpi"; //$NON-NLS-1$
    private static final String AUTO_SCALE = "autoScale"; //$NON-NLS-1$
    private static final String THEME = "theme"; //$NON-NLS-1$
    private static final String FONT = "font"; //$NON-NLS-1$
    private static final String NONE = "none"; //$NON-NLS-1$

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    /** The values in the order of the script */
    private final Map<String, JsonPrimitive> values;

    private Rendering(Map<String, JsonPrimitive> aValues) {
        values = aValues;
    }

    /**
     * Creates the rendering of a test instance.
     *
     * @param anSwtVersion - SWT.getVersion()
     * @param anOs - name and version of the operating system
     * @param aDpi - horizontal DPI of the display
     * @param anAutoScale - value of swt.autoScale or 'default'
     * @param aTheme - id of the theme
     * @param aFont - the dialog font, e.g. 'Segoe UI 9'
     * @return rendering
     */
    public static Rendering of(int anSwtVersion, String anOs, int aDpi, String anAutoScale, String aTheme, String aFont) {
        Map<String, JsonPrimitive> values = new LinkedHashMap<String, JsonPrimitive>();
        values.put(SWT, new JsonPrimitive(Integer.valueOf(anSwtVersion)));
        values.put(OS, new JsonPrimitive(anOs));
        values.put(DPI, new JsonPrimitive(Integer.valueOf(aDpi)));
        values.put(AUTO_SCALE, new JsonPrimitive(anAutoScale));
        values.put(THEME, new JsonPrimitive(aTheme));
        values.put(FONT, new JsonPrimitive(aFont));
        return new Rendering(values);
    }

    /**
     * Reads the rendering of a script.
     *
     * @param aJson - the field 'rendering'
     * @return rendering
     * @throws IllegalArgumentException if it is no object of single values
     */
    public static Rendering fromJson(JsonElement aJson) {

        if (aJson == null || !aJson.isJsonObject()) {
            throw invalid();
        }
        Map<String, JsonPrimitive> values = new LinkedHashMap<String, JsonPrimitive>();
        for (Map.Entry<String, JsonElement> value : aJson.getAsJsonObject().entrySet()) {
            if (!value.getValue().isJsonPrimitive()) {
                throw invalid();
            }
            values.put(value.getKey(), value.getValue().getAsJsonPrimitive());
        }

        return new Rendering(values);
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Field '" + FIELD + "' must be an object of single values, e.g. {\"swt\":4950,\"dpi\":96}."); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the rendering as the field of a script.
     *
     * @return JSON object
     */
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        for (Map.Entry<String, JsonPrimitive> value : values.entrySet()) {
            json.add(value.getKey(), value.getValue());
        }
        return json;
    }

    /**
     * Returns, how this rendering differs from an expected one, e.g. 'dpi 120
     * instead of 96': first the values of the expected one, then those, that
     * only this one has.
     *
     * @param anExpected - the rendering of a script
     * @return one text per value, that differs; empty, if the same
     */
    public List<String> differences(Rendering anExpected) {

        Set<String> names = new LinkedHashSet<String>(anExpected.values.keySet());
        names.addAll(values.keySet());
        List<String> differences = new ArrayList<String>();
        for (String name : names) {
            JsonPrimitive actual = values.get(name);
            JsonPrimitive expected = anExpected.values.get(name);
            if (actual == null ? expected != null : !actual.equals(expected)) {
                differences.add(name + " " + text(actual) + " instead of " + text(expected)); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }

        return differences;
    }

    private static String text(JsonPrimitive aValue) {
        return aValue == null ? NONE : GSON.toJson(aValue);
    }

    /**
     * Returns the rendering as JSON in one line.
     */
    @Override
    public String toString() {
        return GSON.toJson(toJson());
    }
}
