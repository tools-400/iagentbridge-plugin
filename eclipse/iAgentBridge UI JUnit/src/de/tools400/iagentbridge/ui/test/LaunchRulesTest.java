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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient.Kind;
import de.tools400.iagentbridge.ui.forwarding.ForwardingClient.Response;
import de.tools400.iagentbridge.ui.forwarding.TestInstance;
import de.tools400.iagentbridge.ui.launches.CloseResult;
import de.tools400.iagentbridge.ui.launches.Identity;
import de.tools400.iagentbridge.ui.launches.LaunchInfo;
import de.tools400.iagentbridge.ui.launches.RunningLaunch;
import de.tools400.iagentbridge.ui.launches.StartChecks;
import de.tools400.iagentbridge.ui.launches.StopDecision;
import de.tools400.iagentbridge.ui.launches.StopDecision.Action;
import de.tools400.iagentbridge.ui.launches.WorkspaceLock;
import de.tools400.iagentbridge.ui.model.LaunchNames;

/**
 * The decisions of start_launch and stop_launch, without Eclipse: which launch
 * may start, and how a launch ends.
 */
public class LaunchRulesTest {

    private static final String DE = "iAgentBridge (de)"; //$NON-NLS-1$
    private static final String EN = "iAgentBridge (en)"; //$NON-NLS-1$
    private static final String PROJECT = "iAgentBridge Launches (RDi 9.6)"; //$NON-NLS-1$
    private static final String VM_DE = "-Diagentbridge.port=39196 -Diagentbridge.uiTools=true"; //$NON-NLS-1$

    @Test
    public void testTestInstance_ofCommandLine() {
        TestInstance withUiTools = TestInstance.ofCommandLine(DE, "java -Diagentbridge.port=39196 -Diagentbridge.uiTools=true Main"); //$NON-NLS-1$
        assertTrue(withUiTools.hasUiTools());
        assertEquals(Integer.valueOf(39196), withUiTools.getPort());
        TestInstance withoutUiTools = TestInstance.ofCommandLine("other", "java -Diagentbridge.port=39197 Main"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(withoutUiTools.hasUiTools());
        assertEquals(Integer.valueOf(39197), withoutUiTools.getPort());
        assertNull(TestInstance.fromCommandLine("other", "java -Diagentbridge.port=39197 Main")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testStart_allowed() {
        assertNull(StartChecks.check(app(DE, VM_DE), none(), null, false));
        assertNull(
            StartChecks.check(new LaunchInfo("rt pde", LaunchInfo.TYPE_JUNIT_PLUGIN_TEST, null, "", "", null, false, false), none(), null, false)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testStart_type() {
        assertEquals(
            "\"build\" is a launch configuration of the type org.eclipse.jdt.launching.localJavaApplication. start_launch starts only " //$NON-NLS-1$
                + "Eclipse Applications and JUnit Plug-in Tests.", //$NON-NLS-1$
            StartChecks.check(new LaunchInfo("build", "org.eclipse.jdt.launching.localJavaApplication", null, "", "", null, false, false), none(), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                null, false));
    }

    @Test
    public void testStart_promptVariables() {
        String prompt = StartChecks.check(app(DE, VM_DE + " -Dx=${string_prompt:Value}"), none(), null, false); //$NON-NLS-1$
        assertTrue(prompt, prompt.contains("${string_prompt")); //$NON-NLS-1$
        assertTrue(prompt, prompt.endsWith(", which would open a dialog in this RDi. Ask the developer to start it by hand: the UI tools " //$NON-NLS-1$
            + "cannot reach the RDi, in which the developer works.")); //$NON-NLS-1$
        assertTrue(StartChecks
            .check(new LaunchInfo(DE, LaunchInfo.TYPE_ECLIPSE_APPLICATION, PROJECT, VM_DE, "-pw ${password_prompt}", null, false, false), none(), //$NON-NLS-1$
                null, false)
            .contains("${password_prompt")); //$NON-NLS-1$
        assertNull(StartChecks.check(app(DE, VM_DE + " -Dhome=${workspace_loc}"), none(), null, false)); //$NON-NLS-1$
    }

    @Test
    public void testStart_clearWorkspace() {
        String clear = StartChecks.check(new LaunchInfo(DE, LaunchInfo.TYPE_ECLIPSE_APPLICATION, PROJECT, VM_DE, "", null, true, true), none(), null, //$NON-NLS-1$
            false);
        assertTrue(clear, clear.contains("asks, whether its workspace shall be cleared")); //$NON-NLS-1$
        assertTrue(clear, clear.endsWith(" Ask the developer to start it by hand or to turn off the question in the launch configuration: " //$NON-NLS-1$
            + "the UI tools cannot reach the RDi, in which the developer works.")); //$NON-NLS-1$
        assertNull(
            StartChecks.check(new LaunchInfo(DE, LaunchInfo.TYPE_ECLIPSE_APPLICATION, PROJECT, VM_DE, "", null, true, false), none(), null, false)); //$NON-NLS-1$
    }

    @Test
    public void testStart_sameName() {
        assertEquals("\"iAgentBridge (de)\" runs already. Stop it with stop_launch only, if you started it; otherwise ask the developer to end it.", //$NON-NLS-1$
            StartChecks.check(app(DE, VM_DE), Arrays.asList(application(DE, PROJECT, 39196)), null, false));
        // Also a JUnit Plug-in Test runs only once.
        LaunchInfo test = new LaunchInfo("rt pde", LaunchInfo.TYPE_JUNIT_PLUGIN_TEST, PROJECT, "", "", null, false, false); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertTrue(StartChecks.check(test, Arrays.asList(junitTest("rt pde")), null, false).startsWith("\"rt pde\" runs already.")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Of one plug-in only one test instance runs: the project of the .launch
     * file tells, whose plug-in it is, also with ports of their own.
     */
    @Test
    public void testStart_sameProject() {
        String expected = "\"iAgentBridge (en)\" cannot run beside \"iAgentBridge (de)\", which runs already: both belong to the project " //$NON-NLS-1$
            + "\"iAgentBridge Launches (RDi 9.6)\", so they test the same plug-in. Stop \"iAgentBridge (de)\" with stop_launch only, if you " //$NON-NLS-1$
            + "started it; otherwise ask the developer to end it."; //$NON-NLS-1$
        assertEquals(expected, StartChecks.check(app(EN, VM_DE), Arrays.asList(application(DE, PROJECT, 39196)), null, false));
        assertEquals(expected, StartChecks.check(app(EN, VM_DE), Arrays.asList(application(DE, PROJECT, 39197)), null, false));
        assertEquals("the port of the running one is not known", expected, //$NON-NLS-1$
            StartChecks.check(app(EN, VM_DE), Arrays.asList(application(DE, PROJECT, null)), null, false));
    }

    @Test
    public void testStart_samePort() {
        assertEquals(
            "\"iAgentBridge (de)\" cannot run beside \"iRPGUnit (de)\", which runs already: both have the port 39196. Every plug-in needs a port " //$NON-NLS-1$
                + "of its own (-Diagentbridge.port). Stop \"iRPGUnit (de)\" with stop_launch only, if you started it; otherwise ask the " //$NON-NLS-1$
                + "developer to end it.", //$NON-NLS-1$
            StartChecks.check(app(DE, VM_DE), Arrays.asList(application("iRPGUnit (de)", "iRPGUnit Launches (RDi 9.6)", 39196)), null, false)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Test instances of different plug-ins run side by side, also without a
     * port: no port is not the same port.
     */
    @Test
    public void testStart_otherPlugIn() {
        RunningLaunch other = application("iRPGUnit (de)", "iRPGUnit Launches (RDi 9.6)", 39496); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(StartChecks.check(app(DE, VM_DE), Arrays.asList(other), null, false));
        RunningLaunch withoutPort = application("iSphere (de)", "iSphere Launches (RDi 9.6)", null); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(StartChecks.check(app(DE, ""), Arrays.asList(other, withoutPort), null, false)); //$NON-NLS-1$
    }

    /**
     * Local configurations have no project, so nobody knows, whether they test
     * the same plug-in.
     */
    @Test
    public void testStart_localConfigurations() {
        LaunchInfo local = new LaunchInfo("b", LaunchInfo.TYPE_ECLIPSE_APPLICATION, null, "", "", null, false, false); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        String rejected = StartChecks.check(local, Arrays.asList(application("a", null, null)), null, false); //$NON-NLS-1$
        assertTrue(rejected, rejected.startsWith("\"b\" cannot run beside \"a\", which runs already: neither is saved in a project")); //$NON-NLS-1$
        assertTrue(rejected, rejected.contains("'Shared file' (tab Common)")); //$NON-NLS-1$
        assertNull(StartChecks.check(local, Arrays.asList(application(DE, PROJECT, 39196)), null, false));
    }

    /**
     * JUnit Plug-in Tests run beside a test instance of the same plug-in, in
     * both directions.
     */
    @Test
    public void testStart_junitPluginTest() {
        LaunchInfo test = new LaunchInfo("rt pde", LaunchInfo.TYPE_JUNIT_PLUGIN_TEST, PROJECT, VM_DE, "", null, false, false); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(StartChecks.check(test, Arrays.asList(application(DE, PROJECT, 39196)), null, false));
        assertNull(StartChecks.check(app(DE, VM_DE), Arrays.asList(junitTest("rt pde")), null, false)); //$NON-NLS-1$
    }

    private static RunningLaunch application(String aName, String aProject, Integer aPort) {
        return new RunningLaunch(aName, LaunchInfo.TYPE_ECLIPSE_APPLICATION, aProject, "run", aPort, true, 0, false, null); //$NON-NLS-1$
    }

    private static RunningLaunch junitTest(String aName) {
        return new RunningLaunch(aName, LaunchInfo.TYPE_JUNIT_PLUGIN_TEST, PROJECT, "run", null, false, 0, false, null); //$NON-NLS-1$
    }

    @Test
    public void testStart_waitingAndPort() {
        assertEquals(
            "A start of \"iAgentBridge (de)\" is still waiting - probably for an answer in a dialog of RDi. Ask the developer to answer " //$NON-NLS-1$
                + "the dialog: the UI tools cannot reach the RDi, in which the developer works.", //$NON-NLS-1$
            StartChecks.check(app(EN, VM_DE), none(), DE, false));
        assertEquals(
            "Port 39196 of \"iAgentBridge (en)\" is in use by another process. list_launches shows, whether a launch uses it. Stop " //$NON-NLS-1$
                + "such a launch with stop_launch only, if you started it; otherwise ask the developer to end it or the other process.", //$NON-NLS-1$
            StartChecks.check(app(EN, VM_DE), none(), null, true));
    }

    @Test
    public void testStop_before() {
        RunningLaunch testInstance = running(39196, true, false);
        RunningLaunch withoutPort = new RunningLaunch("rt pde", LaunchInfo.TYPE_JUNIT_PLUGIN_TEST, PROJECT, "run", null, false, 0, false, null); //$NON-NLS-1$ //$NON-NLS-2$

        assertFalse(StopDecision.needsIdentity(withoutPort, false));
        assertFalse(StopDecision.needsIdentity(testInstance, true));
        assertFalse(StopDecision.needsIdentity(running(39196, true, true), false));
        assertTrue(StopDecision.needsIdentity(testInstance, false));

        assertEquals(Action.TERMINATE, StopDecision.before(withoutPort, false, Identity.Result.SAME).getAction());
        assertEquals(Action.TERMINATE, StopDecision.before(running(39196, false, false), false, Identity.Result.SAME).getAction());
        assertEquals(Action.TERMINATE, StopDecision.before(testInstance, true, Identity.Result.SAME).getAction());
        StopDecision suspended = StopDecision.before(running(39196, true, true), false, Identity.Result.SAME);
        assertEquals(Action.TERMINATE, suspended.getAction());
        assertTrue(suspended.getReason(), suspended.getReason().contains("stopped in the debugger")); //$NON-NLS-1$
        StopDecision other = StopDecision.before(testInstance, false, Identity.Result.OTHER);
        assertEquals(Action.TERMINATE, other.getAction());
        assertTrue(other.getReason(), other.getReason().contains("belongs to another process")); //$NON-NLS-1$
        assertEquals("its port belongs to another process, which keeps running. start_launch rejects a new start on this port, until that " //$NON-NLS-1$
            + "process ends; list_launches shows, whether a launch uses it. Stop such a launch with stop_launch only, if you started it; " //$NON-NLS-1$
            + "otherwise ask the developer to end it or the other process.", other.getReason()); //$NON-NLS-1$
        assertEquals(Action.CLOSE, StopDecision.before(testInstance, false, Identity.Result.SAME).getAction());
        StopDecision silent = StopDecision.before(testInstance, false, Identity.Result.NO_ANSWER);
        assertEquals(Action.TERMINATE, silent.getAction());
        assertTrue(silent.getReason(), silent.getReason().contains("does not answer")); //$NON-NLS-1$
        StopDecision unknown = StopDecision.before(testInstance, false, Identity.Result.UNKNOWN);
        assertEquals(Action.TERMINATE, unknown.getAction());
        assertTrue(unknown.getReason(), unknown.getReason().contains("could not be compared")); //$NON-NLS-1$
        StopDecision rejected = StopDecision.before(testInstance, false, Identity.Result.REJECTED);
        assertEquals(Action.TERMINATE, rejected.getAction());
        assertEquals(
            "its server rejected the token: 'New Token' may have replaced the token file after its start, or another " //$NON-NLS-1$
                + "process has its port. start_launch starts it again; it rejects the start, if another process has the port.", //$NON-NLS-1$
            rejected.getReason());
    }

    private static RunningLaunch running(int aPort, boolean aUiTools, boolean aSuspended) {
        return new RunningLaunch(DE, LaunchInfo.TYPE_ECLIPSE_APPLICATION, PROJECT, "debug", Integer.valueOf(aPort), aUiTools, 0, aSuspended, null); //$NON-NLS-1$
    }

    @Test
    public void testStop_afterClose() {
        assertEquals(Action.WAIT,
            StopDecision.afterClose(new Response(Kind.ANSWERED, McpToolResult.success("Closing the workbench of the test instance."))).getAction()); //$NON-NLS-1$
        assertEquals(Action.WAIT, StopDecision.afterClose(new Response(Kind.BROKEN, McpToolResult.error("failed"))).getAction()); //$NON-NLS-1$
        assertEquals(Action.REJECT, StopDecision
            .afterClose(new Response(Kind.ANSWERED,
                McpToolResult.error(
                    "Test instance \"t\" (port 1):\nUnsaved changes in the test instance: editor a. Save or revert them, or stop it with force."))) //$NON-NLS-1$
            .getAction());
        for (Kind kind : new Kind[] { Kind.REFUSED, Kind.TIMEOUT, Kind.REJECTED }) {
            assertEquals(kind.name(), Action.TERMINATE, StopDecision.afterClose(new Response(kind, McpToolResult.error("x"))).getAction()); //$NON-NLS-1$
        }
        StopDecision busy = StopDecision.afterClose(new Response(Kind.ANSWERED, McpToolResult.error("UI thread busy for 10 s"))); //$NON-NLS-1$
        assertEquals(Action.TERMINATE, busy.getAction());
        assertTrue(busy.getReason(), busy.getReason().contains("UI thread busy for 10 s")); //$NON-NLS-1$
    }

    @Test
    public void testDescribePort() {
        assertEquals("port 39196", app(DE, VM_DE).describePort()); //$NON-NLS-1$
        assertEquals("port only known after the start", //$NON-NLS-1$
            app(DE, "-Diagentbridge.port=${env_var:IAB_PORT} -Diagentbridge.uiTools=true").describePort()); //$NON-NLS-1$
        assertEquals("without a valid -Diagentbridge.port", app(DE, "-Diagentbridge.port=abc -Diagentbridge.uiTools=true").describePort()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("without a valid -Diagentbridge.port", app(DE, "-Diagentbridge.uiTools=true").describePort()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testStart_promptInLocation() {
        LaunchInfo info = new LaunchInfo(DE, LaunchInfo.TYPE_ECLIPSE_APPLICATION, PROJECT, VM_DE, "", "${workspace_loc}/../${folder_prompt}", false, //$NON-NLS-1$ //$NON-NLS-2$
            false);
        String rejected = StartChecks.check(info, none(), null, false);
        assertTrue(rejected, rejected.startsWith("\"iAgentBridge (de)\" asks for a value at the start (${folder_prompt})")); //$NON-NLS-1$
        assertTrue(StartChecks.hasPrompt("${string_prompt:Name}")); //$NON-NLS-1$
        assertFalse(StartChecks.hasPrompt("${workspace_loc}/../runtime-iagentbridge-de")); //$NON-NLS-1$
    }

    @Test
    public void testStart_lockedWorkspace() {
        LaunchInfo info = app(DE, VM_DE);
        assertEquals(
            "\"iAgentBridge (de)\" uses the workspace C:\\w, which another process has locked. list_launches shows, whether a " //$NON-NLS-1$
                + "launch uses it. Stop such a launch with stop_launch only, if you started it; otherwise ask the developer to end it or the " //$NON-NLS-1$
                + "other process.", //$NON-NLS-1$
            StartChecks.checkWorkspace(info, "C:\\w", true)); //$NON-NLS-1$
        assertNull(StartChecks.checkWorkspace(info, "C:\\w", false)); //$NON-NLS-1$
    }

    /**
     * start_launch rejects a name, that several configurations have, e.g. those
     * of the launch projects of two versions of RDi.
     */
    @Test
    public void testStart_severalConfigurations() {
        assertEquals(
            "2 launch configurations are named \"iAgentBridge (de)\": /iAgentBridge Launches (RDi 9.6)/iAgentBridge (de).launch, " //$NON-NLS-1$
                + "local. It is not clear, which one is meant. Ask the developer to close the projects of the ones, that are not needed, or to " //$NON-NLS-1$
                + "rename one: the UI tools cannot reach the RDi, in which the developer works.", //$NON-NLS-1$
            LaunchNames.severalConfigurations(DE, Arrays.asList("/" + PROJECT + "/" + DE + ".launch", LaunchNames.LOCAL))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * stop_launch rejects a name, that several running launches have; a second
     * configuration, that does not run, does not count.
     */
    @Test
    public void testStop_severalRunning() {
        assertEquals(
            "2 launches \"iAgentBridge (de)\" run, so it is not clear, which one is meant. Ask the developer to end the ones, that " //$NON-NLS-1$
                + "are not needed, in the view Debug: the UI tools cannot reach the RDi, in which the developer works.", //$NON-NLS-1$
            LaunchNames.severalRunning(DE, 2));
    }

    @Test
    public void testWorkspaceLock() throws IOException {
        File workspace = Files.createTempDirectory("iab-ws").toFile(); //$NON-NLS-1$
        File metadata = new File(workspace, ".metadata"); //$NON-NLS-1$
        File lockFile = new File(metadata, ".lock"); //$NON-NLS-1$
        try {
            assertFalse("no .metadata/.lock", WorkspaceLock.isLocked(workspace.getPath())); //$NON-NLS-1$
            metadata.mkdir();
            try (RandomAccessFile file = new RandomAccessFile(lockFile, "rw")) { //$NON-NLS-1$
                assertFalse("not locked", WorkspaceLock.isLocked(workspace.getPath())); //$NON-NLS-1$
                try (FileLock lock = file.getChannel().lock()) {
                    assertTrue("locked", WorkspaceLock.isLocked(workspace.getPath())); //$NON-NLS-1$
                }
                assertFalse("released", WorkspaceLock.isLocked(workspace.getPath())); //$NON-NLS-1$
            }
        } finally {
            lockFile.delete();
            metadata.delete();
            workspace.delete();
        }
    }

    @Test
    public void testStop_reasonInOwnWords() {
        StopDecision refused = StopDecision.afterClose(
            new Response(Kind.REFUSED, McpToolResult.error("The test instance \"t\" (port 1) does not accept connections yet - still starting?"))); //$NON-NLS-1$
        assertEquals(Action.TERMINATE, refused.getAction());
        assertFalse(refused.getReason(), refused.getReason().contains("still starting")); //$NON-NLS-1$
        StopDecision timeout = StopDecision.afterClose(new Response(Kind.TIMEOUT,
            McpToolResult.error("The test instance \"t\" (port 1) did " //$NON-NLS-1$
                + "not answer within 20 s - stopped in the debugger? If 1 is the port of this RDi, correct -Diagentbridge.port of the launch " //$NON-NLS-1$
                + "configuration."))); //$NON-NLS-1$
        assertFalse(timeout.getReason(), timeout.getReason().contains("-Diagentbridge.port")); //$NON-NLS-1$
        // The port belongs to the instance, stop_launch has checked it: the
        // hint of the forwarding about another program does not fit.
        StopDecision rejected = StopDecision.afterClose(new Response(Kind.REJECTED,
            McpToolResult.error("The test instance \"t\" (port 1) answered with HTTP 404. Check -Diagentbridge.port of its launch " //$NON-NLS-1$
                + "configuration: the port may belong to another program."), //$NON-NLS-1$
            "The test instance \"t\" (port 1) answered with HTTP 404")); //$NON-NLS-1$
        assertEquals(Action.TERMINATE, rejected.getAction());
        assertEquals("its server rejected ui_close: The test instance \"t\" (port 1) answered with HTTP 404", rejected.getReason()); //$NON-NLS-1$
    }

    @Test
    public void testCloseResult() {

        McpToolResult closing = CloseResult.of(new ArrayList<String>());
        assertFalse(closing.isError());
        assertEquals("Closing the workbench of the test instance.", closing.getText()); //$NON-NLS-1$
        assertFalse(CloseResult.isUnsaved(closing));

        McpToolResult unsaved = CloseResult.of(Arrays.asList("editor hello.rpgle", "view Properties")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(unsaved.isError());
        assertTrue(CloseResult.isUnsaved(unsaved));
        assertEquals("Unsaved changes in the test instance: editor hello.rpgle, view Properties. Save or revert them, or stop it with force.", //$NON-NLS-1$
            unsaved.getText());
        assertFalse(CloseResult.isUnsaved(McpToolResult.error("UI thread busy for 10 s"))); //$NON-NLS-1$
    }

    private static LaunchInfo app(String aName, String aVmArguments) {
        return new LaunchInfo(aName, LaunchInfo.TYPE_ECLIPSE_APPLICATION, PROJECT, aVmArguments, "", null, false, false); //$NON-NLS-1$
    }

    private static List<RunningLaunch> none() {
        return Collections.unmodifiableList(new ArrayList<RunningLaunch>());
    }
}
