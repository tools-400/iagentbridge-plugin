/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.tools;

import java.util.List;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.jdt.internal.ui.JavaPlugin;

import com.google.gson.JsonObject;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.mcp.ToolArguments;

/**
 * Runs 'Source > Clean Up' of RDi on Java files, with the clean-up profile,
 * that applies to their projects: the profile of the project settings or else
 * the profile of the workspace. This is what the menu does, when the wizard
 * uses the configured profiles.
 */
public class CleanUpTool implements IMcpTool {

    private static final String ARGUMENT_FILES = "files"; //$NON-NLS-1$

    private static final String DESCRIPTION = "Runs 'Source > Clean Up' of this RDi (Eclipse) on Java files and saves them. " //$NON-NLS-1$
        + "It uses the clean-up profile, that applies in RDi: the one of the project settings or else the one of the workspace, " //$NON-NLS-1$
        + "including the formatter. The files must belong to an open Java project of the RDi workspace (see workspace_info) " //$NON-NLS-1$
        + "and must not have unsaved changes in an RDi editor. Returns for each file, whether Clean Up changed it."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{\"files\":{\"type\":\"array\"," //$NON-NLS-1$
        + "\"items\":{\"type\":\"string\"},\"description\":\"Absolute paths of the .java files in the file system, " //$NON-NLS-1$
        + "e.g. C:/workspaces/project/src/a/B.java\"}},\"required\":[\"files\"]}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return "clean_up"; //$NON-NLS-1$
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
        CleanUpRun run = new CleanUpRun("Clean Up", JavaPlugin.getDefault().getCleanUpRegistry().createCleanUps(), true, "profile", //$NON-NLS-1$ //$NON-NLS-2$
            CleanUpProfiles::describe);

        return run.execute(paths);
    }
}
