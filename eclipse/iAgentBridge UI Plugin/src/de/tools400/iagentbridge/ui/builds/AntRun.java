/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import java.io.File;
import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.ant.launching.IAntLaunchConstants;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.ILogListener;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.Platform;
import org.eclipse.debug.core.DebugException;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.debug.core.ILaunchManager;
import org.eclipse.debug.core.model.IProcess;

import de.tools400.iagentbridge.ui.model.Deadline;

/**
 * A run of a target of an Ant launch configuration in the JRE of the workspace.
 * <p>
 * How the build ended, only two signs tell (executed in RDi 9.6, 9.8 and 9.9):
 * the exit value of the process is always 0, and the texts 'BUILD FAILED' and
 * 'BUILD SUCCESSFUL' are translated.
 * <ul>
 * <li>A failed build writes an error of the plug-in org.eclipse.ant.launching
 * to the log, before the process ends. RDi 9.9 writes an error of
 * org.eclipse.ant.core at every build, also at a good one.</li>
 * <li>A cancelled build writes nothing, but its process, which is the progress
 * monitor of the build, is cancelled.</li>
 * </ul>
 */
public final class AntRun {

    /**
     * How a build ended.
     */
    public enum End {
        /** All tasks ran. */
        SUCCESSFUL,
        /** A task failed, or the script or the target does not exist. */
        FAILED,
        /** The user cancelled the job or ended the build in the console. */
        CANCELED,
        /** The timeout was reached. */
        TIMEOUT
    }

    /** Option of Ant, with which a task 'input' fails instead of waiting */
    static final String NO_INPUT = "-noinput"; //$NON-NLS-1$

    private static final String ANT_LAUNCHING = "org.eclipse.ant.launching"; //$NON-NLS-1$

    /**
     * Attribute with the arguments of Ant (IExternalToolConstants, internal)
     */
    private static final String ATTR_TOOL_ARGUMENTS = "org.eclipse.ui.externaltools.ATTR_TOOL_ARGUMENTS"; //$NON-NLS-1$

    /** Attribute, whether launch() returns, while the build runs */
    private static final String ATTR_LAUNCH_IN_BACKGROUND = "org.eclipse.debug.ui.ATTR_LAUNCH_IN_BACKGROUND"; //$NON-NLS-1$

    private static final long POLL_MILLIS = 200;

    private final ILaunchConfiguration configuration;
    private final String target;
    private final File outputFile;
    private final int timeoutSeconds;
    private final AtomicReference<String> failure;

    private End end;

    /**
     * Creates a run.
     *
     * @param aConfiguration - Ant launch configuration; it is not changed
     * @param aTarget - target
     * @param anOutputFile - file, into which Ant writes its output
     * @param aTimeoutSeconds - maximum duration of the build in seconds
     */
    public AntRun(ILaunchConfiguration aConfiguration, String aTarget, File anOutputFile, int aTimeoutSeconds) {
        configuration = aConfiguration;
        target = aTarget;
        outputFile = anOutputFile;
        timeoutSeconds = aTimeoutSeconds;
        failure = new AtomicReference<>();
        end = End.CANCELED;
    }

    /**
     * Returns how the build ended.
     *
     * @return end; CANCELED, if it did not run
     */
    public End getEnd() {
        return end;
    }

    /**
     * Returns the message of a failed build.
     *
     * @return message, e.g. 'C:\project\build.xml:5: The file is missing', or
     *         <code>null</code>
     */
    public String getFailure() {
        return failure.get();
    }

    /**
     * Runs the target and waits for its end. The job, that calls the method,
     * must not have a scheduling rule: the build waits for the rule of the
     * workspace in a thread of its own, e.g. in the task eclipse.refreshLocal,
     * and both would wait for each other.
     *
     * @param aMonitor - progress monitor of the job
     * @throws CoreException if RDi cannot start the build
     */
    public void run(IProgressMonitor aMonitor) throws CoreException {

        ILaunchConfigurationWorkingCopy copy = configuration.getWorkingCopy();
        copy.setAttribute(IAntLaunchConstants.ATTR_ANT_TARGETS, target);
        copy.setAttribute(ATTR_TOOL_ARGUMENTS, arguments(copy.getAttribute(ATTR_TOOL_ARGUMENTS, ""), outputFile)); //$NON-NLS-1$
        copy.setAttribute(ATTR_LAUNCH_IN_BACKGROUND, true);

        // The argument with the plug-in does not name the one of the status.
        ILogListener listener = (aStatus, aPlugin) -> {
            if (aStatus.getSeverity() == IStatus.ERROR && ANT_LAUNCHING.equals(aStatus.getPlugin())) {
                failure.compareAndSet(null, message(aStatus));
            }
        };
        Platform.addLogListener(listener);
        try {
            Deadline deadline = Deadline.inSeconds(timeoutSeconds);
            ILaunch launch = copy.launch(ILaunchManager.RUN_MODE, new NullProgressMonitor());
            end = waitForEnd(launch, deadline, aMonitor);
        } finally {
            Platform.removeLogListener(listener);
        }
    }

    private End waitForEnd(ILaunch aLaunch, Deadline aDeadline, IProgressMonitor aMonitor) throws DebugException {

        if (aLaunch.getProcesses().length == 0) {
            // The user cancelled a dialog of RDi before the start.
            return End.CANCELED;
        }

        while (!aLaunch.isTerminated()) {
            if (aMonitor.isCanceled() || !pause()) {
                aLaunch.terminate();
                return End.CANCELED;
            }
            if (aDeadline.isExpired()) {
                aLaunch.terminate();
                return End.TIMEOUT;
            }
        }

        if (failure.get() != null) {
            return End.FAILED;
        }

        IProcess process = aLaunch.getProcesses()[0];
        boolean canceled = process instanceof IProgressMonitor && ((IProgressMonitor)process).isCanceled();

        return canceled ? End.CANCELED : End.SUCCESSFUL;
    }

    /**
     * Waits for the poll interval.
     *
     * @return <code>false</code>, if the thread has been interrupted
     */
    private static boolean pause() {
        try {
            Thread.sleep(POLL_MILLIS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * Adds the options of run_ant to the arguments of a configuration. RDi 9.6
     * does not know '-noinput': a task 'input' may wait there for ever.
     *
     * @param anArguments - arguments of the configuration
     * @param anOutputFile - file for the output
     * @return arguments
     */
    static String arguments(String anArguments, File anOutputFile) {
        return (anArguments + " " + NO_INPUT + " -logfile \"" + anOutputFile.getPath() + "\"").trim(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static String message(IStatus aStatus) {
        Throwable exception = aStatus.getException();
        String message = exception == null ? null : exception.getMessage();
        return message == null || message.trim().isEmpty() ? aStatus.getMessage() : message.trim();
    }
}
