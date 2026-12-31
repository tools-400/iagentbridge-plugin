/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.launches;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.debug.core.model.IProcess;
import org.junit.Test;

import de.tools400.iagentbridge.ui.model.Deadline;
import de.tools400.iagentbridge.ui.test.SignedPackages;

/**
 * The attributes, with which start_launch starts a working copy of a launch
 * configuration, and the start, that waits for a dialog. The test lies in the
 * package of the class, because it calls a package visible method.
 */
public class LaunchStarterTest {

    @Test
    public void testWorkingCopyAttributes_noValidation() {

        Map<String, Boolean> attributes = LaunchStarter.workingCopyAttributes(true);

        // The check of the plug-ins of PDE shows a dialog in this RDi.
        assertEquals(Boolean.FALSE, attributes.get("automaticValidate")); //$NON-NLS-1$
        // PDE of RDi 9.6 and 9.9 takes the splash screen from config.ini, not
        // from the attribute showSplash: -nosplash suppresses it.
        assertEquals(2, attributes.size());
    }

    /**
     * The extension registry caches the names of plugin.xml, translated with
     * plugin*.properties, in the configuration area and does not notice a
     * change of the properties alone: without clearing the area a restarted
     * test instance shows the old names (probe 8 of phase 4, part b).
     */
    @Test
    public void testWorkingCopyAttributes_clearConfigurationArea() {

        Map<String, Boolean> attributes = LaunchStarter.workingCopyAttributes(true);

        assertEquals(Boolean.TRUE, attributes.get("clearConfig")); //$NON-NLS-1$
    }

    /**
     * PDE clears also a configuration area, that the developer chose, which may
     * hold files of the developer or of another launch: start_launch clears
     * only the configuration area of PDE (review 1 of the corrections of phase
     * 4, part b, question F1.1).
     */
    @Test
    public void testWorkingCopyAttributes_ownConfigurationAreaStays() {

        Map<String, Boolean> attributes = LaunchStarter.workingCopyAttributes(false);

        assertFalse(attributes.containsKey("clearConfig")); //$NON-NLS-1$
        assertEquals(Boolean.FALSE, attributes.get("automaticValidate")); //$NON-NLS-1$
        assertEquals(1, attributes.size());
    }

    /**
     * Other calls run during a start: only one, that did not return within its
     * time, waits for a dialog.
     */
    @Test
    public void testGetWaiting_onlyAfterTheDeadline() throws Exception {

        CountDownLatch launching = new CountDownLatch(1);
        CountDownLatch answered = new CountDownLatch(1);
        ILaunchConfiguration configuration = configuration(launching, answered);
        ExecutorService thread = Executors.newSingleThreadExecutor();
        try {
            Future<String> start = thread.submit(() -> {
                try {
                    LaunchStarter.launch(configuration, "run", Deadline.inSeconds(2)); //$NON-NLS-1$
                    return null;
                } catch (LaunchStarter.LaunchException e) {
                    return e.getMessage();
                }
            });
            assertTrue(launching.await(1, TimeUnit.SECONDS));
            assertNull("a normal start", LaunchStarter.getWaiting()); //$NON-NLS-1$

            assertEquals(LaunchStarter.noReturn("iRPGUnit (de)"), start.get(5, TimeUnit.SECONDS)); //$NON-NLS-1$
            assertEquals("iRPGUnit (de)", LaunchStarter.getWaiting()); //$NON-NLS-1$

            answered.countDown();
            assertNull("the dialog was answered", waitingAfterTheEnd()); //$NON-NLS-1$
        } finally {
            answered.countDown();
            thread.shutdownNow();
        }
    }

    /**
     * The server stops during a start, e.g. after 'New Token': RDi goes on with
     * the start, so the next server must know it. The server stops, while the
     * start waits for its job: the job may already run, while the start is
     * still in Job.schedule(), and there the core.jobs of RDi 9.9
     * (JobListeners.waitAndSendEvents) loses an interrupt.
     */
    @Test
    public void testGetWaiting_afterTheEndOfTheServer() throws Exception {

        CountDownLatch launching = new CountDownLatch(1);
        CountDownLatch answered = new CountDownLatch(1);
        ILaunchConfiguration configuration = configuration(launching, answered);
        AtomicReference<Thread> starter = new AtomicReference<>();
        ExecutorService thread = Executors.newSingleThreadExecutor();
        try {
            Future<ILaunch> start = thread.submit(() -> {
                starter.set(Thread.currentThread());
                return LaunchStarter.launch(configuration, "run", Deadline.inSeconds(30)); //$NON-NLS-1$
            });
            assertTrue(launching.await(5, TimeUnit.SECONDS));
            assertTrue("the start waits for the job", waitsForTheJob(starter.get())); //$NON-NLS-1$

            thread.shutdownNow();
            try {
                start.get(5, TimeUnit.SECONDS);
                fail("The start was not interrupted."); //$NON-NLS-1$
            } catch (ExecutionException e) {
                assertTrue(e.toString(), e.getCause() instanceof InterruptedException);
            }
            assertEquals("iRPGUnit (de)", LaunchStarter.getWaiting()); //$NON-NLS-1$

            answered.countDown();
            assertNull("the start ended", waitingAfterTheEnd()); //$NON-NLS-1$
        } finally {
            answered.countDown();
            thread.shutdownNow();
        }
    }

    /**
     * Waits, until a thread waits in Job.join(): then it has left
     * Job.schedule().
     *
     * @return <code>false</code>, if it does not within 5 s
     */
    private static boolean waitsForTheJob(Thread aThread) throws InterruptedException {
        Deadline end = Deadline.inSeconds(5);
        while (!end.isExpired()) {
            for (StackTraceElement frame : aThread.getStackTrace()) {
                if (Job.class.getName().equals(frame.getClassName()) && "join".equals(frame.getMethodName())) { //$NON-NLS-1$
                    return true;
                }
            }
            Thread.sleep(1);
        }
        return false;
    }

    /**
     * Waits for the end of the job of a start.
     */
    private static String waitingAfterTheEnd() throws InterruptedException {
        Deadline end = Deadline.inSeconds(5);
        while (LaunchStarter.getWaiting() != null && !end.isExpired()) {
            Thread.sleep(20);
        }
        return LaunchStarter.getWaiting();
    }

    /**
     * A configuration, whose launch waits for an answer.
     */
    private static ILaunchConfiguration configuration(CountDownLatch aLaunching, CountDownLatch anAnswered) {
        ILaunch launch = proxy(ILaunch.class, (aName, anArguments) -> "getProcesses".equals(aName) ? new IProcess[1] : null); //$NON-NLS-1$
        ILaunchConfigurationWorkingCopy copyOfCopy = proxy(ILaunchConfigurationWorkingCopy.class, (aName, anArguments) -> {
            if (!"launch".equals(aName)) { //$NON-NLS-1$
                return null;
            }
            aLaunching.countDown();
            anAnswered.await();
            return launch;
        });
        ILaunchConfigurationWorkingCopy copy = proxy(ILaunchConfigurationWorkingCopy.class,
            (aName, anArguments) -> "getAttribute".equals(aName) ? anArguments[1] : "getWorkingCopy".equals(aName) ? copyOfCopy : null); //$NON-NLS-1$ //$NON-NLS-2$
        return proxy(ILaunchConfiguration.class,
            (aName, anArguments) -> "getName".equals(aName) ? "iRPGUnit (de)" : "getWorkingCopy".equals(aName) ? copy : null); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static <T> T proxy(Class<T> aType, Behavior aBehavior) {
        SignedPackages.assumeCoreRuntimeLoadable();
        return aType.cast(Proxy.newProxyInstance(LaunchStarterTest.class.getClassLoader(), new Class<?>[] { aType },
            (aProxy, aMethod, anArguments) -> aBehavior.invoke(aMethod.getName(), anArguments)));
    }

    private interface Behavior {
        Object invoke(String aName, Object[] anArguments) throws Exception;
    }

    @Test
    public void testProgramArguments_noSplash() {
        // The splash screen takes the focus of the operating system.
        assertEquals("-nosplash", LaunchStarter.programArguments(null)); //$NON-NLS-1$
        assertEquals("-nosplash", LaunchStarter.programArguments(" ")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-nosplash -os win32 -nl de", LaunchStarter.programArguments("-os win32 -nl de")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testProgramArguments_noSplashAlready() {
        assertEquals("-nosplash -nl de", LaunchStarter.programArguments("-nosplash -nl de")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-nl de -nosplash", LaunchStarter.programArguments("-nl de -nosplash")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testProgramArguments_similarArgumentIsNoSplash() {
        assertEquals("-nosplash -nosplashx", LaunchStarter.programArguments("-nosplashx")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * In front, an open quote or -vmargs in the program arguments does not
     * swallow it.
     */
    @Test
    public void testProgramArguments_inFront() {
        assertEquals("-nosplash -data \"C:\\my ws", LaunchStarter.programArguments("-data \"C:\\my ws")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-nosplash -nl de -vmargs -Xmx1g", LaunchStarter.programArguments("-nl de -vmargs -Xmx1g")); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
