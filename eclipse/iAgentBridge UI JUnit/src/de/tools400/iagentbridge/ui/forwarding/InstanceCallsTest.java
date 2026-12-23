/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.forwarding;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.After;
import org.junit.Test;

import de.tools400.iagentbridge.mcp.McpToolResult;

/**
 * The calls for a test instance, that wait for each other. The test lies in the
 * package of the class, because it calls a package visible method.
 */
public class InstanceCallsTest {

    private static final String DE = "iAgentBridge (de)"; //$NON-NLS-1$
    private static final String HINT = "Nothing was sent."; //$NON-NLS-1$

    private final ExecutorService threads = Executors.newCachedThreadPool();
    private final CountDownLatch started = new CountDownLatch(1);
    private final CountDownLatch release = new CountDownLatch(1);

    @After
    public void tearDown() {
        release.countDown();
        threads.shutdownNow();
    }

    /**
     * A click behind a long ui_replay is not sent: it would run later, although
     * the agent got an error.
     */
    @Test
    public void testBusy_nothingRuns() throws Exception {

        Future<McpToolResult> replay = startReplay();
        AtomicBoolean sent = new AtomicBoolean();

        McpToolResult click = InstanceCalls.of(DE).call("ui_click", HINT, 1000, () -> { //$NON-NLS-1$
            sent.set(true);
            return McpToolResult.success("clicked"); //$NON-NLS-1$
        });

        assertTrue(click.isError());
        assertEquals("The test instance \"iAgentBridge (de)\" is busy: ui_replay of another call did not end within 1 s. Nothing was sent.", //$NON-NLS-1$
            click.getText());
        release.countDown();
        assertEquals("played", replay.get(5, TimeUnit.SECONDS).getText()); //$NON-NLS-1$
        assertFalse("the click never ran", sent.get()); //$NON-NLS-1$
    }

    @Test
    public void testNextCall_runsAfterTheFirst() throws Exception {

        startReplay();
        Future<McpToolResult> click = threads
            .submit(() -> InstanceCalls.of(DE).call("ui_click", HINT, 5000, () -> McpToolResult.success("clicked " + release.getCount()))); //$NON-NLS-1$ //$NON-NLS-2$
        release.countDown();

        assertEquals("clicked 0", click.get(5, TimeUnit.SECONDS).getText()); //$NON-NLS-1$
    }

    @Test
    public void testOtherInstance_doesNotWait() throws Exception {

        startReplay();

        McpToolResult snapshot = threads
            .submit(() -> InstanceCalls.of("iRPGUnit (de)").call("ui_snapshot", HINT, 0, () -> McpToolResult.success("s"))) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            .get(5, TimeUnit.SECONDS);

        assertEquals("s", snapshot.getText()); //$NON-NLS-1$
    }

    @Test
    public void testFailedCall_letsTheNextOneIn() throws Exception {

        try {
            InstanceCalls.of(DE).call("ui_click", HINT, 0, () -> { //$NON-NLS-1$
                throw new IllegalStateException("x"); //$NON-NLS-1$
            });
        } catch (IllegalStateException e) {
            // The failure of the call.
        }

        Future<McpToolResult> next = threads.submit(() -> InstanceCalls.of(DE).call("ui_click", HINT, 0, () -> McpToolResult.success("ok"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("ok", next.get(5, TimeUnit.SECONDS).getText()); //$NON-NLS-1$
    }

    private Future<McpToolResult> startReplay() throws InterruptedException {
        Future<McpToolResult> replay = threads.submit(() -> InstanceCalls.of(DE).call("ui_replay", HINT, 0, () -> { //$NON-NLS-1$
            started.countDown();
            release.await();
            return McpToolResult.success("played"); //$NON-NLS-1$
        }));
        assertTrue(started.await(5, TimeUnit.SECONDS));
        return replay;
    }
}
