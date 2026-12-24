/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.osgi.framework.Bundle;
import org.osgi.framework.FrameworkUtil;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;
import de.tools400.iagentbridge.ui.model.UiToolNames;

/**
 * Tool 'ui_guide': the workflow of the UI tools for the agent, one text per
 * topic. The instructions of the server, which every session loads, only point
 * to it. It needs no test instance and answers in every RDi.
 */
public class UiGuideTool implements IMcpTool {

    /** Topic, if the argument is missing */
    static final String TOPIC_TEST = "test"; //$NON-NLS-1$

    private static final String TOPIC_SCRIPTS = "scripts"; //$NON-NLS-1$
    private static final String TOPIC_IMAGES = "images"; //$NON-NLS-1$
    private static final String TOPIC_LPEX = "lpex"; //$NON-NLS-1$

    private static final String ARGUMENT_TOPIC = "topic"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Returns the guide of the UI tools for one topic. Read the topic of your task before the first call of a ui_ tool, " //$NON-NLS-1$
        + "start_launch or stop_launch in a session, and the topic 'test' before you ask the developer about a test. Topics: " //$NON-NLS-1$
        + "test - the workflow from the build to the end of the test instance and the questions to the developer; scripts - " //$NON-NLS-1$
        + "record, check and replay scripts; images - images for the documentation and the help; lpex - before a local source is " //$NON-NLS-1$
        + "opened in the LPEX editor. It only returns text and needs no test instance."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"topic\":{\"type\":\"string\",\"enum\":[\"test\",\"scripts\",\"images\",\"lpex\"],\"description\":\"Default: test.\"}}}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.GUIDE;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public JsonObject getInputSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    /**
     * The tool only reads.
     */
    @Override
    public boolean isConcurrent() {
        return true;
    }

    @Override
    public McpToolResult execute(JsonObject anArguments) throws Exception {

        String file = file(topic(anArguments));
        try {
            return McpToolResult.success(read(file));
        } catch (IOException e) {
            return McpToolResult.error("The guide " + file + " of the UI plug-in could not be read: " + e.getMessage()); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Returns the topic, that the arguments name.
     *
     * @param anArguments - arguments of the tool
     * @return topic, 'test' by default
     * @throws IllegalArgumentException if there is no such topic
     */
    static String topic(JsonObject anArguments) {
        return ToolArguments.getChoice(anArguments, ARGUMENT_TOPIC, TOPIC_TEST, TOPIC_TEST, TOPIC_SCRIPTS, TOPIC_IMAGES, TOPIC_LPEX);
    }

    /**
     * Returns the file of a topic.
     *
     * @param aTopic - the topic
     * @return path in the plug-in
     */
    static String file(String aTopic) {
        return "instructions/guide/" + aTopic + ".txt"; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String read(String aFile) throws IOException {

        Bundle bundle = FrameworkUtil.getBundle(UiGuideTool.class);
        URL url = bundle == null ? null : bundle.getEntry(aFile);
        if (url == null) {
            throw new IOException("the file does not exist"); //$NON-NLS-1$
        }

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = url.openStream()) {
            byte[] buffer = new byte[8192];
            for (int count = in.read(buffer); count != -1; count = in.read(buffer)) {
                bytes.write(buffer, 0, count);
            }
        }

        return new String(bytes.toByteArray(), StandardCharsets.UTF_8).replace("\r\n", "\n").trim(); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
