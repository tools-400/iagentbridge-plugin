/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.jdt.internal.corext.fix.CleanUpConstants;
import org.eclipse.jdt.internal.ui.fix.CodeFormatCleanUp;
import org.eclipse.jdt.ui.cleanup.CleanUpOptions;
import org.eclipse.jdt.ui.cleanup.ICleanUp;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;

/**
 * Runs 'Source > Format' of RDi on Java files, with the formatter settings of
 * their projects. Like the menu on several files (MultiFormatAction) it runs
 * the clean-up 'Format source code' alone, with its own options instead of
 * those of the clean-up profile.
 */
public class FormatJavaTool implements IMcpTool {

    private static final String ARGUMENT_FILES = "files"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Runs 'Source > Format' of this RDi (Eclipse) on Java files and saves them. " //$NON-NLS-1$
        + "It formats the whole files with the formatter settings, that apply in RDi: the ones of the project settings or else " //$NON-NLS-1$
        + "the ones of the workspace. Only Java files; RPG sources are formatted by other tools, e.g. format_rpg. The files " //$NON-NLS-1$
        + "must belong to an open Java project of the RDi workspace (see workspace_info) and must not have unsaved changes in " //$NON-NLS-1$
        + "an RDi editor. Returns for each file, whether formatting changed it."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{\"files\":{\"type\":\"array\"," //$NON-NLS-1$
        + "\"items\":{\"type\":\"string\"},\"description\":\"Absolute paths of the .java files in the file system, " //$NON-NLS-1$
        + "e.g. C:/workspaces/project/src/a/B.java\"}},\"required\":[\"files\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return "format_java"; //$NON-NLS-1$
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    public JsonObject getInputSchema() {
        return JsonTexts.parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    public McpToolResult execute(JsonObject anArguments) throws CoreException {

        List<String> paths = ToolArguments.getStringList(anArguments, ARGUMENT_FILES);
        CleanUpRun run = new CleanUpRun("Format", createCleanUps(), false, "formatterProfile", FormatterProfiles::describe); //$NON-NLS-1$ //$NON-NLS-2$

        return run.execute(paths);
    }

    /**
     * Creates the clean-up of the menu: 'Format source code' of the whole file,
     * nothing else.
     */
    private static ICleanUp[] createCleanUps() {

        Map<String, String> options = new HashMap<>();
        options.put(CleanUpConstants.FORMAT_SOURCE_CODE, CleanUpOptions.TRUE);

        return new ICleanUp[] { new CodeFormatCleanUp(options) };
    }
}
