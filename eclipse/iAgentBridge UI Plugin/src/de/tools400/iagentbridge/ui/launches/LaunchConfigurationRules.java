/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.launches;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import de.tools400.iagentbridge.ui.forwarding.TestInstance;
import de.tools400.iagentbridge.ui.launches.CheckedLaunch.Selection;
import de.tools400.iagentbridge.ui.model.LaunchNames;

/**
 * The rules of check_launch, without Eclipse types: what a launch configuration
 * needs, so that its test instance starts with all its plug-ins and
 * start_launch and the UI tools can work with it. Only rules, that hold for
 * every user of iAgentBridge; conventions of a project, e.g. its ports, are not
 * checked.
 */
public final class LaunchConfigurationRules {

    /** Attribute of PDE with the plug-ins of the target platform, RDi 9.6 */
    public static final String TARGET_PLUGINS = "selected_target_plugins"; //$NON-NLS-1$
    /** Attribute of PDE with the plug-ins of the workspace, RDi 9.6 */
    public static final String WORKSPACE_PLUGINS = "selected_workspace_plugins"; //$NON-NLS-1$
    /** Attribute of PDE with the plug-ins of the target platform, RDi 9.8 */
    public static final String TARGET_BUNDLES = "selected_target_bundles"; //$NON-NLS-1$
    /** Attribute of PDE with the plug-ins of the workspace, RDi 9.8 */
    public static final String WORKSPACE_BUNDLES = "selected_workspace_bundles"; //$NON-NLS-1$

    /** Plug-ins, that the UI tools need in the test instance */
    private static final String[] UI_TOOLS_BUNDLES = { "de.tools400.iagentbridge.core.plugin", "de.tools400.iagentbridge.ui.plugin" }; //$NON-NLS-1$ //$NON-NLS-2$

    /** Symbolic name, that every framework knows for its system bundle */
    private static final String SYSTEM_BUNDLE = "system.bundle"; //$NON-NLS-1$

    private static final int MAX_NAMES = 10;

    /** Severity of a finding */
    public enum Severity {
        /** The test instance lacks plug-ins or the tools cannot work with it */
        ERROR,
        /** Probably wrong, or start_launch rejects it */
        WARNING,
        /** What check_launch could not check */
        NOTE
    }

    private LaunchConfigurationRules() {
    }

    /**
     * Checks a launch configuration.
     *
     * @param aLaunch - the configuration
     * @param anAll - the Eclipse Applications of the workspace with their
     *        selection of plug-ins ({@link LaunchFacts#read}), for the ports of
     *        the others. Those do not count, that are of the project of the
     *        configuration (for a local one the local ones), that share one of
     *        its plug-ins of the workspace apart from those of the UI tools, or
     *        whose plug-ins, or those of the configuration, are not known.
     * @param aPlacesByName - the places of all launch configurations of the
     *        workspace by name, of every type
     * @param aCatalog - the bundles of the workspace and the target platform
     * @return the findings, errors first
     */
    public static List<Finding> check(CheckedLaunch aLaunch, List<CheckedLaunch> anAll, Map<String, List<String>> aPlacesByName,
        BundleCatalog aCatalog) {

        List<Finding> findings = new ArrayList<>();
        LaunchInfo info = aLaunch.getInfo();
        TestInstance instance = info.getInstance();

        // L1
        List<String> places = aPlacesByName.get(info.getName());
        if (places != null && places.size() > 1) {
            findings.add(new Finding(Severity.ERROR, "L1", LaunchNames.severalConfigurations(info.getName(), places))); //$NON-NLS-1$
        }

        if (aLaunch.isEclipseApplication()) {
            checkPort(aLaunch, anAll, instance, aCatalog, findings);
        }

        // L6
        String prompt = StartChecks.checkPrompt(info.getName(),
            info.getVmArguments() + " " + info.getProgramArguments() + " " + Objects.toString(info.getLocation(), "")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        if (prompt != null) {
            findings.add(new Finding(Severity.WARNING, "L6", prompt)); //$NON-NLS-1$
        }
        if (aLaunch.isPde() && info.asksToClear()) {
            findings.add(new Finding(Severity.WARNING, "L6", //$NON-NLS-1$
                "It asks, whether its workspace shall be cleared, which start_launch rejects, because RDi would ask in a dialog. Turn off the " //$NON-NLS-1$
                    + "question on the tab Main.")); //$NON-NLS-1$
        }

        if (aLaunch.isPde()) {
            checkSelection(aLaunch, instance, aCatalog, findings);
        } else if (aLaunch.isJUnit()) {
            checkClasspathJava(aLaunch, findings);
        }

        Collections.sort(findings, (aFinding, anOther) -> aFinding.getSeverity().compareTo(anOther.getSeverity()));
        return findings;
    }

    /**
     * L2 to L5: the port and the arguments, that the UI tools need.
     */
    private static void checkPort(CheckedLaunch aLaunch, List<CheckedLaunch> anAll, TestInstance anInstance, BundleCatalog aCatalog,
        List<Finding> aFindings) {

        Integer port = anInstance.getPort();
        if (port != null && aLaunch.hasOwnPort()) {
            aFindings.add(new Finding(Severity.ERROR, "L2", "-Diagentbridge.port=" + port //$NON-NLS-1$ //$NON-NLS-2$
                + " is the port of the server of this RDi, so the test instance has no server of its own. Choose a free port.")); //$NON-NLS-1$
        }

        if (port != null) {
            Set<String> own = pluginsUnderTest(aLaunch, aCatalog);
            Set<String> others = new TreeSet<>();
            for (CheckedLaunch other : anAll) {
                // The configuration itself is of its own project.
                if (other.isEclipseApplication() && port.equals(other.getInfo().getInstance().getPort())
                    && !Objects.equals(aLaunch.getInfo().getProject(), other.getInfo().getProject())
                    && isOtherPlugIn(own, pluginsUnderTest(other, aCatalog))) {
                    others.add("\"" + other.getInfo().getName() + "\" (" + other.getPlace() + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                }
            }
            if (!others.isEmpty()) {
                boolean one = others.size() == 1;
                aFindings.add(new Finding(Severity.ERROR, "L3", //$NON-NLS-1$
                    "Port " + port + " is the port of " + names(new ArrayList<>(others)) //$NON-NLS-1$ //$NON-NLS-2$
                        + " too, which " + (one ? "selects" : "select") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                        + " none of the plug-ins of the workspace, that this configuration selects, apart from those of iAgentBridge and " //$NON-NLS-1$
                        + "iAgentBridge UI, so " + (one ? "it belongs" : "they belong") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                        + " to another plug-in and cannot run at the same time as this one. Give every plug-in a port of its own.")); //$NON-NLS-1$
            }
        }

        // A port from a variable is only known after the start.
        boolean portVariable = aLaunch.getInfo().hasPortVariable();
        if (anInstance.hasUiTools() && port == null && !portVariable) {
            aFindings.add(new Finding(Severity.ERROR, "L4", "-Diagentbridge.uiTools=true without a valid -Diagentbridge.port: the UI tools " //$NON-NLS-1$ //$NON-NLS-2$
                + "cannot reach the test instance. Add -Diagentbridge.port=<free port> to the VM arguments.")); //$NON-NLS-1$
        }

        if ((port != null || portVariable) && aLaunch.usesArgumentFile()) {
            aFindings.add(new Finding(Severity.ERROR, "L5", "'Use @argfile when launching' is on, so RDi 9.8 and 9.9 pass the VM arguments " //$NON-NLS-1$ //$NON-NLS-2$
                + "in a file, and this RDi does not find the port in the command line of the test instance. Turn it off on the tab Arguments.")); //$NON-NLS-1$
        }
    }

    /**
     * L4, L7 to L10 (a): the plug-ins of a configuration of PDE.
     */
    private static void checkSelection(CheckedLaunch aLaunch, TestInstance anInstance, BundleCatalog aCatalog, List<Finding> aFindings) {

        checkLists(aLaunch, TARGET_PLUGINS, TARGET_BUNDLES, aFindings);
        checkLists(aLaunch, WORKSPACE_PLUGINS, WORKSPACE_BUNDLES, aFindings);

        if (aLaunch.getSelection() != Selection.BUNDLES) {
            aFindings.add(new Finding(Severity.NOTE, "", (aLaunch.getSelection() == Selection.FEATURES ? "It selects features" //$NON-NLS-1$ //$NON-NLS-2$
                : "It selects all plug-ins") + ", so its plug-ins are not checked.")); //$NON-NLS-1$ //$NON-NLS-2$
            return;
        }

        Set<String> explicit = new LinkedHashSet<>();
        explicit.addAll(ids(effectiveList(aLaunch, TARGET_PLUGINS, TARGET_BUNDLES)));
        Set<String> selected = new LinkedHashSet<>(explicit);
        Set<String> workspace = workspacePlugins(aLaunch, aCatalog);
        if (workspace != null) {
            selected.addAll(workspace);
            if (!aLaunch.isAutomaticAdd()) {
                explicit.addAll(workspace);
            }
        }

        if (anInstance.hasUiTools()) {
            List<String> missing = new ArrayList<>();
            for (String bundle : UI_TOOLS_BUNDLES) {
                if (!selected.contains(bundle)) {
                    missing.add(bundle);
                }
            }
            if (!missing.isEmpty()) {
                aFindings.add(new Finding(Severity.ERROR, "L4", "-Diagentbridge.uiTools=true, but the UI tools lack " + names(missing) //$NON-NLS-1$ //$NON-NLS-2$
                    + ". Select the plug-ins of iAgentBridge and iAgentBridge UI on the tab Plug-ins.")); //$NON-NLS-1$
            }
        }

        if (!aCatalog.isAvailable()) {
            return;
        }

        // L8
        List<String> unknown = new ArrayList<>();
        for (String bundle : explicit) {
            if (!aCatalog.exists(bundle)) {
                unknown.add(bundle);
            }
        }
        if (!unknown.isEmpty()) {
            aFindings.add(new Finding(Severity.WARNING, "L8", "Bundles, that this RDi does not have, are selected, so PDE leaves them out: " //$NON-NLS-1$ //$NON-NLS-2$
                + names(unknown) + ". Remove them, or check, whether the configuration belongs to another version of RDi.")); //$NON-NLS-1$
        }

        // L9
        if (!aLaunch.includesRequirements()) {
            List<String> missing = new ArrayList<>();
            for (String bundle : selected) {
                for (String required : aCatalog.required(bundle)) {
                    if (!SYSTEM_BUNDLE.equals(required) && !selected.contains(required)) {
                        missing.add(bundle + " requires " + required); //$NON-NLS-1$
                    }
                }
            }
            if (!missing.isEmpty()) {
                aFindings.add(new Finding(aLaunch.isAutomaticAdd() ? Severity.WARNING : Severity.ERROR, "L9", //$NON-NLS-1$
                    "Required bundles are not selected, so these plug-ins do not resolve in the test instance: " + names(missing) //$NON-NLS-1$
                        + ". Add them on the tab Plug-ins. Import-Package is not checked; ui_bundles reports it after the start." //$NON-NLS-1$
                        + (aLaunch.isIncludeRequirementsIgnored()
                            ? " This RDi ignores 'automaticIncludeRequirements', which only PDE of RDi 9.9 knows." //$NON-NLS-1$
                            : ""))); //$NON-NLS-1$
            }
        }

        // L10 (a): PDE chooses a JRE after the plug-ins, if the configuration
        // names none.
        if (aLaunch.hasJreContainer() && aLaunch.getJava() > 0) {
            String highest = null;
            int highestJava = 0;
            for (String bundle : selected) {
                int java = aCatalog.requiredJava(bundle);
                if (java > highestJava) {
                    highest = bundle;
                    highestJava = java;
                }
            }
            if (highestJava > aLaunch.getJava()) {
                aFindings.add(new Finding(Severity.ERROR, "L10", //$NON-NLS-1$
                    "Its JRE is Java " + aLaunch.getJava() + ", but " + highest //$NON-NLS-1$ //$NON-NLS-2$
                        + " requires Java " + highestJava + ", so it and the plug-ins, that need it, do not resolve. Choose a JRE of Java " //$NON-NLS-1$ //$NON-NLS-2$
                        + highestJava + " or newer on the tab Main.")); //$NON-NLS-1$
            }
        }
    }

    /**
     * L7: RDi 9.6 reads only the attributes *_plugins; RDi 9.8 and 9.9 copy
     * them into *_bundles at the start. If both differ, an edit of only one is
     * lost in one of the versions.
     */
    private static void checkLists(CheckedLaunch aLaunch, String aPlugins, String aBundles, List<Finding> aFindings) {

        List<String> plugins = aLaunch.getList(aPlugins);
        List<String> bundles = aLaunch.getList(aBundles);
        if (plugins == null || bundles == null) {
            return;
        }

        Set<String> onlyPlugins = new TreeSet<>(plugins);
        onlyPlugins.removeAll(bundles);
        Set<String> onlyBundles = new TreeSet<>(bundles);
        onlyBundles.removeAll(plugins);
        if (onlyPlugins.isEmpty() && onlyBundles.isEmpty()) {
            return;
        }

        List<String> differences = new ArrayList<>();
        if (!onlyPlugins.isEmpty()) {
            differences.add("only in " + aPlugins + ": " + names(new ArrayList<>(onlyPlugins))); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (!onlyBundles.isEmpty()) {
            differences.add("only in " + aBundles + ": " + names(new ArrayList<>(onlyBundles))); //$NON-NLS-1$ //$NON-NLS-2$
        }
        aFindings.add(new Finding(Severity.ERROR, "L7", //$NON-NLS-1$
            aPlugins + " and " + aBundles + " differ: RDi 9.6, 9.8 and 9.9 start the plug-ins of " //$NON-NLS-1$ //$NON-NLS-2$
                + aPlugins + ", 9.8 and 9.9 copy them into " + aBundles + " at the start; " + String.join("; ", differences) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + ". Make both lists equal.")); //$NON-NLS-1$
    }

    /**
     * L10 (b): a JUnit configuration loads the classes of its class path; one
     * of a bundle, that requires a newer Java, ends the tests with an
     * UnsupportedClassVersionError.
     */
    private static void checkClasspathJava(CheckedLaunch aLaunch, List<Finding> aFindings) {
        if (aLaunch.getJava() > 0 && aLaunch.getClasspathJava() > aLaunch.getJava()) {
            aFindings.add(new Finding(Severity.ERROR, "L10", //$NON-NLS-1$
                "Its JRE is Java " + aLaunch.getJava() + ", but " + aLaunch.getClasspathBundle() //$NON-NLS-1$ //$NON-NLS-2$
                    + " on its class path requires Java " + aLaunch.getClasspathJava() //$NON-NLS-1$
                    + ", so the tests can end with an UnsupportedClassVersionError. Choose a JRE of Java " + aLaunch.getClasspathJava() //$NON-NLS-1$
                    + " or newer on the tab JRE.")); //$NON-NLS-1$
        }
    }

    /**
     * Returns the plug-ins of the workspace, that a configuration of PDE
     * starts.
     *
     * @param aLaunch - the configuration
     * @param aCatalog - the bundles of the workspace and the target platform
     * @return their symbolic names, or <code>null</code>, if they are not
     *         known: it selects features, or all plug-ins or with
     *         'automaticAdd' those of the workspace, and PDE is not installed
     */
    private static Set<String> workspacePlugins(CheckedLaunch aLaunch, BundleCatalog aCatalog) {

        if (aLaunch.getSelection() == Selection.FEATURES) {
            return null;
        }
        if (aLaunch.getSelection() == Selection.ALL || aLaunch.isAutomaticAdd()) {
            if (!aCatalog.isAvailable()) {
                return null;
            }
            Set<String> workspace = new LinkedHashSet<>(aCatalog.workspaceBundles());
            if (aLaunch.getSelection() == Selection.BUNDLES) {
                workspace.removeAll(ids(aLaunch.getDeselectedWorkspaceBundles()));
            }
            return workspace;
        }
        return new LinkedHashSet<>(ids(effectiveList(aLaunch, WORKSPACE_PLUGINS, WORKSPACE_BUNDLES)));
    }

    /**
     * Returns the plug-ins of the workspace, that a configuration tests: those,
     * that it starts, without the plug-ins of the UI tools, which every test
     * instance with the UI tools has.
     *
     * @return their symbolic names, or <code>null</code>, if they are not known
     */
    private static Set<String> pluginsUnderTest(CheckedLaunch aLaunch, BundleCatalog aCatalog) {
        Set<String> plugins = workspacePlugins(aLaunch, aCatalog);
        if (plugins != null) {
            plugins.removeAll(Arrays.asList(UI_TOOLS_BUNDLES));
        }
        return plugins;
    }

    /**
     * Returns, whether two configurations with the same port test different
     * plug-ins: they share no plug-in of the workspace, e.g. a copy of the
     * configuration of another plug-in, whose port was not changed. A
     * configuration of the same plug-in in another project, e.g. for videos,
     * shares its plug-ins. If the plug-ins of one are not known, it is not an
     * error.
     */
    private static boolean isOtherPlugIn(Set<String> aPlugins, Set<String> anOtherPlugins) {
        return aPlugins != null && anOtherPlugins != null && Collections.disjoint(aPlugins, anOtherPlugins);
    }

    /**
     * Returns the list of a selection, that PDE starts: *_plugins, if the
     * configuration has it, else *_bundles.
     */
    private static List<String> effectiveList(CheckedLaunch aLaunch, String aPlugins, String aBundles) {
        List<String> plugins = aLaunch.getList(aPlugins);
        if (plugins != null) {
            return plugins;
        }
        List<String> bundles = aLaunch.getList(aBundles);
        return bundles == null ? Collections.<String> emptyList() : bundles;
    }

    /**
     * Returns the symbolic names of entries like 'id*1.0.0@default:default'.
     *
     * @param anEntries - the entries
     * @return the names
     */
    public static List<String> ids(List<String> anEntries) {
        List<String> ids = new ArrayList<>();
        for (String entry : anEntries) {
            String id = entry.trim();
            int end = id.indexOf('@');
            id = end < 0 ? id : id.substring(0, end);
            end = id.indexOf('*');
            id = end < 0 ? id : id.substring(0, end);
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static String names(List<String> aNames) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(MAX_NAMES, aNames.size()); i++) {
            text.append(i == 0 ? "" : ", ").append(aNames.get(i)); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (aNames.size() > MAX_NAMES) {
            text.append(" and ").append(aNames.size() - MAX_NAMES).append(" more"); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return text.toString();
    }

    /**
     * A finding of a rule.
     */
    public static final class Finding {

        private final Severity severity;
        private final String rule;
        private final String text;

        /**
         * Creates a finding.
         *
         * @param aSeverity - its severity
         * @param aRule - the rule, e.g. 'L9', or an empty string for a note
         * @param aText - what is wrong and what to do
         */
        public Finding(Severity aSeverity, String aRule, String aText) {
            severity = aSeverity;
            rule = aRule;
            text = aText;
        }

        public Severity getSeverity() {
            return severity;
        }

        public String getRule() {
            return rule;
        }

        public String getText() {
            return text;
        }

        /**
         * Describes the finding in one line.
         *
         * @return e.g. 'error L9: ...'
         */
        public String describe() {
            String kind = severity.name().toLowerCase(Locale.ENGLISH);
            return (rule.isEmpty() ? kind : kind + " " + rule) + ": " + text; //$NON-NLS-1$ //$NON-NLS-2$
        }
    }
}
