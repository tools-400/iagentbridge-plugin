/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.launches;

import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.tools400.iagentbridge.ui.model.Hints;

/**
 * The checks of start_launch before the launch, without Eclipse types. Each
 * would otherwise end in a dialog of the RDi, in which the developer works, or
 * in a test instance, that the UI tools cannot reach.
 */
public final class StartChecks {

    /**
     * Variables, that ask for a value in a dialog, e.g. ${string_prompt:Name}
     */
    private static final Pattern PROMPT = Pattern.compile("\\$\\{\\w*_prompt(:[^}]*)?\\}"); //$NON-NLS-1$

    private StartChecks() {
    }

    /**
     * Checks, whether a launch configuration may start now. Of one plug-in only
     * one Eclipse Application runs at a time, see
     * {@link #checkSamePlugIn(LaunchInfo, List)}; those of different plug-ins
     * and JUnit Plug-in Tests run side by side.
     *
     * @param anInfo - the configuration
     * @param aRunning - the launches, that run
     * @param aWaiting - name of a start, that still waits, or <code>null</code>
     * @param aPortAnswers - <code>true</code>, if the port of the configuration
     *        answers already
     * @return the reason, why it may not start, or <code>null</code>
     */
    public static String check(LaunchInfo anInfo, List<RunningLaunch> aRunning, String aWaiting, boolean aPortAnswers) {

        String name = quote(anInfo.getName());
        if (!anInfo.isAllowedType()) {
            return name + " is a launch configuration of the type " + anInfo.getType() //$NON-NLS-1$
                + ". start_launch starts only Eclipse Applications and JUnit Plug-in Tests."; //$NON-NLS-1$
        }

        String location = anInfo.getLocation() == null ? "" : anInfo.getLocation(); //$NON-NLS-1$
        String prompt = checkPrompt(anInfo.getName(), anInfo.getVmArguments() + " " + anInfo.getProgramArguments() + " " + location); //$NON-NLS-1$ //$NON-NLS-2$
        if (prompt != null) {
            return prompt;
        }

        if (anInfo.asksToClear()) {
            return name + " asks, whether its workspace shall be cleared, which would open a dialog in this RDi. " //$NON-NLS-1$
                + Hints.askDeveloper("start it by hand or to turn off the question in the launch configuration"); //$NON-NLS-1$
        }

        if (aWaiting != null) {
            return "A start of " + quote(aWaiting) + " is still waiting - probably for an answer in a dialog of RDi. " //$NON-NLS-1$ //$NON-NLS-2$
                + Hints.askDeveloper("answer the dialog"); //$NON-NLS-1$
        }

        for (RunningLaunch launch : aRunning) {
            if (launch.getName().equals(anInfo.getName())) {
                return name + " runs already. " + Hints.foreignLaunch("it"); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }
        String samePlugIn = checkSamePlugIn(anInfo, aRunning);
        if (samePlugIn != null) {
            return samePlugIn;
        }

        Integer port = anInfo.getInstance().getPort();
        if (aPortAnswers && port != null) {
            return "Port " + port + " of " + name + " is in use by another process. " + Hints.FOREIGN_PROCESS; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        return null;
    }

    /**
     * Checks, whether an Eclipse Application of the same plug-in runs: one,
     * whose .launch file is in the same project, or one with the same port.
     * Both would load the same classes, which a build changes under the other
     * one. Local configurations have no project and count as one plug-in.
     *
     * @param anInfo - the configuration
     * @param aRunning - the launches, that run
     * @return the reason, why it may not start, or <code>null</code>
     */
    private static String checkSamePlugIn(LaunchInfo anInfo, List<RunningLaunch> aRunning) {

        if (!LaunchInfo.TYPE_ECLIPSE_APPLICATION.equals(anInfo.getType())) {
            return null;
        }

        String project = anInfo.getProject();
        Integer port = anInfo.getInstance().getPort();
        for (RunningLaunch launch : aRunning) {
            if (!launch.isEclipseApplication()) {
                continue;
            }
            String reason = null;
            if (Objects.equals(project, launch.getProject())) {
                reason = project == null
                    ? "neither is saved in a project, so they may test the same plug-in. To run both, save them as 'Shared file' (tab Common) in " //$NON-NLS-1$
                        + "the launch projects of their plug-ins" //$NON-NLS-1$
                    : "both belong to the project " + quote(project) + ", so they test the same plug-in"; //$NON-NLS-1$ //$NON-NLS-2$
            } else if (port != null && port.equals(launch.getPort())) {
                reason = "both have the port " + port + ". Every plug-in needs a port of its own (-Diagentbridge.port)"; //$NON-NLS-1$ //$NON-NLS-2$
            }
            if (reason != null) {
                String other = quote(launch.getName());
                return quote(anInfo.getName()) + " cannot run beside " + other + ", which runs already: " + reason + ". " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                    + Hints.foreignLaunch(other);
            }
        }

        return null;
    }

    /**
     * Checks the workspace of a launch configuration, after
     * {@link #check(LaunchInfo, List, String, boolean)} found nothing: a
     * workspace, that another process has locked, cannot be used by a second
     * instance, and PDE reports it in a dialog (read in the code of
     * LauncherUtils, not tested).
     *
     * @param anInfo - the configuration
     * @param aWorkspace - its workspace, resolved
     * @param aLocked - <code>true</code>, if the workspace is locked
     * @return the reason, why it may not start, or <code>null</code>
     */
    public static String checkWorkspace(LaunchInfo anInfo, String aWorkspace, boolean aLocked) {
        if (aLocked) {
            return quote(anInfo.getName()) + " uses the workspace " + aWorkspace //$NON-NLS-1$
                + ", which another process has locked. " + Hints.FOREIGN_PROCESS; //$NON-NLS-1$
        }
        return null;
    }

    /**
     * Checks, whether a launch configuration asks for a value in a dialog of
     * RDi. Its launch would not return, until the dialog is closed.
     *
     * @param aName - name of the configuration
     * @param aText - its attributes, that may contain variables
     * @return the reason, why it may not start, or <code>null</code>
     */
    public static String checkPrompt(String aName, String aText) {
        Matcher prompt = PROMPT.matcher(aText);
        if (!prompt.find()) {
            return null;
        }
        return quote(aName) + " asks for a value at the start (" + prompt.group() //$NON-NLS-1$
            + "), which would open a dialog in this RDi. " + Hints.askDeveloper("start it by hand"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns whether a text contains a variable, that asks for a value in a
     * dialog.
     *
     * @param aText - the text, e.g. an attribute of a launch configuration
     * @return <code>true</code>, if it contains e.g. ${string_prompt}
     */
    public static boolean hasPrompt(String aText) {
        return PROMPT.matcher(aText).find();
    }

    private static String quote(String aName) {
        return "\"" + aName + "\""; //$NON-NLS-1$ //$NON-NLS-2$
    }
}
