/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The bundles of a test instance, that did not resolve, and why, without
 * Eclipse types: after the start Equinox has resolved every bundle, that it
 * can; one, that stays INSTALLED, lacks a requirement, and its plug-in is
 * missing in the test instance. The causes come first: a required bundle, that
 * is not installed at all, a Java, that is too old, and other requirements,
 * e.g. Import-Package; the bundles, that only require a bundle, that did not
 * resolve, come last.
 */
public final class BundleStates {

    /** State of a bundle, that did not resolve */
    public static final String INSTALLED = "INSTALLED"; //$NON-NLS-1$

    /**
     * Report, if bundles did not resolve: a line with the number, 'bundle' or
     * 'bundles' and this, and the lines after it
     */
    private static final Pattern NOT_RESOLVED = Pattern.compile("(?ms)^\\d+ bundles? of the test instance did not resolve.*"); //$NON-NLS-1$

    /** Symbolic name, that every framework knows for its system bundle */
    private static final String SYSTEM_BUNDLE = "system.bundle"; //$NON-NLS-1$

    /** An execution environment of a filter of 'osgi.ee', e.g. JavaSE 11 */
    private static final Pattern EXECUTION_ENVIRONMENT = Pattern.compile("\\(osgi\\.ee=([^)]+)\\)(?:\\(version(?:>=|=)([^)]+)\\))?"); //$NON-NLS-1$

    private final List<Bundle> bundles;
    private final Map<String, List<Bundle>> byName;

    /**
     * Creates the states.
     *
     * @param aBundles - the bundles of the test instance, without those of
     *        another platform
     */
    public BundleStates(List<Bundle> aBundles) {

        bundles = new ArrayList<>(aBundles);
        byName = new HashMap<>();
        for (Bundle bundle : bundles) {
            byName.computeIfAbsent(bundle.getName(), aName -> new ArrayList<>()).add(bundle);
        }
    }

    /**
     * Returns the bundles, that did not resolve, with their reasons, causes
     * first.
     *
     * @return the bundles and reasons
     */
    public List<Unresolved> unresolved() {

        List<Unresolved> unresolved = new ArrayList<>();
        for (Bundle bundle : bundles) {
            if (!bundle.isResolved()) {
                unresolved.add(new Unresolved(bundle, reason(bundle)));
            }
        }

        Collections.sort(unresolved,
            Comparator.comparingInt((Unresolved aBundle) -> aBundle.getReason().ordinal()).thenComparing(aBundle -> aBundle.getBundle().getName()));
        return unresolved;
    }

    /**
     * Returns the report of the bundles, that did not resolve.
     *
     * @param aJavaVersion - the Java of the test instance, e.g. '1.8'
     * @return text; it begins with the number of bundles, that did not resolve,
     *         if there are any
     */
    public String report(String aJavaVersion) {

        List<Unresolved> unresolved = unresolved();
        if (unresolved.isEmpty()) {
            return "All " + bundles.size() + " bundles of the test instance are resolved."; //$NON-NLS-1$ //$NON-NLS-2$
        }

        StringBuilder text = new StringBuilder();
        text.append(unresolved.size() == 1 ? "1 bundle of the test instance did not resolve, so its plug-in is missing in it:\n" //$NON-NLS-1$
            : unresolved.size() + " bundles of the test instance did not resolve, so their plug-ins are missing in it:\n"); //$NON-NLS-1$
        for (Unresolved bundle : unresolved) {
            text.append("  ").append(bundle.describe(aJavaVersion)).append('\n'); //$NON-NLS-1$
        }
        return text.toString();
    }

    /**
     * Returns the states of the bundles, whose name matches a pattern.
     *
     * @param aPattern - a symbolic name, or its beginning followed by '*'
     * @param aJavaVersion - the Java of the test instance, e.g. '1.8'
     * @return text
     */
    public String states(String aPattern, String aJavaVersion) {

        boolean prefix = aPattern.endsWith("*"); //$NON-NLS-1$
        String start = prefix ? aPattern.substring(0, aPattern.length() - 1) : aPattern;
        List<Bundle> matching = new ArrayList<>();
        for (Bundle bundle : bundles) {
            if (prefix ? bundle.getName().startsWith(start) : bundle.getName().equals(start)) {
                matching.add(bundle);
            }
        }
        if (matching.isEmpty()) {
            return "No bundle of the test instance matches '" + aPattern + "': its launch configuration does not contain it."; //$NON-NLS-1$ //$NON-NLS-2$
        }

        Collections.sort(matching, Comparator.comparing(Bundle::getName));
        StringBuilder text = new StringBuilder();
        for (Bundle bundle : matching) {
            if (bundle.isResolved()) {
                text.append(bundle.getName()).append(' ').append(bundle.getVersion()).append(": ").append(bundle.getState()); //$NON-NLS-1$
            } else {
                text.append(new Unresolved(bundle, reason(bundle)).describe(aJavaVersion));
            }
            text.append('\n');
        }
        return text.toString();
    }

    private Reason reason(Bundle aBundle) {

        if (!missing(aBundle).isEmpty()) {
            return Reason.MISSING;
        }
        if (aBundle.getJavaRequirement() != null) {
            return Reason.JAVA;
        }
        if (!notResolved(aBundle).isEmpty()) {
            return Reason.REQUIRES_UNRESOLVED;
        }
        return Reason.OTHER;
    }

    /**
     * Returns the required bundles, that are not installed at all.
     */
    private List<String> missing(Bundle aBundle) {
        List<String> missing = new ArrayList<>();
        for (String name : aBundle.getRequired()) {
            if (!SYSTEM_BUNDLE.equals(name) && !byName.containsKey(name)) {
                missing.add(name);
            }
        }
        return missing;
    }

    /**
     * Returns the required bundles, that are installed, but of which no version
     * resolved.
     */
    private List<String> notResolved(Bundle aBundle) {
        List<String> notResolved = new ArrayList<>();
        for (String name : aBundle.getRequired()) {
            List<Bundle> named = byName.get(name);
            if (named != null && named.stream().noneMatch(Bundle::isResolved)) {
                notResolved.add(name);
            }
        }
        return notResolved;
    }

    /**
     * Returns the report of bundles, that did not resolve, of a text.
     *
     * @param aText - the text, e.g. the result of ui_bundles, that the
     *        forwarding returns after a line with the test instance
     * @return the report from its line with the number of bundles, that did not
     *         resolve, or <code>null</code>, if the text has none
     */
    public static String findNotResolvedReport(String aText) {
        Matcher report = NOT_RESOLVED.matcher(aText);
        return report.find() ? report.group() : null;
    }

    /**
     * Returns an execution environment of a filter of 'osgi.ee' as a name, e.g.
     * 'JavaSE-11'; alternatives are joined with 'or'.
     *
     * @param aFilter - the filter, e.g. '(&amp;(osgi.ee=JavaSE)(version=11))'
     * @return name, or the filter, if it names no execution environment
     */
    public static String describeJava(String aFilter) {

        List<String> names = new ArrayList<>();
        Matcher matcher = EXECUTION_ENVIRONMENT.matcher(aFilter.replace(" ", "")); //$NON-NLS-1$ //$NON-NLS-2$
        while (matcher.find()) {
            names.add(matcher.group(2) == null ? matcher.group(1) : matcher.group(1) + "-" + matcher.group(2)); //$NON-NLS-1$
        }
        return names.isEmpty() ? aFilter : String.join(" or ", names); //$NON-NLS-1$
    }

    /**
     * Why a bundle did not resolve, in the order of the report.
     */
    public enum Reason {
        /** A required bundle is not installed */
        MISSING,
        /** The Java of the test instance is too old */
        JAVA,
        /** Another requirement, e.g. Import-Package */
        OTHER,
        /** A required bundle did not resolve either */
        REQUIRES_UNRESOLVED
    }

    /**
     * A bundle, that did not resolve, and why.
     */
    public final class Unresolved {

        private final Bundle bundle;
        private final Reason reason;

        Unresolved(Bundle aBundle, Reason aReason) {
            bundle = aBundle;
            reason = aReason;
        }

        public Bundle getBundle() {
            return bundle;
        }

        public Reason getReason() {
            return reason;
        }

        /**
         * Describes the bundle and the reason in one line.
         *
         * @param aJavaVersion - the Java of the test instance, e.g. '1.8'
         * @return text
         */
        public String describe(String aJavaVersion) {

            String start = bundle.getName() + " " + bundle.getVersion() + ": "; //$NON-NLS-1$ //$NON-NLS-2$
            switch (reason) {
            case MISSING:
                return start + "requires " + String.join(", ", missing(bundle)) + ", which the launch configuration lacks"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            case JAVA:
                return start + "requires " + describeJava(bundle.getJavaRequirement()) + ", but the test instance runs with Java " + aJavaVersion; //$NON-NLS-1$ //$NON-NLS-2$
            case REQUIRES_UNRESOLVED:
                return start + "requires " + String.join(", ", notResolved(bundle)) + ", which did not resolve"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            default:
                return start + "another requirement is missing, e.g. Import-Package; ui_error_log shows the reason, if Equinox wrote one"; //$NON-NLS-1$
            }
        }
    }

    /**
     * A bundle of the test instance, as far as the report needs it.
     */
    public static final class Bundle {

        private final String name;
        private final String version;
        private final String state;
        private final List<String> required;
        private final String javaRequirement;

        /**
         * Creates a bundle.
         *
         * @param aName - symbolic name
         * @param aVersion - version
         * @param aState - state, e.g. ACTIVE or {@link BundleStates#INSTALLED}
         * @param aRequired - the bundles of Require-Bundle without
         *        'resolution:=optional' and the host of a fragment
         * @param aJavaRequirement - the filter of 'osgi.ee', that the test
         *        instance does not meet, or <code>null</code>
         */
        public Bundle(String aName, String aVersion, String aState, List<String> aRequired, String aJavaRequirement) {
            name = aName;
            version = aVersion;
            state = aState;
            required = new ArrayList<>(aRequired);
            javaRequirement = aJavaRequirement;
        }

        public String getName() {
            return name;
        }

        public String getVersion() {
            return version;
        }

        public String getState() {
            return state;
        }

        public List<String> getRequired() {
            return Collections.unmodifiableList(required);
        }

        public String getJavaRequirement() {
            return javaRequirement;
        }

        /**
         * Returns, whether the bundle resolved.
         *
         * @return <code>false</code> for a bundle, that stays INSTALLED
         */
        public boolean isResolved() {
            return !INSTALLED.equals(state);
        }
    }
}
