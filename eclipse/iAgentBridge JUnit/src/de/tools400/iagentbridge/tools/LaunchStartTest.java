/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.lang.reflect.Proxy;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.IJobChangeEvent;
import org.eclipse.core.runtime.jobs.IJobChangeListener;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.jobs.JobChangeAdapter;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.junit.After;
import org.junit.Test;

/**
 * The start of run_tests, for which RDi may ask in a dialog: the launch returns
 * only, when it is answered. The test lies in the package of the class, because
 * the class is package visible.
 */
public class LaunchStartTest {

    private static final String NAME = "my tests"; //$NON-NLS-1$

    private static final long LONG_MILLIS = 30000;

    /** The dialog, for which the launch waits */
    private final CountDownLatch answered = new CountDownLatch(1);
    private final CountDownLatch launching = new CountDownLatch(1);
    private final CountDownLatch terminated = new CountDownLatch(1);
    private final AtomicBoolean canceledAfterTheAnswer = new AtomicBoolean();

    @After
    public void answerTheDialog() throws InterruptedException {
        answered.countDown();
        assertNull("the launch returned", waitingAfterTheAnswer()); //$NON-NLS-1$
    }

    @Test
    public void testStart_returnsTheLaunch() throws Exception {

        ILaunch launch = launch();
        ILaunchConfiguration configuration = configuration(aMonitor -> launch);

        assertSame(launch, new LaunchStart(configuration).start(in(LONG_MILLIS), new NullProgressMonitor()));
        assertNull(LaunchStart.getWaiting());
    }

    /**
     * A dialog, that nobody answers, let run_tests wait without an end, because
     * the timeout started after the launch (seen on 2026-12-27 in RDi 9.8).
     */
    @Test
    public void testStart_givesUpAtTheDeadline() throws Exception {

        long start = System.nanoTime();
        ILaunch launch = new LaunchStart(waitingConfiguration()).start(in(500), new NullProgressMonitor());
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

        assertNull(launch);
        assertTrue("took " + millis + " ms", millis >= 450 && millis < 5000); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(NAME, LaunchStart.getWaiting());
    }

    /**
     * An answer after the deadline starts no tests: the launch is cancelled,
     * and a launch, that starts nevertheless, is ended.
     */
    @Test
    public void testStart_lateAnswerStartsNoTests() throws Exception {

        assertNull(new LaunchStart(waitingConfiguration()).start(in(300), new NullProgressMonitor()));

        answered.countDown();

        assertTrue("the launch was ended", terminated.await(5, TimeUnit.SECONDS)); //$NON-NLS-1$
        assertTrue("the launch was cancelled", canceledAfterTheAnswer.get()); //$NON-NLS-1$
    }

    @Test
    public void testStart_answerInTimeKeepsTheLaunch() throws Exception {

        ILaunchConfiguration configuration = waitingConfiguration();
        Thread developer = new Thread(() -> {
            try {
                launching.await();
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            answered.countDown();
        });
        developer.start();

        ILaunch launch = new LaunchStart(configuration).start(in(LONG_MILLIS), new NullProgressMonitor());

        assertTrue(launch != null);
        assertFalse(canceledAfterTheAnswer.get());
        assertEquals("not ended", 1, terminated.getCount()); //$NON-NLS-1$
    }

    /**
     * The developer cancels the job in the view Progress, while the dialog is
     * open.
     */
    @Test
    public void testStart_cancel() throws Exception {

        IProgressMonitor monitor = new NullProgressMonitor();
        Thread developer = new Thread(() -> {
            try {
                launching.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            monitor.setCanceled(true);
        });
        developer.start();

        long start = System.nanoTime();
        try {
            new LaunchStart(waitingConfiguration()).start(in(LONG_MILLIS), monitor);
            fail("The start was not cancelled."); //$NON-NLS-1$
        } catch (OperationCanceledException e) {
            long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            assertTrue("not at once, but after " + millis + " ms", millis < 5000); //$NON-NLS-1$ //$NON-NLS-2$
            assertEquals(NAME, LaunchStart.getWaiting());
        }
    }

    /**
     * The launch returns in the moment, in which the developer cancels the job:
     * the test VM must not go on without an owner.
     */
    @Test
    public void testStart_cancelWhenTheLaunchReturns() throws Exception {

        IProgressMonitor monitor = new NullProgressMonitor();
        ILaunchConfiguration configuration = configuration(aMonitor -> {
            monitor.setCanceled(true);
            return launch();
        });

        try {
            new LaunchStart(configuration).start(in(LONG_MILLIS), monitor);
            fail("The start was not cancelled."); //$NON-NLS-1$
        } catch (OperationCanceledException e) {
            assertTrue("the launch was ended", terminated.await(5, TimeUnit.SECONDS)); //$NON-NLS-1$
        }
    }

    /**
     * Nobody waits for the result any more: the job ends with the failure, so
     * that the error log of RDi has it.
     */
    @Test
    public void testStart_lateFailureIsLogged() throws Exception {

        IStatus result = resultOfTheJob(new NoClassDefFoundError("a/B")); //$NON-NLS-1$

        assertEquals(IStatus.ERROR, result.getSeverity());
        assertEquals("java.lang.NoClassDefFoundError: a/B", result.getMessage()); //$NON-NLS-1$
    }

    /**
     * The launch, that was given up, is cancelled: this is no error.
     */
    @Test
    public void testStart_lateCancellationIsNotLogged() throws Exception {

        assertTrue(resultOfTheJob(new OperationCanceledException()).isOK());
        assertTrue(resultOfTheJob(new CoreException(Status.CANCEL_STATUS)).isOK());
    }

    @Test
    public void testStart_failure() throws Exception {

        CoreException failure = new CoreException(new Status(IStatus.ERROR, "test", "no project")); //$NON-NLS-1$ //$NON-NLS-2$
        try {
            new LaunchStart(configuration(aMonitor -> {
                throw failure;
            })).start(in(LONG_MILLIS), new NullProgressMonitor());
            fail("The start did not fail."); //$NON-NLS-1$
        } catch (CoreException e) {
            assertSame(failure, e);
        }
    }

    /**
     * An Error of a delegate must not look like a dialog.
     */
    @Test
    public void testStart_error() throws Exception {

        try {
            new LaunchStart(configuration(aMonitor -> {
                throw new NoClassDefFoundError("a/B"); //$NON-NLS-1$
            })).start(in(LONG_MILLIS), new NullProgressMonitor());
            fail("The start did not fail."); //$NON-NLS-1$
        } catch (CoreException e) {
            assertEquals("java.lang.NoClassDefFoundError: a/B", e.getStatus().getMessage()); //$NON-NLS-1$
        }
    }

    /**
     * The check of the plug-ins of PDE shows a dialog in RDi. It is turned off
     * in a copy of a working copy, so that PDE does not write the file.
     */
    @Test
    public void testWithoutValidation() throws Exception {

        AtomicBoolean turnedOff = new AtomicBoolean();
        ILaunchConfigurationWorkingCopy copyOfCopy = proxy(ILaunchConfigurationWorkingCopy.class, (aName, anArguments) -> null);
        ILaunchConfigurationWorkingCopy copy = proxy(ILaunchConfigurationWorkingCopy.class, (aName, anArguments) -> {
            if ("setAttribute".equals(aName)) { //$NON-NLS-1$
                turnedOff.set("automaticValidate".equals(anArguments[0]) && Boolean.FALSE.equals(anArguments[1])); //$NON-NLS-1$
            }
            return "getWorkingCopy".equals(aName) ? copyOfCopy : null; //$NON-NLS-1$
        });
        ILaunchConfiguration configuration = proxy(ILaunchConfiguration.class,
            (aName, anArguments) -> "getAttribute".equals(aName) ? Boolean.TRUE : "getWorkingCopy".equals(aName) ? copy : null); //$NON-NLS-1$ //$NON-NLS-2$

        assertSame(copyOfCopy, LaunchStart.withoutValidation(configuration));
        assertTrue(turnedOff.get());
    }

    @Test
    public void testWithoutValidation_noCheckOfPde() throws Exception {

        ILaunchConfiguration configuration = configuration(aMonitor -> null);

        assertSame(configuration, LaunchStart.withoutValidation(configuration));
    }

    /**
     * Returns the result of the job of a launch, which fails, after it was
     * given up.
     */
    private static IStatus resultOfTheJob(Throwable aFailure) throws Exception {

        CountDownLatch givenUp = new CountDownLatch(1);
        BlockingQueue<IStatus> results = new LinkedBlockingQueue<>();
        IJobChangeListener listener = new JobChangeAdapter() {
            @Override
            public void done(IJobChangeEvent anEvent) {
                if (NAME.equals(anEvent.getJob().getName())) {
                    results.add(anEvent.getResult());
                }
            }
        };
        Job.getJobManager().addJobChangeListener(listener);
        try {
            assertNull(new LaunchStart(configuration(aMonitor -> {
                givenUp.await();
                throw aFailure;
            })).start(in(200), new NullProgressMonitor()));
            givenUp.countDown();
            return results.poll(5, TimeUnit.SECONDS);
        } finally {
            givenUp.countDown();
            Job.getJobManager().removeJobChangeListener(listener);
        }
    }

    private static long in(long aMillis) {
        return System.currentTimeMillis() + aMillis;
    }

    /**
     * Waits for the end of the job of a start.
     */
    private static String waitingAfterTheAnswer() throws InterruptedException {

        long end = in(5000);
        while (LaunchStart.getWaiting() != null && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }

        return LaunchStart.getWaiting();
    }

    /**
     * A configuration, whose launch waits for the answer to a dialog and starts
     * the tests then, even if it has been cancelled.
     */
    private ILaunchConfiguration waitingConfiguration() {
        return configuration(aMonitor -> {
            launching.countDown();
            answered.await();
            canceledAfterTheAnswer.set(aMonitor.isCanceled());
            return launch();
        });
    }

    private static ILaunchConfiguration configuration(Launcher aLauncher) {
        return proxy(ILaunchConfiguration.class, (aName, anArguments) -> {
            switch (aName) {
            case "getName": //$NON-NLS-1$
                return NAME;
            case "getAttribute": //$NON-NLS-1$
                return anArguments[1];
            case "launch": //$NON-NLS-1$
                return aLauncher.launch((IProgressMonitor)anArguments[1]);
            default:
                return null;
            }
        });
    }

    private ILaunch launch() {
        return proxy(ILaunch.class, (aName, anArguments) -> {
            if ("terminate".equals(aName)) { //$NON-NLS-1$
                terminated.countDown();
            }
            return "canTerminate".equals(aName) ? Boolean.TRUE : null; //$NON-NLS-1$
        });
    }

    private static <T> T proxy(Class<T> aType, Behavior aBehavior) {
        SignedPackages.assumeCoreRuntimeLoadable();
        return aType.cast(Proxy.newProxyInstance(LaunchStartTest.class.getClassLoader(), new Class<?>[] { aType },
            (aProxy, aMethod, anArguments) -> aBehavior.invoke(aMethod.getName(), anArguments)));
    }

    private interface Behavior {
        Object invoke(String aName, Object[] anArguments) throws Throwable;
    }

    private interface Launcher {
        ILaunch launch(IProgressMonitor aMonitor) throws Throwable;
    }
}
