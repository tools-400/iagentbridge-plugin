/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

/**
 * A script of the UI tools, that ui_journal writes and ui_replay plays: JSON
 * with the fields 'format', 'description', 'language', the optional fields
 * 'requires' and 'rendering' (of a script with images) and the steps. A step is
 * named like its tool and has its arguments, with 'scope' and 'locator' instead
 * of 'ref'. The script is written with one step per line.
 */
public final class UiScript {

    /** Format of the scripts, that this version writes and reads */
    public static final String FORMAT = "iagentbridge-ui-script/1"; //$NON-NLS-1$

    /** Field of a step with the name of its tool */
    public static final String FIELD_TOOL = "tool"; //$NON-NLS-1$

    /**
     * The tool of an image for the documentation and its argument with the file
     */
    private static final String TOOL_SCREENSHOT = "ui_screenshot"; //$NON-NLS-1$
    private static final String ARGUMENT_FILE = "file"; //$NON-NLS-1$

    private static final String FIELD_FORMAT = "format"; //$NON-NLS-1$
    private static final String FIELD_DESCRIPTION = "description"; //$NON-NLS-1$
    private static final String FIELD_LANGUAGE = "language"; //$NON-NLS-1$
    private static final String FIELD_REQUIRES = "requires"; //$NON-NLS-1$
    private static final String FIELD_STEPS = "steps"; //$NON-NLS-1$

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final String description;
    private final String language;
    private final List<String> requires;
    private final Rendering rendering;
    private final List<JsonObject> steps;

    /**
     * Creates a script.
     *
     * @param aDescription - what the script does, or <code>null</code>
     * @param aLanguage - language of the test instance, e.g. 'de', or
     *        <code>null</code>
     * @param aRequires - what the script needs besides the test instance, e.g.
     *        'host', or <code>null</code>
     * @param aSteps - the steps
     */
    public UiScript(String aDescription, String aLanguage, List<String> aRequires, List<JsonObject> aSteps) {
        this(aDescription, aLanguage, aRequires, null, aSteps);
    }

    private UiScript(String aDescription, String aLanguage, List<String> aRequires, Rendering aRendering, List<JsonObject> aSteps) {
        description = aDescription;
        language = aLanguage;
        requires = aRequires == null ? Collections.<String> emptyList() : Collections.unmodifiableList(new ArrayList<String>(aRequires));
        rendering = aRendering;
        steps = Collections.unmodifiableList(new ArrayList<JsonObject>(aSteps));
    }

    /**
     * Returns this script with the rendering of the test instance, in which its
     * images were recorded.
     *
     * @param aRendering - the rendering or <code>null</code>
     * @return the script
     */
    public UiScript withRendering(Rendering aRendering) {
        return new UiScript(description, language, requires, aRendering, steps);
    }

    /**
     * Reads a script.
     *
     * @param aJson - the text of the script
     * @return script
     * @throws IllegalArgumentException if the text is no script of this format
     */
    public static UiScript parse(String aJson) {

        JsonElement root;
        try {
            root = new JsonParser().parse(aJson);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("The script is no valid JSON: " + e.getMessage()); //$NON-NLS-1$
        }
        if (root == null || !root.isJsonObject()) {
            throw new IllegalArgumentException("The script is no JSON object."); //$NON-NLS-1$
        }
        JsonObject script = root.getAsJsonObject();

        String format = string(script, FIELD_FORMAT);
        if (format == null) {
            throw new IllegalArgumentException("The script has no field '" + FIELD_FORMAT + "'."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (!FORMAT.equals(format)) {
            throw new IllegalArgumentException("Unknown format '" + format + "' of the script. This version reads '" + FORMAT + "'."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        JsonElement stepsElement = script.get(FIELD_STEPS);
        if (stepsElement == null || !stepsElement.isJsonArray()) {
            throw new IllegalArgumentException("The script has no field '" + FIELD_STEPS + "'."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        List<JsonObject> steps = new ArrayList<JsonObject>();
        JsonArray array = stepsElement.getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            JsonElement step = array.get(i);
            if (!step.isJsonObject()) {
                throw new IllegalArgumentException("Step " + (i + 1) + " of the script is no JSON object."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            if (string(step.getAsJsonObject(), FIELD_TOOL) == null) {
                throw new IllegalArgumentException("Step " + (i + 1) + " of the script has no field '" + FIELD_TOOL + "'."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
            steps.add(step.getAsJsonObject());
        }

        JsonElement renderingElement = script.get(Rendering.FIELD);
        Rendering rendering = renderingElement == null || renderingElement.isJsonNull() ? null : Rendering.fromJson(renderingElement);

        return new UiScript(string(script, FIELD_DESCRIPTION), string(script, FIELD_LANGUAGE), requires(script.get(FIELD_REQUIRES)), rendering,
            steps);
    }

    /**
     * Reads the field 'requires': a string, which is one requirement, or an
     * array of strings.
     */
    private static List<String> requires(JsonElement aRequires) {

        List<String> requires = new ArrayList<String>();
        if (aRequires == null || aRequires.isJsonNull()) {
            return requires;
        }

        if (isString(aRequires)) {
            requires.add(aRequires.getAsString());
        } else if (aRequires.isJsonArray()) {
            for (JsonElement require : aRequires.getAsJsonArray()) {
                if (!isString(require)) {
                    throw requiresInvalid();
                }
                requires.add(require.getAsString());
            }
        } else {
            throw requiresInvalid();
        }

        return requires;
    }

    private static boolean isString(JsonElement anElement) {
        return anElement.isJsonPrimitive() && anElement.getAsJsonPrimitive().isString();
    }

    private static IllegalArgumentException requiresInvalid() {
        return new IllegalArgumentException("Field '" + FIELD_REQUIRES + "' must be a string or an array of strings."); //$NON-NLS-1$ //$NON-NLS-2$
    }

    public String getDescription() {
        return description;
    }

    public String getLanguage() {
        return language;
    }

    public List<String> getRequires() {
        return requires;
    }

    /**
     * Returns the rendering of the test instance, in which the images of the
     * script were recorded.
     *
     * @return rendering or <code>null</code>
     */
    public Rendering getRendering() {
        return rendering;
    }

    public List<JsonObject> getSteps() {
        return steps;
    }

    /**
     * Returns whether the script writes images for the documentation.
     *
     * @return <code>true</code>, if a step is one of ui_screenshot with 'file'
     */
    public boolean hasImages() {
        return hasImages(steps);
    }

    /**
     * Returns whether steps write images for the documentation: the one
     * definition of an image of a script, a step of ui_screenshot with 'file'.
     *
     * @param aSteps - the steps
     * @return <code>true</code>, if a step writes an image
     */
    private static boolean hasImages(List<JsonObject> aSteps) {
        for (JsonObject step : aSteps) {
            JsonElement tool = step.get(FIELD_TOOL);
            if (tool != null && tool.isJsonPrimitive() && TOOL_SCREENSHOT.equals(tool.getAsString()) && step.has(ARGUMENT_FILE)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the text of the script: one field per line, one step per line.
     *
     * @return JSON, ending with a line feed
     */
    public String toJson() {

        StringBuilder json = new StringBuilder("{\n"); //$NON-NLS-1$
        field(json, FIELD_FORMAT, new JsonPrimitive(FORMAT));
        if (description != null) {
            field(json, FIELD_DESCRIPTION, new JsonPrimitive(description));
        }
        if (language != null) {
            field(json, FIELD_LANGUAGE, new JsonPrimitive(language));
        }
        if (!requires.isEmpty()) {
            JsonArray array = new JsonArray();
            for (String require : requires) {
                array.add(new JsonPrimitive(require));
            }
            field(json, FIELD_REQUIRES, array);
        }
        if (rendering != null) {
            field(json, Rendering.FIELD, rendering.toJson());
        }

        json.append("  \"").append(FIELD_STEPS).append("\": [\n"); //$NON-NLS-1$ //$NON-NLS-2$
        for (int i = 0; i < steps.size(); i++) {
            json.append("    ").append(GSON.toJson(steps.get(i))).append(i < steps.size() - 1 ? ",\n" : "\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        return json.append("  ]\n}\n").toString(); //$NON-NLS-1$
    }

    private static void field(StringBuilder aJson, String aName, JsonElement aValue) {
        aJson.append("  \"").append(aName).append("\": ").append(GSON.toJson(aValue)).append(",\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static String string(JsonObject anObject, String aName) {
        JsonElement value = anObject.get(aName);
        return value == null || !value.isJsonPrimitive() ? null : value.getAsString();
    }
}
