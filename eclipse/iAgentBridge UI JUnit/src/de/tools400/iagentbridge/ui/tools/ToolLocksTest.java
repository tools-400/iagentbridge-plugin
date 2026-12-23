/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.After;
import org.junit.Test;

import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.ExclusiveCalls;
import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.ui.forwarding.InstanceCalls;

/**
 * Which tools wait for which calls. The test holds the lock: a tool, that takes
 * it, waits; a tool, that does not, goes on and fails at once, because there is
 * no Eclipse here. The test lies in the package of the tools, because it calls
 * a package visible method.
 */
public class ToolLocksTest {

    private static final String DE = "iAgentBridge (de)"; //$NON-NLS-1$
    private static final String OTHER = "iRPGUnit (de)"; //$NON-NLS-1$

    /**
     * Longer than a tool, that does not wait, needs to fail, also on a slow
     * computer
     */
    private static final long WAITS_MILLIS = 1500;

    private final ExecutorService threads = Executors.newCachedThreadPool();
    private final CountDownLatch held = new CountDownLatch(1);
    private final CountDownLatch release = new CountDownLatch(1);

    @After
    public void tearDown() {
        release.countDown();
        threads.shutdownNow();
    }

    /**
     * Otherwise a call, that waits in the test instance behind a long
     * ui_replay, would time out and run there nevertheless.
     */
    @Test
    public void testUiTool_waitsForItsInstance() throws Exception {
        holdInstance();
        assertTrue(waits(new UiSnapshotTool(), "{\"instance\":\"" + DE + "\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("another instance", waits(new UiSnapshotTool(), "{\"instance\":\"" + OTHER + "\"}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Otherwise a busy instance does not answer, who it is, and is terminated
     * with its unsaved changes.
     */
    @Test
    public void testStopLaunch_waitsForItsInstance() throws Exception {
        holdInstance();
        assertTrue(waits(new StopLaunchTool(), "{\"name\":\"" + DE + "\"}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse("force", waits(new StopLaunchTool(), "{\"name\":\"" + DE + "\",\"force\":true}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFalse("another instance", waits(new StopLaunchTool(), "{\"name\":\"" + OTHER + "\"}")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Otherwise two sessions could start two instances of one plug-in at the
     * same time, or one could start during a build.
     */
    @Test
    public void testStartLaunch_waitsForExclusiveCalls() throws Exception {
        holdExclusiveCalls();
        assertTrue(waits(new StartLaunchTool(), "{\"name\":\"" + DE + "\"}")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * A start, that waited longer than its time, still has all of it: without
     * time left it would report a dialog, that does not exist.
     */
    @Test
    public void testStartLaunch_timeStartsAfterTheWait() throws Exception {

        holdExclusiveCalls();
        Future<Long> remaining = threads.submit(() -> StartLaunchTool.startAlone(1, aDeadline -> Long.valueOf(aDeadline.remainingMillis())));
        Thread.sleep(1200);
        assertFalse("it waits", remaining.isDone()); //$NON-NLS-1$
        release.countDown();

        long millis = remaining.get(5, TimeUnit.SECONDS).longValue();
        assertTrue(millis + " ms left", millis > 500); //$NON-NLS-1$
    }

    private void holdInstance() throws InterruptedException {
        threads.submit(() -> InstanceCalls.call(DE, "ui_replay", "", () -> { //$NON-NLS-1$ //$NON-NLS-2$
            held.countDown();
            release.await();
            return null;
        }));
        assertTrue(held.await(5, TimeUnit.SECONDS));
    }

    private void holdExclusiveCalls() throws InterruptedException {
        threads.submit(() -> ExclusiveCalls.call(() -> {
            held.countDown();
            release.await();
            return null;
        }));
        assertTrue(held.await(5, TimeUnit.SECONDS));
    }

    private boolean waits(IMcpTool aTool, String anArguments) throws InterruptedException {
        Future<?> call = threads.submit(() -> aTool.execute(new JsonParser().parse(anArguments).getAsJsonObject()));
        try {
            call.get(WAITS_MILLIS, TimeUnit.MILLISECONDS);
            return false;
        } catch (ExecutionException e) {
            // It went on to Eclipse, which does not run.
            return false;
        } catch (TimeoutException e) {
            return true;
        } finally {
            call.cancel(true);
        }
    }
}
