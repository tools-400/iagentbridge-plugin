/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.ICoreRunnable;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.debug.core.DebugException;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.debug.core.ILaunchManager;
import org.eclipse.ui.progress.IProgressConstants;

import de.tools400.iagentbridge.IAgentBridgePlugin;

/**
 * The start of a launch configuration for run_tests, which gives up at a
 * deadline.
 * <p>
 * {@link ILaunchConfiguration#launch(String, IProgressMonitor)} returns only,
 * when the developer has answered a dialog, that RDi shows before the launch.
 * Therefore it runs in a job of its own. When nobody waits for the start any
 * more, the launch is cancelled: it starts no tests, also when the dialog is
 * answered later.
 */
final class LaunchStart {

    /** Interval, in which the waiting thread checks for the cancellation */
    private static final long POLL_MILLIS = 200;

    /** Attribute of PDE, which is not API */
    private static final String ATTR_AUTOMATIC_VALIDATE = "automaticValidate"; //$NON-NLS-1$

    private static volatile String waiting;

    private final ILaunchConfiguration configuration;

    private final Object lock;
    private boolean ended;
    private boolean givenUp;
    private ILaunch launch;
    private Throwable failure;

    /**
     * Creates a start.
     *
     * @param aConfiguration - JUnit launch configuration
     */
    LaunchStart(ILaunchConfiguration aConfiguration) {
        configuration = aConfiguration;
        lock = new Object();
    }

    /**
     * Returns the name of the configuration, whose start was given up, but has
     * not returned yet, because RDi still waits for an answer in a dialog.
     *
     * @return name or <code>null</code>
     */
    static String getWaiting() {
        return waiting;
    }

    /**
     * Launches the configuration without a build and waits, until the launch
     * returns.
     *
     * @param aDeadline - time in milliseconds, at which the start is given up
     * @param aMonitor - progress monitor, whose cancellation cancels the launch
     * @return the launch, which has no process, if RDi did not start it, or
     *         <code>null</code>, if the start was given up at the deadline
     * @throws CoreException if the launch fails
     * @throws OperationCanceledException if the monitor is cancelled
     */
    ILaunch start(long aDeadline, IProgressMonitor aMonitor) throws CoreException {

        ILaunchConfiguration launched = withoutValidation(configuration);
        LaunchMonitor monitor = new LaunchMonitor(aMonitor);
        // The cast avoids "create(...) is ambiguous" in RDi 9.8 and 9.9.
        Job job = Job.create(configuration.getName(), (ICoreRunnable)jobMonitor -> launch(launched, monitor));
        // The view Progress shows the job of the test run. An error opens no
        // dialog in RDi, like in ToolJobs.
        job.setSystem(true);
        job.setProperty(IProgressConstants.NO_IMMEDIATE_ERROR_PROMPT_PROPERTY, Boolean.TRUE);
        job.setPriority(Job.LONG);
        job.schedule();

        boolean returned = waitForReturn(aDeadline, aMonitor, monitor);
        if (aMonitor.isCanceled() || Thread.currentThread().isInterrupted()) {
            if (returned) {
                terminate(launch);
            }
            throw new OperationCanceledException();
        }
        if (!returned) {
            return null;
        }
        if (failure instanceof OperationCanceledException) {
            throw (OperationCanceledException)failure;
        }
        if (failure != null) {
            throw toCoreException(failure);
        }

        return launch;
    }

    /**
     * Returns the configuration without the check of the plug-ins of PDE, which
     * shows a dialog in RDi, if it finds a problem. A plug-in, that is really
     * missing, ends the test VM instead, and the tool returns its exit value.
     *
     * @param aConfiguration - JUnit launch configuration
     * @return the configuration or a working copy, if PDE would check the
     *         plug-ins
     */
    static ILaunchConfiguration withoutValidation(ILaunchConfiguration aConfiguration) throws CoreException {

        if (!aConfiguration.getAttribute(ATTR_AUTOMATIC_VALIDATE, false)) {
            return aConfiguration;
        }

        ILaunchConfigurationWorkingCopy copy = aConfiguration.getWorkingCopy();
        copy.setAttribute(ATTR_AUTOMATIC_VALIDATE, false);

        // PDE saves the configuration, that it launches. A copy of the copy
        // saves into the copy in memory, never into the file.
        return copy.getWorkingCopy();
    }

    /**
     * Runs in the job, which logs an exception.
     *
     * @throws CoreException if a launch, for which nobody waits any more, fails
     *         or cannot be ended
     */
    private void launch(ILaunchConfiguration aConfiguration, IProgressMonitor aMonitor) throws CoreException {

        ILaunch result = null;
        Throwable throwable = null;
        try {
            result = aConfiguration.launch(ILaunchManager.RUN_MODE, aMonitor);
        } catch (Throwable e) {
            // Also an Error of a delegate: the waiting thread must not take it
            // for a dialog.
            throwable = e;
        }

        boolean unwanted;
        synchronized (lock) {
            ended = true;
            launch = result;
            failure = throwable;
            unwanted = givenUp;
            lock.notifyAll();
        }

        if (unwanted) {
            try {
                terminate(result);
            } finally {
                waiting = null;
            }
            if (throwable != null && !isCancellation(throwable)) {
                throw toCoreException(throwable);
            }
        }
    }

    /**
     * Waits, until the launch returns. Gives it up at the deadline or when the
     * job of the test run is cancelled: the launch is cancelled, but its job
     * goes on, until the dialog is answered.
     *
     * @return <code>true</code>, if the launch has returned
     */
    private boolean waitForReturn(long aDeadline, IProgressMonitor aMonitor, LaunchMonitor aLaunchMonitor) {

        synchronized (lock) {
            boolean goOn = true;
            while (goOn && !ended) {
                goOn = !aMonitor.isCanceled() && System.currentTimeMillis() < aDeadline && pause();
            }
            if (!ended) {
                givenUp = true;
                waiting = configuration.getName();
                aLaunchMonitor.setCanceled(true);
            }
            return ended;
        }
    }

    /**
     * Waits, until the launch has returned or the poll interval has passed.
     *
     * @return <code>false</code>, if the thread has been interrupted
     */
    private boolean pause() {

        try {
            lock.wait(POLL_MILLIS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static void terminate(ILaunch aLaunch) throws DebugException {

        if (aLaunch != null && aLaunch.canTerminate()) {
            aLaunch.terminate();
        }
    }

    /**
     * Returns whether a launch ended, because it was cancelled, which is the
     * normal end of a launch, that was given up.
     */
    private static boolean isCancellation(Throwable aFailure) {

        if (aFailure instanceof CoreException) {
            return ((CoreException)aFailure).getStatus().getSeverity() == IStatus.CANCEL;
        }

        return aFailure instanceof OperationCanceledException;
    }

    private static CoreException toCoreException(Throwable aFailure) {

        if (aFailure instanceof CoreException) {
            return (CoreException)aFailure;
        }

        return new CoreException(new Status(IStatus.ERROR, IAgentBridgePlugin.PLUGIN_ID, aFailure.toString(), aFailure));
    }

    /**
     * Progress monitor of the launch: passes the cancellation of the job on,
     * but not the progress of the launch, because the view Progress shows the
     * running test instead. A cancellation by the launch stays in the launch:
     * JDT cancels the monitor, when the user cancels a dialog of PDE before the
     * launch, which is no cancellation of the job.
     */
    private static final class LaunchMonitor extends NullProgressMonitor {

        private final IProgressMonitor jobMonitor;

        /**
         * Creates a progress monitor for the launch.
         *
         * @param aJobMonitor - progress monitor of the job
         */
        LaunchMonitor(IProgressMonitor aJobMonitor) {
            jobMonitor = aJobMonitor;
        }

        @Override
        public boolean isCanceled() {
            return super.isCanceled() || jobMonitor.isCanceled();
        }
    }
}
