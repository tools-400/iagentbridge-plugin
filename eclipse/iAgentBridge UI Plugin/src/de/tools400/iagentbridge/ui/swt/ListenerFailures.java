/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.commands.IExecutionListener;
import org.eclipse.core.commands.IExecutionListenerWithChecks;
import org.eclipse.core.commands.NotEnabledException;
import org.eclipse.core.commands.NotHandledException;
import org.eclipse.core.commands.common.CommandException;
import org.eclipse.core.commands.common.NotDefinedException;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.ICommandService;

/**
 * Catches the exceptions and errors of the listeners of an action, and the
 * failures of the commands, that it executes.
 * <p>
 * Since the SWT of RDi 9.8, notifyListeners passes an exception of a listener
 * to the runtime exception handler of the display and an error to its error
 * handler. The workbench sets handlers, that do not throw them again, so that
 * the action would not see them. For the time of the action this class puts
 * handlers in front, that hold the failures of the own calls of the action and
 * pass every failure on to the handler before, so that the workbench still
 * handles it.
 * <p>
 * A listener may also catch the exception of a command and only log it: the
 * menu items and tool items of the workbench (CommandAction,
 * CommandContributionItem) do so, e.g. when the item is enabled, but its
 * command is not enabled or has no handler in the current state of the
 * workbench. The log does not show it reliably: the workbench of RDi 9.6 logs
 * the cause of an ExecutionException instead of the exception, and
 * CommandContributionItem goes through the StatusManager. So for the time of
 * the action a listener of the command service holds the failures, that
 * Command.executeWithChecks reports to it in the thread, that executes the
 * command - not defined, not enabled, not handled, and the ExecutionException
 * of a handler -, if the UI thread executes it in the own calls of the action.
 * In RDi 9.6 the ExecutionException of a handler does not reach it: the
 * dependency injection of E4 wraps it in an InjectionException, which
 * HandlerServiceHandler of org.eclipse.e4.core.commands 0.11 does not unwrap,
 * so Command.executeWithChecks reports nothing after preExecute, and an action,
 * whose handler failed, reports success there.
 * <p>
 * A failure comes from a nested event loop and is not held, if a frame of
 * Display.readAndDispatch, Synchronizer.runAsyncMessages or Display.runTimer
 * lies on the stack above the depth, that the action had at its start: then it
 * was thrown e.g. by the next action in a dialog, that the action opened, or by
 * other code of the UI thread, also in the loop of a native dialog, which does
 * not call readAndDispatch. The depth, not the name of a method, finds the
 * frame of the action, because all actions run the same code. Nothing is held,
 * while a native dialog is open: then the action waits in Windows, and the loop
 * of the dialog runs other code without such a frame, e.g. the Settings
 * listeners.
 * <p>
 * The SWT of RDi 9.6 has no such handlers: there the exception reaches the
 * action anyway. The handlers are set by reflection, because the plug-in is
 * built against the SWT of RDi 9.6. Used in the UI thread only.
 */
public final class ListenerFailures {

    private static final String[][] NESTED_LOOPS = { //
        { "org.eclipse.swt.widgets.Display", "readAndDispatch" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "org.eclipse.swt.widgets.Synchronizer", "runAsyncMessages" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "org.eclipse.swt.widgets.Display", "runTimer" } }; //$NON-NLS-1$ //$NON-NLS-2$

    /** The commands of the workbench */
    private static final CommandListeners WORKBENCH_COMMANDS = new CommandListeners() {

        @Override
        public void add(IExecutionListener aListener) {
            ICommandService commands = commandService();
            if (commands != null) {
                commands.addExecutionListener(aListener);
            }
        }

        @Override
        public void remove(IExecutionListener aListener) {
            ICommandService commands = commandService();
            if (commands != null) {
                commands.removeExecutionListener(aListener);
            }
        }

        private ICommandService commandService() {
            return PlatformUI.isWorkbenchRunning() ? PlatformUI.getWorkbench().getService(ICommandService.class) : null;
        }
    };

    /**
     * Adds and removes the listeners of the execution of commands: those of the
     * workbench, or those of a test.
     */
    interface CommandListeners {

        /**
         * Adds a listener.
         *
         * @param aListener - the listener
         */
        void add(IExecutionListener aListener);

        /**
         * Removes a listener.
         *
         * @param aListener - the listener
         */
        void remove(IExecutionListener aListener);
    }

    private ListenerFailures() {
    }

    /**
     * Runs an action with the handlers in front and a listener of the commands
     * of the workbench.
     *
     * @param aDisplay - the display
     * @param anAction - the action
     * @return result of the action
     * @throws ListenerFailedException if a listener of the own calls of the
     *         action failed, and the failure did not reach the action, or a
     *         command of the own calls failed or did not run
     * @throws Exception exception of the action
     */
    public static <T> T run(Display aDisplay, Callable<T> anAction) throws Exception {
        return run(aDisplay, anAction, WORKBENCH_COMMANDS);
    }

    /**
     * Runs an action like {@link #run(Display, Callable)}, with a listener of
     * the commands, that a test gives.
     *
     * @param aDisplay - the display
     * @param anAction - the action
     * @param aCommands - the commands, whose failures are held during the
     *        action
     * @return result of the action
     * @throws ListenerFailedException if a listener of the own calls of the
     *         action failed, and the failure did not reach the action, or a
     *         command of the own calls failed or did not run
     * @throws Exception exception of the action
     */
    static <T> T run(Display aDisplay, Callable<T> anAction, CommandListeners aCommands) throws Exception {

        if (aDisplay == null) {
            // Tests outside of RDi, without a display.
            return anAction.call();
        }

        int depth = new Throwable().getStackTrace().length;
        List<ListenerFailedException> held = new ArrayList<>();
        IExecutionListener commands = new CommandFailures(aDisplay, Thread.currentThread(), depth, held);

        T result;
        aCommands.add(commands);
        try {
            result = runWithHandlers(aDisplay, anAction, depth, held);
        } finally {
            aCommands.remove(commands);
        }

        if (!held.isEmpty()) {
            throw held.get(0);
        }

        return result;
    }

    /**
     * Runs the action with the handlers of the display in front, if the SWT has
     * them.
     */
    @SuppressWarnings("unchecked")
    private static <T> T runWithHandlers(Display aDisplay, Callable<T> anAction, int aDepth, List<ListenerFailedException> aHeld) throws Exception {

        Method getRuntime;
        Method setRuntime;
        Method getError;
        Method setError;
        try {
            getRuntime = Display.class.getMethod("getRuntimeExceptionHandler"); //$NON-NLS-1$
            setRuntime = Display.class.getMethod("setRuntimeExceptionHandler", Consumer.class); //$NON-NLS-1$
            getError = Display.class.getMethod("getErrorHandler"); //$NON-NLS-1$
            setError = Display.class.getMethod("setErrorHandler", Consumer.class); //$NON-NLS-1$
        } catch (NoSuchMethodException e) {
            // The SWT of RDi 9.6: the failure reaches the action.
            return anAction.call();
        }

        Consumer<RuntimeException> runtimeBefore = (Consumer<RuntimeException>)getRuntime.invoke(aDisplay);
        Consumer<Error> errorBefore = (Consumer<Error>)getError.invoke(aDisplay);
        Consumer<RuntimeException> runtimeHandler = anException -> {
            hold(aDisplay, new ListenerFailedException(anException), aDepth, aHeld);
            runtimeBefore.accept(anException);
        };
        Consumer<Error> errorHandler = anError -> {
            hold(aDisplay, new ListenerFailedException(anError), aDepth, aHeld);
            errorBefore.accept(anError);
        };

        setRuntime.invoke(aDisplay, runtimeHandler);
        setError.invoke(aDisplay, errorHandler);
        try {
            return anAction.call();
        } finally {
            setRuntime.invoke(aDisplay, runtimeBefore);
            setError.invoke(aDisplay, errorBefore);
        }
    }

    /**
     * Holds a failure, unless it comes from a nested event loop or from the
     * loop of a native dialog, or is held already.
     *
     * @param aFailure - the exception, whose cause is the failure
     */
    private static void hold(Display aDisplay, ListenerFailedException aFailure, int aDepth, List<ListenerFailedException> aHeld) {

        if (NativeDialogs.find(aDisplay) != null) {
            return;
        }

        StackTraceElement[] stack = new Throwable().getStackTrace();
        for (int i = 0; i < stack.length - aDepth; i++) {
            for (String[] loop : NESTED_LOOPS) {
                if (loop[0].equals(stack[i].getClassName()) && loop[1].equals(stack[i].getMethodName())) {
                    return;
                }
            }
        }

        for (ListenerFailedException held : aHeld) {
            if (held.getCause() == aFailure.getCause()) {
                return;
            }
        }
        aHeld.add(aFailure);
    }

    /**
     * Holds the failures of the commands, that the UI thread executes during
     * the action. Command.executeWithChecks calls it in the thread, that
     * executes the command, before it throws the exception.
     */
    private static final class CommandFailures implements IExecutionListenerWithChecks {

        private final Display display;
        private final Thread uiThread;
        private final int depth;
        private final List<ListenerFailedException> held;

        CommandFailures(Display aDisplay, Thread aThread, int aDepth, List<ListenerFailedException> aHeld) {
            display = aDisplay;
            uiThread = aThread;
            depth = aDepth;
            held = aHeld;
        }

        @Override
        public void notDefined(String aCommandId, NotDefinedException anException) {
            failed(anException);
        }

        @Override
        public void notEnabled(String aCommandId, NotEnabledException anException) {
            failed(anException);
        }

        @Override
        public void notHandled(String aCommandId, NotHandledException anException) {
            failed(anException);
        }

        @Override
        public void postExecuteFailure(String aCommandId, ExecutionException anException) {
            failed(anException);
        }

        @Override
        public void postExecuteSuccess(String aCommandId, Object aReturnValue) {
        }

        @Override
        public void preExecute(String aCommandId, ExecutionEvent anEvent) {
        }

        private void failed(CommandException anException) {
            if (Thread.currentThread() == uiThread) {
                hold(display, ListenerFailedException.ofCommand(anException), depth, held);
            }
        }
    }
}
