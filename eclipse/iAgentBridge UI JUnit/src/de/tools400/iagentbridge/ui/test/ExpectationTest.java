/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.Expectation;
import de.tools400.iagentbridge.ui.model.WidgetNode;

/**
 * ui_expect compares a widget or an entry, as the snapshot describes it, with
 * an expected text, value, state words of the snapshot and the weights of the
 * SashForm of a sash.
 */
public class ExpectationTest {

    private static final List<String> NONE = Collections.<String> emptyList();

    @Test
    public void testText() {
        WidgetNode button = WidgetNode.widget("button", "Anwenden", "w20"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(NONE, new Expectation("Anwenden", null, null, false).mismatches(button)); //$NON-NLS-1$
        assertEquals(Arrays.asList("text is \"Anwenden\", expected \"Apply\""), new Expectation("Apply", null, null, false).mismatches(button)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(NONE, new Expectation("wend", null, null, true).mismatches(button)); //$NON-NLS-1$
        assertEquals(Arrays.asList("text is \"Anwenden\", expected to contain \"Apply\""), //$NON-NLS-1$
            new Expectation("Apply", null, null, true).mismatches(button)); //$NON-NLS-1$
        assertEquals(Arrays.asList("text is \"\", expected \"OK\""), //$NON-NLS-1$
            new Expectation("OK", null, null, false).mismatches(WidgetNode.widget("button", null, "w21"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testValue() {
        WidgetNode text = WidgetNode.widget("text", null, "w5").addValue("label", "Port:").addValue("value", "39196"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$
        assertEquals(NONE, new Expectation(null, "39196", null, false).mismatches(text)); //$NON-NLS-1$
        assertEquals(Arrays.asList("value is \"39196\", expected \"39096\""), new Expectation(null, "39096", null, false).mismatches(text)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(NONE, new Expectation(null, "391", null, true).mismatches(text)); //$NON-NLS-1$
        assertEquals(Arrays.asList("has no value, expected \"x\""), //$NON-NLS-1$
            new Expectation(null, "x", null, false).mismatches(WidgetNode.widget("label", "Port:", "w4"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    @Test
    public void testState() {
        WidgetNode radio = WidgetNode.widget("radio", "Im Vordergrund", "w31").addFlag("selected"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals(NONE, new Expectation(null, null, Arrays.asList("selected", "not disabled"), false).mismatches(radio)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Arrays.asList("is not disabled", "is selected"), //$NON-NLS-1$ //$NON-NLS-2$
            new Expectation(null, null, Arrays.asList("disabled", "not selected"), false).mismatches(radio)); //$NON-NLS-1$ //$NON-NLS-2$

        WidgetNode item = WidgetNode.widget("item", "Editoren", "w40").addFlag("collapsed").addFlag("checked"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        assertEquals("trees and tables have 'checked'", NONE, //$NON-NLS-1$
            new Expectation(null, null, Arrays.asList("checked", "collapsed", "not expanded"), false).mismatches(item)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * The snapshot shows 'selected' for a checkbox, a radio and a toggle, never
     * 'checked': 'not checked' would be met in any state.
     */
    @Test
    public void testState_notCheckedOnCheckedCheckbox() {
        WidgetNode checkbox = WidgetNode.widget("checkbox", "Benutzer-ID speichern", "w5").addFlag("selected"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        List<String> mismatches = new Expectation(null, null, Arrays.asList("not checked"), false).mismatches(checkbox); //$NON-NLS-1$
        assertFalse("'not checked' is met by a checked checkbox", mismatches.isEmpty()); //$NON-NLS-1$
        assertEquals(Arrays.asList("a checkbox shows 'selected', not 'checked'"), mismatches); //$NON-NLS-1$
        assertEquals(Arrays.asList("a checkbox shows 'selected', not 'checked'"), //$NON-NLS-1$
            new Expectation(null, null, Arrays.asList("checked"), false).mismatches(checkbox)); //$NON-NLS-1$

        WidgetNode radio = WidgetNode.widget("radio", "Im Vordergrund", "w31"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(Arrays.asList("a radio shows 'selected', not 'checked'"), //$NON-NLS-1$
            new Expectation(null, null, Arrays.asList("not checked"), false).mismatches(radio)); //$NON-NLS-1$
        WidgetNode toggle = WidgetNode.widget("toggle", "Bold", "w32"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(Arrays.asList("a toggle shows 'selected', not 'checked'"), //$NON-NLS-1$
            new Expectation(null, null, Arrays.asList("checked"), false).mismatches(toggle)); //$NON-NLS-1$
    }

    /**
     * A state word, that the type of the node never shows, is a mismatch, that
     * names the types, that show it.
     */
    @Test
    public void testState_wordOfOtherTypes() {
        WidgetNode button = WidgetNode.widget("button", "OK", "w19"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(
            Arrays.asList("type 'button' never shows 'selected' (types with 'selected': " //$NON-NLS-1$
                + "checkbox, radio, toggle, toolitem, tab, row, item)"), //$NON-NLS-1$
            new Expectation(null, null, Arrays.asList("not selected"), false).mismatches(button)); //$NON-NLS-1$

        WidgetNode row = WidgetNode.widget("row", "Projekt", "w41").addFlag("selected"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals(
            Arrays.asList("type 'row' never shows 'expanded' (types with 'expanded': item)", //$NON-NLS-1$
                "type 'row' never shows 'collapsed' (types with 'collapsed': item)"), //$NON-NLS-1$
            new Expectation(null, null, Arrays.asList("selected", "not expanded", "collapsed"), false).mismatches(row)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        WidgetNode tree = WidgetNode.widget("tree", null, "w42"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Arrays.asList("type 'tree' never shows 'checked' (types with 'checked': row, item)"), //$NON-NLS-1$
            new Expectation(null, null, Arrays.asList("not checked", "not disabled"), false).mismatches(tree)); //$NON-NLS-1$ //$NON-NLS-2$

        WidgetNode tab = WidgetNode.widget("tab", "Allgemein", "w43").addFlag("selected"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals(NONE, new Expectation(null, null, Arrays.asList("selected"), false).mismatches(tab)); //$NON-NLS-1$
        WidgetNode toolItem = WidgetNode.widget("toolitem", "Link with Editor", "w44"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(NONE, new Expectation(null, null, Arrays.asList("not selected"), false).mismatches(toolItem)); //$NON-NLS-1$
    }

    @Test
    public void testWeights() {
        WidgetNode sash = WidgetNode.widget("sash", null, "w12").addFlag("vertical").addPlainValue("weights", "237,762"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        assertEquals(NONE, new Expectation(null, null, null, false, new int[] { 237, 762 }).mismatches(sash));
        assertEquals(Arrays.asList("weights are 237,762, expected 262,738"), //$NON-NLS-1$
            new Expectation(null, null, null, false, new int[] { 262, 738 }).mismatches(sash));
        assertEquals("compared as they are, also with 'contains'", Arrays.asList("weights are 237,762, expected 237"), //$NON-NLS-1$ //$NON-NLS-2$
            new Expectation(null, null, null, true, new int[] { 237 }).mismatches(sash));
        assertEquals(Arrays.asList("has no weights, expected 237,762 (only a sash of a SashForm has weights)"), //$NON-NLS-1$
            new Expectation(null, null, null, false, new int[] { 237, 762 }).mismatches(WidgetNode.widget("tree", null, "w13"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("a sash outside of a SashForm", Arrays.asList("has no weights, expected 500,500 (only a sash of a SashForm has weights)"), //$NON-NLS-1$ //$NON-NLS-2$
            new Expectation(null, null, null, false, new int[] { 500, 500 }).mismatches(WidgetNode.widget("sash", null, "w14"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("weights 237,762", new Expectation(null, null, null, false, new int[] { 237, 762 }).describe()); //$NON-NLS-1$
        assertFalse(new Expectation(null, null, null, false, new int[] { 237, 762 }).isEmpty());
    }

    @Test
    public void testAll() {
        WidgetNode button = WidgetNode.widget("button", "OK", "w19").addFlag("disabled").addFlag("default"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        assertEquals(Arrays.asList("text is \"OK\", expected \"Abbrechen\"", "is disabled"), //$NON-NLS-1$ //$NON-NLS-2$
            new Expectation("Abbrechen", null, Arrays.asList("not disabled", "default"), false).mismatches(button)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testDescribe() {
        assertEquals("text \"OK\"", new Expectation("OK", null, null, false).describe()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("text containing \"O\", value containing \"1\", state selected, not disabled", //$NON-NLS-1$
            new Expectation("O", "1", Arrays.asList("selected", "not disabled"), true).describe()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals("value \"\"", new Expectation(null, "", null, false).describe()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testEmpty() {
        assertTrue(new Expectation(null, null, null, false).isEmpty());
        assertTrue(new Expectation(null, null, NONE, true).isEmpty());
        assertFalse(new Expectation(null, "", null, false).isEmpty());
    }

    @Test
    public void testUnknownState() {
        for (String state : new String[] { "enabled", "not", "not visible", "Selected", "" }) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
            try {
                new Expectation(null, null, Arrays.asList(state), false);
                fail("accepted: " + state); //$NON-NLS-1$
            } catch (IllegalArgumentException e) {
                assertEquals("Unknown state '" + state + "'. States are the words of the snapshot: selected, checked, disabled, expanded, " //$NON-NLS-1$ //$NON-NLS-2$
                    + "collapsed, default, focus, active, modal; 'not ' in front negates one, e.g. 'not disabled' for a button.", e.getMessage()); //$NON-NLS-1$
            }
        }
    }
}
