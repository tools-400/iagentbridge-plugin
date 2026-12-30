/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationType;
import org.junit.Test;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.launches.BundleCatalog;
import de.tools400.iagentbridge.ui.launches.LaunchConfigurationRules;
import de.tools400.iagentbridge.ui.launches.LaunchInfo;
import de.tools400.iagentbridge.ui.test.SignedPackages;

/**
 * check_launch with launch configurations, as the launch manager returns them:
 * the way from the configurations to the rules.
 */
public class CheckLaunchToolTest {

    private static final String IFS_PROJECTS = "de.tools400.ifsprojects.core.plugin"; //$NON-NLS-1$

    /**
     * The configurations for videos of IFS Projects in RDi 9.8 are in a project
     * of their own and have the port of IFS Projects on purpose: L3 compares
     * the plug-ins of the workspace of the others, too, so it reports only a
     * configuration of another plug-in.
     */
    @Test
    public void testL3_readsTheSelectionOfTheOthers() throws CoreException {
        ILaunchConfiguration de = application("IFS Projects (de)", "IFS Projects Launches (RDi 9.8)", 39598, IFS_PROJECTS, //$NON-NLS-1$ //$NON-NLS-2$
            "de.tools400.ifsprojects.help"); //$NON-NLS-1$
        ILaunchConfiguration video = application("IFS Projects Video 9.8 (de)", "ifs-projects-video", 39598, IFS_PROJECTS, //$NON-NLS-1$ //$NON-NLS-2$
            "de.tools400.iagentbridge.core.plugin"); //$NON-NLS-1$
        ILaunchConfiguration other = application("iSphere (de)", "iSphere Launches (RDi 9.8)", 39598, "biz.isphere.core", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "de.tools400.iagentbridge.core.plugin"); //$NON-NLS-1$

        McpToolResult result = check(de, video);
        assertFalse(result.getText(), result.isError());
        assertEquals("The 2 launch configurations have no errors and no warnings.", result.getText()); //$NON-NLS-1$

        result = check(de, video, other);
        assertTrue(result.getText(), result.getText().contains("\"IFS Projects (de)\" (/IFS Projects Launches (RDi 9.8)/IFS Projects (de).launch):\n" //$NON-NLS-1$
            + "  error L3: Port 39598 is the port of \"iSphere (de)\" (/iSphere Launches (RDi 9.8)/iSphere (de).launch) too")); //$NON-NLS-1$
        assertTrue(result.getText(), result.getText().endsWith("3 of 3 launch configurations have findings: 3 errors, 0 warnings.")); //$NON-NLS-1$
    }

    /**
     * With a name it checks only that configuration, but compares it with all
     * others.
     */
    @Test
    public void testL3_oneName() throws CoreException {
        ILaunchConfiguration de = application("IFS Projects (de)", "IFS Projects Launches (RDi 9.8)", 39598, IFS_PROJECTS); //$NON-NLS-1$ //$NON-NLS-2$
        ILaunchConfiguration video = application("IFS Projects Video 9.8 (de)", "ifs-projects-video", 39598, IFS_PROJECTS); //$NON-NLS-1$ //$NON-NLS-2$

        McpToolResult result = CheckLaunchTool.check(new ILaunchConfiguration[] { de, video }, "IFS Projects Video 9.8 (de)", //$NON-NLS-1$
            () -> catalog(IFS_PROJECTS), false, anInstance -> false);
        assertEquals("The launch configuration has no errors and no warnings.", result.getText()); //$NON-NLS-1$
    }

    private static McpToolResult check(ILaunchConfiguration... aConfigurations) throws CoreException {
        return CheckLaunchTool.check(aConfigurations, null, () -> catalog(IFS_PROJECTS, "de.tools400.ifsprojects.help", "biz.isphere.core", //$NON-NLS-1$ //$NON-NLS-2$
            "de.tools400.iagentbridge.core.plugin"), false, anInstance -> false); //$NON-NLS-1$
    }

    /**
     * Returns an Eclipse Application with the UI tools, as RDi 9.8 saves it in
     * a project: plug-ins of the target platform and of the workspace as sets,
     * not all plug-ins and none added automatically.
     */
    private static ILaunchConfiguration application(String aName, String aProject, int aPort, String... aWorkspacePlugins) {

        Map<String, Object> attributes = new HashMap<>();
        attributes.put("org.eclipse.jdt.launching.VM_ARGUMENTS", "-Diagentbridge.port=" + aPort + " -Diagentbridge.uiTools=true"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        attributes.put("default", Boolean.FALSE); //$NON-NLS-1$
        attributes.put("automaticAdd", Boolean.FALSE); //$NON-NLS-1$
        attributes.put("useCustomFeatures", Boolean.FALSE); //$NON-NLS-1$
        attributes.put(LaunchConfigurationRules.TARGET_BUNDLES, entries("org.eclipse.ui", "de.tools400.iagentbridge.core.plugin", //$NON-NLS-1$ //$NON-NLS-2$
            "de.tools400.iagentbridge.ui.plugin")); //$NON-NLS-1$
        attributes.put(LaunchConfigurationRules.WORKSPACE_BUNDLES, entries(aWorkspacePlugins));

        String path = "/" + aProject + "/" + aName + ".launch"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        IProject project = proxy(IProject.class, (aMethod, anArguments) -> "getName".equals(aMethod) ? aProject : null); //$NON-NLS-1$
        IPath fullPath = proxy(IPath.class, (aMethod, anArguments) -> "toString".equals(aMethod) ? path : null); //$NON-NLS-1$
        IFile file = proxy(IFile.class,
            (aMethod, anArguments) -> "getProject".equals(aMethod) ? project : "getFullPath".equals(aMethod) ? fullPath : null); //$NON-NLS-1$ //$NON-NLS-2$
        ILaunchConfigurationType type = proxy(ILaunchConfigurationType.class,
            (aMethod, anArguments) -> "getIdentifier".equals(aMethod) ? LaunchInfo.TYPE_ECLIPSE_APPLICATION : null); //$NON-NLS-1$

        return proxy(ILaunchConfiguration.class, (aMethod, anArguments) -> {
            switch (aMethod) {
            case "getName": //$NON-NLS-1$
                return aName;
            case "getType": //$NON-NLS-1$
                return type;
            case "getFile": //$NON-NLS-1$
                return file;
            case "getAttributes": //$NON-NLS-1$
                return new HashMap<>(attributes);
            case "getAttribute": //$NON-NLS-1$
                return attributes.containsKey(anArguments[0]) ? attributes.get(anArguments[0]) : anArguments[1];
            default:
                return null;
            }
        });
    }

    private static Set<String> entries(String... anIds) {
        Set<String> entries = new LinkedHashSet<>();
        for (String id : anIds) {
            entries.add(id + "@default:default"); //$NON-NLS-1$
        }
        return entries;
    }

    /**
     * Returns a catalog, in which every bundle exists and requires nothing.
     */
    private static BundleCatalog catalog(String... aWorkspaceBundles) {
        Set<String> workspace = new LinkedHashSet<>(Arrays.asList(aWorkspaceBundles));
        return new BundleCatalog() {

            @Override
            public boolean isAvailable() {
                return true;
            }

            @Override
            public boolean exists(String anId) {
                return true;
            }

            @Override
            public List<String> required(String anId) {
                return Collections.emptyList();
            }

            @Override
            public int requiredJava(String anId) {
                return 0;
            }

            @Override
            public Set<String> workspaceBundles() {
                return workspace;
            }
        };
    }

    private static <T> T proxy(Class<T> aType, Behavior aBehavior) {
        SignedPackages.assumeCoreRuntimeLoadable();
        return aType.cast(Proxy.newProxyInstance(CheckLaunchToolTest.class.getClassLoader(), new Class<?>[] { aType },
            (aProxy, aMethod, anArguments) -> aBehavior.invoke(aMethod.getName(), anArguments)));
    }

    private interface Behavior {
        Object invoke(String aMethod, Object[] anArguments);
    }
}
