/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.RejectedExecutionException;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.debug.core.DebugPlugin;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.swt.widgets.Widget;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.ClosedDialogs;
import de.tools400.iagentbridge.ui.model.DialogAnswers;
import de.tools400.iagentbridge.ui.model.ErrorLogEntry;
import de.tools400.iagentbridge.ui.model.ErrorLogParser;
import de.tools400.iagentbridge.ui.model.LocatorBuilder;
import de.tools400.iagentbridge.ui.model.MessageBoxAnswers;
import de.tools400.iagentbridge.ui.model.Rendering;
import de.tools400.iagentbridge.ui.model.ReplayRunner;
import de.tools400.iagentbridge.ui.model.ReplayStep;
import de.tools400.iagentbridge.ui.model.Scope;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.model.WorkspaceObjects;
import de.tools400.iagentbridge.ui.swt.AbstractScopeFinder;
import de.tools400.iagentbridge.ui.swt.NativeMenus;
import de.tools400.iagentbridge.ui.swt.OpenDialogs;
import de.tools400.iagentbridge.ui.swt.RememberedDialogState;
import de.tools400.iagentbridge.ui.swt.RenderingReader;
import de.tools400.iagentbridge.ui.swt.ScopeScanner;
import de.tools400.iagentbridge.ui.swt.ShellPicker;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;
import de.tools400.iagentbridge.ui.swt.WidgetRefs;
import de.tools400.iagentbridge.ui.swt.WorkbenchScopeFinder;

/**
 * The test instance, in which ui_replay plays the steps of scripts: a step
 * waits for its target - its scope and its locator, visible, for an action also
 * enabled - and calls its tool with the reference of the target. Runs in the
 * thread of the server; it reads the widgets in the UI thread.
 */
final class ReplayEnvironment implements ReplayRunner.Environment {

    /**
     * Time, that a look for a target, the snapshot and the closing of the
     * dialogs wait at least for the UI thread, also if the time for them is
     * over
     */
    static final int MIN_UI_SECONDS = 1;

    /** Pause between two looks for a target */
    private static final long POLL_MILLIS = 200;

    private final Display display;
    private final File log;
    private final String language;
    private final Map<String, AbstractUiTool> tools = new HashMap<>();
    private final UiScreenshotTool screenshotTool = new UiScreenshotTool();
    private Set<Shell> shellsBefore = Collections.emptySet();
    private long scriptStart;
    private String hint;
    private String imageCheck;
    private boolean waitFailure;
    /** The script, that played last with this environment */
    private String lastScript;

    /**
     * Creates the environment.
     *
     * @param aDisplay - display of the test instance
     * @param aLog - the error log of the test instance
     * @param aLanguage - language of the test instance
     */
    ReplayEnvironment(Display aDisplay, File aLog, String aLanguage) {
        display = aDisplay;
        log = aLog;
        language = aLanguage;
        for (AbstractUiTool tool : Arrays.asList(new UiClickTool(), new UiTypeTool(), new UiSelectTool(), new UiCheckTool(), new UiKeyTool(),
            new UiMenuTool(), new UiLpexTool(), new UiCommandTool(), new UiResizeTool(), new UiDropTool(), new UiWaitTool(), new UiExpectTool(),
            new UiFileDialogTool(), new UiMessageBoxTool(), screenshotTool)) {
            tools.put(tool.getName(), tool);
        }
    }

    /**
     * Tells, whether the environment can play a step of a tool.
     *
     * @param aTool - name of the tool, e.g. ui_click
     * @return <code>true</code>, if it has the tool
     */
    boolean knows(String aTool) {
        return tools.containsKey(aTool);
    }

    @Override
    public String getLanguage() {
        return language;
    }

    @Override
    public Rendering getRendering() {
        return ui(AbstractUiTool.UI_TIMEOUT_SECONDS, () -> RenderingReader.read(display));
    }

    @Override
    public long currentMillis() {
        return System.currentTimeMillis();
    }

    @Override
    public void beginScript() {
        scriptStart = System.currentTimeMillis();
        shellsBefore = ui(AbstractUiTool.UI_TIMEOUT_SECONDS, () -> {
            Set<Shell> shells = Collections.newSetFromMap(new IdentityHashMap<Shell, Boolean>());
            shells.addAll(Arrays.asList(display.getShells()));
            return shells;
        });
        // The late failures stay: the runner names those, that ended after the
        // script before, under that script, and a step of this script those,
        // that end, while it runs.
        AbstractUiTool.getDialogAnswers().clear();
        AbstractUiTool.getMessageBoxAnswers().clear();
    }

    @Override
    public List<String> endScript() {
        List<String> unused = new ArrayList<>();
        for (DialogAnswers.Answer answer : AbstractUiTool.getDialogAnswers().clear()) {
            unused.add(answer.describe());
        }
        for (MessageBoxAnswers.Answer answer : AbstractUiTool.getMessageBoxAnswers().clear()) {
            unused.add("message box " + answer.describe()); //$NON-NLS-1$
        }
        return unused;
    }

    @Override
    public List<String> resetRememberedState() {
        return ui(AbstractUiTool.UI_TIMEOUT_SECONDS, RememberedDialogState::reset);
    }

    @Override
    public WorkspaceObjects listObjects() {

        WorkspaceObjects objects = new WorkspaceObjects();
        List<String> projects = new ArrayList<>();
        for (IProject project : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
            projects.add(project.getName());
        }
        objects.add(WorkspaceObjects.PROJECT, projects);

        List<String> configurations = new ArrayList<>();
        try {
            for (ILaunchConfiguration configuration : DebugPlugin.getDefault().getLaunchManager().getLaunchConfigurations()) {
                configurations.add(configuration.getName());
            }
        } catch (CoreException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
        objects.add(WorkspaceObjects.LAUNCH_CONFIGURATION, configurations);

        List<String> connections = RseConnections.names();
        if (connections != null) {
            objects.add(WorkspaceObjects.CONNECTION, connections);
        }

        return objects;
    }

    @Override
    public String getLastScript() {
        return lastScript;
    }

    @Override
    public void setLastScript(String aName) {
        lastScript = aName;
    }

    @Override
    public String runStep(ReplayStep aStep, long aWaitMillis) throws Exception {
        hint = null;
        imageCheck = null;
        waitFailure = false;
        try {
            return play(aStep, aWaitMillis);
        } catch (IllegalArgumentException | InterruptedException | UiThreadBusyException | RejectedExecutionException e) {
            // An argument error, the end of the run, a busy UI thread or the
            // end of the workbench: the result of the step tells it.
            throw e;
        } catch (Exception | LinkageError e) {
            // The runner reports it as the failure of the step; the error log
            // keeps its stack trace, as for a tool, that is called directly.
            AbstractUiTool.logError("The step " + aStep.describe() + " of ui_replay failed unexpectedly.", e); //$NON-NLS-1$ //$NON-NLS-2$
            throw e;
        }
    }

    private String play(ReplayStep aStep, long aWaitMillis) throws Exception {

        long deadline = System.currentTimeMillis() + aWaitMillis;
        String ref = null;
        boolean shellMissing = false;
        if (aStep.getLocator() != null) {
            Look look = poll(deadline, () -> locate(aStep.getScope(), aStep.getLocator(), aStep.getItem(), aStep.getRow(), aStep.isActing()));
            if (!look.found) {
                waitFailure = !look.fatal;
                return look.reason + (look.fatal ? "" : " after " + seconds(aWaitMillis) + " s."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
            ref = look.ref;
        } else if (aStep.getScope() != null) {
            Look look = poll(deadline, () -> activeShell(aStep.getScope()));
            if (!look.found) {
                waitFailure = true;
                return look.reason + " after " + seconds(aWaitMillis) + " s."; //$NON-NLS-1$ //$NON-NLS-2$
            }
        } else if (UiToolNames.EXPECT.equals(aStep.getTool())) {
            // A check of a shell waits for it like a step for its target; then
            // ui_expect reports, whether it is met.
            shellMissing = !poll(deadline, () -> shellCondition(aStep)).found;
        }

        // The target of a drop, like the target of the step.
        String dropTargetRef = null;
        ReplayStep.Location dropTarget = aStep.getDropTarget();
        if (dropTarget != null) {
            Look look = poll(deadline, () -> locate(dropTarget.getScope(), dropTarget.getLocator(), dropTarget.getItem(), dropTarget.getRow(), true));
            if (!look.found) {
                waitFailure = !look.fatal;
                return "target: " + look.reason + (look.fatal ? "" : " after " + seconds(aWaitMillis) + " s."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            }
            dropTargetRef = look.ref;
        }

        // The widgets of the marks of an image, like targets.
        List<String> markRefs = null;
        if (!aStep.getMarks().isEmpty()) {
            markRefs = new ArrayList<>();
            for (ReplayStep.Mark mark : aStep.getMarks()) {
                Look look = poll(deadline, () -> locate(mark.getScope(), mark.getLocator(), mark.getItem(), mark.getRow(), false));
                if (!look.found) {
                    waitFailure = !look.fatal;
                    return "mark: " + look.reason + (look.fatal ? "" : " after " + seconds(aWaitMillis) + " s."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                }
                markRefs.add(look.ref);
            }
        }

        // A late failure of the action of the step before.
        String earlier = AbstractUiTool.takePendingFailures();
        if (!earlier.isEmpty()) {
            return earlier.trim();
        }

        JsonObject arguments = aStep.toArguments(ref, markRefs, dropTargetRef);
        McpToolResult result;
        if (aStep.isScreenshot()) {
            // E.g. that the screen limits the size of the shell: no failure,
            // but the report names it, like the result of the comparison of
            // an image with its file ('screenshots': 'check').
            result = screenshotTool.execute(arguments, aHint -> hint = aHint, aCheck -> imageCheck = aCheck);
        } else {
            result = tools.get(aStep.getTool()).executeInTestInstance(arguments);
        }
        if (!result.isError()) {
            return null;
        }
        // A check, whose shell did not come, or a wait, whose condition was
        // not met in time or whose checks the busy UI thread did not take,
        // failed, because the wait ended.
        waitFailure = shellMissing
            || UiToolNames.WAIT.equals(aStep.getTool()) && (UiWaitTool.isTimedOut(result.getText()) || UiWaitTool.isBusy(result.getText()));

        return result.getText();
    }

    @Override
    public boolean isWaitFailure() {
        return waitFailure;
    }

    @Override
    public String takeHint() {
        String taken = hint;
        hint = null;
        return taken;
    }

    @Override
    public String takeImageCheck() {
        String taken = imageCheck;
        imageCheck = null;
        return taken;
    }

    @Override
    public List<String> newErrors() {

        List<String> errors = new ArrayList<>();
        try {
            for (ErrorLogEntry entry : ErrorLogParser.parse(UiErrorLogTool.read(log))) {
                if (entry.getSeverity() == IStatus.ERROR && entry.getTime() >= scriptStart) {
                    errors.add(entry.getPlugin() + ": " + entry.getMessage()); //$NON-NLS-1$
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        String earlier = AbstractUiTool.takePendingFailures();
        for (String line : earlier.split("\n")) { //$NON-NLS-1$
            if (!line.trim().isEmpty()) {
                errors.add(line.trim());
            }
        }

        return errors;
    }

    @Override
    public String takePendingFailures() {
        return AbstractUiTool.takePendingFailures();
    }

    @Override
    public ClosedDialogs closeDialogs(long aTimeoutMillis) {

        Set<Shell> before = shellsBefore;
        ClosedDialogs dialogs;
        try {
            // The native menu first: every action of the next script is
            // refused, while it is open, and a menu of a dialog, that closed
            // first, would vanish without Hide (measured with the SWT of RDi
            // 9.6).
            dialogs = ui(uiSeconds(aTimeoutMillis), () -> {
                Menu menu = NativeMenus.open(display);
                String items = menu == null ? null : NativeMenus.describe(display);
                boolean menuClosed = menu == null || NativeMenus.close(menu);
                return OpenDialogs.closeOpenedSince(display, before).withNativeMenu(items, menuClosed);
            });
        } catch (RuntimeException | LinkageError e) {
            logUnexpected("The dialogs of a script of ui_replay could not be closed.", e); //$NON-NLS-1$
            throw e;
        }
        // The result names the exception, the error log keeps its stack trace.
        for (ClosedDialogs.Failure failure : dialogs.getFailures()) {
            AbstractUiTool.logError("The dialog \"" + failure.getTitle() + "\" could not be closed after a script of ui_replay.", //$NON-NLS-1$ //$NON-NLS-2$
                failure.getException());
        }

        return dialogs;
    }

    @Override
    public String snapshot(long aTimeoutMillis) {
        try {
            return ui(uiSeconds(aTimeoutMillis), () -> Snapshots.take(display, null, null).write(Snapshots.DEFAULT_MAX_NODES, false));
        } catch (RuntimeException | LinkageError e) {
            logUnexpected("The snapshot after a failed step of ui_replay could not be taken.", e); //$NON-NLS-1$
            throw e;
        }
    }

    /**
     * Writes an unexpected exception of the closing of the dialogs or of the
     * snapshot with its stack trace to the error log; the runner names it in
     * the result. A busy UI thread, an interrupt and the end of the workbench
     * are states, that the result names, no errors.
     */
    private static void logUnexpected(String aMessage, Throwable aThrowable) {

        Throwable cause = aThrowable.getCause();
        if (aThrowable instanceof RejectedExecutionException || cause instanceof UiThreadBusyException || cause instanceof InterruptedException) {
            return;
        }

        AbstractUiTool.logError(aMessage, aThrowable);
    }

    /**
     * Returns the time, that a look for a target, the snapshot or the closing
     * of the dialogs waits for the UI thread: the time, that is left for it, in
     * whole seconds, rounded up, at least {@link #MIN_UI_SECONDS}, at most
     * {@link AbstractUiTool#UI_TIMEOUT_SECONDS}.
     *
     * @param aMillis - the time, that is left
     * @return seconds
     */
    static int uiSeconds(long aMillis) {
        long seconds = (Math.max(0, aMillis) + 999) / 1000;
        return (int)Math.min(AbstractUiTool.UI_TIMEOUT_SECONDS, Math.max(MIN_UI_SECONDS, seconds));
    }

    /**
     * Looks for the target of a step or a mark: the root of its scope, the
     * widget of its locator, the tree item or the row. Runs in the UI thread.
     *
     * @param aScope - the scope
     * @param aLocator - the locator in the scope
     * @param anItem - the texts of a tree item, or <code>null</code>
     * @param aRow - the text of the first column of a row, or <code>null</code>
     * @param anActing - <code>true</code>, if the target must be enabled
     */
    private static Look locate(Scope aScope, String aLocator, List<String> anItem, String aRow, boolean anActing) {

        Control root = new WorkbenchScopeFinder().findRoot(aScope, aLocator);
        if (root == null || !root.isVisible()) {
            return Look.notYet(notOpen(aScope, aLocator));
        }

        Widget widget;
        try {
            widget = ScopeScanner.scan(aScope, root).find(aLocator);
        } catch (IllegalArgumentException e) {
            return Look.fatal(e.getMessage());
        }
        if (widget == null) {
            return Look.notYet(aLocator + " not found in " + aScope.getText()); //$NON-NLS-1$
        }

        Widget target = widget;
        if (anItem != null) {
            if (!(widget instanceof Tree)) {
                return Look.fatal(aLocator + " in " + aScope.getText() + " is no tree, but the step names an item."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            target = findItem((Tree)widget, anItem);
            if (target == null) {
                return Look.notYet("item " + anItem + " not found in " + aLocator + " in " + aScope.getText()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
        } else if (aRow != null) {
            if (!(widget instanceof Table)) {
                return Look.fatal(aLocator + " in " + aScope.getText() + " is no table, but the step names a row."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            target = findRow((Table)widget, aRow);
            if (target == null) {
                return Look.notYet("row \"" + aRow + "\" not found in " + aLocator + " in " + aScope.getText()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
        }

        if (anActing && !isEnabled(target)) {
            return Look.notYet(aLocator + " in " + aScope.getText() + " is not enabled"); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return Look.found(WidgetRefs.of(target));
    }

    /**
     * Returns why the root of a locator is not there: its scope is not open, or
     * no tool item shows the view menu of the view - E4 shows it only for the
     * selected view of a part stack, whose view menu has visible items.
     *
     * @param aScope - the scope
     * @param aLocator - the locator
     * @return text without a period
     */
    static String notOpen(Scope aScope, String aLocator) {
        if (aScope.getKind() == Scope.Kind.VIEW_TOOLBAR && LocatorBuilder.isViewMenu(aLocator)) {
            return "the tool item " + aLocator.trim() + " of " + aScope.getText() //$NON-NLS-1$ //$NON-NLS-2$
                + " is not shown - its view is not open or not the selected view of its stack, or it has no view menu now"; //$NON-NLS-1$
        }
        return aScope.getText() + " is not open"; //$NON-NLS-1$
    }

    /**
     * Looks, whether the shell of a scope is the active shell: a step without
     * target, e.g. ESC or a menu of the menu bar, acts on it. Runs in the UI
     * thread.
     */
    private Look activeShell(Scope aScope) {

        WorkbenchScopeFinder finder = new WorkbenchScopeFinder();
        Shell active = ShellPicker.activeShell(display);
        if (aScope.getKind() == Scope.Kind.SHELL) {
            if (active != null && !finder.isWindow(active) && aScope.getArgument().equals(active.getText())) {
                return Look.found(null);
            }
            return Look.notYet("the shell \"" + aScope.getArgument() + "\" is not active" + activeText(active)); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (active != null && finder.isWindow(active)) {
            return Look.found(null);
        }
        return Look.notYet("the window of the workbench is not active" + activeText(active)); //$NON-NLS-1$
    }

    /**
     * Looks, whether the shell of a step of ui_expect is open or gone. Runs in
     * the UI thread.
     */
    private Look shellCondition(ReplayStep aStep) {

        JsonElement shell = aStep.toArguments(null).get("shell"); //$NON-NLS-1$
        JsonElement gone = aStep.toArguments(null).get("gone"); //$NON-NLS-1$
        if (shell != null && shell.isJsonPrimitive()) {
            return UiWaitTool.findShell(display, shell.getAsString().trim()) != null ? Look.found(null) : Look.notYet(null);
        }
        if (gone != null && gone.isJsonPrimitive()) {
            return UiWaitTool.findShell(display, gone.getAsString().trim()) == null ? Look.found(null) : Look.notYet(null);
        }
        return Look.found(null);
    }

    private static String activeText(Shell anActive) {
        return anActive == null ? " (no shell is active)" : " (active: \"" + anActive.getText() + "\")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static TreeItem findItem(Tree aTree, List<String> aPath) {

        TreeItem[] items = aTree.getItems();
        TreeItem current = null;
        for (String text : aPath) {
            current = null;
            for (TreeItem item : items) {
                if (text.equals(item.getText())) {
                    current = item;
                    break;
                }
            }
            if (current == null) {
                return null;
            }
            items = current.getItems();
        }

        return current;
    }

    private static TableItem findRow(Table aTable, String aText) {
        for (TableItem item : aTable.getItems()) {
            if (aText.equals(item.getText())) {
                return item;
            }
        }
        return null;
    }

    private static boolean isEnabled(Widget aTarget) {
        if (aTarget instanceof ToolItem) {
            return ((ToolItem)aTarget).isEnabled() && ((ToolItem)aTarget).getParent().isEnabled();
        }
        Control control = AbstractScopeFinder.controlOf(aTarget);
        return control != null && control.isEnabled();
    }

    /**
     * Looks in the UI thread until found, a fatal reason or the deadline, with
     * a pause between the looks outside of the UI thread. A look waits for the
     * UI thread no longer than the time, that is left until the deadline, but
     * at least {@link #MIN_UI_SECONDS}; a look, that the busy UI thread does
     * not take in that time, found nothing yet, so that the wait ends at the
     * deadline like any other wait for a target.
     */
    private Look poll(long aDeadline, Callable<Look> aLook) throws Exception {

        while (true) {
            Look look;
            try {
                look = UiThread.read(display, uiSeconds(aDeadline - System.currentTimeMillis()), aLook);
            } catch (UiThreadBusyException e) {
                look = Look.notYet(e.getMessage());
            }
            long remaining = aDeadline - System.currentTimeMillis();
            if (look.found || look.fatal || remaining <= 0) {
                return look;
            }
            Thread.sleep(Math.min(POLL_MILLIS, remaining));
        }
    }

    private <T> T ui(int aSeconds, Callable<T> aCallable) {
        try {
            return UiThread.read(display, aSeconds, aCallable);
        } catch (RuntimeException e) {
            throw e;
        } catch (InterruptedException e) {
            // The runner ends the run, when the thread is interrupted.
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e.getMessage(), e);
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    private static String seconds(long aMillis) {
        return String.format(Locale.ROOT, "%.1f", Double.valueOf(aMillis / 1000.0)); //$NON-NLS-1$
    }

    /**
     * The result of one look for a target.
     */
    private static final class Look {

        private final boolean found;
        private final boolean fatal;
        private final String ref;
        private final String reason;

        private Look(boolean aFound, boolean aFatal, String aRef, String aReason) {
            found = aFound;
            fatal = aFatal;
            ref = aRef;
            reason = aReason;
        }

        static Look found(String aRef) {
            return new Look(true, false, aRef, null);
        }

        static Look notYet(String aReason) {
            return new Look(false, false, null, aReason);
        }

        static Look fatal(String aReason) {
            return new Look(false, true, null, aReason);
        }
    }
}
