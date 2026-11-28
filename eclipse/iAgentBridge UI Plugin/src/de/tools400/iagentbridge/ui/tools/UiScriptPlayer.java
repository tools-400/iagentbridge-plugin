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
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.Path;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.URIUtil;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.PlatformUI;
import org.osgi.framework.Bundle;
import org.osgi.framework.FrameworkUtil;

import de.tools400.iagentbridge.ui.model.ReplayRunner;

/**
 * Plays the scripts of ui_journal for the JUnit runner of the scripts (bundle
 * iAgentBridge UI Test Runner) in the RDi, that runs the JUnit Plug-in Test:
 * each script on its own, with the rules of ui_replay. A script, that requires
 * more than the test instance (field 'requires'), is skipped, because nobody
 * signs on there. Runs in the thread of the test, not in the UI thread. The
 * package of this class is exported to the runner only (x-friends).
 */
public final class UiScriptPlayer {

    /**
     * System property, that lets the steps of ui_screenshot write their images:
     * -Diagentbridge.uiScripts.screenshots=true
     */
    public static final String PROPERTY_SCREENSHOTS = "iagentbridge.uiScripts.screenshots"; //$NON-NLS-1$

    /**
     * Time of a script: the runner has no limit of Claude Code, but a script,
     * that hangs, ends
     */
    static final int TIMEOUT_SECONDS = 600;

    /** Time, that a step waits for its target, as in ui_replay */
    static final int WAIT_SECONDS = 10;

    private static final String EXTENSION = ".json"; //$NON-NLS-1$

    private final ReplayRunner.Environment environment;
    private final boolean screenshots;
    /** The late failures, one line per failure with the name of its script */
    private final StringBuilder lateFailures = new StringBuilder();
    /** The name of the script, that played last, or <code>null</code> */
    private String lastPlayed;

    /**
     * Creates the player.
     *
     * @param anEnvironment - the test instance
     * @param aScreenshots - <code>true</code>: the steps of ui_screenshot write
     *        their images
     */
    UiScriptPlayer(ReplayRunner.Environment anEnvironment, boolean aScreenshots) {
        environment = anEnvironment;
        screenshots = aScreenshots;
    }

    /**
     * Creates the player for the workbench of this RDi. The steps of
     * ui_screenshot write their images only with the system property
     * {@link #PROPERTY_SCREENSHOTS}.
     *
     * @return the player
     * @throws IllegalStateException if there is no workbench or the caller runs
     *         in the UI thread, where the steps would wait for themselves
     */
    public static UiScriptPlayer forThisInstance() {

        if (!PlatformUI.isWorkbenchRunning()) {
            throw new IllegalStateException("The scripts need a workbench: run the test class as JUnit Plug-in Test with a product or the " //$NON-NLS-1$
                + "application of the workbench, not headless."); //$NON-NLS-1$
        }
        if (Display.getCurrent() != null) {
            throw new IllegalStateException("The scripts cannot run in the UI thread: clear 'Run in UI thread' on the tab Test of the launch " //$NON-NLS-1$
                + "configuration."); //$NON-NLS-1$
        }

        ReplayEnvironment instance = new ReplayEnvironment(AbstractUiTool.getDisplay(), Platform.getLogFileLocation().toFile(), Platform.getNL());
        return new UiScriptPlayer(instance, isScreenshots(System.getProperty(PROPERTY_SCREENSHOTS)));
    }

    /**
     * Returns whether a value of the system property
     * {@link #PROPERTY_SCREENSHOTS} lets the steps of ui_screenshot write their
     * images.
     *
     * @param aValue - value of the property or <code>null</code>
     * @return <code>true</code> for 'true' in any case
     */
    static boolean isScreenshots(String aValue) {
        return aValue != null && Boolean.TRUE.toString().equalsIgnoreCase(aValue.trim());
    }

    /**
     * Returns the folder of the scripts of a test class: a folder of its
     * bundle.
     *
     * @param aTestClass - the test class
     * @param aPath - path of the folder in the bundle, e.g. 'ui-scripts'
     * @return the folder
     * @throws IllegalArgumentException if the class lies in no bundle or its
     *         bundle has no such folder
     */
    public static File findFolder(Class<?> aTestClass, String aPath) {

        Bundle bundle = FrameworkUtil.getBundle(aTestClass);
        if (bundle == null) {
            throw new IllegalArgumentException("The class " + aTestClass.getName() + " lies in no bundle: run it as JUnit Plug-in Test."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        URL url = FileLocator.find(bundle, new Path(aPath), null);
        if (url == null) {
            throw new IllegalArgumentException("The bundle " + bundle.getSymbolicName() + " has no folder " + aPath + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
        try {
            return URIUtil.toFile(URIUtil.toURI(FileLocator.toFileURL(url)));
        } catch (IOException | URISyntaxException e) {
            throw new IllegalArgumentException("The folder " + aPath + " of the bundle " + bundle.getSymbolicName() + " cannot be read: " + e, e); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
    }

    /**
     * Returns the scripts of a folder: its files *.json by their names,
     * ignoring the case, as ui_replay plays them. Their paths are normalized:
     * the folder of a bundle of the workspace may come with '..', e.g.
     * C:\IBM\RDi_096\..\..\workspaces\...
     *
     * @param aFolder - the folder
     * @return the files
     * @throws IllegalArgumentException if there is no such folder or it has no
     *         scripts
     */
    public static List<File> list(File aFolder) {

        if (!aFolder.isDirectory()) {
            throw new IllegalArgumentException("There is no folder " + aFolder.getPath() + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        File[] files = aFolder.toPath().normalize().toFile()
            .listFiles(aChild -> aChild.isFile() && aChild.getName().toLowerCase(Locale.ROOT).endsWith(EXTENSION));
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("The folder " + aFolder.getPath() + " has no scripts (*" + EXTENSION + ")."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
        List<File> sorted = new ArrayList<File>(Arrays.asList(files));
        Collections.sort(sorted, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

        return sorted;
    }

    /**
     * Plays a script. Runs in the thread of the test, not in the UI thread.
     *
     * @param aScript - the file of the script
     * @return passed, failed or skipped, with the text of the script
     */
    public Result play(File aScript) {

        ReplayRunner runner = ReplayRunner.forTestRunner(environment, TIMEOUT_SECONDS, WAIT_SECONDS, screenshots);
        ReplayRunner.Report report = runner.play(Collections.singletonList(UiReplayTool.read(aScript)));
        // They ended before this script began, after the script, that played
        // last.
        addLateFailures(report.getPendingFailures());
        ReplayRunner.ScriptResult script = report.getScripts().get(0);
        if (script.isPlayed()) {
            lastPlayed = aScript.getName();
        }
        // Those, that ended at the end of the script: JUnit shows the text of
        // a failed script, but not that of a passed one.
        if (script.getKind() == ReplayRunner.ScriptResult.Kind.PASSED) {
            addLateFailures(String.join("\n", script.getLateFailures())); //$NON-NLS-1$
        }

        return Result.of(script);
    }

    /**
     * Returns the late failures of actions, that ended after the end of their
     * script, and forgets them: those, that came before a later script, and
     * those, that came after the last one. Call it after the last script; JUnit
     * has reported the results of the scripts already.
     *
     * @return one line per failure with the name of the script, that played
     *         before it, or an empty text
     */
    public String takeLateFailures() {

        addLateFailures(environment.takePendingFailures());
        if (lateFailures.length() == 0) {
            return ""; //$NON-NLS-1$
        }

        String text = "Late failures of actions, that ended after their script:\n" + lateFailures.substring(0, lateFailures.length() - 1); //$NON-NLS-1$
        lateFailures.setLength(0);

        return text;
    }

    /**
     * Adds late failures to those of the script, that played last.
     */
    private void addLateFailures(String aFailures) {
        for (String failure : aFailures.split("\n")) { //$NON-NLS-1$
            if (!failure.trim().isEmpty()) {
                lateFailures.append("  ").append(lastPlayed == null ? "before the first script" : lastPlayed).append(": ").append(failure.trim()) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                    .append('\n');
            }
        }
    }

    /**
     * The result of a script for JUnit: passed, failed - also a script, that
     * stopped -, or skipped, e.g. a script of another language.
     */
    public static final class Result {

        /**
         * How the script ended for JUnit.
         */
        public enum Kind {
            PASSED,
            FAILED,
            /** JUnit reports it as an assumption, that failed */
            SKIPPED
        }

        private final Kind kind;
        private final String message;

        private Result(Kind aKind, String aMessage) {
            kind = aKind;
            message = aMessage;
        }

        /**
         * Returns the result of a script for JUnit.
         */
        static Result of(ReplayRunner.ScriptResult aScript) {

            Kind kind;
            switch (aScript.getKind()) {
            case PASSED:
                kind = Kind.PASSED;
                break;
            case SKIPPED:
                kind = Kind.SKIPPED;
                break;
            default:
                kind = Kind.FAILED;
            }

            String text = aScript.getText();
            return new Result(kind, text.endsWith("\n") ? text.substring(0, text.length() - 1) : text); //$NON-NLS-1$
        }

        public Kind getKind() {
            return kind;
        }

        /**
         * Returns the text of the script, e.g. the failed step, its reason, the
         * new errors of the error log, the closed dialogs and the snapshot of
         * the active shell.
         *
         * @return text without a line feed at the end
         */
        public String getMessage() {
            return message;
        }
    }
}
