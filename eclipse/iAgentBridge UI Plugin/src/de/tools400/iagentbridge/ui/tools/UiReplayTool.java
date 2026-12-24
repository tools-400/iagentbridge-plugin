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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.eclipse.core.runtime.Platform;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.ReplayRunner;
import de.tools400.iagentbridge.ui.model.UiToolNames;

/**
 * Plays scripts of ui_journal in the test instance: a file, or all files *.json
 * of a folder by their names. Runs in the thread of the server; the steps use
 * the tools of the actions and checks.
 */
public class UiReplayTool extends AbstractUiTool {

    private static final String ARGUMENT_FILE = "file"; //$NON-NLS-1$
    private static final String ARGUMENT_WAIT_SECONDS = "waitSeconds"; //$NON-NLS-1$
    private static final String ARGUMENT_TIMEOUT_SECONDS = "timeoutSeconds"; //$NON-NLS-1$
    private static final String ARGUMENT_SCREENSHOTS = "screenshots"; //$NON-NLS-1$

    /**
     * Value of 'screenshots', with which the images are compared with their
     * files
     */
    private static final String SCREENSHOTS_CHECK = "check"; //$NON-NLS-1$

    private static final String ARGUMENT_ISOLATION = "isolation"; //$NON-NLS-1$

    /** How a caller of ui_replay switches the isolation off */
    static final String ISOLATION_OFF = "\"" + ARGUMENT_ISOLATION + "\": false"; //$NON-NLS-1$ //$NON-NLS-2$

    private static final int DEFAULT_WAIT_SECONDS = 10;
    private static final int MAX_WAIT_SECONDS = 60;
    private static final int DEFAULT_TIMEOUT_SECONDS = 50;
    private static final int MAX_TIMEOUT_SECONDS = 600;

    /**
     * Time, that the answer of the test instance needs on the network, and the
     * work of the call outside of the UI thread and outside of the time of the
     * scripts: the reading of the scripts before that time starts, the reading
     * of the error log after the snapshot of a failure
     */
    private static final int NETWORK_SECONDS = 2;

    /**
     * Time, that the RDi, that forwards the call, waits longer than the
     * scripts. A step, that begins just before the end of the time, looks for
     * its target at most a second longer, then its action has its deadline. A
     * step of ui_wait waits the time, that is left, rounded up to whole
     * seconds, and its checks and its snapshot wait for a busy UI thread at
     * most 10 s longer: it ends earlier than an action. After a failure the
     * snapshot and the closing of the dialogs end some seconds later, the
     * closing gets a minimum on top.
     */
    private static final int FORWARDING_RESERVE_SECONDS = ReplayEnvironment.MIN_UI_SECONDS + AbstractActionTool.ACTION_DEADLINE_SECONDS
        + ReplayRunner.CLEANUP_SECONDS + ReplayRunner.MIN_CLOSING_SECONDS + NETWORK_SECONDS;

    private static final String DESCRIPTION = "Plays scripts of ui_journal in the test instance of RDi: a file, or all files *.json of a " //$NON-NLS-1$
        + "folder by their names. Each step waits up to 'waitSeconds' for its target - scope and locator, visible, for an action also " //$NON-NLS-1$
        + "enabled - and runs its tool; a script ends at its first failing step, and the dialogs, that it opened, are closed like Cancel; " //$NON-NLS-1$
        + "a question, that a dialog asks then, is answered like ESC, so a dialog may stay open, which the result names. " //$NON-NLS-1$
        + "A script, whose steps passed, fails, if the error log has new errors; a script is skipped, if its language is not the one of " //$NON-NLS-1$
        + "the test instance. Returns a line with the counts, then per script: passed, failed with step, reason and snapshot, skipped, " //$NON-NLS-1$
        + "stopped (the time was up or the run was interrupted), or not run; after a failed or stopped script also the dialogs, that " //$NON-NLS-1$
        + "stayed open. The steps are not recorded in the journal. Claude Code ends a call after 60 s, unless the entry of the server " //$NON-NLS-1$
        + "has a \"timeout\" like the one of the command of the preference page iAgentBridge: without it give 'timeoutSeconds' at most " //$NON-NLS-1$
        + "28, because the call may take up to 30 s longer than the scripts; with it up to 600. While the scripts run, the other " //$NON-NLS-1$
        + "calls for this test instance wait up to 30 s and then fail. Steps of ui_screenshot, which write images for the documentation, run only with 'screenshots': true; then a " //$NON-NLS-1$
        + "script with images needs 'language' and 'rendering' (ui_journal writes both) and fails without playing, if the test instance " //$NON-NLS-1$
        + "renders otherwise (SWT, Windows, DPI, theme, font), so that an image looks the same at every run. With 'screenshots': \"check\" " //$NON-NLS-1$
        + "they write nothing, but compare each image with its file pixel by pixel: the script names per image 'same', or 'differs' with " //$NON-NLS-1$
        + "the number and the rectangle of the pixels, that differ, and the widgets, to which they belong. With 'screenshots' the " //$NON-NLS-1$
        + "isolation is on: before each script, that plays, the test instance forgets the page, with which the Preferences and the " //$NON-NLS-1$
        + "Properties open ('reset: ... left by <script>'), and after it the result names the projects, launch configurations and " //$NON-NLS-1$
        + "connections, that it left behind, new or missing ('left behind: ...'); nothing is deleted. 'isolation': false switches it " //$NON-NLS-1$
        + "off, only as a way out, if a reset fails in an RDi, and for a diagnosis." //$NON-NLS-1$
        + " Rules for scripts: ui_guide, topic scripts." + DESCRIPTION_SUFFIX; //$NON-NLS-1$

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"file\":{\"type\":\"string\",\"description\":\"Absolute path of a script or of a folder with scripts (*.json).\"}," //$NON-NLS-1$
        + "\"waitSeconds\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":60,\"description\":\"Time, that a step waits for its target. " //$NON-NLS-1$
        + "Default: 10.\"}," //$NON-NLS-1$
        + "\"timeoutSeconds\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":600,\"description\":\"Time for all scripts; the result " //$NON-NLS-1$
        + "names the scripts, that stopped or did not run. Default: 50. Without a \\\"timeout\\\" in the entry of the server in Claude " //$NON-NLS-1$
        + "Code at most 28, with it up to 600.\"}," //$NON-NLS-1$
        + "\"screenshots\":{\"type\":[\"boolean\",\"string\"],\"enum\":[true,false,\"check\"],\"description\":\"true: run the steps of " //$NON-NLS-1$
        + "ui_screenshot and write their images; \\\"check\\\": run them and compare each image with its file, without writing it. " //$NON-NLS-1$
        + "Default: false.\"}," //$NON-NLS-1$
        + "\"isolation\":{\"type\":\"boolean\",\"description\":\"Reset the remembered pages of the Preferences and the Properties " //$NON-NLS-1$
        + "before each script and name the objects, that a script left behind. Default: true with 'screenshots', else false. false only " //$NON-NLS-1$
        + "as a way out and for a diagnosis.\"}}," //$NON-NLS-1$
        + "\"required\":[\"file\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.REPLAY;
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
    protected int getForwardingTimeoutMillis(JsonObject anArguments) {
        return (Request.parse(anArguments).getTimeoutSeconds() + FORWARDING_RESERVE_SECONDS) * 1000;
    }

    @Override
    protected McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {

        Request request;
        List<ReplayRunner.Source> sources;
        try {
            request = Request.parse(anArguments);
            sources = sources(request.getFile());
        } catch (IllegalArgumentException e) {
            return McpToolResult.error(takePendingFailures() + e.getMessage());
        }

        ReplayEnvironment environment = new ReplayEnvironment(getDisplay(), Platform.getLogFileLocation().toFile(), Platform.getNL());
        ReplayRunner.Isolation isolation = request.isIsolation() ? ReplayRunner.Isolation.on(ISOLATION_OFF) : ReplayRunner.Isolation.off();
        String report = new ReplayRunner(environment, request.getTimeoutSeconds(), request.getWaitSeconds(), request.getImages(), isolation)
            .run(sources);

        // A failed script is a result, not an error of the tool.
        return McpToolResult.success(report);
    }

    /**
     * Returns the scripts of a file or a folder.
     *
     * @param aFile - a script, or a folder with scripts (*.json)
     * @return the scripts, those of a folder by their names
     * @throws IllegalArgumentException if there is no such file or folder, or
     *         the folder has no scripts
     */
    static List<ReplayRunner.Source> sources(File aFile) {

        if (aFile.isFile()) {
            return Collections.singletonList(read(aFile));
        }
        if (!aFile.isDirectory()) {
            throw new IllegalArgumentException("There is no file or folder " + aFile.getPath() + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        List<ReplayRunner.Source> sources = new ArrayList<>();
        for (File file : UiScriptPlayer.list(aFile)) {
            sources.add(read(file));
        }

        return sources;
    }

    /**
     * Reads a script.
     *
     * @param aFile - the file of the script
     * @return the script, or the error, why it cannot be read
     */
    static ReplayRunner.Source read(File aFile) {
        try {
            return new ReplayRunner.Source(aFile.getPath(), new String(Files.readAllBytes(aFile.toPath()), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return ReplayRunner.Source.unreadable(aFile.getPath(), e.toString());
        }
    }

    /**
     * The arguments of ui_replay.
     */
    static final class Request {

        private final File file;
        private final int waitSeconds;
        private final int timeoutSeconds;
        private final ReplayRunner.Images images;
        private final boolean isolation;

        private Request(File aFile, int aWaitSeconds, int aTimeoutSeconds, ReplayRunner.Images anImages, boolean anIsolation) {
            file = aFile;
            waitSeconds = aWaitSeconds;
            timeoutSeconds = aTimeoutSeconds;
            images = anImages;
            isolation = anIsolation;
        }

        /**
         * Reads the arguments.
         *
         * @param anArguments - arguments of the tool
         * @return the request
         * @throws IllegalArgumentException if an argument is wrong
         */
        static Request parse(JsonObject anArguments) {

            String path = UiArguments.getOptionalString(anArguments, ARGUMENT_FILE);
            if (path == null) {
                throw new IllegalArgumentException("Argument '" + ARGUMENT_FILE + "' is missing."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            File file = new File(ToolArguments.toLocalPath(path));
            if (!file.isAbsolute()) {
                throw new IllegalArgumentException("Argument '" + ARGUMENT_FILE + "' must be an absolute path."); //$NON-NLS-1$ //$NON-NLS-2$
            }

            int wait = ToolArguments.getInt(anArguments, ARGUMENT_WAIT_SECONDS, DEFAULT_WAIT_SECONDS, 1);
            if (wait > MAX_WAIT_SECONDS) {
                throw new IllegalArgumentException("Argument '" + ARGUMENT_WAIT_SECONDS + "' must be at most " + MAX_WAIT_SECONDS + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
            int timeout = ToolArguments.getInt(anArguments, ARGUMENT_TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS, 1);
            if (timeout > MAX_TIMEOUT_SECONDS) {
                throw new IllegalArgumentException("Argument '" + ARGUMENT_TIMEOUT_SECONDS + "' must be at most " + MAX_TIMEOUT_SECONDS + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }

            ReplayRunner.Images images = images(anArguments.get(ARGUMENT_SCREENSHOTS));
            // On, as soon as images are written or checked.
            boolean isolation = UiArguments.getBoolean(anArguments, ARGUMENT_ISOLATION, images != ReplayRunner.Images.SKIP);

            return new Request(file, wait, timeout, images, isolation);
        }

        /**
         * Reads the argument 'screenshots'.
         *
         * @param aScreenshots - the argument or <code>null</code>
         * @return what the steps of ui_screenshot do with their images
         * @throws IllegalArgumentException if it is not true, false or 'check'
         */
        private static ReplayRunner.Images images(JsonElement aScreenshots) {

            if (aScreenshots == null || aScreenshots.isJsonNull()) {
                return ReplayRunner.Images.SKIP;
            }
            if (aScreenshots.isJsonPrimitive()) {
                JsonPrimitive value = aScreenshots.getAsJsonPrimitive();
                if (value.isBoolean()) {
                    return value.getAsBoolean() ? ReplayRunner.Images.WRITE : ReplayRunner.Images.SKIP;
                }
                if (value.isString() && SCREENSHOTS_CHECK.equals(value.getAsString())) {
                    return ReplayRunner.Images.CHECK;
                }
            }

            throw new IllegalArgumentException("Argument '" + ARGUMENT_SCREENSHOTS + "' must be true, false or \"" + SCREENSHOTS_CHECK + "\"."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        File getFile() {
            return file;
        }

        int getWaitSeconds() {
            return waitSeconds;
        }

        int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        /**
         * Returns what the steps of ui_screenshot do with their images.
         *
         * @return {@link ReplayRunner.Images#WRITE} for 'screenshots': true,
         *         {@link ReplayRunner.Images#CHECK} for 'check', else
         *         {@link ReplayRunner.Images#SKIP}
         */
        ReplayRunner.Images getImages() {
            return images;
        }

        /**
         * Returns whether the scripts are isolated from each other.
         *
         * @return the argument 'isolation', by default <code>true</code> with
         *         'screenshots' <code>true</code> or 'check'
         */
        boolean isIsolation() {
            return isolation;
        }
    }
}
