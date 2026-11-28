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
import static org.junit.Assert.fail;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.Scope;

/**
 * The scope of a locator is written as the object of SWTBot 3.1.0, on which the
 * method of the locator is called, e.g.
 * <code>shell("Preferences").bot()</code>.
 */
public class ScopeTest {

    @Test
    public void testText() {
        assertEquals("shell(\"Preferences\").bot()", Scope.shell("Preferences").getText());
        assertEquals("viewById(\"org.eclipse.ui.navigator.ProjectExplorer\").bot()",
            Scope.view("org.eclipse.ui.navigator.ProjectExplorer").getText());
        assertEquals("viewById(\"org.eclipse.rse.ui.view.systemView\")", Scope.viewToolBar("org.eclipse.rse.ui.view.systemView").getText());
        assertEquals("editorByTitle(\"hello.rpgle\").bot()", Scope.editor("hello.rpgle").getText());
        assertEquals("workbench()", Scope.workbench().getText());
    }

    @Test
    public void testText_escapes() {
        assertEquals("shell(\"Say \\\"Hi\\\" \\\\ now\").bot()", Scope.shell("Say \"Hi\" \\ now").getText());
        assertEquals("editorByTitle(\"a.bot()\").bot()", Scope.editor("a.bot()").getText());
    }

    @Test
    public void testKindAndArgument() {
        assertEquals(Scope.Kind.SHELL, Scope.shell("Preferences").getKind());
        assertEquals("Preferences", Scope.shell("Preferences").getArgument());
        assertEquals(Scope.Kind.VIEW, Scope.view("v").getKind());
        assertEquals(Scope.Kind.VIEW_TOOLBAR, Scope.viewToolBar("v").getKind());
        assertEquals(Scope.Kind.EDITOR, Scope.editor("e").getKind());
        assertEquals(Scope.Kind.WORKBENCH, Scope.workbench().getKind());
        assertEquals(null, Scope.workbench().getArgument());
    }

    @Test
    public void testParse_roundTrip() {
        for (Scope scope : new Scope[] { Scope.shell("Preferences"), Scope.shell("Say \"Hi\" \\ now"), Scope.view("org.eclipse.ui.views.ProblemView"),
            Scope.viewToolBar("org.eclipse.ui.views.ProblemView"), Scope.editor("a.bot()"), Scope.editor("hello.rpgle"), Scope.workbench() }) {
            Scope parsed = Scope.parse(scope.getText());
            assertEquals(scope.getText(), scope, parsed);
            assertEquals(scope.getText(), scope.getKind(), parsed.getKind());
            assertEquals(scope.getText(), scope.getArgument(), parsed.getArgument());
        }
    }

    @Test
    public void testParse_blanks() {
        assertEquals(Scope.shell("Preferences"), Scope.parse(" shell( \"Preferences\" ).bot() "));
    }

    @Test
    public void testParse_invalid() {
        for (String text : new String[] { "shell(\"t\")", "editorByTitle(\"t\")", "workbench().bot()", "viewById(\"a\", 1).bot()",
            "viewById(\"a\", 1)", "foo(\"x\").bot()", "shell().bot()", "viewById()", "workbench(\"x\")", "viewById(\"x\").bot",
            "shell(\"t\").bot().bot()", "button(\"OK\")", "", "shell" }) {
            try {
                Scope.parse(text);
                fail("accepted: " + text);
            } catch (IllegalArgumentException e) {
                assertEquals("'" + text + "' is no scope of the UI tools.", e.getMessage());
            }
        }
    }

    @Test
    public void testEquals() {
        assertEquals(Scope.view("v"), Scope.view("v"));
        assertEquals(Scope.view("v").hashCode(), Scope.view("v").hashCode());
        assertEquals(Scope.workbench(), Scope.workbench());
        assertFalse(Scope.view("v").equals(Scope.viewToolBar("v")));
        assertFalse(Scope.view("v").equals(Scope.view("w")));
        assertFalse(Scope.shell("v").equals(null));
    }
}
