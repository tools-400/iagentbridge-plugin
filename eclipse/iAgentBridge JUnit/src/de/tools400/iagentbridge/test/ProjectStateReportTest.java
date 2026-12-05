/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.tools.ProjectStateReport;

public class ProjectStateReportTest {

    @Test
    public void testToJson_emptyOpen() {

        ProjectStateReport report = ProjectStateReport.forOpen();

        assertEquals("{\"counts\":{\"opened\":0,\"alreadyOpen\":0,\"failed\":0},\"projects\":[]}", report.toJson().toString());
        assertTrue(report.isCompleted());
    }

    @Test
    public void testToJson_emptyClose() {

        ProjectStateReport report = ProjectStateReport.forClose();

        assertEquals("{\"counts\":{\"closed\":0,\"alreadyClosed\":0,\"failed\":0},\"projects\":[]}", report.toJson().toString());
        assertTrue(report.isCompleted());
    }

    @Test
    public void testToJson_openInOrder() {

        ProjectStateReport report = ProjectStateReport.forOpen();
        report.addOpened("rt-java", "C:/git/tests/rt-java", null);
        report.addAlreadyOpen("rt-old", "C:/git/tests/rt-old");
        report.addOpened("rt-lib", "C:/git/tests/rt-lib", "rt-java");

        assertEquals(
            "{\"counts\":{\"opened\":2,\"alreadyOpen\":1,\"failed\":0},\"projects\":["
                + "{\"result\":\"opened\",\"project\":\"rt-java\",\"location\":\"C:/git/tests/rt-java\"},"
                + "{\"result\":\"alreadyOpen\",\"project\":\"rt-old\",\"location\":\"C:/git/tests/rt-old\"},"
                + "{\"result\":\"opened\",\"project\":\"rt-lib\",\"location\":\"C:/git/tests/rt-lib\",\"message\":\"Referenced by project 'rt-java'.\"}]}",
            report.toJson().toString());
        assertTrue(report.isCompleted());
    }

    @Test
    public void testToJson_closeInOrder() {

        ProjectStateReport report = ProjectStateReport.forClose();
        report.addClosed("rt-java", "C:/git/tests/rt-java");
        report.addAlreadyClosed("rt-old", "C:/git/tests/rt-old");

        assertEquals("{\"counts\":{\"closed\":1,\"alreadyClosed\":1,\"failed\":0},\"projects\":["
            + "{\"result\":\"closed\",\"project\":\"rt-java\",\"location\":\"C:/git/tests/rt-java\"},"
            + "{\"result\":\"alreadyClosed\",\"project\":\"rt-old\",\"location\":\"C:/git/tests/rt-old\"}]}", report.toJson().toString());
        assertTrue(report.isCompleted());
    }

    @Test
    public void testToJson_failedWithoutLocation() {

        ProjectStateReport report = ProjectStateReport.forClose();
        report.addFailed("unknown", null, "The RDi workspace C:/ws has no project of that name.");

        assertEquals("{\"result\":\"failed\",\"project\":\"unknown\",\"message\":\"The RDi workspace C:/ws has no project of that name.\"}",
            report.toJson().getAsJsonArray("projects").get(0).toString());
        assertFalse(report.isCompleted());
    }

    @Test(expected = IllegalStateException.class)
    public void testAdd_resultOfTheOtherTool() {
        ProjectStateReport.forOpen().addClosed("p", "C:/git/p");
    }

    @Test
    public void testToToolResult_completed() {

        ProjectStateReport report = ProjectStateReport.forOpen();
        report.addOpened("p", "C:/git/p", null);

        McpToolResult result = report.toToolResult();

        assertFalse(result.isError());
        assertEquals(report.toJson(), parse(result));
    }

    @Test
    public void testToToolResult_failedIsError() {

        ProjectStateReport report = ProjectStateReport.forClose();
        report.addClosed("p", "C:/git/p");
        report.addFailed("q", "C:/git/q", "The project stays open.");

        McpToolResult result = report.toToolResult();

        assertTrue(result.isError());
        assertEquals(report.toJson(), parse(result));
    }

    @Test
    public void testToToolResult_canceledIsError() {

        ProjectStateReport report = ProjectStateReport.forOpen();
        report.addOpened("p", "C:/git/p", null);
        report.setCanceled();

        McpToolResult result = report.toToolResult();

        assertTrue(result.isError());
        assertTrue(parse(result).get("cancelled").getAsBoolean());
    }

    @Test
    public void testToToolResult_errorIsError() {

        ProjectStateReport report = ProjectStateReport.forClose();
        report.setError("Closing the projects failed: disk full");

        McpToolResult result = report.toToolResult();

        assertTrue(result.isError());
        assertEquals("Closing the projects failed: disk full", parse(result).get("error").getAsString());
    }

    private static JsonObject parse(McpToolResult aResult) {
        return new JsonParser().parse(aResult.getText()).getAsJsonObject();
    }
}
