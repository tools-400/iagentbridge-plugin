/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.mcp;

import java.util.concurrent.Callable;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Lets the tools, that are not concurrent (see
 * {@link IMcpTool#isConcurrent()}), run one after the other, in the order of
 * their calls. There is one lock per RDi, not per server: a new server starts
 * with new tools, while a call of the stopped one may still end, and a
 * concurrent tool of another plug-in can run a part of its work under the same
 * lock.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
public final class ExclusiveCalls {

    private static final ReentrantLock LOCK = new ReentrantLock(true);

    private ExclusiveCalls() {
    }

    /**
     * Waits for the calls before this one and runs it.
     *
     * @param aCall - the call
     * @return its result
     * @throws InterruptedException if the server stops, while the call waits
     * @throws Exception if the call failed
     */
    public static <T> T call(Callable<T> aCall) throws Exception {
        LOCK.lockInterruptibly();
        try {
            return aCall.call();
        } finally {
            LOCK.unlock();
        }
    }
}
