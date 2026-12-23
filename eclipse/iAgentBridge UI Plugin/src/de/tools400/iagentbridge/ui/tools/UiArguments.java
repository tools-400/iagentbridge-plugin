/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import de.tools400.iagentbridge.ui.forwarding.ForwardingClient;
import de.tools400.iagentbridge.ui.model.MarkStyle;
import de.tools400.iagentbridge.ui.model.ReplayStep;

/**
 * Reads the arguments of the UI tools, which ToolArguments of the core plug-in
 * does not cover: optional strings, booleans and the reference of a widget.
 */
public final class UiArguments {

    /** Argument of the actions: reference of the widget */
    public static final String ARGUMENT_REF = "ref"; //$NON-NLS-1$

    /** Argument of the actions: return the snapshot of the active shell */
    public static final String ARGUMENT_SNAPSHOT = "snapshot"; //$NON-NLS-1$

    /**
     * Argument of ui_menu and ui_key: the action operates the native menu, that
     * is open on the screen
     */
    public static final String ARGUMENT_NATIVE_MENU = "nativeMenu"; //$NON-NLS-1$

    /**
     * Argument, that the forwarding RDi adds: its preference, whether the
     * dialogs of actions are put behind the other windows. Not in the schemas.
     */
    public static final String ARGUMENT_KEEP_DIALOGS_BEHIND = "keepDialogsBehind"; //$NON-NLS-1$

    /**
     * Argument of a forwarded call: the defaults of the marks of an image, as
     * the preferences of the forwarding RDi say
     */
    public static final String ARGUMENT_MARK_DEFAULTS = "markDefaults"; //$NON-NLS-1$

    /**
     * Argument of a forwarded call: the color of the active title bar of an
     * image, that names none, as the preferences of the forwarding RDi say -
     * #RRGGBB, or an empty text for none. Not in the schemas.
     */
    public static final String ARGUMENT_TITLE_BAR_COLOR_DEFAULT = "titleBarColorDefault"; //$NON-NLS-1$

    /**
     * Argument of a forwarded call: the space after the last tab, that
     * ui_screenshot checks in an image, that names none, as the preferences of
     * the forwarding RDi say. Not in the schemas.
     */
    public static final String ARGUMENT_TAB_GAP_DEFAULT = "tabGapDefault"; //$NON-NLS-1$

    /**
     * Required argument of every UI tool in the RDi, that forwards its calls:
     * the name of the launch configuration of the test instance. The test
     * instance itself does not get it.
     */
    public static final String ARGUMENT_INSTANCE = "instance"; //$NON-NLS-1$

    private static final String SCHEMA_PROPERTIES = "properties"; //$NON-NLS-1$

    private static final String SCHEMA_REQUIRED = "required"; //$NON-NLS-1$

    /** The arguments, that do not describe an action */
    private static final Set<String> NOT_FOR_JOURNAL = Collections
        .unmodifiableSet(new HashSet<>(Arrays.asList(ARGUMENT_INSTANCE, ForwardingClient.ARGUMENT_FORWARDED, ARGUMENT_SNAPSHOT,
            ARGUMENT_KEEP_DIALOGS_BEHIND, ARGUMENT_MARK_DEFAULTS, ARGUMENT_TITLE_BAR_COLOR_DEFAULT, ARGUMENT_TAB_GAP_DEFAULT)));

    private UiArguments() {
    }

    /**
     * Returns an optional string argument.
     *
     * @param anArguments - the arguments
     * @param aName - name of the argument
     * @return value or <code>null</code>, if the argument is missing or empty
     * @throws IllegalArgumentException if the argument is no string
     */
    public static String getOptionalString(JsonObject anArguments, String aName) {

        JsonElement element = anArguments.get(aName);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonPrimitive() || !((JsonPrimitive)element).isString()) {
            throw new IllegalArgumentException("Argument '" + aName + "' must be a string."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        String value = element.getAsString().trim();
        return value.isEmpty() ? null : value;
    }

    /**
     * Returns an optional string argument as it is, with its blanks, e.g. a
     * text to type.
     *
     * @param anArguments - the arguments
     * @param aName - name of the argument
     * @return value or <code>null</code>, if the argument is missing
     * @throws IllegalArgumentException if the argument is no string
     */
    public static String getOptionalRawString(JsonObject anArguments, String aName) {

        JsonElement element = anArguments.get(aName);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonPrimitive() || !((JsonPrimitive)element).isString()) {
            throw new IllegalArgumentException("Argument '" + aName + "' must be a string."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return element.getAsString();
    }

    /**
     * Returns an optional boolean argument.
     *
     * @param anArguments - the arguments
     * @param aName - name of the argument
     * @param aDefault - value, if the argument is missing
     * @return value
     * @throws IllegalArgumentException if the argument is no boolean
     */
    public static boolean getBoolean(JsonObject anArguments, String aName, boolean aDefault) {

        JsonElement element = anArguments.get(aName);
        if (element == null || element.isJsonNull()) {
            return aDefault;
        }
        if (!element.isJsonPrimitive() || !((JsonPrimitive)element).isBoolean()) {
            throw new IllegalArgumentException("Argument '" + aName + "' must be true or false."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return element.getAsBoolean();
    }

    /**
     * Returns a boolean argument, that must be there.
     *
     * @param anArguments - the arguments
     * @param aName - name of the argument
     * @return value
     * @throws IllegalArgumentException if the argument is missing or no boolean
     */
    public static boolean getRequiredBoolean(JsonObject anArguments, String aName) {

        JsonElement element = anArguments.get(aName);
        if (element == null || element.isJsonNull()) {
            throw new IllegalArgumentException("Argument '" + aName + "' is missing."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return getBoolean(anArguments, aName, false);
    }

    /**
     * Returns the reference of the widget of an action, without blanks around
     * it.
     *
     * @param anArguments - the arguments
     * @return reference, e.g. 'w17'
     * @throws IllegalArgumentException if the argument 'ref' is missing, empty
     *         or no string
     */
    public static String getRef(JsonObject anArguments) {

        String ref = getOptionalString(anArguments, ARGUMENT_REF);
        if (ref == null) {
            throw new IllegalArgumentException("Argument 'ref' is missing."); //$NON-NLS-1$
        }

        return ref;
    }

    /**
     * Returns the arguments of an action for the journal: without the
     * arguments, that do not describe the action ('instance', 'forwarded',
     * 'snapshot', 'keepDialogsBehind', 'markDefaults', 'titleBarColorDefault',
     * 'tabGapDefault').
     *
     * @param anArguments - the arguments
     * @return arguments as JSON
     */
    public static String forJournal(JsonObject anArguments) {

        JsonObject arguments = new JsonObject();
        for (Map.Entry<String, JsonElement> argument : anArguments.entrySet()) {
            if (!NOT_FOR_JOURNAL.contains(argument.getKey())) {
                arguments.add(argument.getKey(), argument.getValue());
            }
        }

        return arguments.toString();
    }

    /**
     * Returns whether ui_replay calls the tool for a step of a script: then the
     * call is not recorded in the journal.
     *
     * @param anArguments - the arguments
     * @return <code>true</code>, if the argument 'replay' is true
     */
    public static boolean isReplay(JsonObject anArguments) {
        return getBoolean(anArguments, ReplayStep.ARGUMENT_REPLAY, false);
    }

    /**
     * Returns whether ui_replay calls ui_screenshot to compare its image with
     * its file instead of writing it ('screenshots': 'check').
     *
     * @param anArguments - the arguments
     * @return <code>true</code>, if the arguments 'replay' and 'checkImage' are
     *         true
     */
    public static boolean isImageCheck(JsonObject anArguments) {
        return isReplay(anArguments) && getBoolean(anArguments, ReplayStep.ARGUMENT_CHECK_IMAGE, false);
    }

    /**
     * Returns the arguments for the test instance: a copy with the preference
     * of the forwarding RDi, whether the dialogs of actions are put behind the
     * other windows, unless the arguments have it already.
     *
     * @param anArguments - the arguments of the call
     * @param aKeepDialogsBehind - the preference of the forwarding RDi
     * @return the arguments to forward
     */
    public static JsonObject withKeepDialogsBehind(JsonObject anArguments, boolean aKeepDialogsBehind) {

        JsonObject arguments = copy(anArguments);
        if (!arguments.has(ARGUMENT_KEEP_DIALOGS_BEHIND)) {
            arguments.addProperty(ARGUMENT_KEEP_DIALOGS_BEHIND, Boolean.valueOf(aKeepDialogsBehind));
        }

        return arguments;
    }

    /**
     * Returns the arguments for the test instance: a copy with the defaults of
     * the marks of the forwarding RDi, unless the arguments have them already.
     *
     * @param anArguments - the arguments of the call
     * @param aMarkDefaults - the preferences of the forwarding RDi
     * @return the arguments to forward
     */
    public static JsonObject withMarkDefaults(JsonObject anArguments, MarkStyle aMarkDefaults) {

        JsonObject arguments = copy(anArguments);
        if (!arguments.has(ARGUMENT_MARK_DEFAULTS)) {
            JsonObject defaults = new JsonObject();
            aMarkDefaults.addTo(defaults);
            arguments.add(ARGUMENT_MARK_DEFAULTS, defaults);
        }

        return arguments;
    }

    /**
     * Returns the arguments for the test instance: a copy with the color of the
     * active title bar of the forwarding RDi, unless the arguments have it
     * already.
     *
     * @param anArguments - the arguments of the call
     * @param aColor - the preference of the forwarding RDi as RGB, or
     *        <code>null</code> for none
     * @return the arguments to forward
     */
    public static JsonObject withTitleBarColorDefault(JsonObject anArguments, Integer aColor) {

        JsonObject arguments = copy(anArguments);
        if (!arguments.has(ARGUMENT_TITLE_BAR_COLOR_DEFAULT)) {
            arguments.addProperty(ARGUMENT_TITLE_BAR_COLOR_DEFAULT, aColor == null ? "" : MarkStyle.hex(aColor.intValue())); //$NON-NLS-1$
        }

        return arguments;
    }

    /**
     * Returns the arguments for the test instance: a copy with the space after
     * the last tab of the forwarding RDi, unless the arguments have it already.
     *
     * @param anArguments - the arguments of the call
     * @param aTabGap - the preference of the forwarding RDi
     * @return the arguments to forward
     */
    public static JsonObject withTabGapDefault(JsonObject anArguments, int aTabGap) {

        JsonObject arguments = copy(anArguments);
        if (!arguments.has(ARGUMENT_TAB_GAP_DEFAULT)) {
            arguments.addProperty(ARGUMENT_TAB_GAP_DEFAULT, Integer.valueOf(aTabGap));
        }

        return arguments;
    }

    /**
     * Returns the arguments for the test instance: a copy without 'instance',
     * which only tells the forwarding RDi, where the call goes.
     *
     * @param anArguments - the arguments of the call
     * @return the arguments to forward
     */
    public static JsonObject withoutInstance(JsonObject anArguments) {
        JsonObject arguments = copy(anArguments);
        arguments.remove(ARGUMENT_INSTANCE);
        return arguments;
    }

    /**
     * Returns the input schema of a UI tool in the RDi, that forwards its
     * calls: a copy with the required argument 'instance' in front.
     *
     * @param aSchema - the input schema of the tool
     * @return the schema
     */
    public static JsonObject withInstance(JsonObject aSchema) {

        JsonObject instance = new JsonObject();
        instance.addProperty("type", "string"); //$NON-NLS-1$ //$NON-NLS-2$
        instance.addProperty("description", "The test instance: the name of its launch configuration, e.g. 'iAgentBridge (de)', as " //$NON-NLS-1$ //$NON-NLS-2$
            + "list_launches shows it."); //$NON-NLS-1$

        JsonObject properties = new JsonObject();
        properties.add(ARGUMENT_INSTANCE, instance);
        for (Map.Entry<String, JsonElement> property : aSchema.getAsJsonObject(SCHEMA_PROPERTIES).entrySet()) {
            properties.add(property.getKey(), property.getValue());
        }
        JsonArray required = new JsonArray();
        required.add(new JsonPrimitive(ARGUMENT_INSTANCE));
        if (aSchema.has(SCHEMA_REQUIRED)) {
            required.addAll(aSchema.getAsJsonArray(SCHEMA_REQUIRED));
        }

        JsonObject schema = copy(aSchema);
        schema.add(SCHEMA_PROPERTIES, properties);
        schema.add(SCHEMA_REQUIRED, required);
        return schema;
    }

    private static JsonObject copy(JsonObject anArguments) {
        JsonObject arguments = new JsonObject();
        for (Map.Entry<String, JsonElement> argument : anArguments.entrySet()) {
            arguments.add(argument.getKey(), argument.getValue());
        }
        return arguments;
    }

    /**
     * Checks, that at most one of the arguments 'shell' and 'ref' is given.
     *
     * @param aShell - value of 'shell' or <code>null</code>
     * @param aRef - value of 'ref' or <code>null</code>
     * @throws IllegalArgumentException if both are given
     */
    public static void checkShellOrRef(String aShell, String aRef) {
        if (aShell != null && aRef != null) {
            throw new IllegalArgumentException("Use either the argument 'shell' or the argument 'ref', not both."); //$NON-NLS-1$
        }
    }
}
