/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.debug.core.DebugPlugin;
import org.eclipse.debug.core.ILaunchConfiguration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.IMcpTool;
import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.forwarding.TestInstance;
import de.tools400.iagentbridge.ui.launches.BundleCatalog;
import de.tools400.iagentbridge.ui.launches.CheckedLaunch;
import de.tools400.iagentbridge.ui.launches.Identity;
import de.tools400.iagentbridge.ui.launches.LaunchConfigurationRules;
import de.tools400.iagentbridge.ui.launches.LaunchConfigurationRules.Finding;
import de.tools400.iagentbridge.ui.launches.LaunchConfigurationRules.Severity;
import de.tools400.iagentbridge.ui.launches.LaunchFacts;
import de.tools400.iagentbridge.ui.launches.LaunchInfo;
import de.tools400.iagentbridge.ui.launches.Launches;
import de.tools400.iagentbridge.ui.model.UiToolNames;

/**
 * Tool 'check_launch': checks launch configurations of the RDi, in which the
 * developer works, before start_launch or run_tests starts them. It only reads.
 * The types of PDE stay in the classes, that it loads in execute, so that the
 * tool is created also in a test instance without PDE.
 */
public class CheckLaunchTool implements IMcpTool {

    private static final String DESCRIPTION = "Checks launch configurations of the RDi, in which the developer works, before start_launch " //$NON-NLS-1$
        + "or run_tests starts them: a name of several configurations, the port of iAgentBridge and the arguments of the UI tools, the " //$NON-NLS-1$
        + "lists of plug-ins of RDi 9.6 and newer, selected plug-ins, that this RDi does not have, required plug-ins, that are not " //$NON-NLS-1$
        + "selected, and the Java of the JRE. Call it after a launch configuration was created or changed, and fix its errors. Without " //$NON-NLS-1$
        + "'name' it checks all Eclipse Applications, JUnit Plug-in Tests and JUnit configurations. It changes nothing."; //$NON-NLS-1$

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"name\":{\"type\":\"string\",\"description\":\"Name of a launch configuration. Default: all of the three types.\"}}}"; //$NON-NLS-1$

    @Override
    public String getName() {
        return UiToolNames.CHECK_LAUNCH;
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

        if (AbstractUiTool.isTestInstance()) {
            return McpToolResult.error("check_launch works in the RDi, in which the developer works, not in a test instance."); //$NON-NLS-1$
        }
        String name = UiArguments.getOptionalString(anArguments, "name"); //$NON-NLS-1$

        ILaunchConfiguration[] all = DebugPlugin.getDefault().getLaunchManager().getLaunchConfigurations();
        String workspace = ResourcesPlugin.getWorkspace().getRoot().getLocation().toOSString();
        Map<Integer, Boolean> ownPorts = new HashMap<>();
        return check(all, name, LaunchFacts::catalog, LaunchFacts.knowsIncludeRequirements(),
            anInstance -> isOwnPort(anInstance, workspace, ownPorts));
    }

    /**
     * Checks launch configurations: {@link #execute(JsonObject)} without the
     * workspace and the servers at the ports, so that a test runs the same code
     * with configurations of its own.
     *
     * @param anAll - all launch configurations of the workspace
     * @param aName - the name of the configuration to check, or
     *        <code>null</code> for all
     * @param aCatalog - creates the catalog of the bundles, if there is
     *        something to check
     * @param aKnowsIncludeRequirements - <code>true</code>, if PDE of this RDi
     *        knows 'automaticIncludeRequirements'
     * @param anOwnPort - tells, whether the port of an instance is the one of
     *        the server of this RDi
     * @return the report
     * @throws CoreException if a configuration cannot be read
     */
    static McpToolResult check(ILaunchConfiguration[] anAll, String aName, Supplier<BundleCatalog> aCatalog, boolean aKnowsIncludeRequirements,
        Predicate<TestInstance> anOwnPort) throws CoreException {

        Map<String, List<String>> placesByName = new HashMap<>();
        List<ILaunchConfiguration> checked = new ArrayList<>();
        // L3 compares a configuration with these; they need their selection
        // of plug-ins as much as the checked ones.
        List<CheckedLaunch> applications = new ArrayList<>();
        for (ILaunchConfiguration configuration : anAll) {
            placesByName.computeIfAbsent(configuration.getName(), aConfigurationName -> new ArrayList<>()).add(Launches.place(configuration));
            LaunchInfo info = Launches.info(configuration);
            if (LaunchInfo.TYPE_ECLIPSE_APPLICATION.equals(info.getType())) {
                applications.add(LaunchFacts.read(configuration, aKnowsIncludeRequirements));
            }
            if ((info.isAllowedType() || CheckedLaunch.TYPE_JUNIT.equals(info.getType())) && (aName == null || aName.equals(info.getName()))) {
                checked.add(configuration);
            }
        }
        if (checked.isEmpty()) {
            return McpToolResult.error(aName == null ? "This RDi has no Eclipse Application, JUnit Plug-in Test or JUnit configuration." //$NON-NLS-1$
                : "There is no Eclipse Application, JUnit Plug-in Test or JUnit configuration \"" + aName + "\". list_launches lists them."); //$NON-NLS-1$ //$NON-NLS-2$
        }

        BundleCatalog catalog = aCatalog.get();
        List<CheckedLaunch> launches = new ArrayList<>();
        for (ILaunchConfiguration configuration : checked) {
            launches.add(LaunchFacts.of(configuration, anOwnPort.test(Launches.info(configuration).getInstance()), aKnowsIncludeRequirements));
        }
        launches.sort(Comparator.comparing((CheckedLaunch aLaunch) -> aLaunch.getInfo().getName()).thenComparing(CheckedLaunch::getPlace));

        Map<CheckedLaunch, List<Finding>> findings = new LinkedHashMap<>();
        for (CheckedLaunch launch : launches) {
            findings.put(launch, LaunchConfigurationRules.check(launch, applications, placesByName, catalog));
        }

        return McpToolResult.success(report(findings, catalog.isAvailable()));
    }

    /**
     * Returns, whether the port of an instance is the one of the server of this
     * RDi: the server, that answers there, has the workspace of this RDi.
     */
    private static boolean isOwnPort(TestInstance anInstance, String aWorkspace, Map<Integer, Boolean> aChecked) {
        Integer port = anInstance.getPort();
        if (port == null) {
            return false;
        }
        return aChecked.computeIfAbsent(port, aPort -> Boolean.valueOf(Identity.check(anInstance, aWorkspace) == Identity.Result.SAME))
            .booleanValue();
    }

    /**
     * Returns the text of the findings.
     *
     * @param aFindings - the findings by configuration
     * @param aCatalog - <code>false</code>, if PDE is not installed
     * @return text
     */
    static String report(Map<CheckedLaunch, List<Finding>> aFindings, boolean aCatalog) {

        StringBuilder text = new StringBuilder();
        int errors = 0;
        int warnings = 0;
        int withFindings = 0;
        for (Map.Entry<CheckedLaunch, List<Finding>> entry : aFindings.entrySet()) {
            if (entry.getValue().isEmpty()) {
                continue;
            }
            CheckedLaunch launch = entry.getKey();
            text.append('"').append(launch.getInfo().getName()).append("\" (").append(launch.getPlace()).append("):\n"); //$NON-NLS-1$ //$NON-NLS-2$
            boolean counted = false;
            for (Finding finding : entry.getValue()) {
                text.append("  ").append(finding.describe()).append('\n'); //$NON-NLS-1$
                if (finding.getSeverity() == Severity.ERROR) {
                    errors++;
                    counted = true;
                } else if (finding.getSeverity() == Severity.WARNING) {
                    warnings++;
                    counted = true;
                }
            }
            if (counted) {
                withFindings++;
            }
        }

        if (!aCatalog) {
            text.append("PDE is not installed in this RDi, so L8, L9 and L10 of the plug-ins were not checked.\n"); //$NON-NLS-1$
        }
        int count = aFindings.size();
        if (errors + warnings == 0) {
            text.append(count == 1 ? "The launch configuration has no errors and no warnings." //$NON-NLS-1$
                : "The " + count + " launch configurations have no errors and no warnings."); //$NON-NLS-1$ //$NON-NLS-2$
        } else {
            text.append(withFindings).append(" of ").append(count).append(" launch configurations have findings: ") //$NON-NLS-1$ //$NON-NLS-2$
                .append(plural(errors, "error")).append(", ").append(plural(warnings, "warning")).append('.'); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
        return text.toString();
    }

    private static String plural(int aCount, String aWord) {
        return aCount + " " + aWord + (aCount == 1 ? "" : "s"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }
}
