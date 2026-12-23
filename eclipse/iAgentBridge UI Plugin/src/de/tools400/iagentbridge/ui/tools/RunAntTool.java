/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.io.File;
import java.nio.file.Files;
import java.util.Date;

import org.eclipse.core.runtime.ICoreRunnable;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.osgi.util.NLS;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.mcp.ToolJobs;
import de.tools400.iagentbridge.ui.Messages;
import de.tools400.iagentbridge.ui.builds.AntConfigurations;
import de.tools400.iagentbridge.ui.builds.AntOutput;
import de.tools400.iagentbridge.ui.builds.AntRun;
import de.tools400.iagentbridge.ui.builds.AntRun.End;
import de.tools400.iagentbridge.ui.model.Hints;
import de.tools400.iagentbridge.ui.model.TimestampedFiles;
import de.tools400.iagentbridge.ui.model.UiToolNames;

/**
 * Tool 'run_ant': runs a target of an Ant launch configuration in the RDi,
 * whose server offers the tool, and returns its output.
 */
public class RunAntTool implements IMcpTool {

    private static final String DESCRIPTION = "Runs one target of an Ant launch configuration of RDi (Eclipse), waits for its end and " //$NON-NLS-1$
        + "returns its output. The build runs in the JRE of the workspace, so that tasks like eclipse.refreshLocal work. 'target' replaces " //$NON-NLS-1$
        + "the targets of the launch configuration for this run; its other settings, e.g. arguments, apply, and its file is not changed. " //$NON-NLS-1$
        + "The tool fails, if a task fails or if the developer cancels the build. A script may report a problem and still end " //$NON-NLS-1$
        + "successfully: read the output. Ant writes the whole output into a file, whose path the result names. If it is longer than 20000 " //$NON-NLS-1$
        + "characters, the result has its end and, from the part before, the lines with 'warning' or 'problem'. The tool rejects the call, " //$NON-NLS-1$
        + "if another Ant build runs, if an editor of RDi has unsaved changes or if the launch configuration asks for a value " //$NON-NLS-1$
        + "(${string_prompt}). Do not run a target, that asks for a value (task input): the developer starts it. After timeoutSeconds " //$NON-NLS-1$
        + "the tool cancels the build, but its current task goes on until its end. " //$NON-NLS-1$
        + "While it runs, start_launch and the other tools, that work with the workspace, wait; the UI tools do not."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"launch\":{\"type\":\"string\",\"description\":\"Name of an Ant launch configuration. An unknown name returns an error, that " //$NON-NLS-1$
        + "lists them.\"}," //$NON-NLS-1$
        + "\"target\":{\"type\":\"string\",\"description\":\"Name of the target.\"}," //$NON-NLS-1$
        + BuildToolSupport.TIMEOUT_SCHEMA + "}," //$NON-NLS-1$
        + "\"required\":[\"launch\",\"target\"]}"; //$NON-NLS-1$

    private static final TimestampedFiles OUTPUT_FILES = new TimestampedFiles("ant-", ".log"); //$NON-NLS-1$ //$NON-NLS-2$

    /** Number of output files, that the folder keeps */
    private static final int KEEP = 50;

    @Override
    public String getName() {
        return UiToolNames.RUN_ANT;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public JsonObject getInputSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    public McpToolResult execute(JsonObject anArguments) throws Exception {

        String name = ToolArguments.getString(anArguments, "launch"); //$NON-NLS-1$
        String target = target(anArguments);
        int timeoutSeconds = BuildToolSupport.timeoutSeconds(anArguments);

        ILaunchConfiguration configuration = AntConfigurations.find(name);
        String rejected = BuildToolSupport.check(getName());
        if (rejected != null) {
            return McpToolResult.error(rejected);
        }

        File folder = TimestampedFiles.getTempFolder("ant"); //$NON-NLS-1$
        Files.createDirectories(folder.toPath());
        File outputFile = OUTPUT_FILES.next(folder, new Date());

        AntRun run = new AntRun(configuration, target, outputFile, timeoutSeconds);
        long start = System.currentTimeMillis();
        // No scheduling rule, see AntRun.run(). The cast avoids "create(...) is
        // ambiguous" in RDi 9.8 and 9.9.
        Job job = Job.create(NLS.bind(Messages.Task_Running_Ant_target_A_of_B, target, name), (ICoreRunnable)monitor -> run.run(monitor));
        job.setPriority(Job.LONG);
        IStatus status = ToolJobs.runAndWait(job);
        String seconds = LaunchToolSupport.secondsSince(start);
        OUTPUT_FILES.keepNewest(folder, KEEP);

        if (status.matches(IStatus.ERROR)) {
            return McpToolResult.error("RDi could not start the build: " + status.getMessage()); //$NON-NLS-1$
        }

        String text = summary(run.getEnd(), run.getFailure(), "Target '" + target + "' of " + LaunchToolSupport.quote(name), seconds) //$NON-NLS-1$ //$NON-NLS-2$
            + output(outputFile, AntOutput.read(outputFile));

        return run.getEnd() == End.SUCCESSFUL ? McpToolResult.success(text) : McpToolResult.error(text);
    }

    /**
     * Returns the argument 'target'. A launch configuration separates several
     * targets with commas; one run has one target, so that its result belongs
     * to it.
     */
    private static String target(JsonObject anArguments) {
        String target = ToolArguments.getString(anArguments, "target"); //$NON-NLS-1$
        if (target.indexOf(',') >= 0) {
            throw new IllegalArgumentException("Argument 'target' must be the name of one target."); //$NON-NLS-1$
        }
        return target;
    }

    /**
     * Returns the sentences about the end of a build.
     *
     * @param anEnd - how it ended
     * @param aFailure - message of a failed build or <code>null</code>
     * @param aBuild - target and launch configuration
     * @param aSeconds - duration
     * @return text
     */
    static String summary(End anEnd, String aFailure, String aBuild, String aSeconds) {
        switch (anEnd) {
        case SUCCESSFUL:
            return aBuild + " ended successfully after " + aSeconds + " s."; //$NON-NLS-1$ //$NON-NLS-2$
        case FAILED:
            return aBuild + " failed after " + aSeconds + " s: " + Hints.sentence(aFailure); //$NON-NLS-1$ //$NON-NLS-2$
        case TIMEOUT:
            return aBuild + " did not end within timeoutSeconds and was cancelled after " + aSeconds + " s. " + BuildToolSupport.TASK_GOES_ON //$NON-NLS-1$ //$NON-NLS-2$
                + " A task, that waits for an input, may end only with RDi: tell the developer."; //$NON-NLS-1$
        default:
            return aBuild + " was cancelled in RDi after " + aSeconds + " s. " + BuildToolSupport.TASK_GOES_ON; //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    private static String output(File aFile, String anOutput) {
        if (anOutput.isEmpty()) {
            return " It has no output."; //$NON-NLS-1$
        }
        return " Output, also in " + aFile.getPath() + ":\n" + AntOutput.shorten(anOutput); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
