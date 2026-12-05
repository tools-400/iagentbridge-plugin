/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.McpToolResult;

/**
 * Result of a tool, that handles projects one by one, e.g. import_projects or
 * open_projects: for each project a result, e.g. 'imported' or 'failed', the
 * number of projects per result, and whether the tool has been cancelled or has
 * ended with an error.
 * <p>
 * The class has no Eclipse dependencies, so that it can be tested outside of
 * RDi.
 */
public abstract class ProjectReport {

    /** Result of a project, that could not be handled */
    protected static final String FAILED = "failed"; //$NON-NLS-1$

    private final List<String> results;
    private final List<Entry> entries;
    private boolean canceled;
    private String error;

    /**
     * Creates an empty report.
     *
     * @param aResults - the results, that the report counts, in this order;
     *        {@link #FAILED} must be one of them
     */
    protected ProjectReport(String... aResults) {
        results = Arrays.asList(aResults);
        entries = new ArrayList<>();
    }

    /**
     * Adds a project.
     *
     * @param aResult - result of the project, one of the results of the report
     * @param aProject - name of the project or <code>null</code>, if it is not
     *        known
     * @param aLocation - location of the project or <code>null</code>, if it is
     *        not known
     * @param aMessage - note or reason or <code>null</code>
     */
    protected void add(String aResult, String aProject, String aLocation, String aMessage) {

        // A programming error: e.g. 'closed' in the report of open_projects.
        if (!results.contains(aResult)) {
            throw new IllegalStateException("The result '" + aResult + "' does not belong to this report."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        entries.add(new Entry(aResult, aProject, aLocation, aMessage));
    }

    /**
     * Tells the report, that the user has cancelled the tool. The projects of
     * the report have been handled before.
     */
    public void setCanceled() {
        canceled = true;
    }

    /**
     * Tells the report, that the tool has ended with an error. The projects of
     * the report have been handled before.
     *
     * @param aMessage - error
     */
    public void setError(String aMessage) {
        error = aMessage;
    }

    /**
     * Tells, whether the tool has handled all projects.
     *
     * @return <code>true</code>, if no project failed and the tool has neither
     *         been cancelled nor ended with an error
     */
    public boolean isCompleted() {
        return !canceled && error == null && count(FAILED) == 0;
    }

    /**
     * Returns the report as JSON object.
     *
     * @return the report with 'counts', 'projects', 'cancelled', if the tool
     *         has been cancelled, and 'error', if it has ended with an error
     */
    public JsonObject toJson() {

        JsonObject counts = new JsonObject();
        for (String result : results) {
            counts.addProperty(result, Integer.valueOf(count(result)));
        }

        JsonArray projectArray = new JsonArray();
        for (Entry entry : entries) {
            projectArray.add(entry.toJson());
        }

        JsonObject report = new JsonObject();
        report.add("counts", counts); //$NON-NLS-1$
        report.add("projects", projectArray); //$NON-NLS-1$
        if (canceled) {
            report.addProperty("cancelled", Boolean.TRUE); //$NON-NLS-1$
        }
        if (error != null) {
            report.addProperty("error", error); //$NON-NLS-1$
        }

        return report;
    }

    /**
     * Returns the report as result of the tool.
     *
     * @return the report as text; an error, unless the tool is complete
     */
    public McpToolResult toToolResult() {

        String text = JsonTexts.toText(toJson());
        if (!isCompleted()) {
            return McpToolResult.error(text);
        }

        return McpToolResult.success(text);
    }

    private int count(String aResult) {

        int count = 0;
        for (Entry entry : entries) {
            if (entry.result.equals(aResult)) {
                count++;
            }
        }

        return count;
    }

    /**
     * A project of the report.
     */
    private static final class Entry {

        private final String result;
        private final String project;
        private final String location;
        private final String message;

        private Entry(String aResult, String aProject, String aLocation, String aMessage) {
            result = aResult;
            project = aProject;
            location = aLocation;
            message = aMessage;
        }

        private JsonObject toJson() {

            JsonObject json = new JsonObject();
            json.addProperty("result", result); //$NON-NLS-1$
            if (project != null) {
                json.addProperty("project", project); //$NON-NLS-1$
            }
            if (location != null) {
                json.addProperty("location", location); //$NON-NLS-1$
            }
            if (message != null) {
                json.addProperty("message", message); //$NON-NLS-1$
            }

            return json;
        }
    }
}
