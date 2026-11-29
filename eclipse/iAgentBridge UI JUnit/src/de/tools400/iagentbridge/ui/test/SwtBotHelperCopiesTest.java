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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.Journal;
import de.tools400.iagentbridge.ui.model.JournalEntry;
import de.tools400.iagentbridge.ui.model.JournalTarget;
import de.tools400.iagentbridge.ui.model.SwtBotCode;

/**
 * The SWTBot test PreferencesUiToolsTest of the project 'iAgentBridge UI SWTBot
 * Tests' holds helper methods, that ui_journal wrote, and RDi compiles them
 * there. They must be the code of SwtBotCode, apart from the line breaks, that
 * Clean Up changes: else a change of a helper of SwtBotCode is never compiled.
 * Reads the file as text, without SWTBot.
 */
public class SwtBotHelperCopiesTest {

    private static final String FILE = "../iAgentBridge UI SWTBot Tests/src/de/tools400/iagentbridge/ui/swtbot/tests/PreferencesUiToolsTest.java"; //$NON-NLS-1$
    private static final String DIALOG = "shell(\"Benutzervorgaben\").bot()"; //$NON-NLS-1$
    private static final String HELPERS = "// Helper methods of the test class:\n"; //$NON-NLS-1$
    private static final String BODY = "\n// Body of the test method"; //$NON-NLS-1$
    private static final String JAVADOC = "    /**"; //$NON-NLS-1$

    @Test
    public void testHelpersOfPreferencesUiToolsTest() throws IOException {

        Journal journal = new Journal(Journal.DEFAULT_CAPACITY);
        ok(journal, "ui_command", "{\"id\":\"org.eclipse.ui.window.preferences\"}", //$NON-NLS-1$ //$NON-NLS-2$
            JournalTarget.of("command", "org.eclipse.ui.window.preferences").inShell("RDi").inScope("workbench()")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        ok(journal, "ui_wait", "{\"shell\":\"Benutzervorgaben\"}", JournalTarget.of("shell", "Benutzervorgaben").inShell("RDi")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        ok(journal, "ui_select", "{\"ref\":\"w2\",\"values\":[\"iAgentBridge > UI-Tools\"]}", //$NON-NLS-1$ //$NON-NLS-2$
            JournalTarget.of("item", "UI-Tools").inShell("Benutzervorgaben").inScope(DIALOG).withLocator("tree()") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                .withPath(Arrays.asList("iAgentBridge", "UI-Tools"))); //$NON-NLS-1$ //$NON-NLS-2$
        ok(journal, "ui_key", "{\"keys\":\"ENTER\"}", //$NON-NLS-1$ //$NON-NLS-2$
            JournalTarget.of("button", "OK").inShell("Benutzervorgaben").inScope(DIALOG).withLocator("button(\"OK\")")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        SwtBotCode.Code code = SwtBotCode.of(journal.getEntries(), null);
        assertEquals(Arrays.asList("command", "treeItem", "defaultButton", "waitForShell"), code.getHelpers()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        String test = normalize(new String(Files.readAllBytes(Paths.get(FILE)), StandardCharsets.UTF_8));
        List<String> helpers = helpers(code.getText());
        assertEquals(4, helpers.size());
        for (String helper : helpers) {
            assertTrue(FILE + " has not the code of SwtBotCode for:\n" + helper, test.contains(normalize(helper))); //$NON-NLS-1$
        }
    }

    /**
     * Returns the helper methods of the text of SWTBot code, each with its
     * Javadoc.
     */
    private static List<String> helpers(String aText) {

        int start = aText.indexOf(HELPERS);
        int end = aText.indexOf(BODY);
        assertTrue(aText, start >= 0 && end > start);

        List<String> helpers = new ArrayList<String>();
        StringBuilder helper = null;
        for (String line : aText.substring(start + HELPERS.length(), end).split("\n")) { //$NON-NLS-1$
            if (line.equals(JAVADOC)) {
                helper = new StringBuilder();
                helpers.add(null);
            }
            if (helper != null) {
                helper.append(line).append('\n');
                helpers.set(helpers.size() - 1, helper.toString());
            }
        }

        return helpers;
    }

    /**
     * Returns the code without line breaks, blanks and the leading '*' of the
     * lines of a Javadoc, so that two formats of the same code are equal.
     */
    private static String normalize(String aCode) {

        StringBuilder code = new StringBuilder();
        for (String line : aCode.split("\r?\n")) { //$NON-NLS-1$
            String text = line.trim();
            if (text.startsWith("*") && !text.startsWith("*/")) { //$NON-NLS-1$ //$NON-NLS-2$
                text = text.substring(1);
            }
            code.append(text);
        }

        return code.toString().replaceAll("\\s+", ""); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static void ok(Journal aJournal, String aTool, String anArguments, JournalTarget aTarget) {
        aJournal.add(aTool, anArguments, aTarget).setResult(JournalEntry.OK);
    }
}
