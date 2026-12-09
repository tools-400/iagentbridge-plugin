/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What ui_expect expects of a widget or an entry: a text, a value, state words
 * and the weights of the SashForm of a sash, compared with the node, that the
 * snapshot shows for it. A state is a word of the snapshot, e.g. 'selected' for
 * checkboxes, radios, toggles and selected entries or 'checked' for entries
 * with a check mark in trees and tables; 'not ' in front negates it. One of the
 * states, that are bound to types - 'selected', 'checked', 'expanded' and
 * 'collapsed' -, on a type of node, that never shows it, is a mismatch, also
 * with 'not ': else 'not checked' would be met by every checkbox. The other
 * states are compared without their type.
 */
public final class Expectation {

    /** The state words of the snapshot, that an expectation may name */
    public static final List<String> STATES = Collections.unmodifiableList(Arrays.asList("selected", "checked", "disabled", "expanded", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        "collapsed", "default", "focus", "active", "modal")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$

    private static final String NOT = "not "; //$NON-NLS-1$
    private static final String VALUE = "value"; //$NON-NLS-1$
    private static final String SELECTED = "selected"; //$NON-NLS-1$
    private static final String CHECKED = "checked"; //$NON-NLS-1$
    private static final String ROW = "row"; //$NON-NLS-1$
    private static final String ITEM = "item"; //$NON-NLS-1$

    /** The types of the nodes, that show 'selected' instead of 'checked' */
    private static final List<String> BUTTONS = Arrays.asList("checkbox", "radio", "toggle"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

    /**
     * The types of the nodes, that show a state, for the four states, that are
     * bound to types (WidgetModelBuilder); the other states are not checked
     * against the type
     */
    private static final Map<String, List<String>> TYPES_OF_STATES = typesOfStates();

    private final String text;
    private final String value;
    private final List<String> states;
    private final boolean contains;
    private final String weights;

    /**
     * Creates an expectation.
     *
     * @param aText - expected text without mnemonic, or <code>null</code>
     * @param aValue - expected value, or <code>null</code>
     * @param aStates - expected state words, or <code>null</code>
     * @param aContains - <code>true</code>: text and value contain the expected
     *        ones, instead of being equal
     * @throws IllegalArgumentException if a state is no word of the snapshot
     */
    public Expectation(String aText, String aValue, List<String> aStates, boolean aContains) {
        this(aText, aValue, aStates, aContains, null);
    }

    /**
     * Creates an expectation, that may include the weights of the SashForm of a
     * sash.
     *
     * @param aText - expected text without mnemonic, or <code>null</code>
     * @param aValue - expected value, or <code>null</code>
     * @param aStates - expected state words, or <code>null</code>
     * @param aContains - <code>true</code>: text and value contain the expected
     *        ones, instead of being equal
     * @param aWeights - expected weights, or <code>null</code>; they are always
     *        compared as they are
     * @throws IllegalArgumentException if a state is no word of the snapshot
     */
    public Expectation(String aText, String aValue, List<String> aStates, boolean aContains, int[] aWeights) {

        weights = aWeights == null ? null : SashWeights.format(aWeights);
        text = aText;
        value = aValue;
        states = aStates == null ? Collections.<String> emptyList() : Collections.unmodifiableList(new ArrayList<>(aStates));
        contains = aContains;

        for (String state : states) {
            if (!STATES.contains(word(state))) {
                throw new IllegalArgumentException("Unknown state '" + state + "'. States are the words of the snapshot: " + join(STATES) //$NON-NLS-1$ //$NON-NLS-2$
                    + "; 'not ' in front negates one, e.g. 'not disabled' for a button."); //$NON-NLS-1$
            }
        }
    }

    /**
     * Returns whether the expectation expects nothing.
     *
     * @return <code>true</code>, if neither text, value, state nor weights are
     *         given
     */
    public boolean isEmpty() {
        return text == null && value == null && states.isEmpty() && weights == null;
    }

    /**
     * Compares the expectation with a node of the snapshot.
     *
     * @param aNode - the node of the widget or the entry
     * @return what differs, e.g. 'text is "A", expected "B"'; empty, if the
     *         expectation is met
     */
    public List<String> mismatches(WidgetNode aNode) {

        List<String> mismatches = new ArrayList<>();
        if (text != null) {
            String actual = aNode.getText() == null ? "" : aNode.getText(); //$NON-NLS-1$
            if (!matches(actual, text)) {
                mismatches.add("text is " + quote(actual) + ", expected " + expected(text)); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }

        if (value != null) {
            WidgetNode.Value actual = aNode.getValues().get(VALUE);
            if (actual == null) {
                mismatches.add("has no value, expected " + expected(value)); //$NON-NLS-1$
            } else if (!matches(actual.getText(), value)) {
                mismatches.add("value is " + quote(actual.getText()) + ", expected " + expected(value)); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }

        if (weights != null) {
            WidgetNode.Value actual = aNode.getValues().get(SashWeights.ARGUMENT_WEIGHTS);
            if (actual == null) {
                mismatches.add("has no weights, expected " + weights + " (only a sash of a SashForm has weights)"); //$NON-NLS-1$ //$NON-NLS-2$
            } else if (!weights.equals(actual.getText())) {
                mismatches.add("weights are " + actual.getText() + ", expected " + weights); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }

        for (String state : states) {
            String word = word(state);
            List<String> types = TYPES_OF_STATES.get(word);
            boolean negated = state.startsWith(NOT);
            boolean present = aNode.getFlags().contains(word);
            if (types != null && !types.contains(aNode.getType())) {
                mismatches.add(neverShows(aNode.getType(), word, types));
            } else if (negated && present) {
                mismatches.add("is " + word); //$NON-NLS-1$
            } else if (!negated && !present) {
                mismatches.add("is not " + state); //$NON-NLS-1$
            }
        }

        return mismatches;
    }

    /**
     * Describes a state, that a type of node never shows, with the types, that
     * show it, e.g. "a checkbox shows 'selected', not 'checked'".
     */
    private static String neverShows(String aType, String aState, List<String> aTypes) {
        if (CHECKED.equals(aState) && BUTTONS.contains(aType)) {
            return "a " + aType + " shows '" + SELECTED + "', not '" + CHECKED + "'"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }
        return "type '" + aType + "' never shows '" + aState + "' (types with '" + aState + "': " + join(aTypes) + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    }

    private static Map<String, List<String>> typesOfStates() {
        List<String> selected = new ArrayList<>(BUTTONS);
        selected.addAll(Arrays.asList("toolitem", "tab", ROW, ITEM)); //$NON-NLS-1$ //$NON-NLS-2$

        Map<String, List<String>> types = new HashMap<>();
        types.put(SELECTED, Collections.unmodifiableList(selected));
        types.put(CHECKED, Arrays.asList(ROW, ITEM));
        types.put("expanded", Arrays.asList(ITEM)); //$NON-NLS-1$
        types.put("collapsed", Arrays.asList(ITEM)); //$NON-NLS-1$
        return Collections.unmodifiableMap(types);
    }

    /**
     * Describes the expectation for a result.
     *
     * @return e.g. 'text "OK", state selected, not disabled'
     */
    public String describe() {

        List<String> parts = new ArrayList<>();
        if (text != null) {
            parts.add((contains ? "text containing " : "text ") + quote(text)); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (value != null) {
            parts.add((contains ? "value containing " : "value ") + quote(value)); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (!states.isEmpty()) {
            parts.add("state " + join(states)); //$NON-NLS-1$
        }
        if (weights != null) {
            parts.add("weights " + weights); //$NON-NLS-1$
        }

        return join(parts);
    }

    private boolean matches(String anActual, String anExpected) {
        return contains ? anActual.contains(anExpected) : anActual.equals(anExpected);
    }

    private String expected(String anExpected) {
        return (contains ? "to contain " : "") + quote(anExpected); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String word(String aState) {
        return aState.startsWith(NOT) ? aState.substring(NOT.length()) : aState;
    }

    private static String quote(String aText) {
        return "\"" + aText + "\""; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String join(List<String> aParts) {
        StringBuilder text = new StringBuilder();
        for (String part : aParts) {
            text.append(text.length() == 0 ? "" : ", ").append(part); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return text.toString();
    }
}
