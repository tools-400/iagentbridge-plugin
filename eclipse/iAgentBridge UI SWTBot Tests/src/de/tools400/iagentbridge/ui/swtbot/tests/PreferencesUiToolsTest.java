/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swtbot.tests;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.eclipse.core.commands.Command;
import org.eclipse.core.commands.ParameterizedCommand;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.swt.finder.SWTBot;
import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;
import org.eclipse.swtbot.swt.finder.results.VoidResult;
import org.eclipse.swtbot.swt.finder.results.WidgetResult;
import org.eclipse.swtbot.swt.finder.waits.Conditions;
import org.eclipse.swtbot.swt.finder.waits.DefaultCondition;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotButton;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotTree;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotTreeItem;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.ICommandService;
import org.eclipse.ui.handlers.IHandlerService;
import org.junit.Test;

/**
 * The flow of the script ui-scripts/preferences-ui-tools.json of the project
 * 'iAgentBridge UI Tests' as SWTBot 3.1.0 test, made with ui_journal and the
 * format 'swtbot' from the same flow in the test instance (de): the page
 * UI-Tools of the preferences applies 'Im Vordergrund', 'Standardwerte
 * wiederherstellen' sets 'Im Hintergrund' again, ENTER closes the dialog with
 * OK. Each step checks both radio buttons; the spinner of the group 'Bilder'
 * shows the default space after the last tab. Plain SWTBot, the JUnit runner;
 * it takes the focus: run it with the launch configuration 'iAgentBridge UI
 * SWTBot Tests (de)' of the project 'iAgentBridge Launches (RDi 9.6)' only,
 * when nobody works at the computer.
 */
public class PreferencesUiToolsTest {

    /**
     * Executes a command like ui_command, asynchronously, because it may open a
     * modal dialog. The parameters are pairs of ID and value. An error goes to
     * the error log of the test instance.
     */
    private static void command(final String anId, final String... aParameters) {
        UIThreadRunnable.asyncExec(new VoidResult() {
            @Override
            public void run() {
                IWorkbench workbench = PlatformUI.getWorkbench();
                IWorkbenchWindow window = workbench.getActiveWorkbenchWindow();
                if (window == null) {
                    window = workbench.getWorkbenchWindows()[0];
                }
                Command command = window.getService(ICommandService.class).getCommand(anId);
                Map<String, String> parameters = new HashMap<>();
                for (int i = 0; i + 1 < aParameters.length; i += 2) {
                    parameters.put(aParameters[i], aParameters[i + 1]);
                }
                try {
                    window.getService(IHandlerService.class).executeCommand(
                        parameters.isEmpty() ? new ParameterizedCommand(command, null) : ParameterizedCommand.generateCommand(command, parameters),
                        null);
                } catch (Exception e) {
                    throw new IllegalStateException("The command " + anId + " failed.", e);
                }
            }
        });
    }

    /**
     * Returns a tree item by its texts from the root, like ui_select: expands
     * the items on the way and waits for each next item, as viewers create
     * children later.
     */
    private static SWTBotTreeItem treeItem(SWTBotTree aTree, String... aPath) {
        SWTBotTreeItem item = aTree.getTreeItem(aPath[0]);
        for (int i = 1; i < aPath.length; i++) {
            item.expand();
            new SWTBot().waitUntil(Conditions.treeItemHasNode(item, aPath[i]));
            item = item.getNode(aPath[i]);
        }
        return item;
    }

    /**
     * Returns the default button of a shell, which ENTER clicks, like ui_key
     * ENTER: its text differs between the versions of RDi.
     */
    private static SWTBotButton defaultButton(final SWTBotShell aShell) {
        Button button = UIThreadRunnable.syncExec(new WidgetResult<Button>() {
            @Override
            public Button run() {
                return aShell.widget.getDefaultButton();
            }
        });
        assertNotNull("The shell " + aShell.getText() + " has no default button.", button);
        return new SWTBotButton(button);
    }

    /**
     * Waits like ui_wait and ui_expect with 'shell' (anOpen true) or 'gone'
     * (false), until a visible shell with the title is open or none is:
     * Conditions.waitForShell() counts a hidden shell, too.
     */
    private static void waitForShell(final String aTitle, final boolean anOpen, long aTimeout) {
        final SWTBot bot = new SWTBot();
        bot.waitUntil(new DefaultCondition() {
            @Override
            public boolean test() {
                for (SWTBotShell shell : bot.shells()) {
                    if (shell.isVisible() && aTitle.equals(shell.getText())) {
                        return anOpen;
                    }
                }
                return !anOpen;
            }

            @Override
            public String getFailureMessage() {
                return "The shell \"" + aTitle + (anOpen ? "\" did not open." : "\" did not close.");
            }
        }, aTimeout);
    }

    @Test
    public void testUiToolsPage() {
        SWTWorkbenchBot bot = new SWTWorkbenchBot();
        // #4 ui_command
        command("org.eclipse.ui.window.preferences");
        // #5 ui_wait
        waitForShell("Benutzervorgaben", true, 15000);
        // #6 ui_select
        treeItem(bot.shell("Benutzervorgaben").bot().tree(), "iAgentBridge", "UI-Tools").select();
        // #7 ui_expect
        assertTrue(bot.shell("Benutzervorgaben").bot().radio("Im Hintergrund: hinter alle anderen Fenster legen (sie flackern kurz)").isSelected());
        // The group 'Bilder' (plan of the size of dialogs for images)
        assertEquals(80, bot.shell("Benutzervorgaben").bot().spinnerWithLabel("Abstand nach dem letzten Reiter (Pixel):").getSelection());
        // #8 ui_check
        bot.shell("Benutzervorgaben").bot().radio("Im Vordergrund: über den anderen Fenstern liegen lassen").click();
        // #9 ui_click
        bot.shell("Benutzervorgaben").bot().button("Anwenden").click();
        // #10 ui_expect
        assertTrue(bot.shell("Benutzervorgaben").bot().radio("Im Vordergrund: über den anderen Fenstern liegen lassen").isSelected());
        // #11 ui_expect
        assertFalse(bot.shell("Benutzervorgaben").bot().radio("Im Hintergrund: hinter alle anderen Fenster legen (sie flackern kurz)").isSelected());
        // #12 ui_click
        bot.shell("Benutzervorgaben").bot().button("Standardwerte wiederherstellen").click();
        // #13 ui_expect
        assertTrue(bot.shell("Benutzervorgaben").bot().radio("Im Hintergrund: hinter alle anderen Fenster legen (sie flackern kurz)").isSelected());
        // #14 ui_expect
        assertFalse(bot.shell("Benutzervorgaben").bot().radio("Im Vordergrund: über den anderen Fenstern liegen lassen").isSelected());
        // #15 ui_key
        defaultButton(bot.shell("Benutzervorgaben")).click();
        // #16 ui_expect
        waitForShell("Benutzervorgaben", false, 10000);
    }
}
