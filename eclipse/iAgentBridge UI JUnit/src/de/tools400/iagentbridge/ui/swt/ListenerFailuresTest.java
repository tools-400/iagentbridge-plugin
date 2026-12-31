/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.Category;
import org.eclipse.core.commands.Command;
import org.eclipse.core.commands.CommandManager;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.commands.IExecutionListener;
import org.eclipse.core.commands.IHandler;
import org.eclipse.core.commands.NotEnabledException;
import org.eclipse.core.commands.NotHandledException;
import org.eclipse.core.commands.ParameterizedCommand;
import org.eclipse.core.commands.common.CommandException;
import org.eclipse.core.commands.common.NotDefinedException;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * The failures, that ListenerFailures holds during an action: the failures of
 * the commands, that the UI thread executes in the own calls of the action,
 * also if the caller only logs them, like a menu item of the workbench does,
 * and the exceptions of listeners. The commands belong to a CommandManager of
 * the test and run through Command.executeWithChecks like in the workbench; the
 * shell lies outside of the screen, and a native dialog is only registered in
 * the display, like SWT does it in open(), and not shown.
 */
public class ListenerFailuresTest {

    private static final String RESULT = "done"; //$NON-NLS-1$

    private final CommandManager manager = new CommandManager();
    private final List<IExecutionListener> listeners = new CopyOnWriteArrayList<>();
    private final ListenerFailures.CommandListeners commands = new ListenerFailures.CommandListeners() {

        @Override
        public void add(IExecutionListener aListener) {
            listeners.add(aListener);
            manager.addExecutionListener(aListener);
        }

        @Override
        public void remove(IExecutionListener aListener) {
            listeners.remove(aListener);
            manager.removeExecutionListener(aListener);
        }
    };

    private Category category;
    private Display display;
    private boolean ownDisplay;
    private Shell shell;
    private Consumer<RuntimeException> runtimeHandler;

    @Before
    public void setUp() throws Exception {
        category = manager.getCategory("test"); //$NON-NLS-1$
        category.define("test", null); //$NON-NLS-1$
        display = Display.getCurrent();
        if (display == null) {
            display = new Display();
            ownDisplay = true;
        }
        shell = new Shell(display, SWT.SHELL_TRIM | SWT.NO_FOCUS);
        shell.setBounds(-5000, -5000, 200, 100);
        runtimeHandler = getRuntimeHandler();
    }

    @After
    public void tearDown() throws Exception {
        setNativeDialog(null);
        if (runtimeHandler != null) {
            setRuntimeHandler(runtimeHandler);
        }
        shell.dispose();
        if (ownDisplay) {
            display.dispose();
        }
    }

    /**
     * A menu item, whose command is not enabled: the item catches the exception
     * and only logs it, the action fails with it, and the listener of the
     * commands is removed.
     */
    @Test
    public void testNotEnabled() throws Exception {

        Command command = command("test.disabled", new AbstractHandler() { //$NON-NLS-1$

            @Override
            public Object execute(ExecutionEvent anEvent) {
                return null;
            }

            @Override
            public boolean isEnabled() {
                return false;
            }
        });

        ListenerFailedException held = held(() -> {
            assertEquals(1, listeners.size());
            return RESULT + executeLikeAMenuItem(command);
        });

        assertTrue(held.getCause() instanceof NotEnabledException);
        assertTrue(held.getMessage(), held.getMessage().startsWith("The command of the action did not run: ")); //$NON-NLS-1$
        assertTrue(listeners.isEmpty());
    }

    @Test
    public void testNotHandled() throws Exception {

        Command command = command("test.unhandled", null); //$NON-NLS-1$
        ListenerFailedException held = held(() -> RESULT + executeLikeAMenuItem(command));

        assertTrue(held.getCause() instanceof NotHandledException);
        assertTrue(held.getMessage(), held.getMessage().startsWith("The command of the action did not run: ")); //$NON-NLS-1$
    }

    @Test
    public void testNotDefined() throws Exception {

        Command command = manager.getCommand("test.undefined"); //$NON-NLS-1$
        ListenerFailedException held = held(() -> RESULT + executeLikeAMenuItem(command));

        assertTrue(held.getCause() instanceof NotDefinedException);
        assertTrue(held.getMessage(), held.getMessage().startsWith("The command of the action failed: ")); //$NON-NLS-1$
    }

    /**
     * A handler, that fails with an ExecutionException with a cause: the action
     * fails with the ExecutionException. The handler is set to the command
     * directly; in the workbench of RDi 9.6 the dependency injection of E4
     * wraps the exception, and the action does not see it.
     */
    @Test
    public void testExecutionFailed() throws Exception {

        IllegalStateException cause = new IllegalStateException("cause"); //$NON-NLS-1$
        ExecutionException failure = new ExecutionException("handler failed", cause); //$NON-NLS-1$
        Command command = command("test.failing", new AbstractHandler() { //$NON-NLS-1$

            @Override
            public Object execute(ExecutionEvent anEvent) throws ExecutionException {
                throw failure;
            }
        });

        ListenerFailedException held = held(() -> RESULT + executeLikeAMenuItem(command));

        assertSame(failure, held.getCause());
        assertTrue(held.getMessage(), held.getMessage().startsWith("The command of the action failed: ")); //$NON-NLS-1$
    }

    /**
     * Of two failures the first one is reported.
     */
    @Test
    public void testFirstFailure() throws Exception {

        Command first = command("test.first", null); //$NON-NLS-1$
        Command second = manager.getCommand("test.second"); //$NON-NLS-1$
        ListenerFailedException held = held(() -> RESULT + executeLikeAMenuItem(first) + executeLikeAMenuItem(second));

        assertTrue(held.getCause() instanceof NotHandledException);
    }

    /**
     * A command, that runs, does not fail the action.
     */
    @Test
    public void testExecuted() throws Exception {

        Command command = command("test.working", new AbstractHandler() { //$NON-NLS-1$

            @Override
            public Object execute(ExecutionEvent anEvent) {
                return null;
            }
        });

        assertEquals(RESULT, ListenerFailures.run(display, () -> RESULT + executeLikeAMenuItem(command), commands));
    }

    /**
     * A command, that another thread executes during the action, belongs to
     * that thread.
     */
    @Test
    public void testOtherThread() throws Exception {

        Command command = command("test.unhandled", null); //$NON-NLS-1$
        assertEquals(RESULT, ListenerFailures.run(display, () -> {
            Thread thread = new Thread(() -> executeLikeAMenuItem(command));
            thread.start();
            thread.join();
            return RESULT;
        }, commands));
    }

    /**
     * A command, that is executed in a nested event loop of the action, belongs
     * to the code, that the loop runs, e.g. the next action in a dialog, that
     * the action opened.
     */
    @Test
    public void testNestedLoop() throws Exception {

        Command command = command("test.unhandled", null); //$NON-NLS-1$
        assertEquals(RESULT, ListenerFailures.run(display, () -> {
            boolean[] executed = new boolean[1];
            display.asyncExec(() -> {
                executeLikeAMenuItem(command);
                executed[0] = true;
            });
            while (!executed[0]) {
                if (!display.readAndDispatch()) {
                    display.sleep();
                }
            }
            return RESULT;
        }, commands));
    }

    /**
     * Nothing is held, while a native dialog is open: the action waits in
     * Windows, and the loop of the dialog runs other code.
     */
    @Test
    public void testNativeDialog() throws Exception {

        Command command = command("test.unhandled", null); //$NON-NLS-1$
        setNativeDialog(new MessageBox(shell));
        assertEquals(RESULT, ListenerFailures.run(display, () -> RESULT + executeLikeAMenuItem(command), commands));
    }

    /**
     * The exception of the action itself comes first, like the one, with which
     * ui_command reports a command, that is not enabled, and the listener of
     * the commands is removed.
     */
    @Test
    public void testActionException() throws Exception {

        Command command = command("test.unhandled", null); //$NON-NLS-1$
        try {
            ListenerFailures.run(display, () -> new ParameterizedCommand(command, null).executeWithChecks(null, null), commands);
            fail("no exception"); //$NON-NLS-1$
        } catch (NotHandledException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("test.unhandled")); //$NON-NLS-1$
        }
        assertTrue(listeners.isEmpty());
    }

    /**
     * Without a display, as in the tests of the tools, the action runs without
     * a listener of the commands.
     */
    @Test
    public void testWithoutDisplay() throws Exception {

        assertEquals(RESULT, ListenerFailures.run(null, () -> {
            assertTrue(listeners.isEmpty());
            return RESULT;
        }, commands));
    }

    /**
     * The exception of a listener, that the handler of the display does not
     * throw again, like the one of the workbench: since the SWT of RDi 9.8 it
     * is held, in the SWT of RDi 9.6 it reaches the action.
     */
    @Test
    public void testListenerException() throws Exception {

        boolean handlers = setRuntimeHandler(anException -> {
            // Like the workbench: the exception is not thrown again.
        });
        IllegalStateException exception = new IllegalStateException("listener failed"); //$NON-NLS-1$
        shell.addListener(SWT.Selection, anEvent -> {
            throw exception;
        });

        try {
            ListenerFailures.run(display, () -> {
                shell.notifyListeners(SWT.Selection, null);
                return RESULT;
            }, commands);
            fail("no exception"); //$NON-NLS-1$
        } catch (ListenerFailedException e) {
            assertTrue("held without the handlers of RDi 9.8", handlers); //$NON-NLS-1$
            assertSame(exception, e.getCause());
        } catch (IllegalStateException e) {
            assertFalse("not held with the handlers of RDi 9.8", handlers); //$NON-NLS-1$
            assertSame(exception, e);
        }
    }

    private ListenerFailedException held(Callable<String> anAction) throws Exception {
        try {
            ListenerFailures.run(display, anAction, commands);
        } catch (ListenerFailedException e) {
            return e;
        }
        fail("not held"); //$NON-NLS-1$
        return null;
    }

    private Command command(String anId, IHandler aHandler) {
        Command command = manager.getCommand(anId);
        command.define(anId, null, category);
        command.setHandler(aHandler);
        return command;
    }

    /**
     * Executes a command like CommandAction and CommandContributionItem of the
     * workbench: the exception of the command is caught and only logged.
     *
     * @return an empty string
     */
    private static String executeLikeAMenuItem(Command aCommand) {
        try {
            new ParameterizedCommand(aCommand, null).executeWithChecks(null, null);
        } catch (CommandException e) {
            // Only logged.
        }
        return ""; //$NON-NLS-1$
    }

    private void setNativeDialog(Dialog aDialog) throws Exception {
        Method method = Display.class.getDeclaredMethod("setModalDialog", Dialog.class); //$NON-NLS-1$
        method.setAccessible(true);
        method.invoke(display, aDialog);
    }

    /**
     * Returns the runtime exception handler of the display, or
     * <code>null</code> in the SWT of RDi 9.6, which has none.
     */
    @SuppressWarnings("unchecked")
    private Consumer<RuntimeException> getRuntimeHandler() throws Exception {
        try {
            return (Consumer<RuntimeException>)Display.class.getMethod("getRuntimeExceptionHandler").invoke(display); //$NON-NLS-1$
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Sets the runtime exception handler of the display.
     *
     * @return <code>false</code> in the SWT of RDi 9.6, which has none
     */
    private boolean setRuntimeHandler(Consumer<RuntimeException> aHandler) throws Exception {
        try {
            Display.class.getMethod("setRuntimeExceptionHandler", Consumer.class).invoke(display, aHandler); //$NON-NLS-1$
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }
}
