/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tests;

import org.junit.runner.RunWith;

import de.tools400.iagentbridge.ui.testrunner.UiScriptFolder;
import de.tools400.iagentbridge.ui.testrunner.UiScriptRunner;

/**
 * Plays the scripts of the folder ui-scripts, one test per script. Run it as
 * JUnit Plug-in Test with the launch configuration 'iAgentBridge UI Tests (de)'
 * of the project 'iAgentBridge Launches (RDi 9.6)', '(RDi 9.8)' or '(RDi 9.9)'
 * of the version of RDi, that runs the test.
 */
@RunWith(UiScriptRunner.class)
@UiScriptFolder("ui-scripts")
public class UiScriptsTest {
}
