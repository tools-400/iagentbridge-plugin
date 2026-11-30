/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.ui.model.Rendering;
import de.tools400.iagentbridge.ui.model.UiScript;

/**
 * A script of the UI tools is JSON: format, description, language, the optional
 * field 'requires' and one step per line.
 */
public class UiScriptTest {

    private static final String REQUIRES_INVALID = "Field 'requires' must be a string or an array of strings."; //$NON-NLS-1$

    private static final String SCRIPT = "{\n" //
        + "  \"format\": \"iagentbridge-ui-script/1\",\n" //
        + "  \"description\": \"Seite \\\"UI-Tools\\\" <öffnen>\",\n" //
        + "  \"language\": \"de\",\n" //
        + "  \"steps\": [\n" //
        + "    {\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"org.eclipse.ui.window.preferences\"},\n" //
        + "    {\"tool\":\"ui_select\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"locator\":\"tree()\",\"values\":[\"iAgentBridge > UI-Tools\"]}\n" //
        + "  ]\n" //
        + "}\n";

    @Test
    public void testToJson() {
        UiScript script = new UiScript("Seite \"UI-Tools\" <öffnen>", "de", Collections.<String> emptyList(),
            Arrays.asList(step("{\"tool\":\"ui_command\",\"scope\":\"workbench()\",\"id\":\"org.eclipse.ui.window.preferences\"}"),
                step("{\"tool\":\"ui_select\",\"scope\":\"shell(\\\"Benutzervorgaben\\\").bot()\",\"locator\":\"tree()\","
                    + "\"values\":[\"iAgentBridge > UI-Tools\"]}")));
        assertEquals(SCRIPT, script.toJson());
    }

    @Test
    public void testToJson_requiresAndNoSteps() {
        UiScript script = new UiScript(null, "en", Arrays.asList("host"), Collections.<JsonObject> emptyList());
        assertEquals("{\n  \"format\": \"iagentbridge-ui-script/1\",\n  \"language\": \"en\",\n  \"requires\": [\"host\"],\n  \"steps\": [\n  ]\n}\n",
            script.toJson());
    }

    @Test
    public void testParse() {
        UiScript script = UiScript.parse(SCRIPT);
        assertEquals("Seite \"UI-Tools\" <öffnen>", script.getDescription());
        assertEquals("de", script.getLanguage());
        assertEquals(Collections.<String> emptyList(), script.getRequires());
        assertEquals(2, script.getSteps().size());
        assertEquals("tree()", script.getSteps().get(1).get("locator").getAsString());
        assertEquals(SCRIPT, script.toJson());
    }

    @Test
    public void testParse_requiresAndUnknownFields() {
        UiScript script = UiScript.parse("{\"format\":\"iagentbridge-ui-script/1\",\"language\":\"de\",\"requires\":[\"host\"],\"author\":\"x\","
            + "\"steps\":[{\"tool\":\"ui_click\",\"locator\":\"button(\\\"OK\\\")\",\"future\":1}]}");
        assertEquals(Arrays.asList("host"), script.getRequires());
        assertEquals("the fields of a step are kept", 1, script.getSteps().get(0).get("future").getAsInt());
    }

    /**
     * 'requires' is a string, which is one requirement, or an array of strings;
     * null is no requirement.
     */
    @Test
    public void testParse_requires() {
        assertEquals(Arrays.asList("host"), //$NON-NLS-1$
            UiScript.parse("{\"format\":\"iagentbridge-ui-script/1\",\"requires\":\"host\",\"steps\":[]}").getRequires()); //$NON-NLS-1$
        assertEquals(Arrays.asList("host", "db"), //$NON-NLS-1$ //$NON-NLS-2$
            UiScript.parse("{\"format\":\"iagentbridge-ui-script/1\",\"requires\":[\"host\",\"db\"],\"steps\":[]}").getRequires()); //$NON-NLS-1$
        assertEquals(Collections.<String> emptyList(),
            UiScript.parse("{\"format\":\"iagentbridge-ui-script/1\",\"requires\":null,\"steps\":[]}").getRequires()); //$NON-NLS-1$
    }

    @Test
    public void testParse_invalid() {
        String[][] cases = { { "{\"format\":\"iagentbridge-ui-script/2\",\"steps\":[]}", "Unknown format 'iagentbridge-ui-script/2' of the script." },
            { "{\"steps\":[]}", "The script has no field 'format'." },
            { "{\"format\":\"iagentbridge-ui-script/1\"}", "The script has no field 'steps'." },
            { "{\"format\":\"iagentbridge-ui-script/1\",\"steps\":[{\"locator\":\"tree()\"}]}", "Step 1 of the script has no field 'tool'." },
            { "{\"format\":\"iagentbridge-ui-script/1\",\"steps\":[\"ui_click\"]}", "Step 1 of the script is no JSON object." },
            { "[]", "The script is no JSON object." }, { "{", "The script is no valid JSON: " }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            { "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":[null],\"steps\":[]}", REQUIRES_INVALID }, //$NON-NLS-1$
            { "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":[{\"host\":true}],\"steps\":[]}", REQUIRES_INVALID }, //$NON-NLS-1$
            { "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":[[\"a\",\"b\"]],\"steps\":[]}", REQUIRES_INVALID }, //$NON-NLS-1$
            { "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":[\"host\",1],\"steps\":[]}", REQUIRES_INVALID }, //$NON-NLS-1$
            { "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":true,\"steps\":[]}", REQUIRES_INVALID }, //$NON-NLS-1$
            { "{\"format\":\"iagentbridge-ui-script/1\",\"requires\":{\"host\":true},\"steps\":[]}", REQUIRES_INVALID } }; //$NON-NLS-1$
        for (String[] invalid : cases) {
            try {
                UiScript.parse(invalid[0]);
                fail("accepted: " + invalid[0]);
            } catch (IllegalArgumentException e) {
                if (!e.getMessage().startsWith(invalid[1])) {
                    assertEquals(invalid[1], e.getMessage());
                }
            }
        }
    }

    /**
     * A script with images keeps the rendering, in which it was recorded: one
     * line after 'requires'. A script without has none; an invalid one is an
     * error of the script.
     */
    @Test
    public void testRendering() {
        UiScript script = UiScript
            .parse("{\"format\":\"iagentbridge-ui-script/1\",\"language\":\"en\",\"rendering\":{\"swt\":4950,\"dpi\":96},\"steps\":[]}"); //$NON-NLS-1$
        assertEquals("{\"swt\":4950,\"dpi\":96}", script.getRendering().toJson().toString()); //$NON-NLS-1$
        assertEquals("{\n  \"format\": \"iagentbridge-ui-script/1\",\n  \"language\": \"en\",\n  \"rendering\": {\"swt\":4950,\"dpi\":96},\n" //$NON-NLS-1$
            + "  \"steps\": [\n  ]\n}\n", script.toJson()); //$NON-NLS-1$

        assertNull(UiScript.parse("{\"format\":\"iagentbridge-ui-script/1\",\"steps\":[]}").getRendering()); //$NON-NLS-1$

        UiScript with = new UiScript(null, "en", Arrays.asList("host"), Collections.<JsonObject> emptyList()) //$NON-NLS-1$ //$NON-NLS-2$
            .withRendering(Rendering.of(4630, "Windows 11 10.0", 96, "default", "t", "Segoe UI 9")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals("{\n  \"format\": \"iagentbridge-ui-script/1\",\n  \"language\": \"en\",\n  \"requires\": [\"host\"],\n" //$NON-NLS-1$
            + "  \"rendering\": {\"swt\":4630,\"os\":\"Windows 11 10.0\",\"dpi\":96,\"autoScale\":\"default\",\"theme\":\"t\",\"font\":\"Segoe UI 9\"},\n" //$NON-NLS-1$
            + "  \"steps\": [\n  ]\n}\n", with.toJson()); //$NON-NLS-1$

        try {
            UiScript.parse("{\"format\":\"iagentbridge-ui-script/1\",\"rendering\":[1],\"steps\":[]}"); //$NON-NLS-1$
            fail("accepted a rendering, that is no object"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertEquals("Field 'rendering' must be an object of single values, e.g. {\"swt\":4950,\"dpi\":96}.", e.getMessage()); //$NON-NLS-1$
        }
    }

    private static JsonObject step(String aJson) {
        return new JsonParser().parse(aJson).getAsJsonObject();
    }
}
