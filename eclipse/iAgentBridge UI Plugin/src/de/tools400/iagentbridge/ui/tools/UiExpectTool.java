/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.List;
import java.util.concurrent.RejectedExecutionException;

import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Widget;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.Expectation;
import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.SashWeights;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.model.WidgetNode;
import de.tools400.iagentbridge.ui.swt.AbstractScopeFinder;
import de.tools400.iagentbridge.ui.swt.ActionTarget;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;
import de.tools400.iagentbridge.ui.swt.WidgetModelBuilder;
import de.tools400.iagentbridge.ui.swt.WidgetRefs;
import de.tools400.iagentbridge.ui.swt.WorkbenchScopeFinder;

/**
 * Checks a state in the test instance and records the check in the journal, so
 * that a script checks it, too. No action: it sends no events and reads in the
 * UI thread like ui_snapshot. A check, that is not met, is a failed entry of
 * the journal, which a script leaves out.
 */
public class UiExpectTool extends AbstractUiTool {

    private static final String ARGUMENT_REF = "ref"; //$NON-NLS-1$
    private static final String ARGUMENT_SHELL = "shell"; //$NON-NLS-1$
    private static final String ARGUMENT_GONE = "gone"; //$NON-NLS-1$
    private static final String ARGUMENT_TEXT = "text"; //$NON-NLS-1$
    private static final String ARGUMENT_VALUE = "value"; //$NON-NLS-1$
    private static final String ARGUMENT_STATE = "state"; //$NON-NLS-1$
    private static final String ARGUMENT_CONTAINS = "contains"; //$NON-NLS-1$

    private static final String HINT = " Check the code or the expectation."; //$NON-NLS-1$

    private static final String DESCRIPTION = "Checks a state in the test instance of RDi and records the check in the journal, so that a " //$NON-NLS-1$
        + "script of ui_journal checks it, too: with 'ref' the text, the value or the state words of a widget, a row or a tree item, as " //$NON-NLS-1$
        + "the snapshot shows them (e.g. ['selected'] for a checkbox, ['disabled'], ['not checked'] for a row or a tree item), or the " //$NON-NLS-1$
        + "weights of the SashForm of a sash; with 'shell' a " //$NON-NLS-1$
        + "visible shell with this title; with 'gone' the title of a shell or a reference, that is closed or hidden. Sends no events. A " //$NON-NLS-1$
        + "check, that is not met, is an error and does not go into a script." //$NON-NLS-1$
        + DESCRIPTION_SUFFIX;

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"ref\":{\"type\":\"string\",\"description\":\"Reference of a widget, a row or a tree item from the latest snapshot, e.g. w17.\"}," //$NON-NLS-1$
        + "\"text\":{\"type\":\"string\",\"description\":\"Expected text, without mnemonic, not shortened.\"}," //$NON-NLS-1$
        + "\"value\":{\"type\":\"string\",\"description\":\"Expected value of a field, a selection or a spinner.\"}," //$NON-NLS-1$
        + "\"state\":{\"type\":\"array\",\"items\":{\"type\":\"string\"},\"description\":\"Expected state words of the snapshot: selected, " //$NON-NLS-1$
        + "checked, disabled, expanded, collapsed, default, focus, active, modal; 'not ' in front negates one, e.g. 'not disabled' for a " //$NON-NLS-1$
        + "button.\"}," //$NON-NLS-1$
        + "\"weights\":{\"type\":\"array\",\"items\":{\"type\":\"integer\"},\"description\":\"Expected weights of the SashForm of " //$NON-NLS-1$
        + "a sash, as the snapshot shows them, e.g. [237, 762].\"}," //$NON-NLS-1$
        + "\"contains\":{\"type\":\"boolean\",\"description\":\"true: text and value contain the expected ones. Default: false.\"}," //$NON-NLS-1$
        + "\"shell\":{\"type\":\"string\",\"description\":\"Without 'ref': title of a shell, that is open and visible.\"}," //$NON-NLS-1$
        + "\"gone\":{\"type\":\"string\",\"description\":\"Without 'ref': title of a shell or reference of a widget, that is closed or " //$NON-NLS-1$
        + "hidden. A script cannot replay a reference.\"}}}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.EXPECT;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    protected JsonObject getToolSchema() {
        return new JsonParser().parse(SCHEMA).getAsJsonObject();
    }

    @Override
    protected McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {

        Request request;
        try {
            request = Request.parse(anArguments);
        } catch (IllegalArgumentException e) {
            return McpToolResult.error(takePendingFailures() + e.getMessage());
        }

        Display display = getDisplay();
        // The steps of ui_replay are not recorded.
        String arguments = UiArguments.isReplay(anArguments) ? null : UiArguments.forJournal(anArguments);
        Check check;
        try {
            check = UiThread.read(display, UI_TIMEOUT_SECONDS, () -> check(request, arguments, display));
        } catch (UiThreadBusyException e) {
            return busy(e);
        } catch (RejectedExecutionException e) {
            return McpToolResult.error(takePendingFailures() + WORKBENCH_ENDED);
        } catch (IllegalArgumentException e) {
            return McpToolResult.error(takePendingFailures() + e.getMessage());
        }

        String text = journalLine(check.entry) + takePendingFailures() + check.text;
        return check.met ? McpToolResult.success(text) : McpToolResult.error(text);
    }

    /**
     * Checks the expectation and records it in the journal, unless the
     * arguments for the journal are <code>null</code>. Runs in the UI thread.
     */
    private Check check(Request aRequest, String anArguments, Display aDisplay) {

        Journal journal = anArguments == null ? null : getJournal();
        if (aRequest.getRef() != null) {
            Widget widget = WidgetRefs.get(aRequest.getRef());
            WidgetRefs.checkText(aRequest.getRef(), widget);
            ActionTarget target = ActionTarget.of(widget);
            AbstractScopeFinder scopes = new WorkbenchScopeFinder();
            WidgetNode node = new WidgetModelBuilder(aDisplay.getFocusControl(), scopes).describeTarget(widget);
            List<String> mismatches = aRequest.getExpectation().mismatches(node);
            JournalEntry entry = journal == null ? null : target.record(journal, scopes, getName(), anArguments);
            String description = target.describe();
            if (mismatches.isEmpty()) {
                return Check.met(entry, "Expectation met: " + description + ": " + aRequest.getExpectation().describe() + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
            StringBuilder text = new StringBuilder();
            for (String mismatch : mismatches) {
                text.append(text.length() == 0 ? "" : "; ").append(mismatch); //$NON-NLS-1$ //$NON-NLS-2$
            }
            return Check.notMet(entry, "Expectation not met: " + description + ": " + text + "." + HINT); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        if (aRequest.getShell() != null) {
            String title = aRequest.getShell();
            JournalEntry entry = journal == null ? null : journal.add(getName(), anArguments, JournalTarget.of(ARGUMENT_SHELL, title).inShell(title));
            if (UiWaitTool.findShell(aDisplay, title) != null) {
                return Check.met(entry, "Expectation met: the shell \"" + title + "\" is open."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            return Check.notMet(entry, "Expectation not met: no visible shell \"" + title + "\"." + HINT); //$NON-NLS-1$ //$NON-NLS-2$
        }

        String gone = aRequest.getGone();
        boolean reference = gone.matches("w[0-9]+"); //$NON-NLS-1$
        boolean met = reference ? UiWaitTool.isGone(gone) : UiWaitTool.findShell(aDisplay, gone) == null;
        JournalEntry entry = journal == null ? null : journal.add(getName(), anArguments, JournalTarget.of(ARGUMENT_GONE, gone).inShell(gone));
        String what = reference ? "[" + gone + "]" : "the shell \"" + gone + "\""; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        if (met) {
            return Check.met(entry, "Expectation met: " + what + " is gone."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return Check.notMet(entry, "Expectation not met: " + what + " is still visible." + HINT); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * The result of a check, recorded in the journal.
     */
    private static final class Check {

        private final JournalEntry entry;
        private final boolean met;
        private final String text;

        private Check(JournalEntry anEntry, boolean aMet, String aText) {
            entry = anEntry;
            met = aMet;
            text = aText;
            setResult(anEntry, aMet ? JournalEntry.OK : aText);
        }

        static Check met(JournalEntry anEntry, String aText) {
            return new Check(anEntry, true, aText);
        }

        static Check notMet(JournalEntry anEntry, String aText) {
            return new Check(anEntry, false, aText);
        }
    }

    /**
     * The arguments of a check: a widget with its expectation, or a shell, that
     * is open or gone.
     */
    static final class Request {

        private final String ref;
        private final String shell;
        private final String gone;
        private final Expectation expectation;

        private Request(String aRef, String aShell, String aGone, Expectation anExpectation) {
            ref = aRef;
            shell = aShell;
            gone = aGone;
            expectation = anExpectation;
        }

        /**
         * Reads the arguments.
         *
         * @param anArguments - arguments of the tool
         * @return the request
         * @throws IllegalArgumentException if the arguments do not fit
         */
        static Request parse(JsonObject anArguments) {

            String ref = UiArguments.getOptionalString(anArguments, ARGUMENT_REF);
            String shell = UiArguments.getOptionalString(anArguments, ARGUMENT_SHELL);
            String gone = UiArguments.getOptionalString(anArguments, ARGUMENT_GONE);
            int targets = (ref == null ? 0 : 1) + (shell == null ? 0 : 1) + (gone == null ? 0 : 1);
            if (targets == 0) {
                throw new IllegalArgumentException("Give one of 'ref', 'shell' and 'gone'."); //$NON-NLS-1$
            }
            if (targets > 1) {
                throw new IllegalArgumentException("Give only one of 'ref', 'shell' and 'gone'."); //$NON-NLS-1$
            }

            String text = UiArguments.getOptionalRawString(anArguments, ARGUMENT_TEXT);
            String value = UiArguments.getOptionalRawString(anArguments, ARGUMENT_VALUE);
            List<String> states = ToolArguments.getOptionalStringList(anArguments, ARGUMENT_STATE);
            boolean contains = UiArguments.getBoolean(anArguments, ARGUMENT_CONTAINS, false);
            int[] weights = SashWeights.parse(anArguments);
            if (ref == null && (text != null || value != null || isGiven(anArguments, ARGUMENT_STATE) || isGiven(anArguments, ARGUMENT_CONTAINS)
                || weights != null)) {
                throw new IllegalArgumentException("'text', 'value', 'state', 'weights' and 'contains' belong to 'ref'."); //$NON-NLS-1$
            }

            Expectation expectation = new Expectation(text, value, states, contains, weights);
            if (ref != null && expectation.isEmpty()) {
                throw new IllegalArgumentException("Give 'text', 'value', 'state' or 'weights' with 'ref'."); //$NON-NLS-1$
            }

            return new Request(ref, shell, gone, expectation);
        }

        private static boolean isGiven(JsonObject anArguments, String aName) {
            JsonElement element = anArguments.get(aName);
            return element != null && !element.isJsonNull();
        }

        String getRef() {
            return ref;
        }

        String getShell() {
            return shell;
        }

        String getGone() {
            return gone;
        }

        Expectation getExpectation() {
            return expectation;
        }
    }
}
