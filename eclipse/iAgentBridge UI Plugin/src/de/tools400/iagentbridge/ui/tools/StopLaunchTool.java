/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.debug.core.DebugException;
import org.eclipse.debug.core.ILaunch;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.forwarding.Forwarding;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient.Response;
import de.tools400.iagentbridge.ui.forwarding.InstanceCalls;
import de.tools400.iagentbridge.ui.forwarding.TestInstance;
import de.tools400.iagentbridge.ui.launches.Identity;
import de.tools400.iagentbridge.ui.launches.LaunchStarter;
import de.tools400.iagentbridge.ui.launches.Launches;
import de.tools400.iagentbridge.ui.launches.RunningLaunch;
import de.tools400.iagentbridge.ui.launches.StopDecision;
import de.tools400.iagentbridge.ui.launches.StopDecision.Action;
import de.tools400.iagentbridge.ui.model.Deadline;
import de.tools400.iagentbridge.ui.model.Hints;
import de.tools400.iagentbridge.ui.model.LaunchNames;
import de.tools400.iagentbridge.ui.model.UiToolNames;

/**
 * Tool 'stop_launch': ends a launch. A test instance with the UI tools closes
 * its workbench itself (ui_close), unless it has unsaved changes; everything
 * else ends with ILaunch.terminate().
 */
public class StopLaunchTool implements IMcpTool {

    private static final String DESCRIPTION = "Ends a launch, that start_launch or the developer started. A test instance with the UI " //$NON-NLS-1$
        + "tools closes its workbench itself, so that it ends cleanly; if an editor or a view has unsaved changes, it rejects and names " //$NON-NLS-1$
        + "them, unless 'force' is true. Everything else - without the UI tools, stopped in the debugger, not answering, its port used " //$NON-NLS-1$
        + "by another process, or still running after the time - ends with terminate(), a JUnit Plug-in Test also in the middle of " //$NON-NLS-1$
        + "run_tests. While another call works with the test instance, it waits up to 30 s and then rejects, unless 'force' is true. " //$NON-NLS-1$
        + "End only what you started."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"name\":{\"type\":\"string\",\"description\":\"Name of the launch configuration. list_launches lists what runs.\"}," //$NON-NLS-1$
        + "\"force\":{\"type\":\"boolean\",\"description\":\"true: end it with terminate() at once, also with unsaved changes. Default: false.\"}," //$NON-NLS-1$
        + "\"timeoutSeconds\":{\"type\":\"integer\",\"description\":\"Time to wait for the end after closing, 1 to 600 seconds. Default: 60.\"}}," //$NON-NLS-1$
        + "\"required\":[\"name\"]}"; //$NON-NLS-1$

    /** What the agent does, when another call takes too long */
    static final String NOTHING_STOPPED = "Nothing was stopped: repeat stop_launch later. 'force': true ends it at once, also with unsaved " //$NON-NLS-1$
        + "changes - only if you started it."; //$NON-NLS-1$

    private static final int DEFAULT_TIMEOUT_SECONDS = 60;
    private static final int TERMINATE_WAIT_SECONDS = 10;
    private static final int CLOSE_TIMEOUT_MILLIS = 20000;
    private static final long POLL_MILLIS = 300;

    @Override
    public String getName() {
        return UiToolNames.STOP_LAUNCH;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public JsonObject getInputSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    /**
     * The tool waits only for the calls, that work with the same test instance.
     */
    @Override
    public boolean isConcurrent() {
        return true;
    }

    @Override
    public McpToolResult execute(JsonObject anArguments) throws Exception {

        if (AbstractUiTool.isTestInstance()) {
            return McpToolResult.error("stop_launch works in the RDi, in which the developer works, not in a test instance."); //$NON-NLS-1$
        }

        String name = ToolArguments.getString(anArguments, "name"); //$NON-NLS-1$
        boolean force = UiArguments.getBoolean(anArguments, "force", false); //$NON-NLS-1$
        int timeoutSeconds = LaunchToolSupport.timeoutSeconds(anArguments, DEFAULT_TIMEOUT_SECONDS);

        return force ? stop(name, true, timeoutSeconds)
            : InstanceCalls.call(name, getName(), NOTHING_STOPPED, () -> stop(name, false, timeoutSeconds));
    }

    /**
     * Ends a launch. Without 'force' it asks the instance, who it is, only
     * after the calls before this one: a busy instance would not answer and end
     * with terminate().
     */
    private static McpToolResult stop(String aName, boolean aForce, int aTimeoutSeconds) throws Exception {

        List<ILaunch> launches = select(aName);
        if (launches.isEmpty()) {
            return McpToolResult.error(notRunning(aName));
        }
        if (launches.size() > 1) {
            return McpToolResult.error(LaunchNames.severalRunning(aName, launches.size()));
        }

        ILaunch launch = launches.get(0);
        String quoted = LaunchToolSupport.quote(aName);
        RunningLaunch running = Launches.describe(launch);
        TestInstance instance = Launches.instance(launch);
        Identity.Result identity = StopDecision.needsIdentity(running, aForce)
            ? Identity.check(instance, Launches.workspace(launch.getLaunchConfiguration())) : Identity.Result.UNKNOWN;

        long start = System.currentTimeMillis();
        StopDecision decision = StopDecision.before(running, aForce, identity);
        if (decision.getAction() == Action.CLOSE) {
            decision = close(instance);
        }

        switch (decision.getAction()) {
        case REJECT:
            return McpToolResult.error(decision.getReason());
        case WAIT:
            if (waitForEnd(launch, Deadline.inSeconds(aTimeoutSeconds))) {
                return McpToolResult.success("Closed " + quoted + "; it ended after " + LaunchToolSupport.secondsSince(start) + " s."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
            return terminated(launch, quoted + " did not end within " + aTimeoutSeconds + " s after closing its workbench and was terminated."); //$NON-NLS-1$ //$NON-NLS-2$
        default:
            return terminated(launch, terminatedBecause(quoted, decision.getReason()));
        }
    }

    /**
     * Returns the text for a launch, that is terminated.
     *
     * @param aQuoted - the name of the launch configuration in quotes
     * @param aReason - the reason of the decision
     * @return text
     */
    static String terminatedBecause(String aQuoted, String aReason) {
        return Hints.sentence("Terminated " + aQuoted + ", because " + aReason); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Terminates a launch and says, whether it ended.
     */
    private static McpToolResult terminated(ILaunch aLaunch, String aText) throws DebugException, InterruptedException {
        aLaunch.terminate();
        if (waitForEnd(aLaunch, Deadline.inSeconds(TERMINATE_WAIT_SECONDS))) {
            return McpToolResult.success(aText);
        }
        return McpToolResult.error(stillRuns(aText));
    }

    /**
     * Returns the text for a launch, whose process still runs after
     * terminate().
     *
     * @param aText - the text about the termination
     * @return text
     */
    static String stillRuns(String aText) {
        return aText + " Its process still runs " + TERMINATE_WAIT_SECONDS //$NON-NLS-1$
            + " s later; the view Debug of RDi shows it. Ask the developer to end it there; list_launches shows, whether it runs."; //$NON-NLS-1$
    }

    private static StopDecision close(TestInstance anInstance) {
        try {
            Response response = new ForwardingClient(ForwardingClient.CONNECT_TIMEOUT_MILLIS, CLOSE_TIMEOUT_MILLIS).send(anInstance,
                Forwarding.token(anInstance, System.getProperties()), UiToolNames.CLOSE, new JsonObject());
            return StopDecision.afterClose(response);
        } catch (IOException e) {
            return StopDecision
                .afterClose(new Response(ForwardingClient.Kind.REJECTED, McpToolResult.error("the token could not be read: " + e.getMessage()))); //$NON-NLS-1$
        }
    }

    /**
     * Returns the running launches of a name: a second configuration of the
     * name, that does not run, does not count, so that a running instance can
     * always be stopped.
     */
    private static List<ILaunch> select(String aName) {
        List<ILaunch> launches = new ArrayList<>();
        for (ILaunch launch : Launches.running()) {
            if (aName.equals(launch.getLaunchConfiguration().getName())) {
                launches.add(launch);
            }
        }
        return launches;
    }

    private static String notRunning(String aName) {
        if (aName.equals(LaunchStarter.getWaiting())) {
            return startWaiting(aName);
        }
        return "No launch \"" + aName + "\" runs. list_launches lists them."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the text for a start, that still waits.
     *
     * @param aWaiting - the name of the launch configuration, whose start waits
     * @return text
     */
    static String startWaiting(String aWaiting) {
        return "The start of \"" + aWaiting + "\" still waits for an answer in a dialog of RDi. " + Hints.askDeveloper("answer the dialog") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + " Then repeat stop_launch."; //$NON-NLS-1$
    }

    private static boolean waitForEnd(ILaunch aLaunch, Deadline aDeadline) throws InterruptedException {
        while (!aLaunch.isTerminated() && !Launches.hasEnded(aLaunch)) {
            if (aDeadline.isExpired()) {
                return false;
            }
            Thread.sleep(POLL_MILLIS);
        }
        return true;
    }
}
