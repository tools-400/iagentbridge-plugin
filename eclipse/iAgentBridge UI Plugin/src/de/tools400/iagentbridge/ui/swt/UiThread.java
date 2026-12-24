/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.eclipse.swt.SWT;
import org.eclipse.swt.SWTException;
import org.eclipse.swt.widgets.Display;

import de.tools400.iagentbridge.ui.model.Deadline;
import de.tools400.iagentbridge.ui.model.Hints;

/**
 * Runs code in the UI thread without blocking the thread of the MCP server for
 * longer than a timeout. In the test instance the UI tools run one after the
 * other, so one, that waits for a busy UI thread with Display.syncExec, would
 * block all of them.
 * <p>
 * The methods with an Executor use no type of SWT: the executor passes the code
 * to the UI thread, e.g. Display.asyncExec. So they can be tested outside of
 * RDi.
 */
public final class UiThread {

    private static final int WAITING = 0;
    private static final int STARTED = 1;
    private static final int FINISHED = 2;
    private static final int EXPIRED = 3;
    private static final int ABANDONED = 4;

    /** Frames of a stack, after which its text is cut */
    static final int MAX_STACK_FRAMES = 60;

    private UiThread() {
    }

    /**
     * Returns the stack of an action, that runs in the UI thread and has not
     * returned, as text: the frames above {@link #act}, the innermost first.
     * The frames below, which started the action, say nothing about it.
     *
     * @param aStack - the stack of the UI thread
     * @return a line for each frame, each after a line feed; at most
     *         {@value #MAX_STACK_FRAMES} frames
     */
    public static String describeStack(StackTraceElement[] aStack) {

        int end = 0;
        while (end < aStack.length && !UiThread.class.getName().equals(aStack[end].getClassName())) {
            end++;
        }

        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(end, MAX_STACK_FRAMES); i++) {
            text.append("\n  at ").append(aStack[i]); //$NON-NLS-1$
        }
        if (end > MAX_STACK_FRAMES) {
            text.append("\n  ... ").append(end - MAX_STACK_FRAMES).append(" more"); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return text.toString();
    }

    /**
     * Returns the executor, that passes code to the UI thread with asyncExec.
     * After the end of the display, e.g. when an action closed the last dialog
     * of a closing workbench, it throws a RejectedExecutionException, which the
     * tools handle without types of SWT.
     *
     * @param aDisplay - the display
     * @return executor
     */
    public static Executor executor(Display aDisplay) {
        return aRunnable -> {
            try {
                aDisplay.asyncExec(aRunnable);
            } catch (SWTException e) {
                if (e.code == SWT.ERROR_DEVICE_DISPOSED) {
                    throw new RejectedExecutionException(displayEnded(), e);
                }
                throw e;
            }
        };
    }

    /**
     * Returns the text for the end of the display.
     *
     * @return text
     */
    static String displayEnded() {
        return "The display of the test instance has ended. " + Hints.INSTANCE_RUNS; //$NON-NLS-1$
    }

    /**
     * Runs code in the UI thread and returns its result. The code is passed
     * with asyncExec; this thread waits at most the timeout for it. Code, that
     * gets its turn after the timeout, is skipped.
     *
     * @param aDisplay - the display
     * @param aTimeoutSeconds - timeout
     * @param aCallable - code, that runs in the UI thread
     * @return result of the code
     * @throws UiThreadBusyException if the UI thread did not run the code
     *         within the timeout
     * @throws Exception exception of the code
     */
    public static <T> T read(Display aDisplay, int aTimeoutSeconds, Callable<T> aCallable) throws Exception {
        return read(aDisplay, aTimeoutSeconds, aCallable, null);
    }

    /**
     * Runs code in the UI thread and returns its result, like
     * {@link #read(Display, int, Callable)}; the result of code, that starts
     * within the timeout and ends after it, goes to a consumer.
     *
     * @param aDisplay - the display
     * @param aTimeoutSeconds - timeout
     * @param aCallable - code, that runs in the UI thread
     * @param aLateResult - gets in the UI thread the result of code, that ended
     *        without an exception after this thread stopped waiting, e.g. to
     *        undo, what the code changed; or <code>null</code>
     * @return result of the code
     * @throws UiThreadBusyException if the UI thread did not run the code
     *         within the timeout
     * @throws Exception exception of the code
     */
    public static <T> T read(Display aDisplay, int aTimeoutSeconds, Callable<T> aCallable, Consumer<T> aLateResult) throws Exception {

        if (aDisplay.getThread() == Thread.currentThread()) {
            return aCallable.call();
        }

        return read(executor(aDisplay), Deadline.inSeconds(aTimeoutSeconds), aCallable, aLateResult);
    }

    /**
     * Runs code in the UI thread and returns its result, within the time left
     * of a deadline. Code, that gets its turn after the deadline, is skipped.
     *
     * @param anExecutor - passes the code to the UI thread
     * @param aDeadline - deadline of the call
     * @param aCallable - code, that runs in the UI thread
     * @return result of the code
     * @throws UiThreadBusyException if the UI thread did not run the code
     *         before the deadline
     * @throws Exception exception of the code
     */
    public static <T> T read(Executor anExecutor, Deadline aDeadline, Callable<T> aCallable) throws Exception {
        return read(anExecutor, aDeadline, aCallable, null);
    }

    /**
     * Runs code in the UI thread and returns its result, within the time left
     * of a deadline, like {@link #read(Executor, Deadline, Callable)}; the
     * result of code, that starts before the deadline and ends after it, goes
     * to a consumer (check of review 1.3 of phase 6: else e.g. a title bar,
     * that ui_screenshot drew active, would stay so).
     *
     * @param anExecutor - passes the code to the UI thread
     * @param aDeadline - deadline of the call
     * @param aCallable - code, that runs in the UI thread
     * @param aLateResult - gets in the UI thread the result of code, that ended
     *        without an exception after this thread stopped waiting; or
     *        <code>null</code>
     * @return result of the code
     * @throws UiThreadBusyException if the UI thread did not run the code
     *         before the deadline
     * @throws Exception exception of the code
     */
    public static <T> T read(Executor anExecutor, Deadline aDeadline, Callable<T> aCallable, Consumer<T> aLateResult) throws Exception {

        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        // WAITING, STARTED, then FINISHED by the code or EXPIRED by this
        // thread: whoever comes second knows, that the other one is done.
        AtomicInteger state = new AtomicInteger(WAITING);
        CountDownLatch done = new CountDownLatch(1);

        anExecutor.execute(() -> {
            if (!state.compareAndSet(WAITING, STARTED)) {
                return;
            }
            try {
                result.set(aCallable.call());
            } catch (Throwable e) {
                failure.set(e);
            } finally {
                done.countDown();
            }
            if (!state.compareAndSet(STARTED, FINISHED) && aLateResult != null && failure.get() == null) {
                aLateResult.accept(result.get());
            }
        });

        if (!done.await(aDeadline.remainingMillis(), TimeUnit.MILLISECONDS)
            && (state.compareAndSet(WAITING, EXPIRED) || state.compareAndSet(STARTED, EXPIRED))) {
            throw new UiThreadBusyException(aDeadline.getSeconds());
        }

        return valueOrFailure(result, failure);
    }

    /**
     * Runs an action in the UI thread. Unlike {@link #read}, an action may open
     * a modal dialog, whose event loop runs, until the user or the next tool
     * closes it; then the action does not return for a long time, while the UI
     * thread is not busy.
     * <ul>
     * <li>The action ends within the wait: <code>DONE</code>.</li>
     * <li>Otherwise a probe is passed to the UI thread. It gets its turn, while
     * the action has not returned: <code>NOT_RETURNED</code>. An event loop
     * runs within the action, as a rule that of a dialog. The probe gets its
     * turn after the end of the action: DONE.</li>
     * <li>The probe gets no turn before the deadline: the action has started
     * and still runs - <code>STILL_RUNNING</code> - or has not started and
     * never runs - <code>NOT_EXECUTED</code>, so that a repeated call does not
     * act twice.</li>
     * </ul>
     * A state, that changes with compareAndSet only, decides between start and
     * expiry of the action.
     *
     * @param anExecutor - passes the code to the UI thread, in the order of the
     *        calls
     * @param aDeadline - deadline of the call
     * @param aWaitMillis - time to wait for the end of the action, before the
     *        probe is passed
     * @param anAction - the action
     * @param aLateEnd - called in the UI thread, when an action ends, after
     *        this method returned NOT_RETURNED or STILL_RUNNING, with the
     *        exception of the action or <code>null</code>
     * @return outcome; with DONE the result of the action
     * @throws Exception exception of an action, that ended within the call
     */
    public static <T> Outcome<T> act(Executor anExecutor, Deadline aDeadline, long aWaitMillis, Callable<T> anAction, Consumer<Throwable> aLateEnd)
        throws Exception {

        AtomicInteger state = new AtomicInteger(WAITING);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        anExecutor.execute(() -> {
            if (!state.compareAndSet(WAITING, STARTED)) {
                return;
            }
            Throwable thrown = null;
            try {
                result.set(anAction.call());
            } catch (Throwable e) {
                thrown = e;
                failure.set(e);
            }
            if (!state.compareAndSet(STARTED, FINISHED)) {
                // The call has returned already.
                aLateEnd.accept(thrown);
            }
            done.countDown();
        });

        if (done.await(Math.min(aWaitMillis, aDeadline.remainingMillis()), TimeUnit.MILLISECONDS)) {
            return Outcome.done(valueOrFailure(result, failure));
        }

        CountDownLatch probe = new CountDownLatch(1);
        anExecutor.execute(probe::countDown);
        boolean answered = probe.await(aDeadline.remainingMillis(), TimeUnit.MILLISECONDS);

        if (state.compareAndSet(WAITING, EXPIRED)) {
            return Outcome.notExecuted(aDeadline.getSeconds());
        }
        if (state.compareAndSet(STARTED, ABANDONED)) {
            return answered ? Outcome.<T> notReturned() : Outcome.<T> stillRunning(aDeadline.getSeconds());
        }

        // FINISHED: the action has ended meanwhile.
        done.await();
        return Outcome.done(valueOrFailure(result, failure));
    }

    private static <T> T valueOrFailure(AtomicReference<T> aResult, AtomicReference<Throwable> aFailure) throws Exception {

        Throwable e = aFailure.get();
        if (e instanceof Exception) {
            throw (Exception)e;
        }
        if (e instanceof Error) {
            throw (Error)e;
        }

        return aResult.get();
    }

    /**
     * The outcome of an action.
     *
     * @param <T> - type of the result of the action
     */
    public static final class Outcome<T> {

        /**
         * Kind of the outcome.
         */
        public enum Kind {
            /** The action has ended. */
            DONE,
            /** The action has not returned, but the UI thread answers. */
            NOT_RETURNED,
            /** The action has started and the UI thread does not answer. */
            STILL_RUNNING,
            /** The action has not started and never runs. */
            NOT_EXECUTED
        }

        private final Kind kind;
        private final T value;
        private final int seconds;

        private Outcome(Kind aKind, T aValue, int aSeconds) {
            kind = aKind;
            value = aValue;
            seconds = aSeconds;
        }

        static <T> Outcome<T> done(T aValue) {
            return new Outcome<>(Kind.DONE, aValue, 0);
        }

        static <T> Outcome<T> notReturned() {
            return new Outcome<>(Kind.NOT_RETURNED, null, 0);
        }

        static <T> Outcome<T> stillRunning(int aSeconds) {
            return new Outcome<>(Kind.STILL_RUNNING, null, aSeconds);
        }

        static <T> Outcome<T> notExecuted(int aSeconds) {
            return new Outcome<>(Kind.NOT_EXECUTED, null, aSeconds);
        }

        public Kind getKind() {
            return kind;
        }

        /**
         * Returns the result of the action.
         *
         * @return result, if the kind is DONE, otherwise <code>null</code>
         */
        public T getValue() {
            return value;
        }

        /**
         * Returns the seconds of the deadline, for STILL_RUNNING and
         * NOT_EXECUTED.
         *
         * @return seconds
         */
        public int getSeconds() {
            return seconds;
        }
    }
}
