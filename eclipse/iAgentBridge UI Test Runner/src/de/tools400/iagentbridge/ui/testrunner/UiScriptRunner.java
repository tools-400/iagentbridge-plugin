/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.testrunner;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.AssumptionViolatedException;
import org.junit.runner.Description;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunNotifier;
import org.junit.runners.ParentRunner;
import org.junit.runners.model.InitializationError;
import org.junit.runners.model.Statement;

import de.tools400.iagentbridge.ui.tools.UiScriptPlayer;

/**
 * Plays the scripts of the UI tools of iAgentBridge (written by ui_journal) as
 * JUnit tests, one test per script, with the rules of ui_replay:
 *
 * <pre>
 * &#64;RunWith(UiScriptRunner.class)
 * &#64;UiScriptFolder("ui-scripts")
 * public class UiScriptsTest {
 * }
 * </pre>
 *
 * Run the test class as JUnit Plug-in Test, with 'Run in UI thread' cleared. A
 * script, that fails, fails its test with the failed step, its reason, the new
 * errors of the error log and the snapshot of the active shell. A script of
 * another language or one, that requires a connection to the IBM i, is skipped
 * as an assumption, that failed. Late failures of actions, that ended after
 * their script, and the objects, that scripts left behind (isolation), are one
 * failure of the test class after the last script. The steps of ui_screenshot
 * write their images only with -Diagentbridge.uiScripts.screenshots=true; then
 * the scripts are isolated from each other, unless
 * -Diagentbridge.uiScripts.isolation=false.
 */
public final class UiScriptRunner extends ParentRunner<File> {

    private final List<File> scripts;
    private final Map<File, Description> descriptions = new HashMap<>();
    private UiScriptPlayer player;

    /**
     * Creates the runner of a test class.
     *
     * @param aTestClass - the test class with the annotation
     *        {@link UiScriptFolder}
     * @throws InitializationError if the annotation is missing, or the folder
     *         is missing or has no scripts
     */
    public UiScriptRunner(Class<?> aTestClass) throws InitializationError {
        super(aTestClass);

        UiScriptFolder folder = aTestClass.getAnnotation(UiScriptFolder.class);
        if (folder == null) {
            throw new InitializationError("The class " + aTestClass.getName() //$NON-NLS-1$
                + " needs the annotation @UiScriptFolder with the folder of the scripts, e.g. @UiScriptFolder(\"ui-scripts\")."); //$NON-NLS-1$
        }
        try {
            scripts = UiScriptPlayer.list(UiScriptPlayer.findFolder(aTestClass, folder.value()));
        } catch (IllegalArgumentException e) {
            throw new InitializationError(e.getMessage());
        }
        for (File script : scripts) {
            descriptions.put(script, Description.createTestDescription(aTestClass, script.getName()));
        }
    }

    @Override
    protected List<File> getChildren() {
        return scripts;
    }

    @Override
    protected Description describeChild(File aScript) {
        return descriptions.get(aScript);
    }

    /**
     * Runs the scripts, then reports the late failures of their actions, that
     * ended after their script, and the objects, that scripts left behind, as
     * one failure of the test class, like a method with AfterClass: the tests
     * of their scripts have ended already.
     */
    @Override
    protected Statement classBlock(RunNotifier aNotifier) {

        Statement children = super.classBlock(aNotifier);

        return new Statement() {
            @Override
            public void evaluate() throws Throwable {
                children.evaluate();
                String failures = player == null ? "" : player.takeFailuresAfterTheScripts(); //$NON-NLS-1$
                if (!failures.isEmpty()) {
                    throw withoutTrace(new AssertionError(failures));
                }
            }
        };
    }

    @Override
    protected void runChild(File aScript, RunNotifier aNotifier) {

        Description description = describeChild(aScript);
        aNotifier.fireTestStarted(description);
        try {
            if (player == null) {
                player = UiScriptPlayer.forThisInstance();
            }
            UiScriptPlayer.Result result = player.play(aScript);
            switch (result.getKind()) {
            case PASSED:
                break;
            case SKIPPED:
                aNotifier.fireTestAssumptionFailed(new Failure(description, withoutTrace(new AssumptionViolatedException(result.getMessage()))));
                break;
            default:
                aNotifier.fireTestFailure(new Failure(description, withoutTrace(new AssertionError(result.getMessage()))));
            }
        } catch (RuntimeException | LinkageError e) {
            aNotifier.fireTestFailure(new Failure(description, e));
        } finally {
            aNotifier.fireTestFinished(description);
        }
    }

    /**
     * Returns the failure or the assumption of a script without stack trace:
     * the message names the step and the reason; a stack trace would show the
     * runner, not the script.
     */
    private static <T extends Throwable> T withoutTrace(T aThrowable) {
        aThrowable.setStackTrace(new StackTraceElement[0]);
        return aThrowable;
    }
}
