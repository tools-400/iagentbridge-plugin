/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.jdt.core.ICompilationUnit;
import org.eclipse.jdt.core.IJavaElement;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.internal.corext.fix.CleanUpRefactoring;
import org.eclipse.jdt.ui.cleanup.ICleanUp;
import org.eclipse.ltk.core.refactoring.CheckConditionsOperation;
import org.eclipse.ltk.core.refactoring.PerformRefactoringOperation;
import org.eclipse.ltk.core.refactoring.RefactoringStatus;
import org.eclipse.ltk.core.refactoring.RefactoringStatusEntry;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import de.tools400.iagentbridge.mcp.McpToolResult;

/**
 * Runs clean-ups of JDT on Java files, like the actions 'Source > Clean Up' and
 * 'Source > Format' of RDi, which are both a CleanUpRefactoring, and returns
 * for each file, whether it changed. The tools clean_up and format_java share
 * it.
 */
final class CleanUpRun {

    private final String name;
    private final ICleanUp[] cleanUps;
    private final boolean useOptionsFromProfile;
    private final String profileProperty;
    private final Function<IProject, String> profileDescriber;

    /**
     * Creates a run.
     *
     * @param aName - name of the action for the error texts, e.g. 'Clean Up'
     * @param aCleanUps - the clean-ups
     * @param aUseOptionsFromProfile - <code>true</code>, if the clean-ups take
     *        the options of the clean-up profile of each project, like 'Source
     *        > Clean Up'; <code>false</code>, if they keep their own options,
     *        like 'Source > Format'
     * @param aProfileProperty - name of the property of the result, that names
     *        the profile, e.g. 'profile'
     * @param aProfileDescriber - names the profile, that applies to a project
     */
    CleanUpRun(String aName, ICleanUp[] aCleanUps, boolean aUseOptionsFromProfile, String aProfileProperty,
        Function<IProject, String> aProfileDescriber) {
        name = aName;
        cleanUps = aCleanUps;
        useOptionsFromProfile = aUseOptionsFromProfile;
        profileProperty = aProfileProperty;
        profileDescriber = aProfileDescriber;
    }

    /**
     * Runs the clean-ups on the files and saves them.
     *
     * @param aPaths - absolute paths of the files, passed by the client
     * @return for each file the project, the profile and whether it changed, or
     *         the reason, why it was skipped; an error, if a file was skipped
     * @throws CoreException if the refactoring fails
     */
    McpToolResult execute(List<String> aPaths) throws CoreException {

        IWorkspaceRoot root = ResourcesPlugin.getWorkspace().getRoot();

        List<Target> targets = new ArrayList<>();
        Set<ICompilationUnit> units = new LinkedHashSet<>();
        for (String path : aPaths) {
            Target target = new Target(path);
            targets.add(target);
            try {
                prepare(root, target);
                units.add(target.unit);
            } catch (IllegalArgumentException e) {
                target.error = e.getMessage();
            } catch (CoreException e) {
                target.error = e.getMessage();
            } catch (IOException e) {
                target.error = e.getMessage();
            }
        }

        List<String> messages = new ArrayList<>();
        if (!units.isEmpty()) {
            messages = run(units);
        }

        JsonArray results = new JsonArray();
        int errorCount = 0;
        for (Target target : targets) {
            JsonObject result = new JsonObject();
            result.addProperty("file", target.path); //$NON-NLS-1$
            if (target.error == null) {
                result.addProperty("project", target.file.getProject().getName()); //$NON-NLS-1$
                result.addProperty(profileProperty, profileDescriber.apply(target.file.getProject()));
                result.addProperty("changed", Boolean.valueOf(isChanged(target))); //$NON-NLS-1$
            } else {
                result.addProperty("error", target.error); //$NON-NLS-1$
                errorCount++;
            }
            results.add(result);
        }

        JsonObject response = new JsonObject();
        response.addProperty("workspace", root.getLocation().toOSString()); //$NON-NLS-1$
        response.add("results", results); //$NON-NLS-1$
        if (!messages.isEmpty()) {
            JsonArray messageArray = new JsonArray();
            for (String message : messages) {
                messageArray.add(new JsonPrimitive(message));
            }
            response.add("messages", messageArray); //$NON-NLS-1$
        }

        String text = JsonTexts.toText(response);
        if (errorCount > 0) {
            return McpToolResult.error(text);
        }

        return McpToolResult.success(text);
    }

    /**
     * Finds the compilation unit of a file and remembers its content.
     */
    private static void prepare(IWorkspaceRoot aRoot, Target aTarget) throws CoreException, IOException {

        IFile file = WorkspaceFiles.findFile(aRoot, aTarget.path);

        // The file may have been changed outside of RDi.
        file.refreshLocal(IResource.DEPTH_ZERO, new NullProgressMonitor());

        IJavaElement element = JavaCore.create(file);
        if (!(element instanceof ICompilationUnit) || !element.exists()) {
            throw new IllegalArgumentException("The file is not a Java source file on the build path of project " //$NON-NLS-1$
                + file.getProject().getName() + "."); //$NON-NLS-1$
        }

        if (WorkspaceFiles.hasUnsavedChanges(file)) {
            throw new IllegalArgumentException("The file has unsaved changes in an RDi editor."); //$NON-NLS-1$
        }

        aTarget.file = file;
        aTarget.unit = (ICompilationUnit)element;
        aTarget.before = readContents(file);
    }

    /**
     * Runs the clean-ups like the menu.
     *
     * @return messages of the condition checks, e.g. about compile errors
     */
    private List<String> run(Set<ICompilationUnit> aUnits) throws CoreException {

        CleanUpRefactoring refactoring = new CleanUpRefactoring();
        refactoring.setUseOptionsFromProfile(useOptionsFromProfile);
        for (ICompilationUnit unit : aUnits) {
            refactoring.addCompilationUnit(unit);
        }
        for (ICleanUp cleanUp : cleanUps) {
            refactoring.addCleanUp(cleanUp);
        }

        PerformRefactoringOperation operation = new PerformRefactoringOperation(refactoring, CheckConditionsOperation.ALL_CONDITIONS);
        ResourcesPlugin.getWorkspace().run(operation, refactoring.getSchedulingRule(), IWorkspace.AVOID_UPDATE, new NullProgressMonitor());

        List<String> messages = new ArrayList<>();
        addMessages(messages, operation.getConditionStatus());
        addMessages(messages, operation.getValidationStatus());

        return messages;
    }

    private void addMessages(List<String> aMessages, RefactoringStatus aStatus) {

        if (aStatus == null) {
            return;
        }

        if (aStatus.hasFatalError()) {
            throw new IllegalStateException(name + " failed: " + aStatus.getMessageMatchingSeverity(RefactoringStatus.FATAL)); //$NON-NLS-1$
        }

        for (RefactoringStatusEntry entry : aStatus.getEntries()) {
            if (entry.getSeverity() >= RefactoringStatus.WARNING) {
                aMessages.add(entry.getMessage());
            }
        }
    }

    private static boolean isChanged(Target aTarget) {

        try {
            return !Arrays.equals(aTarget.before, readContents(aTarget.file));
        } catch (CoreException e) {
            return true;
        } catch (IOException e) {
            return true;
        }
    }

    private static byte[] readContents(IFile aFile) throws CoreException, IOException {

        try (InputStream in = aFile.getContents(true)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
            }
            return bytes.toByteArray();
        }
    }

    /**
     * A file passed by the client.
     */
    private static class Target {

        private final String path;
        private IFile file;
        private ICompilationUnit unit;
        private byte[] before;
        private String error;

        public Target(String aPath) {
            path = aPath;
        }
    }
}
