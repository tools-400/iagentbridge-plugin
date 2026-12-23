/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.forwarding;

import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import de.tools400.iagentbridge.mcp.McpToolResult;

/**
 * Lets the calls of the UI tools, start_launch and stop_launch work with a test
 * instance one after the other, while calls for other test instances run. The
 * RDi, that forwards the calls, waits before it sends one: a call, that waited
 * in the test instance behind a long ui_replay, would end with a timeout here
 * and run there nevertheless.
 * <p>
 * No call holds this lock and the one of ExclusiveCalls at the same time, so
 * that two calls never wait for each other.
 */
public final class InstanceCalls {

    /** Time, that a call waits for the ones before it */
    private static final long WAIT_MILLIS = 30000;

    /** By the name of the launch configuration */
    private static final Map<String, InstanceCalls> INSTANCES = new ConcurrentHashMap<>();

    private final String instance;
    private final ReentrantLock lock = new ReentrantLock(true);

    /** Tool of the call, that works with the test instance */
    private volatile String tool;

    private InstanceCalls(String anInstance) {
        instance = anInstance;
    }

    /**
     * Returns the calls of a test instance.
     *
     * @param anInstance - name of its launch configuration
     * @return the calls
     */
    public static InstanceCalls of(String anInstance) {
        return INSTANCES.computeIfAbsent(anInstance, InstanceCalls::new);
    }

    /**
     * Runs a call, as soon as the calls before it ended.
     *
     * @param anInstance - name of the launch configuration
     * @param aTool - name of the tool
     * @param aHint - what the agent does, if another call takes too long
     * @param aCall - the call
     * @return its result, or an error, if another call takes too long
     * @throws Exception if the call failed or the server stops
     */
    public static McpToolResult call(String anInstance, String aTool, String aHint, Callable<McpToolResult> aCall) throws Exception {
        return of(anInstance).call(aTool, aHint, WAIT_MILLIS, aCall);
    }

    McpToolResult call(String aTool, String aHint, long aWaitMillis, Callable<McpToolResult> aCall) throws Exception {

        if (!enter(aTool, aWaitMillis)) {
            return McpToolResult.error(busy(aWaitMillis) + " " + aHint); //$NON-NLS-1$
        }
        try {
            return aCall.call();
        } finally {
            leave();
        }
    }

    /**
     * Waits for the calls before this one. After <code>true</code> the caller
     * must call {@link #leave()}.
     *
     * @param aTool - name of the tool
     * @return <code>false</code>, if another call takes too long
     * @throws InterruptedException if the server stops
     */
    public boolean enter(String aTool) throws InterruptedException {
        return enter(aTool, WAIT_MILLIS);
    }

    private boolean enter(String aTool, long aWaitMillis) throws InterruptedException {
        if (!lock.tryLock(aWaitMillis, TimeUnit.MILLISECONDS)) {
            return false;
        }
        tool = aTool;
        return true;
    }

    /**
     * Lets the next call work with the test instance.
     */
    public void leave() {
        tool = null;
        lock.unlock();
    }

    private String busy(long aWaitMillis) {
        String running = tool;
        return "The test instance \"" + instance + "\" is busy: " + (running == null ? "another call" : running + " of another call") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            + " did not end within " + TimeUnit.MILLISECONDS.toSeconds(aWaitMillis) + " s."; //$NON-NLS-1$ //$NON-NLS-2$
    }
}
