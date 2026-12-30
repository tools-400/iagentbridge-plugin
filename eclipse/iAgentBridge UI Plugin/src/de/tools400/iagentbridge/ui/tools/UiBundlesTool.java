/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.tools;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.osgi.util.ManifestElement;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.BundleException;
import org.osgi.framework.Constants;
import org.osgi.framework.Filter;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.InvalidSyntaxException;
import org.osgi.framework.wiring.BundleCapability;
import org.osgi.framework.wiring.BundleRequirement;
import org.osgi.framework.wiring.BundleRevision;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.tools400.iagentbridge.mcp.McpToolResult;
import de.tools400.iagentbridge.ui.model.BundleStates;
import de.tools400.iagentbridge.ui.model.UiToolNames;

/**
 * Tool 'ui_bundles': the bundles of the test instance, that did not resolve,
 * and why, or the states of the bundles of a name. It reads the framework in
 * the thread of the server, without the UI thread, with the API of OSGi and
 * Equinox only.
 */
public class UiBundlesTool extends AbstractUiTool {

    private static final String DESCRIPTION = "Returns the bundles of the test instance of RDi, that did not resolve, and why: a required " //$NON-NLS-1$
        + "bundle, that its launch configuration lacks, a Java, that is too old, or another requirement. Their plug-ins are missing in " //$NON-NLS-1$
        + "the test instance. With 'name' the states of the bundles of that name, e.g. whether the plug-in under test is there. " //$NON-NLS-1$
        + "start_launch reports the bundles, that did not resolve, after the start." //$NON-NLS-1$
        + DESCRIPTION_SUFFIX;

    private static final String INPUT_SCHEMA = "{\"type\":\"object\",\"properties\":{" //$NON-NLS-1$
        + "\"name\":{\"type\":\"string\",\"description\":\"Symbolic name of a bundle, or its beginning followed by *, e.g. " //$NON-NLS-1$
        + "de.tools400.iagentbridge*. Default: the bundles, that did not resolve.\"}}}"; //$NON-NLS-1$

    private static final String NAMESPACE_EXECUTION_ENVIRONMENT = "osgi.ee"; //$NON-NLS-1$

    private static final String HEADER_PLATFORM_FILTER = "Eclipse-PlatformFilter"; //$NON-NLS-1$

    private static final String[] PLATFORM_PROPERTIES = { "osgi.os", "osgi.ws", "osgi.arch", "osgi.nl" }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

    @Override
    public String getName() {
        return UiToolNames.BUNDLES;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
    }

    @Override
    protected JsonObject getToolSchema() {
        return new JsonParser().parse(INPUT_SCHEMA).getAsJsonObject();
    }

    @Override
    protected McpToolResult executeInTestInstance(JsonObject anArguments) throws Exception {

        String name = UiArguments.getOptionalString(anArguments, "name"); //$NON-NLS-1$
        BundleContext context = FrameworkUtil.getBundle(UiBundlesTool.class).getBundleContext();
        BundleStates states = new BundleStates(bundles(context));
        String javaVersion = System.getProperty("java.specification.version"); //$NON-NLS-1$

        return McpToolResult.success(name == null ? states.report(javaVersion) : states.states(name, javaVersion));
    }

    /**
     * Returns the bundles of the framework, without those of another platform.
     */
    private static List<BundleStates.Bundle> bundles(BundleContext aContext) throws BundleException {

        Map<String, String> platform = new HashMap<>();
        for (String property : PLATFORM_PROPERTIES) {
            String value = aContext.getProperty(property);
            if (value != null) {
                platform.put(property, value);
            }
        }
        List<BundleCapability> executionEnvironments = aContext.getBundle(Constants.SYSTEM_BUNDLE_ID).adapt(BundleRevision.class)
            .getDeclaredCapabilities(NAMESPACE_EXECUTION_ENVIRONMENT);

        List<BundleStates.Bundle> bundles = new ArrayList<>();
        for (Bundle bundle : aContext.getBundles()) {
            if (bundle.getSymbolicName() == null || !isOfThisPlatform(bundle, platform)) {
                continue;
            }
            bundles.add(new BundleStates.Bundle(bundle.getSymbolicName(), bundle.getVersion().toString(), state(bundle), required(bundle),
                bundle.getState() == Bundle.INSTALLED ? unmetJava(bundle, executionEnvironments) : null));
        }

        return bundles;
    }

    /**
     * Returns, whether the platform filter of a bundle, if it has one, matches
     * the platform of the test instance. Equinox leaves a bundle of another
     * platform INSTALLED.
     */
    private static boolean isOfThisPlatform(Bundle aBundle, Map<String, String> aPlatform) {

        String filter = aBundle.getHeaders("").get(HEADER_PLATFORM_FILTER); //$NON-NLS-1$
        if (filter == null) {
            return true;
        }
        try {
            return FrameworkUtil.createFilter(filter).matches(aPlatform);
        } catch (InvalidSyntaxException e) {
            // Equinox does not resolve it either; it counts.
            return true;
        }
    }

    /**
     * Returns the required bundles: Require-Bundle without
     * 'resolution:=optional' or the old attribute 'optional=true', and the host
     * of a fragment.
     */
    private static List<String> required(Bundle aBundle) throws BundleException {

        List<String> required = new ArrayList<>();
        ManifestElement[] requireBundle = ManifestElement.parseHeader(Constants.REQUIRE_BUNDLE, aBundle.getHeaders("").get(Constants.REQUIRE_BUNDLE)); //$NON-NLS-1$
        if (requireBundle != null) {
            for (ManifestElement element : requireBundle) {
                if (!Constants.RESOLUTION_OPTIONAL.equals(element.getDirective(Constants.RESOLUTION_DIRECTIVE))
                    && !Boolean.parseBoolean(element.getAttribute("optional"))) { //$NON-NLS-1$
                    required.add(element.getValue());
                }
            }
        }

        ManifestElement[] host = ManifestElement.parseHeader(Constants.FRAGMENT_HOST, aBundle.getHeaders("").get(Constants.FRAGMENT_HOST)); //$NON-NLS-1$
        if (host != null && host.length > 0) {
            required.add(host[0].getValue());
        }

        return required;
    }

    /**
     * Returns the filter of the Java requirement of a bundle, that the system
     * bundle does not offer: Equinox turns Bundle-RequiredExecutionEnvironment
     * into such a requirement, too; several environments become alternatives.
     */
    private static String unmetJava(Bundle aBundle, List<BundleCapability> anExecutionEnvironments) {

        BundleRevision revision = aBundle.adapt(BundleRevision.class);
        if (revision == null) {
            return null;
        }
        for (BundleRequirement requirement : revision.getDeclaredRequirements(NAMESPACE_EXECUTION_ENVIRONMENT)) {
            String text = requirement.getDirectives().get(Constants.FILTER_DIRECTIVE);
            if (text != null && !isMet(text, anExecutionEnvironments)) {
                return text;
            }
        }
        return null;
    }

    private static boolean isMet(String aFilter, List<BundleCapability> anExecutionEnvironments) {
        try {
            Filter filter = FrameworkUtil.createFilter(aFilter);
            for (BundleCapability capability : anExecutionEnvironments) {
                if (filter.matches(capability.getAttributes())) {
                    return true;
                }
            }
            return false;
        } catch (InvalidSyntaxException e) {
            // Not a requirement of Java, that the report can name.
            return true;
        }
    }

    private static String state(Bundle aBundle) {
        switch (aBundle.getState()) {
        case Bundle.INSTALLED:
            return BundleStates.INSTALLED;
        case Bundle.RESOLVED:
            return "RESOLVED"; //$NON-NLS-1$
        case Bundle.STARTING:
            return "STARTING"; //$NON-NLS-1$
        case Bundle.ACTIVE:
            return "ACTIVE"; //$NON-NLS-1$
        case Bundle.STOPPING:
            return "STOPPING"; //$NON-NLS-1$
        default:
            return "UNINSTALLED"; //$NON-NLS-1$
        }
    }
}
