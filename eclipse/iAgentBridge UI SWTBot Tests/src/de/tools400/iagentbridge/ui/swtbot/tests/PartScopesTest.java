/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swtbot.tests;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.swt.widgets.Widget;
import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.eclipse.finder.widgets.SWTBotView;
import org.eclipse.swtbot.swt.finder.SWTBot;
import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;
import org.eclipse.swtbot.swt.finder.matchers.WidgetMatcherFactory;
import org.eclipse.swtbot.swt.finder.results.Result;
import org.eclipse.swtbot.swt.finder.widgets.AbstractSWTBot;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.junit.BeforeClass;
import org.junit.Test;

import de.tools400.iagentbridge.ui.model.Scope;
import de.tools400.iagentbridge.ui.model.ScopeEntry;
import de.tools400.iagentbridge.ui.swt.ScopeScanner;
import de.tools400.iagentbridge.ui.swt.WorkbenchScopeFinder;

/**
 * In a view and in an editor the resolver of ui_replay finds with every
 * locator, that the UI tools give a widget, the same widget as SWTBot 3.1.0
 * with that locator in <code>viewById(…).bot()</code> and
 * <code>editorByTitle(…).bot()</code>; the methods of a view find the items of
 * its tool bar. Unlike the SWTBot code of ui_journal it uses the scopes of the
 * UI plug-in (x-friends). Takes the focus like every SWTBot test: run it with
 * the launch configuration 'iAgentBridge UI SWTBot Tests (de)' of the project
 * 'iAgentBridge Launches (RDi 9.6)' only, when nobody works at the computer.
 */
public class PartScopesTest {

    private static final String PROBLEMS = "org.eclipse.ui.views.ProblemView"; //$NON-NLS-1$
    private static final String PROJECT_EXPLORER = "org.eclipse.ui.navigator.ProjectExplorer"; //$NON-NLS-1$
    private static final String PROJECT = "part-scopes"; //$NON-NLS-1$
    private static final String FILE = "hello.txt"; //$NON-NLS-1$
    private static final String REPORT = "part-scopes-report.txt"; //$NON-NLS-1$

    /** A locator: method, optional text as Java literal, optional index */
    private static final Pattern LOCATOR = Pattern.compile("(\\w+)\\((?:\"((?:[^\"\\\\]|\\\\.)*)\")?(?:,?\\s*(\\d+))?\\)"); //$NON-NLS-1$

    private static SWTWorkbenchBot bot;

    @BeforeClass
    public static void openParts() throws Exception {

        bot = new SWTWorkbenchBot();
        IProject project = ResourcesPlugin.getWorkspace().getRoot().getProject(PROJECT);
        if (!project.exists()) {
            project.create(null);
        }
        project.open(null);
        final IFile file = project.getFile(FILE);
        if (!file.exists()) {
            file.create(new ByteArrayInputStream("Hello\n".getBytes(StandardCharsets.UTF_8)), true, null); //$NON-NLS-1$
        }

        UIThreadRunnable.syncExec(new Result<Object>() {
            @Override
            public Object run() {
                IWorkbenchPage page = PlatformUI.getWorkbench().getWorkbenchWindows()[0].getActivePage();
                try {
                    page.showView(PROJECT_EXPLORER);
                    page.showView(PROBLEMS);
                    IDE.openEditor(page, file);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                return null;
            }
        });
    }

    @Test
    public void testView_problems() {
        show(PROBLEMS);
        compare(Scope.view(PROBLEMS), bot.viewById(PROBLEMS).bot());
    }

    @Test
    public void testView_projectExplorer() {
        show(PROJECT_EXPLORER);
        compare(Scope.view(PROJECT_EXPLORER), bot.viewById(PROJECT_EXPLORER).bot());
    }

    @Test
    public void testEditor() {
        compare(Scope.editor(FILE), bot.editorByTitle(FILE).bot());
    }

    /**
     * The items of the tool bar of a view: SWTBot finds them with the methods
     * of the view, by their tooltip; an item without tooltip in front of one
     * (e.g. a separator) is the question of F18.
     */
    @Test
    public void testViewToolBar_projectExplorer() {

        show(PROJECT_EXPLORER);
        Scope scope = Scope.viewToolBar(PROJECT_EXPLORER);
        List<String> mismatches = new ArrayList<String>();
        Map<String, Widget> locators = locators(scope, mismatches);
        assertTrue("no locator in " + scope + " " + mismatches, !locators.isEmpty()); //$NON-NLS-1$ //$NON-NLS-2$

        SWTBotView view = bot.viewById(PROJECT_EXPLORER);
        for (Map.Entry<String, Widget> locator : locators.entrySet()) {
            Matcher call = parse(locator.getKey());
            try {
                Object found = SWTBotView.class.getMethod(call.group(1), String.class).invoke(view, unescape(call.group(2)));
                check(mismatches, locator.getKey(), locator.getValue(), ((AbstractSWTBot<?>)found).widget);
            } catch (Exception e) {
                mismatches.add(locator.getKey() + ": SWTBot failed: " + cause(e)); //$NON-NLS-1$
            }
        }

        report("PartScopesTest " + scope + ": items " + toolItems(scope) + ", compared " + locators.keySet()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(new ArrayList<String>(), mismatches);
    }

    /**
     * Compares, for every widget of a scope with a locator, the widget, that
     * the resolver of ui_replay finds, and the one, that SWTBot finds, with the
     * widget, that has the locator.
     */
    private static void compare(Scope aScope, SWTBot aBot) {

        List<String> mismatches = new ArrayList<String>();
        Map<String, Widget> locators = locators(aScope, mismatches);
        assertTrue("no locator in " + aScope + " " + mismatches, !locators.isEmpty()); //$NON-NLS-1$ //$NON-NLS-2$

        for (Map.Entry<String, Widget> locator : locators.entrySet()) {
            Matcher call = parse(locator.getKey());
            String method = call.group(1);
            String text = call.group(2) == null ? null : unescape(call.group(2));
            int index = call.group(3) == null ? 0 : Integer.parseInt(call.group(3));
            try {
                Widget found;
                if ("withId".equals(method)) { //$NON-NLS-1$
                    found = aBot.widget(WidgetMatcherFactory.withId(text), index);
                } else if (text != null && call.group(3) != null) {
                    found = ((AbstractSWTBot<?>)SWTBot.class.getMethod(method, String.class, int.class).invoke(aBot, text,
                        Integer.valueOf(index))).widget;
                } else if (text != null) {
                    found = ((AbstractSWTBot<?>)SWTBot.class.getMethod(method, String.class).invoke(aBot, text)).widget;
                } else if (call.group(3) != null) {
                    found = ((AbstractSWTBot<?>)SWTBot.class.getMethod(method, int.class).invoke(aBot, Integer.valueOf(index))).widget;
                } else {
                    found = ((AbstractSWTBot<?>)SWTBot.class.getMethod(method).invoke(aBot)).widget;
                }
                check(mismatches, locator.getKey(), locator.getValue(), found);
            } catch (Exception e) {
                mismatches.add(locator.getKey() + ": SWTBot failed: " + cause(e)); //$NON-NLS-1$
            }
        }

        report("PartScopesTest " + aScope + ": compared " + locators.keySet() + (mismatches.isEmpty() ? "" : ", mismatches " + mismatches)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals(new ArrayList<String>(), mismatches);
    }

    private static void check(List<String> aMismatches, String aLocator, Widget anExpected, Widget aFound) {
        if (aFound != anExpected) {
            aMismatches.add(aLocator + ": SWTBot found " + aFound + ", the UI tools mean " + anExpected); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Writes a line to the console and to the file part-scopes-report.txt in
     * the workspace of the test, which stays until the next run.
     */
    private static void report(String aLine) {
        System.out.println(aLine);
        try {
            Files.write(new File(ResourcesPlugin.getWorkspace().getRoot().getLocation().toFile(), REPORT).toPath(),
                (aLine + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND); //$NON-NLS-1$
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Describes the items of the tool bar of a view: style, tooltip and
     * locator, also of the items without locator, e.g. a separator.
     */
    private static List<String> toolItems(final Scope aScope) {
        return UIThreadRunnable.syncExec(new Result<List<String>>() {
            @Override
            public List<String> run() {
                List<String> items = new ArrayList<String>();
                Control root = new WorkbenchScopeFinder().findRoot(aScope);
                if (!(root instanceof ToolBar)) {
                    items.add("no tool bar: " + root); //$NON-NLS-1$
                    return items;
                }
                ScopeScanner scanner = ScopeScanner.scan(aScope, root);
                for (ToolItem item : ((ToolBar)root).getItems()) {
                    ScopeEntry entry = scanner.entryOf(item);
                    String style = (item.getStyle() & SWT.SEPARATOR) != 0 ? "separator" : entry == null ? "?" : entry.getFamily(); //$NON-NLS-1$ //$NON-NLS-2$
                    items.add(style + " tooltip=" + item.getToolTipText() + " locator=" + (entry == null ? null : entry.getLocator())); //$NON-NLS-1$ //$NON-NLS-2$
                }
                return items;
            }
        });
    }

    /**
     * Shows a view without activating it, so that its content is visible.
     */
    private static void show(final String anId) {
        UIThreadRunnable.syncExec(new Result<Object>() {
            @Override
            public Object run() {
                try {
                    PlatformUI.getWorkbench().getWorkbenchWindows()[0].getActivePage().showView(anId, null, IWorkbenchPage.VIEW_VISIBLE);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                return null;
            }
        });
    }

    /**
     * Returns the locators of the widgets of a scope, as the UI tools give
     * them, each with its widget; adds a mismatch, if the resolver of ui_replay
     * finds another widget with a locator.
     */
    private static Map<String, Widget> locators(final Scope aScope, final List<String> aMismatches) {
        return UIThreadRunnable.syncExec(new Result<Map<String, Widget>>() {
            @Override
            public Map<String, Widget> run() {
                Map<String, Widget> locators = new LinkedHashMap<String, Widget>();
                Control root = new WorkbenchScopeFinder().findRoot(aScope);
                if (root == null) {
                    aMismatches.add(aScope + " is not open"); //$NON-NLS-1$
                    return locators;
                }
                ScopeScanner scanner = ScopeScanner.scan(aScope, root);
                for (Widget widget : widgets(root)) {
                    ScopeEntry entry = scanner.entryOf(widget);
                    if (entry != null && entry.getLocator() != null && !entry.getLocator().startsWith("lpex(")) { //$NON-NLS-1$
                        if (scanner.find(entry.getLocator()) != widget) {
                            aMismatches.add(entry.getLocator() + ": the resolver finds another widget"); //$NON-NLS-1$
                        }
                        locators.put(entry.getLocator(), widget);
                    }
                }
                return locators;
            }
        });
    }

    /**
     * Returns the widgets below a control: its children and the items of tool
     * bars and tab folders.
     */
    private static List<Widget> widgets(Control aControl) {
        List<Widget> widgets = new ArrayList<Widget>();
        widgets.add(aControl);
        if (aControl instanceof ToolBar) {
            widgets.addAll(java.util.Arrays.asList(((ToolBar)aControl).getItems()));
        } else if (aControl instanceof CTabFolder) {
            widgets.addAll(java.util.Arrays.asList(((CTabFolder)aControl).getItems()));
        } else if (aControl instanceof TabFolder) {
            widgets.addAll(java.util.Arrays.asList(((TabFolder)aControl).getItems()));
        }
        if (aControl instanceof Composite) {
            for (Control child : ((Composite)aControl).getChildren()) {
                widgets.addAll(widgets(child));
            }
        }
        return widgets;
    }

    private static Matcher parse(String aLocator) {
        Matcher matcher = LOCATOR.matcher(aLocator);
        assertTrue("no locator: " + aLocator, matcher.matches()); //$NON-NLS-1$
        return matcher;
    }

    private static String unescape(String aLiteral) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < aLiteral.length(); i++) {
            char c = aLiteral.charAt(i);
            if (c == '\\' && i + 1 < aLiteral.length()) {
                char e = aLiteral.charAt(++i);
                text.append(e == 'n' ? '\n' : e == 'r' ? '\r' : e == 't' ? '\t' : e);
            } else {
                text.append(c);
            }
        }
        return text.toString();
    }

    private static String cause(Throwable anException) {
        Throwable cause = anException;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.toString();
    }
}
