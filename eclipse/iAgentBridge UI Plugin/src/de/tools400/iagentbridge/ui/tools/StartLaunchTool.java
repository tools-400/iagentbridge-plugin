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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IResource;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.ExclusiveCalls;
import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.forwarding.Forwarding;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient.Kind;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient.Response;
import de.tools400.iagentbridge.ui.forwarding.InstanceCalls;
import de.tools400.iagentbridge.ui.forwarding.TestInstance;
import de.tools400.iagentbridge.ui.launches.HotCodeReplace;
import de.tools400.iagentbridge.ui.launches.Identity;
import de.tools400.iagentbridge.ui.launches.LaunchInfo;
import de.tools400.iagentbridge.ui.launches.LaunchProblems;
import de.tools400.iagentbridge.ui.launches.LaunchStarter;
import de.tools400.iagentbridge.ui.launches.LaunchStarter.LaunchException;
import de.tools400.iagentbridge.ui.launches.Launches;
import de.tools400.iagentbridge.ui.launches.PortProbe;
import de.tools400.iagentbridge.ui.launches.RunningLaunch;
import de.tools400.iagentbridge.ui.launches.StartChecks;
import de.tools400.iagentbridge.ui.launches.WorkspaceLock;
import de.tools400.iagentbridge.ui.model.BundleStates;
import de.tools400.iagentbridge.ui.model.Deadline;
import de.tools400.iagentbridge.ui.model.Hints;
import de.tools400.iagentbridge.ui.model.UiToolNames;
import de.tools400.iagentbridge.ui.swt.UiThread;
import de.tools400.iagentbridge.ui.swt.UiThreadBusyException;

/**
 * Tool 'start_launch': starts a test instance or a JUnit Plug-in Test from the
 * RDi, in which the developer works, without a dialog of RDi, and waits, until
 * the server of the test instance answers. The checks and the start run alone,
 * like the tools, that are not concurrent: another start or a build would
 * change what they check. While the tool waits for the test instance, only the
 * calls for this one wait.
 */
public class StartLaunchTool implements IMcpTool {

    /**
     * End of the sentences on hot code replace: its result does not tell, which
     * build it belongs to, so a test of a change needs a restart
     */
    private static final String HOT_CODE_REPLACE_TEST = "may belong to an earlier build. To test a change, restart the test instance " //$NON-NLS-1$
        + "with stop_launch and start_launch."; //$NON-NLS-1$

    private static final String DESCRIPTION = "Read ui_guide first. Starts a launch configuration of the RDi, in which the developer works, without a build: " //$NON-NLS-1$
        + "an Eclipse Application, e.g. the test instance 'iAgentBridge (de)', or a JUnit Plug-in Test. With -Diagentbridge.port in its VM " //$NON-NLS-1$
        + "arguments it waits, until that port answers, and names a dialog, that the test instance shows; otherwise, until the process " //$NON-NLS-1$
        + "runs. Before the start it checks, what RDi would ask about in a dialog - errors in the projects of the launch, files with unsaved " //$NON-NLS-1$
        + "changes, a question for a value or for clearing the workspace - and rejects then. Build first with get_problems. In debug mode " //$NON-NLS-1$
        + "hot code replace takes over changed method bodies after get_problems; list_launches shows its last result, which " //$NON-NLS-1$
        + HOT_CODE_REPLACE_TEST + " Test instances of different plug-ins run side by side, of one plug-in only one."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"name\":{\"type\":\"string\",\"description\":\"Name of the launch configuration, e.g. 'iAgentBridge (de)'. list_launches lists them.\"}," //$NON-NLS-1$
        + "\"mode\":{\"type\":\"string\",\"enum\":[\"run\",\"debug\"],\"description\":\"Default: run.\"}," //$NON-NLS-1$
        + "\"timeoutSeconds\":{\"type\":\"integer\",\"description\":\"Time for the start, 1 to 600 seconds. Default: 180. Before it, the call waits for other tools, e.g. run_tests.\"}}," //$NON-NLS-1$
        + "\"required\":[\"name\"]}"; //$NON-NLS-1$

    /**
     * Points to the workflow, also for a client, that hides the instructions
     */
    private static final String GUIDE_NOTE = " Workflow: ui_guide."; //$NON-NLS-1$

    private static final String MODE_RUN = "run"; //$NON-NLS-1$
    private static final String MODE_DEBUG = "debug"; //$NON-NLS-1$
    private static final int DEFAULT_TIMEOUT_SECONDS = 180;
    private static final long POLL_MILLIS = 500;
    private static final int INSTANCE_NOTE_TIMEOUT_MILLIS = 15000;

    /** What the agent does about bundles, that did not resolve */
    static final String BUNDLES_HINT = "check_launch shows the problems of the launch configuration. Fix it and restart the test instance, or " //$NON-NLS-1$
        + "tell the developer."; //$NON-NLS-1$

    /** Line of a snapshot with the shells */
    private static final String SHELLS = "shells: "; //$NON-NLS-1$

    /** A shell of that line: title in quotes, reference and flags */
    private static final Pattern SHELL = Pattern.compile("(\"(?:[^\"\\\\]|\\\\.)*\" \\[w\\d+\\])((?: [a-z]+)*)"); //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.START_LAUNCH;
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
     * The tool itself lets the checks and the start run alone.
     */
    @Override
    public boolean isConcurrent() {
        return true;
    }

    @Override
    public McpToolResult execute(JsonObject anArguments) throws Exception {

        if (AbstractUiTool.isTestInstance()) {
            return McpToolResult.error("start_launch works in the RDi, in which the developer works, not in a test instance."); //$NON-NLS-1$
        }

        String name = ToolArguments.getString(anArguments, "name"); //$NON-NLS-1$
        String mode = ToolArguments.getChoice(anArguments, "mode", MODE_RUN, MODE_RUN, MODE_DEBUG); //$NON-NLS-1$
        int timeoutSeconds = LaunchToolSupport.timeoutSeconds(anArguments, DEFAULT_TIMEOUT_SECONDS);

        Start start;
        try {
            start = startAlone(timeoutSeconds, aDeadline -> launch(name, mode, aDeadline));
        } catch (LaunchException e) {
            return McpToolResult.error(e.getMessage());
        }

        // The port of the process, with the variables of the VM arguments
        // resolved.
        TestInstance instance = Launches.instance(start.launch);
        if (instance.getPort() == null) {
            String quoted = LaunchToolSupport.quote(name);
            if (Launches.hasEnded(start.launch)) {
                return McpToolResult.error(ended(quoted, start.launch, "")); //$NON-NLS-1$
            }
            return McpToolResult.success("Started " + quoted + " in " + mode + " mode; its process runs." + debugNote(mode)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        // Until the instance answers, a stop_launch of another session waits.
        InstanceCalls calls = InstanceCalls.of(name);
        boolean alone = calls.enter(getName());
        try {
            return waitForInstance(start, instance, alone);
        } finally {
            if (alone) {
                calls.leave();
            }
        }
    }

    /**
     * Runs a start alone. Its time starts after the wait for other calls: a
     * start with no time left would report a dialog, that does not exist.
     *
     * @param aTimeoutSeconds - time for the start
     * @param aStart - the start
     * @return its result
     * @throws Exception if the start failed or the server stops
     */
    static <T> T startAlone(int aTimeoutSeconds, TimedStart<T> aStart) throws Exception {
        return ExclusiveCalls.call(() -> aStart.start(Deadline.inSeconds(aTimeoutSeconds)));
    }

    /**
     * Checks and launches a configuration.
     *
     * @throws LaunchException if the configuration may not start or did not
     *         start
     */
    private static Start launch(String aName, String aMode, Deadline aDeadline) throws Exception {

        long time = System.currentTimeMillis();

        ILaunchConfiguration configuration = Launches.find(aName);
        String rejected = check(configuration);
        if (rejected != null) {
            throw new LaunchException(rejected);
        }

        if (MODE_DEBUG.equals(aMode)) {
            HotCodeReplace.register();
        }

        return new Start(configuration, LaunchStarter.launch(configuration, aMode, aDeadline), aMode, aDeadline, time);
    }

    /**
     * Waits, until the server of the instance answers, and checks, that it is
     * the one of the instance.
     *
     * @param aStart - the start
     * @param anInstance - the instance, with its port
     * @param anAlone - <code>false</code>, if another call works with the
     *        instance: it may be busy for long, so nobody asks it, who it is
     */
    private static McpToolResult waitForInstance(Start aStart, TestInstance anInstance, boolean anAlone) throws Exception {

        String quoted = LaunchToolSupport.quote(anInstance.getName());
        Integer port = anInstance.getPort();
        String failure = waitForPort(aStart.launch, quoted, port.intValue(), anInstance.hasUiTools(), aStart.deadline);
        if (failure != null) {
            return McpToolResult.error(failure);
        }

        if (anAlone) {
            // The new instance read the token file at its start: a server,
            // that rejects its token, is another process.
            Identity.Result identity = Identity.check(anInstance, Launches.workspace(aStart.configuration));
            if (identity == Identity.Result.OTHER || identity == Identity.Result.REJECTED) {
                aStart.launch.terminate();
                return McpToolResult.error(portTaken(quoted, port));
            }
        }

        String started = "Started " + quoted + " in " + aStart.mode + " mode in " + LaunchToolSupport.secondsSince(aStart.time) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + " s; port " + port + " answers."; //$NON-NLS-1$ //$NON-NLS-2$
        String bundles = anAlone ? bundleReport(anInstance) : null;
        return McpToolResult.success(startedText(started, bundles, (anInstance.hasUiTools() ? instanceNote(anInstance.getName()) + GUIDE_NOTE : "") //$NON-NLS-1$
            + (anAlone ? dialogNote(anInstance) : "") + debugNote(aStart.mode))); //$NON-NLS-1$
    }

    /**
     * Returns the result of a start: the bundles, that did not resolve, come
     * right after the first sentence, so that they are not overlooked.
     *
     * @param aStarted - the sentence about the start
     * @param aBundles - the report of ui_bundles about the bundles, that did
     *        not resolve, or <code>null</code>
     * @param aNotes - the other notes, each with a leading blank
     * @return text
     */
    static String startedText(String aStarted, String aBundles, String aNotes) {
        if (aBundles == null) {
            return aStarted + aNotes;
        }
        return aStarted + "\n" + aBundles.trim() + "\n" + BUNDLES_HINT + (aNotes.isEmpty() ? "" : "\n" + aNotes.trim()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * Returns the sentence, how the UI tools reach the new test instance.
     *
     * @param aName - name of the launch configuration
     * @return sentence with a leading blank
     */
    static String instanceNote(String aName) {
        return " Give the UI tools 'instance': \"" + aName + "\"."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A start, that has a deadline.
     */
    interface TimedStart<T> {
        T start(Deadline aDeadline) throws Exception;
    }

    /**
     * A launch, that start_launch started, and what it needs to wait for it.
     */
    private static final class Start {

        private final ILaunchConfiguration configuration;
        private final ILaunch launch;
        private final String mode;
        private final Deadline deadline;
        private final long time;

        Start(ILaunchConfiguration aConfiguration, ILaunch aLaunch, String aMode, Deadline aDeadline, long aTime) {
            configuration = aConfiguration;
            launch = aLaunch;
            mode = aMode;
            deadline = aDeadline;
            time = aTime;
        }
    }

    /**
     * Returns the text for a new instance, whose port another process uses.
     *
     * @param aQuoted - the name of the launch configuration in quotes
     * @param aPort - the port
     * @return text
     */
    static String portTaken(String aQuoted, Integer aPort) {
        return "Port " + aPort + " of " + aQuoted //$NON-NLS-1$ //$NON-NLS-2$
            + " is in use by another process, so the new instance has no server. It was stopped. " + Hints.FOREIGN_PROCESS; //$NON-NLS-1$
    }

    /**
     * Checks, what RDi would ask about in a dialog, before the start.
     *
     * @return the reason, why it may not start, or <code>null</code>
     */
    private static String check(ILaunchConfiguration aConfiguration) throws Exception {

        LaunchInfo info = Launches.info(aConfiguration);
        // A port with a variable is only known after the start.
        Integer port = info.getInstance().getPort();
        List<RunningLaunch> running = new ArrayList<>();
        for (ILaunch launch : Launches.running()) {
            running.add(Launches.describe(launch));
        }

        String rejected = StartChecks.check(info, running, LaunchStarter.getWaiting(), port != null && PortProbe.answers(port.intValue()));
        if (rejected == null) {
            String workspace = Launches.workspace(aConfiguration);
            if (workspace != null) {
                rejected = StartChecks.checkWorkspace(info, workspace, WorkspaceLock.isLocked(workspace));
            }
        }
        if (rejected == null) {
            List<IResource> dirtyEditorFiles;
            try {
                dirtyEditorFiles = UiThread.read(PlatformUI.getWorkbench().getDisplay(), AbstractUiTool.UI_TIMEOUT_SECONDS,
                    StartLaunchTool::dirtyEditorFiles);
            } catch (UiThreadBusyException e) {
                return "The UI thread of this RDi is busy, so start_launch cannot check the editors with unsaved changes. Try again later."; //$NON-NLS-1$
            }
            rejected = LaunchProblems.check(aConfiguration, LaunchInfo.TYPE_ECLIPSE_APPLICATION.equals(info.getType()), dirtyEditorFiles);
        }

        return rejected;
    }

    /**
     * Returns the files of the editors with unsaved changes, about which RDi
     * asks in the dialog 'Save and Launch'. Runs in the UI thread.
     */
    private static List<IResource> dirtyEditorFiles() {

        List<IResource> files = new ArrayList<>();
        for (IWorkbenchWindow window : PlatformUI.getWorkbench().getWorkbenchWindows()) {
            for (IWorkbenchPage page : window.getPages()) {
                for (IEditorPart editor : page.getDirtyEditors()) {
                    IFile file = editor.getEditorInput().getAdapter(IFile.class);
                    if (file != null) {
                        files.add(file);
                    }
                }
            }
        }

        return files;
    }

    /**
     * Waits, until the port answers.
     *
     * @return the failure or <code>null</code>
     */
    private static String waitForPort(ILaunch aLaunch, String aQuoted, int aPort, boolean aUiTools, Deadline aDeadline) throws InterruptedException {

        while (!PortProbe.answers(aPort)) {
            if (Launches.hasEnded(aLaunch)) {
                return ended(aQuoted, aLaunch, ", before port " + aPort + " answered"); //$NON-NLS-1$ //$NON-NLS-2$
            }
            if (aDeadline.isExpired()) {
                return portSilent(aQuoted, aPort, aDeadline.getSeconds(), aUiTools);
            }
            Thread.sleep(POLL_MILLIS);
        }

        return null;
    }

    /**
     * Returns the text for a launch, whose port did not answer in time.
     *
     * @param aQuoted - the name of the launch configuration in quotes
     * @param aPort - the port
     * @param aSeconds - the seconds waited
     * @param aUiTools - <code>true</code>, if the launch has the UI tools
     * @return text
     */
    static String portSilent(String aQuoted, int aPort, int aSeconds, boolean aUiTools) {
        return aQuoted + " runs, but port " + aPort + " did not answer within " + aSeconds //$NON-NLS-1$ //$NON-NLS-2$
            + " s. Maybe its server is turned off in its workspace (iagentbridge.serverEnabled). The launch keeps running. " //$NON-NLS-1$
            + (aUiTools ? "Try a UI tool later; if" : "If") + " the port stays silent, end it with stop_launch."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static String ended(String aQuoted, ILaunch aLaunch, String aWhen) {
        return processEnded(aQuoted, Launches.exitValue(aLaunch), aWhen);
    }

    /**
     * Returns the text for a launch, whose process ended.
     *
     * @param aQuoted - the name of the launch configuration in quotes
     * @param anExitValue - the exit code of the process
     * @param aWhen - when it ended, e.g. ', before port 39196 answered', or an
     *        empty string
     * @return text
     */
    static String processEnded(String aQuoted, Integer anExitValue, String aWhen) {
        return "The process of " + aQuoted + " ended with exit code " + anExitValue + aWhen //$NON-NLS-1$ //$NON-NLS-2$
            + ". The view Console of RDi shows its output. Read the file .metadata/.log of its workspace, or ask the developer for the " //$NON-NLS-1$
            + "output in the view Console."; //$NON-NLS-1$
    }

    /**
     * Asks a test instance with the UI tools for its bundles, that did not
     * resolve. An older instance, that has no ui_bundles, or one, that does not
     * answer in time, gives no report.
     *
     * @return the report or <code>null</code>
     */
    private static String bundleReport(TestInstance anInstance) {

        if (!anInstance.hasUiTools()) {
            return null;
        }
        try {
            Response response = new ForwardingClient(ForwardingClient.CONNECT_TIMEOUT_MILLIS, INSTANCE_NOTE_TIMEOUT_MILLIS).send(anInstance,
                Forwarding.token(anInstance, System.getProperties()), UiToolNames.BUNDLES, new JsonObject());
            if (response.getKind() != Kind.ANSWERED || response.getResult().isError()) {
                return null;
            }
            // The forwarding puts a line with the test instance before it.
            return BundleStates.findNotResolvedReport(response.getResult().getText());
        } catch (IOException e) {
            // Without a token no report.
        }
        return null;
    }

    /**
     * Names a modal dialog of the test instance, e.g. a sign-on, that the
     * developer must answer.
     */
    private static String dialogNote(TestInstance anInstance) {

        if (!anInstance.hasUiTools()) {
            return ""; //$NON-NLS-1$
        }
        try {
            JsonObject arguments = new JsonObject();
            arguments.addProperty("maxNodes", Integer.valueOf(1)); //$NON-NLS-1$
            Response response = new ForwardingClient(ForwardingClient.CONNECT_TIMEOUT_MILLIS, INSTANCE_NOTE_TIMEOUT_MILLIS).send(anInstance,
                Forwarding.token(anInstance, System.getProperties()), UiToolNames.SNAPSHOT, arguments);
            if (response.getKind() != Kind.ANSWERED || response.getResult().isError()) {
                return ""; //$NON-NLS-1$
            }
            return modalDialogNote(response.getResult().getText());
        } catch (IOException e) {
            // Without a token no note.
        }
        return ""; //$NON-NLS-1$
    }

    /**
     * Returns the note about the modal shells of a snapshot.
     *
     * @param aSnapshot - text of a snapshot
     * @return sentence, that starts with a blank, or an empty string
     */
    static String modalDialogNote(String aSnapshot) {
        String modalShells = modalShells(aSnapshot);
        if (modalShells == null) {
            return ""; //$NON-NLS-1$
        }
        return " The test instance shows a modal dialog, which blocks its other windows: " + modalShells //$NON-NLS-1$
            + ". Operate or close it with the UI tools; a sign-on is for the developer."; //$NON-NLS-1$
    }

    /**
     * Returns the modal shells of the line 'shells:' of a snapshot.
     *
     * @param aSnapshot - text of a snapshot
     * @return titles and references, e.g.
     *         <code>"Kennwort eingeben" [w4]</code>, or <code>null</code>, if
     *         no shell is modal
     */
    static String modalShells(String aSnapshot) {

        for (String line : aSnapshot.split("\n")) { //$NON-NLS-1$
            if (line.startsWith(SHELLS)) {
                StringBuilder modal = new StringBuilder();
                Matcher shell = SHELL.matcher(line.substring(SHELLS.length()));
                while (shell.find()) {
                    if ((shell.group(2) + " ").contains(" modal ")) { //$NON-NLS-1$ //$NON-NLS-2$
                        modal.append(modal.length() == 0 ? "" : ", ").append(shell.group(1)); //$NON-NLS-1$ //$NON-NLS-2$
                    }
                }
                return modal.length() == 0 ? null : modal.toString();
            }
        }

        return null;
    }

    static String debugNote(String aMode) {
        if (!MODE_DEBUG.equals(aMode)) {
            return ""; //$NON-NLS-1$
        }
        return " Hot code replace takes over changed method bodies after get_problems; list_launches shows its last result, which " //$NON-NLS-1$
            + HOT_CODE_REPLACE_TEST + " After a change of the class hierarchy, signatures or new fields JDT may fail and show a dialog " //$NON-NLS-1$
            + "in this RDi, which only the developer can answer."; //$NON-NLS-1$
    }
}
