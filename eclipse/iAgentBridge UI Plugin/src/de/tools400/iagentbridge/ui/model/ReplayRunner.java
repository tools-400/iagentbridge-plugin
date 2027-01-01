/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Plays scripts one after the other, each until its first failing step, and
 * writes the result: passed - with the hints of its steps -, failed, skipped
 * (language; in the JUnit runner of the scripts also requirements), stopped
 * (time or interrupt) or not run. After a failing step or a stop it closes the
 * dialogs, that the script opened, so that the next script begins in a clean
 * state. A script, whose steps passed, fails, if the error log has new errors.
 * A late failure of an action, that ends after its script, is named under the
 * script. With the isolation it resets the state, that the test instance
 * remembers across dialogs, before each script, that plays, and names the
 * objects, that the script left behind. The test instance is behind an
 * environment, so that tests run the flow without it.
 */
public final class ReplayRunner {

    /**
     * Time after a failing step, in which its snapshot and the closing of the
     * dialogs end, if the time of all scripts is up before
     */
    public static final int CLEANUP_SECONDS = 5;

    /**
     * Time, that the closing of the dialogs gets at least, also if the snapshot
     * used up the time after the failure: the next script needs the closing
     * more than the snapshot
     */
    public static final int MIN_CLOSING_SECONDS = 2;

    /**
     * What the steps of ui_screenshot do with their images.
     */
    public enum Images {
        /** They are left out */
        SKIP,
        /** They write their images */
        WRITE,
        /** They compare their images with their files and write nothing */
        CHECK
    }

    /**
     * Whether the runner isolates the scripts from each other, and how its
     * caller switches it off.
     */
    public static final class Isolation {

        private static final Isolation OFF = new Isolation(null);

        /** How the caller switches the isolation off, or null, if it is off */
        private final String switchOff;

        private Isolation(String aSwitchOff) {
            switchOff = aSwitchOff;
        }

        /**
         * Returns the isolation, that is off.
         *
         * @return isolation
         */
        public static Isolation off() {
            return OFF;
        }

        /**
         * Returns the isolation, that is on.
         *
         * @param aSwitchOff - how the caller switches it off, e.g.
         *        '"isolation": false', for the text of a reset, that fails
         * @return isolation
         */
        public static Isolation on(String aSwitchOff) {
            return new Isolation(aSwitchOff);
        }

        public boolean isOn() {
            return switchOff != null;
        }
    }

    private final Environment environment;
    private final int budgetSeconds;
    private final int waitSeconds;
    private final Images images;
    private final Isolation isolation;
    /**
     * Whether scripts, that require more than the test instance, are skipped:
     * the JUnit runner of the scripts gives nothing more, e.g. no connection to
     * the IBM i, because nobody signs on there
     */
    private final boolean skipRequiring;

    /**
     * Creates the runner, that writes no images for the documentation.
     *
     * @param anEnvironment - the test instance
     * @param aBudgetSeconds - time for all scripts
     * @param aWaitSeconds - time, that a step waits for its target
     */
    public ReplayRunner(Environment anEnvironment, int aBudgetSeconds, int aWaitSeconds) {
        this(anEnvironment, aBudgetSeconds, aWaitSeconds, Images.SKIP);
    }

    /**
     * Creates the runner.
     *
     * @param anEnvironment - the test instance
     * @param aBudgetSeconds - time for all scripts
     * @param aWaitSeconds - time, that a step waits for its target
     * @param anImages - what the steps of ui_screenshot do with their images
     */
    public ReplayRunner(Environment anEnvironment, int aBudgetSeconds, int aWaitSeconds, Images anImages) {
        this(anEnvironment, aBudgetSeconds, aWaitSeconds, anImages, Isolation.off());
    }

    /**
     * Creates the runner.
     *
     * @param anEnvironment - the test instance
     * @param aBudgetSeconds - time for all scripts
     * @param aWaitSeconds - time, that a step waits for its target
     * @param anImages - what the steps of ui_screenshot do with their images
     * @param anIsolation - whether the scripts are isolated from each other
     */
    public ReplayRunner(Environment anEnvironment, int aBudgetSeconds, int aWaitSeconds, Images anImages, Isolation anIsolation) {
        this(anEnvironment, aBudgetSeconds, aWaitSeconds, anImages, anIsolation, false);
    }

    private ReplayRunner(Environment anEnvironment, int aBudgetSeconds, int aWaitSeconds, Images anImages, Isolation anIsolation,
        boolean aSkipRequiring) {
        environment = anEnvironment;
        budgetSeconds = aBudgetSeconds;
        waitSeconds = aWaitSeconds;
        images = anImages;
        isolation = anIsolation;
        skipRequiring = aSkipRequiring;
    }

    private static Images imagesOf(boolean aScreenshots) {
        return aScreenshots ? Images.WRITE : Images.SKIP;
    }

    /**
     * Creates the runner of the JUnit runner of the scripts: it skips the
     * scripts, that require more than the test instance (field 'requires', e.g.
     * 'host' for a connection to the IBM i), because nobody signs on there.
     *
     * @param anEnvironment - the test instance
     * @param aBudgetSeconds - time for all scripts
     * @param aWaitSeconds - time, that a step waits for its target
     * @param aScreenshots - <code>true</code>: the steps of ui_screenshot write
     *        their images; else they are left out
     * @param anIsolation - whether the scripts are isolated from each other
     * @return the runner
     */
    public static ReplayRunner forTestRunner(Environment anEnvironment, int aBudgetSeconds, int aWaitSeconds, boolean aScreenshots,
        Isolation anIsolation) {
        return new ReplayRunner(anEnvironment, aBudgetSeconds, aWaitSeconds, imagesOf(aScreenshots), anIsolation, true);
    }

    /**
     * Plays the scripts and returns the result as text. An interrupt of the
     * thread ends the run; the thread stays interrupted.
     *
     * @param aScripts - the scripts in the order to play
     * @return the result: the failures of earlier actions, a line of counts,
     *         then a line and details per script, among them the late failures
     *         of its actions
     */
    public String run(List<Source> aScripts) {
        return play(aScripts).toText();
    }

    /**
     * Plays the scripts and returns the result per script. An interrupt of the
     * thread ends the run; the thread stays interrupted.
     *
     * @param aScripts - the scripts in the order to play
     * @return the result: the failures of earlier actions and the result of
     *         each script, with the late failures of its actions
     */
    public Report play(List<Source> aScripts) {

        long deadline = environment.currentMillis() + budgetSeconds * 1000L;
        // Like every UI tool, ui_replay puts them in front of its result: they
        // belong to no script.
        String pendingFailures = environment.takePendingFailures();
        List<ScriptResult> results = new ArrayList<>();
        // The script, that played last: a late failure, that ends after it,
        // belongs to one of its actions.
        ScriptResult lastPlayed = null;
        boolean timeUp = false;
        boolean interrupted = false;
        for (Source source : aScripts) {
            addLateFailures(lastPlayed);
            interrupted |= Thread.currentThread().isInterrupted();
            timeUp |= !interrupted && environment.currentMillis() >= deadline;
            if (interrupted || timeUp) {
                results.add(new ScriptResult(source.name, ScriptResult.Kind.NOT_RUN, "not run " + source.name + "\n").beforeThePlay()); //$NON-NLS-1$ //$NON-NLS-2$
                continue;
            }
            ScriptResult result = runScript(source, deadline);
            results.add(result);
            if (result.played) {
                lastPlayed = result;
            }
            if (result.kind == ScriptResult.Kind.STOPPED) {
                if (result.interrupted) {
                    interrupted = true;
                } else {
                    timeUp = true;
                }
            }
        }
        addLateFailures(lastPlayed);

        return new Report(pendingFailures, results, budgetSeconds, timeUp, images == Images.CHECK);
    }

    /**
     * Takes the late failures of earlier actions and names them under the lines
     * of the script, that played last, one line per failure: they ended after
     * the end of that script, e.g. because the closing of its dialogs let an
     * action go on. Before the first script, that plays, they are left to its
     * steps or to the next tool.
     *
     * @param aLastPlayed - the script, that played last, or <code>null</code>
     */
    private void addLateFailures(ScriptResult aLastPlayed) {

        if (aLastPlayed == null) {
            return;
        }

        for (String failure : environment.takePendingFailures().split("\n")) { //$NON-NLS-1$
            if (!failure.trim().isEmpty()) {
                aLastPlayed.text.append("  Late failure of an action of this script: ").append(failure.trim()).append('\n'); //$NON-NLS-1$
                aLastPlayed.lateFailures.add(failure.trim());
            }
        }
    }

    private ScriptResult runScript(Source aSource, long aDeadline) {

        String name = aSource.name;
        if (aSource.text == null) {
            return new ScriptResult(name, ScriptResult.Kind.FAILED, "failed " + name + ": cannot be read: " + aSource.error + "\n").beforeThePlay(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        UiScript script;
        List<ReplayStep> steps = new ArrayList<>();
        try {
            script = UiScript.parse(aSource.text);
        } catch (IllegalArgumentException e) {
            return new ScriptResult(name, ScriptResult.Kind.FAILED, "failed " + name + ": " + e.getMessage() + "\n").beforeThePlay(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        String language = environment.getLanguage();
        if (script.getLanguage() != null && !languageOf(script.getLanguage()).equals(languageOf(language))) {
            return new ScriptResult(name, ScriptResult.Kind.SKIPPED,
                "skipped " + name + ": written in the language '" + script.getLanguage() //$NON-NLS-1$ //$NON-NLS-2$
                    + "', the test instance runs in '" + language + "'. Replay it in a test instance with -nl " + script.getLanguage() + ".\n") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                        .beforeThePlay();
        }
        if (skipRequiring && !script.getRequires().isEmpty()) {
            return new ScriptResult(name, ScriptResult.Kind.SKIPPED, "skipped " + name + ": it requires " + quoted(script.getRequires()) //$NON-NLS-1$ //$NON-NLS-2$
                + ", which the JUnit runner of the scripts does not give. Play it with ui_replay in a test instance.\n").beforeThePlay(); //$NON-NLS-1$
        }
        String imageFailure = images != Images.SKIP && script.hasImages() ? checkImages(script) : null;
        if (imageFailure != null && Thread.currentThread().isInterrupted()) {
            // The rendering could not be read, because the run was stopped.
            return interrupted(name, "before the script").beforeThePlay(); //$NON-NLS-1$
        }
        if (imageFailure != null) {
            return new ScriptResult(name, ScriptResult.Kind.FAILED, "failed " + name + ": " + imageFailure + "\n").beforeThePlay(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        // Images, whose path is relative to the script, lie in its folder.
        File folder = new File(name).getParentFile();
        for (int i = 0; i < script.getSteps().size(); i++) {
            try {
                ReplayStep step = ReplayStep.of(script.getSteps().get(i)).resolveFile(folder);
                steps.add(images == Images.CHECK ? step.checkingImage() : step);
            } catch (IllegalArgumentException e) {
                return new ScriptResult(name, ScriptResult.Kind.FAILED, "failed " + name + ": step " + (i + 1) + ": " + e.getMessage() + "\n") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                    .beforeThePlay();
            }
        }

        ScriptResult result = isolation.isOn() ? playIsolated(name, steps, aDeadline) : playSteps(name, steps, aDeadline);
        rememberLastScript(result);
        return result;
    }

    /**
     * Plays the steps of a script with the isolation: resets the remembered
     * state before it and names the objects, that it left behind. A reset, that
     * fails, fails the script before its first step; objects, that cannot be
     * read, are named instead of those, that it left behind.
     */
    private ScriptResult playIsolated(String aName, List<ReplayStep> aSteps, long aDeadline) {

        List<String> resets = null;
        WorkspaceObjects before = null;
        RuntimeException unreadable = null;
        try {
            resets = environment.resetRememberedState();
            before = environment.listObjects();
        } catch (RuntimeException e) {
            if (Thread.currentThread().isInterrupted()) {
                return interrupted(aName, "before the script").beforeThePlay(); //$NON-NLS-1$
            }
            if (resets == null) {
                return new ScriptResult(aName, ScriptResult.Kind.FAILED, "failed " + aName + ": the isolation could not reset the test instance: " + e //$NON-NLS-1$ //$NON-NLS-2$
                    + ". Play the script with " + isolation.switchOff + ", if the isolation does not work in this RDi.\n").beforeThePlay(); //$NON-NLS-1$ //$NON-NLS-2$
            }
            // The objects only name, what the script leaves behind: without
            // them it plays all the same.
            unreadable = e;
        }

        // Read before the script plays: it left the state, that was reset.
        String leftBy = environment.getLastScript();
        ScriptResult result = playSteps(aName, aSteps, aDeadline);
        result.addResets(resets, leftBy == null ? "an earlier call" : leftBy); //$NON-NLS-1$
        if (result.interrupted) {
            return result;
        }
        if (unreadable != null) {
            result.addUnreadObjects("before", unreadable); //$NON-NLS-1$
        } else {
            addLeftBehind(result, before);
        }

        return result;
    }

    /**
     * Remembers the name of a script, that began to play its steps: the next
     * script names it as the one, that left the state, that the isolation
     * reset.
     */
    private void rememberLastScript(ScriptResult aResult) {
        if (aResult.played) {
            environment.setLastScript(new File(aResult.name).getName());
        }
    }

    /**
     * Names the objects, that a script left behind: those, that are new or
     * missing after it. An error, while they are read, is named instead.
     */
    private void addLeftBehind(ScriptResult aResult, WorkspaceObjects aBefore) {
        try {
            aResult.addLeftBehind(aBefore.differences(environment.listObjects()));
        } catch (RuntimeException e) {
            aResult.addUnreadObjects("after", e); //$NON-NLS-1$
        }
    }

    /**
     * Plays the steps of a script, that was read and checked, until the first
     * failing step, and checks the error log and the answers of ui_file_dialog
     * and ui_message_box after the last step. Whether it passes, fails or
     * stops, the answers, that no dialog took, are forgotten at its end.
     */
    private ScriptResult playSteps(String aName, List<ReplayStep> aSteps, long aDeadline) {
        try {
            return playStepsAndCheck(aName, aSteps, aDeadline);
        } finally {
            environment.endScript();
        }
    }

    /**
     * Plays the steps of a script and checks the error log and the answers of
     * ui_file_dialog and ui_message_box after the last step.
     */
    private ScriptResult playStepsAndCheck(String aName, List<ReplayStep> aSteps, long aDeadline) {

        try {
            environment.beginScript();
        } catch (RuntimeException e) {
            if (Thread.currentThread().isInterrupted()) {
                return interrupted(aName, "before the script").beforeThePlay(); //$NON-NLS-1$
            }
            return new ScriptResult(aName, ScriptResult.Kind.FAILED,
                "failed " + aName + ": the test instance did not answer before the script: " + e + "\n") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                    .beforeThePlay();
        }
        long start = environment.currentMillis();
        int imagesWritten = 0;
        int imagesLeftOut = 0;
        // E.g. that the screen limited the size of the shell of an image: the
        // step passed, the line of the script names it.
        StringBuilder hints = new StringBuilder();
        List<String> checks = new ArrayList<>();
        StringBuilder checkLines = new StringBuilder();
        for (int i = 0; i < aSteps.size(); i++) {
            String position = "step " + (i + 1) + " of " + aSteps.size(); //$NON-NLS-1$ //$NON-NLS-2$
            if (aSteps.get(i).isScreenshot() && images == Images.SKIP) {
                imagesLeftOut++;
                continue;
            }
            if (Thread.currentThread().isInterrupted()) {
                return interrupted(aName, "before " + position); //$NON-NLS-1$
            }
            long remaining = aDeadline - environment.currentMillis();
            if (remaining <= 0) {
                return stopped(aName, "before " + position + ".", aDeadline); //$NON-NLS-1$ //$NON-NLS-2$
            }

            // A step of ui_wait waits with a timeout of its own, the others
            // for their target: both at most the time, that is left.
            ReplayStep step = aSteps.get(i);
            long wait = Math.min(waitSeconds * 1000L, remaining);
            ReplayStep limited = step.limitTimeout(secondsUp(remaining));
            boolean cut = step.isWait() ? limited != step : wait < waitSeconds * 1000L;
            String failure;
            boolean waitFailure = false;
            try {
                failure = environment.runStep(limited, wait);
                waitFailure = failure != null && environment.isWaitFailure();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return interrupted(aName, "during " + position); //$NON-NLS-1$
            } catch (Exception | LinkageError e) {
                failure = e.toString();
            }
            if (Thread.currentThread().isInterrupted()) {
                return interrupted(aName, "during " + position); //$NON-NLS-1$
            }
            if (failure != null) {
                if (cut && waitFailure && environment.currentMillis() >= aDeadline) {
                    // Not the script is wrong: the time was up, before the
                    // step found, what it waited for. A failure of the action
                    // after it found its target is one of the script.
                    return stopped(aName, "during " + position + ": " + failure, aDeadline); //$NON-NLS-1$ //$NON-NLS-2$
                }
                return failed(aName, position, step.describe() + ": " + failure, aDeadline); //$NON-NLS-1$
            }
            if (step.isImage() && images == Images.CHECK) {
                String check = environment.takeImageCheck();
                checks.add(check);
                checkLines.append("  Image ").append(step.getImageFile()).append(": ").append(check == null ? "not checked" : check).append('\n'); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            } else if (step.isScreenshot() && images == Images.WRITE) {
                imagesWritten++;
            }
            String hint = environment.takeHint();
            if (hint != null) {
                hints.append(" Step ").append(i + 1).append(" of ").append(aSteps.size()).append(": ").append(hint); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
        }

        List<String> errors = newErrors();
        if (!errors.isEmpty()) {
            StringBuilder text = new StringBuilder("failed " + aName + ": no step failed, but the error log has new errors:\n"); //$NON-NLS-1$ //$NON-NLS-2$
            for (String error : errors) {
                text.append("  - ").append(error).append('\n'); //$NON-NLS-1$
            }
            return new ScriptResult(aName, ScriptResult.Kind.FAILED, text.toString());
        }

        // An answer, that no dialog took: the dialog, that the script expects,
        // did not open.
        List<String> unused = environment.endScript();
        if (!unused.isEmpty()) {
            StringBuilder text = new StringBuilder("failed " + aName //$NON-NLS-1$
                + ": no step failed, but no dialog took the answers of ui_file_dialog or ui_message_box, that the script prepared:\n"); //$NON-NLS-1$
            for (String answer : unused) {
                text.append("  - ").append(answer).append('\n'); //$NON-NLS-1$
            }
            return new ScriptResult(aName, ScriptResult.Kind.FAILED, text.toString());
        }

        String seconds = String.format(Locale.ROOT, "%.1f", Double.valueOf((environment.currentMillis() - start) / 1000.0)); //$NON-NLS-1$
        String counts = (imagesLeftOut == 0 ? "" : "; " + images(imagesLeftOut) + " not written (screenshots: false)") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + (imagesWritten == 0 ? "" : "; " + images(imagesWritten) + " written") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + (checks.isEmpty() ? "" : "; " + images(checks.size()) + " checked"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        return new ScriptResult(aName, ScriptResult.Kind.PASSED,
            "passed " + aName + ": " + aSteps.size() + (aSteps.size() == 1 ? " step" : " steps") + " in " + seconds //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
                + " s" + counts + "." + hints + "\n" + checkLines).withImageChecks(checks); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the result of a script, whose step failed: the snapshot, the new
     * errors of the error log and the closing of the dialogs follow.
     */
    private ScriptResult failed(String aName, String aPosition, String aFailure, long aDeadline) {

        long cleanupEnd = cleanupEnd(aDeadline);
        String snapshot = snapshot(cleanupEnd);
        if (Thread.currentThread().isInterrupted()) {
            return interrupted(aName, "during " + aPosition); //$NON-NLS-1$
        }
        String errors = errors(newErrors());
        String closed = closeDialogs(cleanupEnd);

        return new ScriptResult(aName, ScriptResult.Kind.FAILED,
            "failed " + aName + ": " + aPosition + " " + aFailure + "\n" + errors + closed + snapshot); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * Returns the result of a script, that stopped, because the time of all
     * scripts was up: the new errors of the error log and the closing of the
     * dialogs follow.
     */
    private ScriptResult stopped(String aName, String aWhen, long aDeadline) {
        String errors = errors(newErrors());
        String closed = closeDialogs(cleanupEnd(aDeadline));
        return new ScriptResult(aName, ScriptResult.Kind.STOPPED,
            "stopped " + aName + ": the time of " + budgetSeconds + " s was up " + aWhen + "\n" + errors + closed); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /**
     * Returns the result of a script, whose thread was interrupted, e.g.
     * because the server stops: no dialog is closed any more.
     */
    private static ScriptResult interrupted(String aName, String aWhen) {
        return ScriptResult.interrupted(aName, "stopped " + aName + ": interrupted " + aWhen + ".\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the time, at which the snapshot and the closing of the dialogs
     * after a failure end: some seconds after it, or the end of the time of all
     * scripts, whichever is later.
     */
    private long cleanupEnd(long aDeadline) {
        return Math.max(environment.currentMillis() + CLEANUP_SECONDS * 1000L, aDeadline);
    }

    /**
     * Checks a script, whose images shall be written: an image belongs to one
     * language, and it is written only in the rendering, in which the script
     * was recorded, so that it looks the same at every run.
     *
     * @return the reason, why its images cannot be written, or
     *         <code>null</code>
     */
    private String checkImages(UiScript aScript) {

        if (aScript.getLanguage() == null) {
            return "a script with images needs the field 'language', so that an image belongs to one language."; //$NON-NLS-1$
        }

        Rendering rendering;
        try {
            rendering = environment.getRendering();
        } catch (RuntimeException e) {
            return "the rendering of the test instance could not be read: " + e; //$NON-NLS-1$
        }
        if (aScript.getRendering() == null) {
            return "a script with images needs the field '" + Rendering.FIELD + "'. The test instance renders with " + rendering //$NON-NLS-1$ //$NON-NLS-2$
                + ": add it to the script, if its images shall look like that."; //$NON-NLS-1$
        }
        List<String> differences = rendering.differences(aScript.getRendering());
        if (!differences.isEmpty()) {
            StringBuilder text = new StringBuilder("its images are not written, the rendering differs from the script: "); //$NON-NLS-1$
            for (int i = 0; i < differences.size(); i++) {
                text.append(i == 0 ? "" : ", ").append(differences.get(i)); //$NON-NLS-1$ //$NON-NLS-2$
            }
            return text.append(". Record the script again or change its field '").append(Rendering.FIELD) //$NON-NLS-1$
                .append("', if the images shall look like that.").toString(); //$NON-NLS-1$
        }

        return null;
    }

    /**
     * Returns the language of a locale, e.g. 'de' of 'de_DE': a test instance
     * without -nl runs in the locale of the JVM and shows the same texts.
     */
    private static String languageOf(String aLocale) {
        if (aLocale == null) {
            return null;
        }
        int separator = aLocale.indexOf('_');
        return separator < 0 ? aLocale : aLocale.substring(0, separator);
    }

    /**
     * Returns a time, that is left, in whole seconds, rounded up.
     */
    private static int secondsUp(long aMillis) {
        return (int)((aMillis + 999) / 1000);
    }

    /**
     * Returns a time in whole seconds, rounded down: the test instance waits
     * for the UI thread in whole seconds, rounded up, so that the limit holds.
     */
    private static long wholeSeconds(long aMillis) {
        return aMillis <= 0 ? 0 : aMillis / 1000 * 1000;
    }

    /**
     * Returns the requirements of a script in quotes, e.g. 'host', 'printer'.
     */
    private static String quoted(List<String> aRequires) {
        StringBuilder text = new StringBuilder();
        for (String require : aRequires) {
            text.append(text.length() == 0 ? "" : ", ").append('\'').append(require).append('\''); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return text.toString();
    }

    private static String images(int aCount) {
        return aCount + (aCount == 1 ? " image" : " images"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the new errors of the error log; an error log, that cannot be
     * read, is an error, too.
     */
    private List<String> newErrors() {
        try {
            return environment.newErrors();
        } catch (RuntimeException e) {
            List<String> errors = new ArrayList<>();
            errors.add("the error log could not be read: " + e); //$NON-NLS-1$
            return errors;
        }
    }

    private static String errors(List<String> anErrors) {
        if (anErrors.isEmpty()) {
            return ""; //$NON-NLS-1$
        }
        StringBuilder text = new StringBuilder("  New errors in the error log:\n"); //$NON-NLS-1$
        for (String error : anErrors) {
            text.append("  - ").append(error).append('\n'); //$NON-NLS-1$
        }
        return text.toString();
    }

    /**
     * Closes the dialogs, that the script opened, until the end of the cleanup
     * after a failure, but with at least {@link #MIN_CLOSING_SECONDS}, and
     * names those, that are closed - the questions, that they asked, while they
     * closed, included -, those, that stayed open, and the exceptions of
     * dialogs, whose closing failed. If the closing fails as a whole, also with
     * a LinkageError, the reason is named instead.
     */
    private String closeDialogs(long aCleanupEnd) {

        ClosedDialogs dialogs;
        try {
            dialogs = environment.closeDialogs(Math.max(MIN_CLOSING_SECONDS * 1000L, wholeSeconds(aCleanupEnd - environment.currentMillis())));
        } catch (RuntimeException | LinkageError e) {
            return "  The dialogs of the script could not be closed: " + e + "\n"; //$NON-NLS-1$ //$NON-NLS-2$
        }

        StringBuilder text = new StringBuilder();
        if (dialogs.getNativeMenu() != null) {
            text.append(dialogs.isNativeMenuClosed() ? "  Closed the native menu of the script: " //$NON-NLS-1$
                : "  Still open, the next script starts with it: the native menu ").append(dialogs.getNativeMenu()).append(".\n"); //$NON-NLS-1$ //$NON-NLS-2$
        }
        text.append(titles("  Closed the dialogs of the script: ", dialogs.getClosed())) //$NON-NLS-1$
            .append(titles("  Still open, the next script starts with them: ", dialogs.getStillOpen())); //$NON-NLS-1$
        for (ClosedDialogs.Failure failure : dialogs.getFailures()) {
            text.append("  Closing \"").append(failure.getTitle()).append("\" failed: ").append(failure.describe().replace("\n", "\n  ")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                .append('\n');
        }

        return text.toString();
    }

    private static String titles(String aText, List<String> aTitles) {

        if (aTitles.isEmpty()) {
            return ""; //$NON-NLS-1$
        }

        StringBuilder text = new StringBuilder(aText);
        for (int i = 0; i < aTitles.size(); i++) {
            text.append(i == 0 ? "" : ", ").append('"').append(aTitles.get(i)).append('"'); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return text.append(".\n").toString(); //$NON-NLS-1$
    }

    /**
     * Returns the snapshot of the active shell, taken until the end of the
     * cleanup after a failure, or the reason, why there is none, also a
     * LinkageError.
     */
    private String snapshot(long aCleanupEnd) {

        String snapshot;
        try {
            snapshot = environment.snapshot(wholeSeconds(aCleanupEnd - environment.currentMillis()));
        } catch (RuntimeException | LinkageError e) {
            return "  No snapshot: " + e + "\n"; //$NON-NLS-1$ //$NON-NLS-2$
        }

        StringBuilder text = new StringBuilder("  Snapshot of the active shell:\n"); //$NON-NLS-1$
        for (String line : snapshot.split("\n")) { //$NON-NLS-1$
            text.append("  ").append(line).append('\n'); //$NON-NLS-1$
        }

        return text.toString();
    }

    /**
     * The result of a run: the failures of earlier actions, that ended before
     * the first script, and the result of each script.
     */
    public static final class Report {

        private final String pendingFailures;
        private final List<ScriptResult> scripts;
        private final int budgetSeconds;
        private final boolean timeUp;
        /** Whether the steps of ui_screenshot compared their images */
        private final boolean checked;

        private Report(String aPendingFailures, List<ScriptResult> aScripts, int aBudgetSeconds, boolean aTimeUp, boolean aChecked) {
            pendingFailures = aPendingFailures;
            scripts = Collections.unmodifiableList(aScripts);
            budgetSeconds = aBudgetSeconds;
            timeUp = aTimeUp;
            checked = aChecked;
        }

        /**
         * Returns the failures of earlier actions, that ended, before the first
         * script began: they belong to no script.
         *
         * @return one line per failure, or an empty string
         */
        public String getPendingFailures() {
            return pendingFailures;
        }

        /**
         * Returns the result of each script.
         *
         * @return the results in the order of the scripts
         */
        public List<ScriptResult> getScripts() {
            return scripts;
        }

        /**
         * Returns the result as text: the failures of earlier actions, a line
         * of counts, with 'screenshots': 'check' a line of the counts of the
         * images, then a line and details per script, and a line, if the time
         * of all scripts was up.
         *
         * @return text
         */
        public String toText() {

            int[] counts = new int[ScriptResult.Kind.values().length];
            int same = 0;
            int differing = 0;
            StringBuilder lines = new StringBuilder();
            for (ScriptResult script : scripts) {
                counts[script.kind.ordinal()]++;
                lines.append(script.text);
                for (String check : script.imageChecks) {
                    if (ImageComparison.isSame(check)) {
                        same++;
                    } else {
                        differing++;
                    }
                }
            }

            StringBuilder report = new StringBuilder(pendingFailures);
            report.append("Scripts: ").append(counts[ScriptResult.Kind.PASSED.ordinal()]).append(" passed, ") //$NON-NLS-1$ //$NON-NLS-2$
                .append(counts[ScriptResult.Kind.FAILED.ordinal()]).append(" failed, ").append(counts[ScriptResult.Kind.STOPPED.ordinal()]) //$NON-NLS-1$
                .append(" stopped, ").append(counts[ScriptResult.Kind.SKIPPED.ordinal()]).append(" skipped, ") //$NON-NLS-1$ //$NON-NLS-2$
                .append(counts[ScriptResult.Kind.NOT_RUN.ordinal()]).append(" not run.\n"); //$NON-NLS-1$
            if (checked) {
                report.append("Images: ").append(same).append(" same, ").append(differing).append(differing == 1 ? " differs" : " differ") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                    .append(" (of the passed scripts).\n"); //$NON-NLS-1$
            }
            report.append(lines);
            if (timeUp) {
                report.append("The time of ").append(budgetSeconds) //$NON-NLS-1$
                    .append(" s is up: call ui_replay again for the scripts, that stopped or did not run.\n"); //$NON-NLS-1$
            }

            return report.toString();
        }
    }

    /**
     * The result of a script: its name, its kind and its text - a line and
     * details, among them the late failures of its actions.
     */
    public static final class ScriptResult {

        /**
         * How a script ended.
         */
        public enum Kind {
            PASSED,
            FAILED,
            SKIPPED,
            /** The time of all scripts was up or the run was interrupted */
            STOPPED,
            /** The time was up or the run was interrupted before the script */
            NOT_RUN
        }

        private final String name;
        private final Kind kind;
        /** The text, to which the late failures of its actions are added */
        private final StringBuilder text;
        /** The late failures of its actions, that the text names */
        private final List<String> lateFailures = new ArrayList<>();
        /**
         * The objects, that the script left behind, that the text names
         * (isolation)
         */
        private final List<String> leftBehind = new ArrayList<>();
        /**
         * When and with which error the objects could not be read, that the
         * text names (isolation), or <code>null</code>
         */
        private String unreadObjects;
        /**
         * The results of the comparisons of its images with their files, that
         * the text names
         */
        private final List<String> imageChecks = new ArrayList<>();
        /** Whether the script began to play its steps */
        private final boolean played;
        /** Whether the script stopped, because the thread was interrupted */
        private final boolean interrupted;

        /**
         * Creates the result of a script, that began to play its steps.
         */
        private ScriptResult(String aName, Kind aKind, String aText) {
            this(aName, aKind, aText, true, false);
        }

        private ScriptResult(String aName, Kind aKind, String aText, boolean aPlayed, boolean anInterrupted) {
            name = aName;
            kind = aKind;
            text = new StringBuilder(aText);
            played = aPlayed;
            interrupted = anInterrupted;
        }

        /**
         * Creates the result of a script, that stopped, because the thread was
         * interrupted, after it began to play its steps.
         */
        private static ScriptResult interrupted(String aName, String aText) {
            return new ScriptResult(aName, Kind.STOPPED, aText, true, true);
        }

        /**
         * Names the states, that the isolation reset before the script, under
         * its first line.
         *
         * @param aResets - e.g. 'start page of Preferences (was "General")'
         * @param aLeftBy - the script, that left them
         */
        private void addResets(List<String> aResets, String aLeftBy) {

            StringBuilder lines = new StringBuilder();
            for (String reset : aResets) {
                lines.append("  reset: ").append(reset).append(" left by ").append(aLeftBy).append('\n'); //$NON-NLS-1$ //$NON-NLS-2$
            }
            int firstLine = text.indexOf("\n"); //$NON-NLS-1$
            text.insert(firstLine < 0 ? text.length() : firstLine + 1, lines);
        }

        /**
         * Names the objects, that the script left behind, in a line of its own.
         *
         * @param anObjects - e.g. 'new project "P"'
         */
        private void addLeftBehind(List<String> anObjects) {

            if (anObjects.isEmpty()) {
                return;
            }
            leftBehind.addAll(anObjects);
            text.append("  left behind: ").append(String.join(", ", anObjects)).append('\n'); //$NON-NLS-1$ //$NON-NLS-2$
        }

        /**
         * Names in a line of its own, that the objects could not be read before
         * or after the script: those, that it left behind, are not named.
         *
         * @param aWhen - 'before' or 'after'
         * @param anError - the error of the reading
         */
        private void addUnreadObjects(String aWhen, RuntimeException anError) {

            unreadObjects = aWhen + " the script: " + anError; //$NON-NLS-1$
            text.append("  The objects ").append(aWhen).append(" the script could not be read, so those, that it left behind, are not named: ") //$NON-NLS-1$ //$NON-NLS-2$
                .append(anError).append('\n');
        }

        /**
         * Adds the results of the comparisons of its images with their files.
         */
        private ScriptResult withImageChecks(List<String> aChecks) {
            imageChecks.addAll(aChecks);
            return this;
        }

        /**
         * Returns this result for a script, that ended, before it began to play
         * its steps: no action of it can fail late.
         */
        private ScriptResult beforeThePlay() {
            return new ScriptResult(name, kind, text.toString(), false, interrupted);
        }

        public String getName() {
            return name;
        }

        public Kind getKind() {
            return kind;
        }

        /**
         * Returns whether the script began to play its steps: only then an
         * action of it can fail late.
         *
         * @return <code>false</code> for a script, that was skipped, not run or
         *         failed, before its first step
         */
        public boolean isPlayed() {
            return played;
        }

        /**
         * Returns the text of the script: a line and details, among them the
         * late failures of its actions.
         *
         * @return text with a line feed at the end
         */
        public String getText() {
            return text.toString();
        }

        /**
         * Returns the late failures of its actions, that ended after the script
         * and that its text names.
         *
         * @return one entry per failure
         */
        public List<String> getLateFailures() {
            return Collections.unmodifiableList(lateFailures);
        }

        /**
         * Returns the objects, that the script left behind and that its text
         * names: new and missing projects, launch configurations and
         * connections, found by the isolation.
         *
         * @return e.g. 'new project "P"'; empty without isolation
         */
        public List<String> getLeftBehind() {
            return Collections.unmodifiableList(leftBehind);
        }

        /**
         * Returns when and with which error the objects could not be read, that
         * the isolation compares, as its text names it: then the objects, that
         * the script left behind, are not known.
         *
         * @return e.g. 'before the script: java.lang.IllegalStateException:
         *         ...'; <code>null</code>, if they were read or without
         *         isolation
         */
        public String getUnreadObjects() {
            return unreadObjects;
        }

        /**
         * Returns the results of the comparisons of its images with their files
         * ('screenshots': 'check'), that its text names: only a passed script
         * has them.
         *
         * @return one entry per image, {@link ImageComparison#SAME} or a text,
         *         that begins with {@link ImageComparison#DIFFERS}; an entry is
         *         <code>null</code>, if the step gave no result
         */
        public List<String> getImageChecks() {
            return Collections.unmodifiableList(imageChecks);
        }
    }

    /**
     * The test instance, in which the scripts run. An interrupt of the thread
     * ends the run: a method, that turns an InterruptedException into another
     * exception, sets the interrupt flag again.
     */
    public interface Environment {

        /**
         * Returns how the test instance renders its user interface; read only
         * for a script with images, whose images shall be written.
         *
         * @return rendering
         * @throws RuntimeException if it cannot be read, e.g. because the UI
         *         thread is busy
         */
        Rendering getRendering();

        /**
         * Returns the language of the test instance.
         *
         * @return e.g. 'de' or 'de_DE'
         */
        String getLanguage();

        /**
         * Returns the time now.
         *
         * @return milliseconds
         */
        long currentMillis();

        /**
         * Returns the failures of earlier actions, that ended after their tool
         * had returned, and forgets them. The runner takes them before the
         * first script for the front of the result, and before every later
         * script and after the last one for the lines of the script, that
         * played before.
         *
         * @return one line per failure, or an empty string
         */
        String takePendingFailures();

        /**
         * Notes the state before a script: its open shells and the time, from
         * which errors of the error log count. It leaves the failures of
         * earlier actions to the runner and to the steps, and forgets the
         * answers, that ui_file_dialog and ui_message_box prepared before the
         * script.
         */
        void beginScript();

        /**
         * Ends a script, whether it passed, failed or stopped: forgets the
         * answers, that ui_file_dialog and ui_message_box prepared and no
         * dialog took. A second call returns nothing.
         *
         * @return the answers, that no dialog took, e.g. 'file C:\x\a.dmp' or
         *         'message box NO'; empty, if every one was taken
         */
        List<String> endScript();

        /**
         * Resets the state, that the test instance remembers across dialogs,
         * e.g. the page, with which the Preferences open (isolation).
         *
         * @return what was reset, e.g. 'start page of Preferences (was
         *         "General")'; empty, if nothing was set
         * @throws RuntimeException if it cannot be reset, e.g. because a field
         *         is missing in this RDi
         */
        List<String> resetRememberedState();

        /**
         * Returns the objects, that a script may leave behind: projects, launch
         * configurations, connections (isolation).
         *
         * @return the objects
         * @throws RuntimeException if they cannot be read
         */
        WorkspaceObjects listObjects();

        /**
         * Returns the name of the script, that played last with this
         * environment: in the same call of ui_replay or, in the JUnit runner of
         * the scripts, in the same run.
         *
         * @return file name of the script or <code>null</code>
         */
        String getLastScript();

        /**
         * Notes the name of the script, that played last.
         *
         * @param aName - file name of the script
         */
        void setLastScript(String aName);

        /**
         * Runs a step: waits for its target and calls its tool.
         *
         * @param aStep - the step
         * @param aWaitMillis - time, that the step waits for its target
         * @return <code>null</code>, if the step ran without an error, else the
         *         reason, why it failed
         * @throws InterruptedException if the thread was interrupted
         * @throws Exception if the step failed unexpectedly
         */
        String runStep(ReplayStep aStep, long aWaitMillis) throws Exception;

        /**
         * Returns the hint of the step, that ran last without an error, e.g.
         * that the screen limited the size of the shell of an image, and
         * forgets it.
         *
         * @return hint or <code>null</code>
         */
        String takeHint();

        /**
         * Returns the result of the comparison of the image of the step, that
         * ran last without an error, with its file, and forgets it: for a step
         * of ui_screenshot, that checks its image ('screenshots': 'check').
         *
         * @return {@link ImageComparison#SAME}, a text, that begins with
         *         {@link ImageComparison#DIFFERS}, or <code>null</code>
         */
        String takeImageCheck();

        /**
         * Returns whether the step, that failed last, failed, because its wait
         * ended: it did not find its target, also because the UI thread was
         * busy, or the condition of ui_wait was not met in time. A failure of
         * the action, after the step had found its target, is none.
         *
         * @return <code>true</code> for a failure of the wait
         */
        boolean isWaitFailure();

        /**
         * Returns the errors of the error log since the start of the script.
         *
         * @return the messages of the errors
         */
        List<String> newErrors();

        /**
         * Closes a native menu, that is open on the screen, like ESC, then the
         * dialogs, that the script opened, like Cancel, and the questions, that
         * they ask then, like ESC. A dialog, whose closing throws an exception,
         * counts as still open; the closing goes on with the other dialogs.
         *
         * @param aTimeoutMillis - time, that the closing waits for the UI
         *        thread
         * @return the titles of the closed dialogs and of those, that stayed
         *         open, the dialogs, whose closing threw an exception, and the
         *         native menu, that was open
         */
        ClosedDialogs closeDialogs(long aTimeoutMillis);

        /**
         * Returns the snapshot of the active shell.
         *
         * @param aTimeoutMillis - time, that the snapshot waits for the UI
         *        thread
         * @return the snapshot
         */
        String snapshot(long aTimeoutMillis);
    }

    /**
     * A script to play: its name and its text, or the error, why it cannot be
     * read.
     */
    public static final class Source {

        private final String name;
        private final String text;
        private final String error;

        /**
         * Creates a script, that was read.
         *
         * @param aName - name of the script, e.g. its path
         * @param aText - the text
         */
        public Source(String aName, String aText) {
            this(aName, aText, null);
        }

        private Source(String aName, String aText, String anError) {
            name = aName;
            text = aText;
            error = anError;
        }

        /**
         * Creates a script, that cannot be read.
         *
         * @param aName - name of the script
         * @param anError - the error
         * @return the script
         */
        public static Source unreadable(String aName, String anError) {
            return new Source(aName, null, anError);
        }

        public String getName() {
            return name;
        }

        /**
         * Returns the text of the script.
         *
         * @return text or <code>null</code>, if it cannot be read
         */
        public String getText() {
            return text;
        }
    }
}
