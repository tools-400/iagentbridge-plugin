/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.ICoreRunnable;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.osgi.util.NLS;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.mcp.ToolJobs;
import de.tools400.iagentbridge.ui.Messages;
import de.tools400.iagentbridge.ui.builds.CompileErrorTexts;
import de.tools400.iagentbridge.ui.builds.SiteBuild;
import de.tools400.iagentbridge.ui.builds.SiteContents;
import de.tools400.iagentbridge.ui.builds.SiteFolder;
import de.tools400.iagentbridge.ui.builds.SiteUnit;
import de.tools400.iagentbridge.ui.model.Deadline;
import de.tools400.iagentbridge.ui.model.Hints;
import de.tools400.iagentbridge.ui.model.UiToolNames;

/**
 * Tool 'build_site': builds an update site project like PDE Tools > Build Site
 * in the RDi, whose server offers the tool, and checks, that the build wrote
 * every feature and every plug-in.
 */
public class BuildSiteTool implements IMcpTool {

    private static final String DESCRIPTION = "Builds the update site of an Update Site project of RDi (Eclipse), like PDE Tools > Build " //$NON-NLS-1$
        + "Site on its site.xml, waits for the end and returns the jars. First it reads the projects of the site, its features and their " //$NON-NLS-1$
        + "plug-ins from disk. It succeeds only, if the build reported no error and wrote a new jar of every feature and every plug-in; " //$NON-NLS-1$
        + "otherwise it names what is missing and the classes with compile errors, which Build Site packs all the same. The versions in " //$NON-NLS-1$
        + "site.xml, feature.xml and MANIFEST.MF must be set before, e.g. by an Ant target of the project (run_ant). Rejects the call, if " //$NON-NLS-1$
        + "files of an earlier build are in the project, because Build Site would keep them without an error; if a feature or plug-in has " //$NON-NLS-1$
        + "no open project or several ones; if an Ant build runs; or if an editor of RDi has unsaved changes. After timeoutSeconds it " //$NON-NLS-1$
        + "cancels the build. While it runs, start_launch and the other tools, that work with the workspace, wait; the UI tools do not."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"project\":{\"type\":\"string\",\"description\":\"Name of the open project with the site.xml, e.g. 'iAgentBridge Update Site'.\"}," //$NON-NLS-1$
        + BuildToolSupport.TIMEOUT_SCHEMA + "}," //$NON-NLS-1$
        + "\"required\":[\"project\"]}"; //$NON-NLS-1$

    private static final String SITE_FILE = "site.xml"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.BUILD_SITE;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public JsonObject getInputSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    public McpToolResult execute(JsonObject anArguments) throws Exception {

        String name = ToolArguments.getString(anArguments, "project"); //$NON-NLS-1$
        Deadline deadline = Deadline.inSeconds(BuildToolSupport.timeoutSeconds(anArguments));
        long start = System.currentTimeMillis();

        IProject project = ResourcesPlugin.getWorkspace().getRoot().getProject(name);
        if (!project.isOpen() || project.getLocation() == null) {
            throw new IllegalArgumentException("The workspace has no open project '" + name + "'. workspace_info lists the projects."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        File siteFile = project.getLocation().append(SITE_FILE).toFile();
        if (!siteFile.isFile()) {
            throw new IllegalArgumentException("Project '" + name + "' has no file " + SITE_FILE + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        String rejected = BuildToolSupport.check(getName());
        if (rejected != null) {
            return McpToolResult.error(rejected);
        }
        SiteFolder folder = new SiteFolder(siteFile.getParentFile());
        List<String> builtFiles = folder.getBuiltFiles();
        if (!builtFiles.isEmpty()) {
            return McpToolResult.error(notEmpty(name, builtFiles));
        }
        SiteContents contents = SiteContents.read(siteFile, openProjects());

        List<IProject> features = projects(contents.getFeatureProjects());
        Set<IProject> projects = new LinkedHashSet<>(features);
        projects.addAll(projects(contents.getPluginProjects()));
        projects.add(project);
        // The cast avoids "create(...) is ambiguous" in RDi 9.8 and 9.9.
        IStatus status = run(
            Job.create(NLS.bind(Messages.Task_Preparing_build_of_update_site_A, name), (ICoreRunnable)monitor -> prepare(projects, monitor)),
            deadline);

        SiteBuild build = null;
        if (status.isOK()) {
            build = create(project.getFile(SITE_FILE), features, name);
            status = run(build.getJob(), deadline);
        }

        String quoted = LaunchToolSupport.quote(name);
        String seconds = LaunchToolSupport.secondsSince(start);
        if (status.getSeverity() == IStatus.CANCEL) {
            return McpToolResult.error(canceled(quoted, seconds, deadline.isExpired()));
        }
        String failure = failure(status, build, folder, contents.getUnits(), start);
        if (failure != null) {
            return McpToolResult.error("The build of " + quoted + " failed after " + seconds + " s. " + failure); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }

        return McpToolResult.success("Built " + quoted + " in " + seconds + " s, features: " + contents.getFeatureProjects().size() //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + ", plug-ins: " + contents.getPluginProjects().size() + ". Files:\n" + String.join("\n", folder.getBuiltFiles())); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /**
     * Returns the names and folders of the open projects.
     */
    private static Map<String, File> openProjects() {
        Map<String, File> projects = new LinkedHashMap<>();
        for (IProject project : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
            if (project.isOpen() && project.getLocation() != null) {
                projects.put(project.getName(), project.getLocation().toFile());
            }
        }
        return projects;
    }

    private static List<IProject> projects(List<String> aNames) {
        IWorkspaceRoot root = ResourcesPlugin.getWorkspace().getRoot();
        List<IProject> projects = new ArrayList<>();
        for (String name : aNames) {
            projects.add(root.getProject(name));
        }
        return projects;
    }

    /**
     * Reads the projects from disk, so that PDE knows the versions, which e.g.
     * an Ant target wrote, and waits for the automatic build, that follows.
     */
    private static void prepare(Set<IProject> aProjects, IProgressMonitor aMonitor) throws CoreException {
        for (IProject project : aProjects) {
            project.refreshLocal(IResource.DEPTH_INFINITE, null);
            if (aMonitor.isCanceled()) {
                throw new OperationCanceledException();
            }
        }
        try {
            Job.getJobManager().join(ResourcesPlugin.FAMILY_AUTO_BUILD, aMonitor);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OperationCanceledException();
        }
    }

    private static SiteBuild create(IFile aSiteFile, List<IProject> aFeatures, String aName) {
        try {
            return SiteBuild.create(aSiteFile, aFeatures, NLS.bind(Messages.Task_Building_update_site_A, aName));
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new IllegalStateException("build_site cannot call Build Site of this RDi: " + Hints.sentence(e.toString()) + " " //$NON-NLS-1$ //$NON-NLS-2$
                + Hints.askDeveloper("run PDE Tools > Build Site on " + SITE_FILE), e); //$NON-NLS-1$
        }
    }

    /**
     * Runs a job and cancels it at the deadline.
     */
    private static IStatus run(Job aJob, Deadline aDeadline) throws InterruptedException {
        Job canceler = Job.createSystem("build_site timeout", (ICoreRunnable)monitor -> aJob.cancel()); //$NON-NLS-1$
        canceler.schedule(aDeadline.remainingMillis());
        try {
            return ToolJobs.runAndWait(aJob);
        } finally {
            canceler.cancel();
        }
    }

    /**
     * Returns, why the build failed.
     *
     * @param aStatus - result of the last job
     * @param aBuild - the build, or <code>null</code>, if its preparation
     *        failed
     * @return sentences or <code>null</code>
     */
    private static String failure(IStatus aStatus, SiteBuild aBuild, SiteFolder aFolder, List<SiteUnit> aUnits, long aStart) throws Exception {

        List<String> reasons = new ArrayList<>();
        if (!aStatus.isOK()) {
            reasons.add(Hints.sentence(aStatus.getMessage()));
        }
        if (aBuild == null) {
            return String.join(" ", reasons); //$NON-NLS-1$
        }
        if (aBuild.hasErrors()) {
            List<String> classes = aFolder.getClassesWithErrors(CompileErrorTexts.get());
            reasons.add("Build Site reported errors." //$NON-NLS-1$
                + (classes.isEmpty() ? "" : " Classes with compile errors: " + String.join(", ", classes) + ".")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }
        List<SiteUnit> missing = aFolder.getMissing(aUnits, aStart);
        if (!missing.isEmpty()) {
            reasons.add("It wrote no jar of: " + names(missing) + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (reasons.isEmpty()) {
            return null;
        }

        File logs = aFolder.getLogs(aStart);
        if (logs != null) {
            reasons.add("The messages of the compiler are in " + logs.getPath() + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return String.join(" ", reasons); //$NON-NLS-1$
    }

    private static String names(List<SiteUnit> aUnits) {
        List<String> names = new ArrayList<>();
        for (SiteUnit unit : aUnits) {
            names.add(unit.toString());
        }
        return String.join(", ", names); //$NON-NLS-1$
    }

    /**
     * Returns the text for a project with files of an earlier build.
     *
     * @param aProject - name of the project
     * @param aFiles - the files
     * @return text
     */
    static String notEmpty(String aProject, List<String> aFiles) {
        return "Project '" + aProject + "' has " + aFiles.size() + " files of an earlier build, e.g. " + aFiles.get(0) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + ". Build Site would keep them and report no error. Remove them first, e.g. with the Ant target of the project, that empties the " //$NON-NLS-1$
            + "update site, often 'build' (run_ant)."; //$NON-NLS-1$
    }

    /**
     * Returns the text for a cancelled build.
     *
     * @param aQuoted - name of the project in quotes
     * @param aSeconds - duration
     * @param aTimeout - <code>true</code>, if the time was over
     * @return text
     */
    static String canceled(String aQuoted, String aSeconds, boolean aTimeout) {
        return "The build of " + aQuoted //$NON-NLS-1$
            + (aTimeout ? " did not end within timeoutSeconds and was cancelled after " : " was cancelled in RDi after ") + aSeconds //$NON-NLS-1$ //$NON-NLS-2$
            + " s. Empty the update site, before you repeat it."; //$NON-NLS-1$
    }
}
