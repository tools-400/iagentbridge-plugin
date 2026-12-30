/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.launches;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The versions of Java of execution environments, of filters of 'osgi.ee' and
 * of JVMs, as the major version, e.g. 8 for Java 1.8 and 11 for Java 11,
 * without Eclipse types. 0 means: no version of Java, e.g.
 * CDC-1.0/Foundation-1.0 or OSGi/Minimum-1.2, which every JVM meets.
 */
public final class JavaVersions {

    /** Execution environments of Java SE: JavaSE-11, J2SE-1.5, JRE-1.1 */
    private static final Pattern EXECUTION_ENVIRONMENT = Pattern.compile("(?:JavaSE|J2SE|JRE)-([0-9.]+)"); //$NON-NLS-1$

    /**
     * An environment of a filter of 'osgi.ee', e.g.
     * (osgi.ee=JavaSE)(version=11)
     */
    private static final Pattern FILTER_ENVIRONMENT = Pattern.compile("\\(osgi\\.ee=([^)]+)\\)\\(version(?:>=|=)([0-9.]+)\\)"); //$NON-NLS-1$

    private JavaVersions() {
    }

    /**
     * Returns the major version of a version of Java.
     *
     * @param aVersion - e.g. '1.8', '1.8.0_351', '11', '17.0.2'
     * @return e.g. 8, 11 or 17; 0, if the text is no version
     */
    public static int major(String aVersion) {

        if (aVersion == null) {
            return 0;
        }
        String[] parts = aVersion.trim().split("[._-]"); //$NON-NLS-1$
        try {
            int first = Integer.parseInt(parts[0]);
            if (first == 1 && parts.length > 1) {
                return Integer.parseInt(parts[1]);
            }
            return first;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Returns the Java, that a list of execution environments of
     * Bundle-RequiredExecutionEnvironment requires: they are alternatives, so
     * the lowest counts; one without a version of Java needs none.
     *
     * @param aNames - the names, e.g. 'JavaSE-11,JavaSE-1.8'
     * @return the major version, or 0
     */
    public static int ofExecutionEnvironments(String aNames) {

        if (aNames == null || aNames.trim().isEmpty()) {
            return 0;
        }
        int lowest = Integer.MAX_VALUE;
        for (String name : aNames.split(",")) { //$NON-NLS-1$
            Matcher matcher = EXECUTION_ENVIRONMENT.matcher(name.trim());
            lowest = Math.min(lowest, matcher.matches() ? major(matcher.group(1)) : 0);
        }
        return lowest;
    }

    /**
     * Returns the Java, that a filter of 'osgi.ee' requires: of alternatives
     * the lowest counts; an environment without a version of Java needs none.
     *
     * @param aFilter - e.g. '(&amp;(osgi.ee=JavaSE)(version=11))'
     * @return the major version, or 0
     */
    public static int ofFilter(String aFilter) {

        if (aFilter == null) {
            return 0;
        }
        int lowest = Integer.MAX_VALUE;
        Matcher matcher = FILTER_ENVIRONMENT.matcher(aFilter.replace(" ", "")); //$NON-NLS-1$ //$NON-NLS-2$
        while (matcher.find()) {
            String environment = matcher.group(1);
            boolean java = "JavaSE".equals(environment) || "J2SE".equals(environment) || "JRE".equals(environment); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            lowest = Math.min(lowest, java ? major(matcher.group(2)) : 0);
        }
        return lowest == Integer.MAX_VALUE ? 0 : lowest;
    }
}
