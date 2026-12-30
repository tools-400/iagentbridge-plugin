/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.launches;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.Platform;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.jdt.launching.IRuntimeClasspathEntry;
import org.eclipse.jdt.launching.IVMInstall;
import org.eclipse.jdt.launching.IVMInstall2;
import org.eclipse.jdt.launching.JavaRuntime;
import org.eclipse.osgi.util.ManifestElement;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleException;
import org.osgi.framework.Constants;
import org.osgi.framework.Version;

import de.tools400.iagentbridge.ui.launches.CheckedLaunch.Selection;

/**
 * Reads what check_launch needs of a launch configuration: its attributes, the
 * Java of its JRE and, for a JUnit configuration, the Java, that its class path
 * requires. It uses no types of PDE: the bundles of the workspace and of the
 * target platform come from {@link PdeBundleCatalog}, if PDE is installed.
 */
public final class LaunchFacts {

    private static final String ATTR_USE_ARGUMENT_FILE = "org.eclipse.jdt.launching.ATTR_ATTR_USE_ARGFILE"; //$NON-NLS-1$
    private static final String ATTR_JRE_CONTAINER = "org.eclipse.jdt.launching.JRE_CONTAINER"; //$NON-NLS-1$
    private static final String ATTR_USE_DEFAULT = "default"; //$NON-NLS-1$
    private static final String ATTR_USE_CUSTOM_FEATURES = "useCustomFeatures"; //$NON-NLS-1$
    private static final String ATTR_AUTOMATIC_ADD = "automaticAdd"; //$NON-NLS-1$
    private static final String ATTR_INCLUDE_REQUIREMENTS = "automaticIncludeRequirements"; //$NON-NLS-1$
    private static final String ATTR_DESELECTED_WORKSPACE_PLUGINS = "deselected_workspace_plugins"; //$NON-NLS-1$
    private static final String ATTR_DESELECTED_WORKSPACE_BUNDLES = "deselected_workspace_bundles"; //$NON-NLS-1$

    private static final String PDE_CORE = "org.eclipse.pde.core"; //$NON-NLS-1$
    private static final String PDE_LAUNCHING = "org.eclipse.pde.launching"; //$NON-NLS-1$

    /**
     * PDE of RDi 9.9 knows 'automaticIncludeRequirements', the one of 9.8 not
     */
    private static final Version INCLUDE_REQUIREMENTS_SINCE = new Version(3, 12, 0);

    private static final String HEADER_REQUIRE_CAPABILITY = "Require-Capability"; //$NON-NLS-1$
    private static final String HEADER_REQUIRED_EXECUTION_ENVIRONMENT = "Bundle-RequiredExecutionEnvironment"; //$NON-NLS-1$
    private static final String NAMESPACE_EXECUTION_ENVIRONMENT = "osgi.ee"; //$NON-NLS-1$
    private static final String MANIFEST = "META-INF/MANIFEST.MF"; //$NON-NLS-1$

    private LaunchFacts() {
    }

    /**
     * Returns the bundles of the workspace and of the target platform.
     *
     * @return the catalog of PDE, or {@link BundleCatalog#NONE}, if PDE is not
     *         installed
     */
    public static BundleCatalog catalog() {
        if (Platform.getBundle(PDE_CORE) == null) {
            return BundleCatalog.NONE;
        }
        try {
            return PdeBundleCatalog.create();
        } catch (LinkageError e) {
            // PDE is there, but cannot be loaded.
            return BundleCatalog.NONE;
        }
    }

    /**
     * Reads what the rules need of every launch configuration, also of the
     * other ones, with which L3 compares a configuration: its name, type,
     * project, place and arguments and, for a configuration of PDE, its
     * selection of plug-ins.
     *
     * @param aConfiguration - the configuration
     * @param aKnowsIncludeRequirements - <code>true</code>, if PDE of this RDi
     *        knows 'automaticIncludeRequirements'
     * @return the facts
     * @throws CoreException if its attributes cannot be read
     */
    public static CheckedLaunch read(ILaunchConfiguration aConfiguration, boolean aKnowsIncludeRequirements) throws CoreException {

        CheckedLaunch launch = new CheckedLaunch(Launches.info(aConfiguration), Launches.place(aConfiguration));
        if (launch.isPde()) {
            readSelection(launch, aConfiguration.getAttributes(), aKnowsIncludeRequirements);
        }
        return launch;
    }

    /**
     * Reads a launch configuration, that check_launch checks: what
     * {@link #read(ILaunchConfiguration, boolean)} reads and its JRE.
     *
     * @param aConfiguration - the configuration
     * @param anOwnPort - <code>true</code>, if its port of iAgentBridge is the
     *        one of the server of this RDi
     * @param aKnowsIncludeRequirements - <code>true</code>, if PDE of this RDi
     *        knows 'automaticIncludeRequirements'
     * @return the facts
     * @throws CoreException if its attributes cannot be read
     */
    public static CheckedLaunch of(ILaunchConfiguration aConfiguration, boolean anOwnPort, boolean aKnowsIncludeRequirements) throws CoreException {

        Map<String, Object> attributes = aConfiguration.getAttributes();
        CheckedLaunch launch = read(aConfiguration, aKnowsIncludeRequirements).withOwnPort(anOwnPort)
            .withArgumentFile(isTrue(attributes.get(ATTR_USE_ARGUMENT_FILE), false)).withJreContainer(attributes.get(ATTR_JRE_CONTAINER) != null);

        if (launch.hasJreContainer() || launch.isJUnit()) {
            launch.withJava(java(aConfiguration));
        }
        if (launch.isJUnit()) {
            readClasspathJava(launch, aConfiguration);
        }

        return launch;
    }

    /**
     * Reads the selection of the plug-ins of a configuration of PDE. An
     * attribute, that is missing, has the default of PDE: a configuration, that
     * an agent wrote as a file, may lack 'default' or 'automaticAdd', and PDE
     * reads both with the default true (executed in the review with
     * BundleLauncherHelper of RDi 9.6, 9.8 and 9.9).
     *
     * @param aLaunch - the facts, that get the selection
     * @param anAttributes - the attributes of the configuration
     * @param aKnowsIncludeRequirements - <code>true</code>, if PDE of this RDi
     *        knows 'automaticIncludeRequirements'
     */
    static void readSelection(CheckedLaunch aLaunch, Map<String, Object> anAttributes, boolean aKnowsIncludeRequirements) {

        // The order of PDE: 'default' first; it does not read 'usefeatures'.
        if (isTrue(anAttributes.get(ATTR_USE_DEFAULT), true)) {
            aLaunch.withSelection(Selection.ALL);
        } else if (isTrue(anAttributes.get(ATTR_USE_CUSTOM_FEATURES), false)) {
            aLaunch.withSelection(Selection.FEATURES);
        }

        for (String attribute : Arrays.asList(LaunchConfigurationRules.TARGET_PLUGINS, LaunchConfigurationRules.WORKSPACE_PLUGINS,
            LaunchConfigurationRules.TARGET_BUNDLES, LaunchConfigurationRules.WORKSPACE_BUNDLES)) {
            if (anAttributes.containsKey(attribute)) {
                aLaunch.withList(attribute, entries(anAttributes.get(attribute)));
            }
        }

        List<String> deselected = new ArrayList<>(entries(anAttributes.get(ATTR_DESELECTED_WORKSPACE_PLUGINS)));
        deselected.addAll(entries(anAttributes.get(ATTR_DESELECTED_WORKSPACE_BUNDLES)));
        boolean includeRequirements = isTrue(anAttributes.get(ATTR_INCLUDE_REQUIREMENTS), false);
        aLaunch.withDeselectedWorkspaceBundles(deselected).withAutomaticAdd(isTrue(anAttributes.get(ATTR_AUTOMATIC_ADD), true))
            .withIncludeRequirements(includeRequirements && aKnowsIncludeRequirements)
            .withIncludeRequirementsIgnored(includeRequirements && !aKnowsIncludeRequirements);
    }

    /**
     * Returns the entries of an attribute of the selection: RDi 9.6 saves the
     * attributes *_plugins as a text with commas, newer versions *_bundles as a
     * set.
     */
    private static List<String> entries(Object aValue) {
        if (aValue instanceof String) {
            List<String> entries = new ArrayList<>();
            for (String entry : ((String)aValue).split(",")) { //$NON-NLS-1$
                if (!entry.trim().isEmpty()) {
                    entries.add(entry.trim());
                }
            }
            return entries;
        }
        if (aValue instanceof Collection) {
            List<String> entries = new ArrayList<>();
            for (Object entry : (Collection<?>)aValue) {
                entries.add(String.valueOf(entry));
            }
            return entries;
        }
        return Collections.emptyList();
    }

    /**
     * Returns, whether PDE of this RDi knows 'automaticIncludeRequirements':
     * that of RDi 9.9, not that of 9.6 and 9.8.
     *
     * @return <code>true</code>, if it knows it
     */
    public static boolean knowsIncludeRequirements() {
        Bundle launching = Platform.getBundle(PDE_LAUNCHING);
        return launching != null && launching.getVersion().compareTo(INCLUDE_REQUIREMENTS_SINCE) >= 0;
    }

    /**
     * Returns the Java of the JRE, that JDT computes for the configuration.
     */
    private static int java(ILaunchConfiguration aConfiguration) {
        try {
            IVMInstall install = JavaRuntime.computeVMInstall(aConfiguration);
            if (install instanceof IVMInstall2) {
                return JavaVersions.major(((IVMInstall2)install).getJavaVersion());
            }
        } catch (CoreException e) {
            // No JRE: L10 cannot check it.
        }
        return 0;
    }

    /**
     * Finds the bundle on the class path of a JUnit configuration, that
     * requires the newest Java.
     */
    private static void readClasspathJava(CheckedLaunch aLaunch, ILaunchConfiguration aConfiguration) {

        IRuntimeClasspathEntry[] entries;
        try {
            entries = JavaRuntime.resolveRuntimeClasspath(JavaRuntime.computeUnresolvedRuntimeClasspath(aConfiguration), aConfiguration);
        } catch (CoreException e) {
            return;
        }

        int highest = 0;
        String bundle = null;
        for (IRuntimeClasspathEntry entry : entries) {
            String location = entry.getLocation();
            Manifest manifest = location == null ? null : manifest(new File(location));
            if (manifest == null) {
                continue;
            }
            int java = requiredJava(manifest.getMainAttributes());
            if (java > highest) {
                highest = java;
                bundle = symbolicName(manifest.getMainAttributes(), location);
            }
        }

        aLaunch.withClasspathJava(highest, bundle);
    }

    /**
     * Returns the Java, that the headers of a bundle require: of several
     * environments of Bundle-RequiredExecutionEnvironment the lowest, of
     * several requirements the highest.
     *
     * @param aHeaders - the main attributes of its manifest
     * @return the major version, or 0
     */
    static int requiredJava(Attributes aHeaders) {

        int highest = JavaVersions.ofExecutionEnvironments(aHeaders.getValue(HEADER_REQUIRED_EXECUTION_ENVIRONMENT));
        try {
            ManifestElement[] capabilities = ManifestElement.parseHeader(HEADER_REQUIRE_CAPABILITY, aHeaders.getValue(HEADER_REQUIRE_CAPABILITY));
            if (capabilities != null) {
                for (ManifestElement capability : capabilities) {
                    if (NAMESPACE_EXECUTION_ENVIRONMENT.equals(capability.getValue())) {
                        highest = Math.max(highest, JavaVersions.ofFilter(capability.getDirective(Constants.FILTER_DIRECTIVE)));
                    }
                }
            }
        } catch (BundleException e) {
            // A header, that the framework rejects, too.
        }
        return highest;
    }

    private static String symbolicName(Attributes aHeaders, String aLocation) {
        String name = aHeaders.getValue(Constants.BUNDLE_SYMBOLICNAME);
        if (name == null) {
            return new File(aLocation).getName();
        }
        int end = name.indexOf(';');
        return (end < 0 ? name : name.substring(0, end)).trim();
    }

    /**
     * Reads the manifest of a jar or of a folder; for the output folder of a
     * project the one of the project.
     */
    private static Manifest manifest(File aLocation) {
        try {
            if (aLocation.isFile()) {
                try (JarFile jar = new JarFile(aLocation)) {
                    return jar.getManifest();
                }
            }
            for (File folder : Arrays.asList(aLocation, aLocation.getParentFile())) {
                File file = folder == null ? null : new File(folder, MANIFEST);
                if (file != null && file.isFile()) {
                    try (InputStream in = new FileInputStream(file)) {
                        return new Manifest(in);
                    }
                }
            }
        } catch (IOException e) {
            // Not a jar or not readable: no requirement.
        }
        return null;
    }

    private static boolean isTrue(Object aValue, boolean aDefault) {
        if (aValue == null) {
            return aDefault;
        }
        return Boolean.TRUE.equals(aValue) || "true".equals(aValue); //$NON-NLS-1$
    }
}
