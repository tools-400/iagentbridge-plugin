/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.launches;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What check_launch knows of a launch configuration, without Eclipse types: the
 * attributes, that its rules read, and the facts, that need Eclipse, e.g. the
 * Java of the configuration.
 */
public final class CheckedLaunch {

    /** Type of a JUnit launch configuration of JDT */
    public static final String TYPE_JUNIT = "org.eclipse.jdt.junit.launchconfig"; //$NON-NLS-1$

    /** The selection of the plug-ins of a configuration of PDE */
    public enum Selection {
        /** Single plug-ins, listed in the attributes of the selection */
        BUNDLES,
        /** Features */
        FEATURES,
        /** All plug-ins of the workspace and of the target platform */
        ALL
    }

    private final LaunchInfo info;
    private final String place;
    private boolean argumentFile;
    private Selection selection = Selection.BUNDLES;
    private final Map<String, List<String>> lists = new LinkedHashMap<>();
    private final List<String> deselectedWorkspaceBundles = new ArrayList<>();
    private boolean automaticAdd;
    private boolean includeRequirements;
    private boolean includeRequirementsIgnored;
    private boolean ownPort;
    private boolean jreContainer;
    private int java;
    private int classpathJava;
    private String classpathBundle;

    /**
     * Creates the facts of a configuration.
     *
     * @param anInfo - its attributes, that start_launch checks, too
     * @param aPlace - the path of its .launch file in the workspace, or 'local'
     */
    public CheckedLaunch(LaunchInfo anInfo, String aPlace) {
        info = anInfo;
        place = aPlace;
    }

    public LaunchInfo getInfo() {
        return info;
    }

    public String getPlace() {
        return place;
    }

    /**
     * Returns, whether the configuration is of PDE: an Eclipse Application or a
     * JUnit Plug-in Test.
     *
     * @return <code>true</code> for a type of PDE
     */
    public boolean isPde() {
        return info.isAllowedType();
    }

    public boolean isEclipseApplication() {
        return LaunchInfo.TYPE_ECLIPSE_APPLICATION.equals(info.getType());
    }

    public boolean isJUnit() {
        return TYPE_JUNIT.equals(info.getType());
    }

    public boolean usesArgumentFile() {
        return argumentFile;
    }

    public CheckedLaunch withArgumentFile(boolean anArgumentFile) {
        argumentFile = anArgumentFile;
        return this;
    }

    public Selection getSelection() {
        return selection;
    }

    public CheckedLaunch withSelection(Selection aSelection) {
        selection = aSelection;
        return this;
    }

    /**
     * Returns the entries of an attribute of the selection.
     *
     * @param anAttribute - e.g. 'selected_target_plugins'
     * @return the entries, e.g. 'org.eclipse.ui@default:default', or
     *         <code>null</code>, if the configuration has no such attribute
     */
    public List<String> getList(String anAttribute) {
        List<String> list = lists.get(anAttribute);
        return list == null ? null : Collections.unmodifiableList(list);
    }

    /**
     * Sets the entries of an attribute of the selection, that the configuration
     * has.
     *
     * @param anAttribute - e.g. 'selected_target_plugins'
     * @param anEntries - the entries
     * @return this
     */
    public CheckedLaunch withList(String anAttribute, List<String> anEntries) {
        lists.put(anAttribute, new ArrayList<>(anEntries));
        return this;
    }

    public List<String> getDeselectedWorkspaceBundles() {
        return Collections.unmodifiableList(deselectedWorkspaceBundles);
    }

    public CheckedLaunch withDeselectedWorkspaceBundles(List<String> aBundles) {
        deselectedWorkspaceBundles.clear();
        deselectedWorkspaceBundles.addAll(aBundles);
        return this;
    }

    /**
     * Returns, whether PDE adds the new plug-ins of the workspace (attribute
     * 'automaticAdd').
     *
     * @return <code>true</code>, if it does
     */
    public boolean isAutomaticAdd() {
        return automaticAdd;
    }

    public CheckedLaunch withAutomaticAdd(boolean anAutomaticAdd) {
        automaticAdd = anAutomaticAdd;
        return this;
    }

    /**
     * Returns, whether PDE of this RDi adds the required plug-ins at the start
     * itself: the attribute 'automaticIncludeRequirements', that only RDi 9.9
     * knows.
     *
     * @return <code>true</code>, if it does
     */
    public boolean includesRequirements() {
        return includeRequirements;
    }

    public CheckedLaunch withIncludeRequirements(boolean anIncludeRequirements) {
        includeRequirements = anIncludeRequirements;
        return this;
    }

    /**
     * Returns, whether the configuration sets 'automaticIncludeRequirements',
     * but PDE of this RDi does not know it.
     *
     * @return <code>true</code>, if this RDi ignores it
     */
    public boolean isIncludeRequirementsIgnored() {
        return includeRequirementsIgnored;
    }

    public CheckedLaunch withIncludeRequirementsIgnored(boolean anIgnored) {
        includeRequirementsIgnored = anIgnored;
        return this;
    }

    /**
     * Returns, whether the port of iAgentBridge of the configuration is the one
     * of the server of this RDi.
     *
     * @return <code>true</code>, if it is
     */
    public boolean hasOwnPort() {
        return ownPort;
    }

    public CheckedLaunch withOwnPort(boolean anOwnPort) {
        ownPort = anOwnPort;
        return this;
    }

    /**
     * Returns, whether the configuration names its JRE (attribute JRE_CONTAINER
     * of JDT); otherwise PDE may choose one after the requirements of the
     * plug-ins.
     *
     * @return <code>true</code>, if it names one
     */
    public boolean hasJreContainer() {
        return jreContainer;
    }

    public CheckedLaunch withJreContainer(boolean aJreContainer) {
        jreContainer = aJreContainer;
        return this;
    }

    /**
     * Returns the Java of the configuration.
     *
     * @return the major version, e.g. 8, or 0, if it is not known
     */
    public int getJava() {
        return java;
    }

    public CheckedLaunch withJava(int aJava) {
        java = aJava;
        return this;
    }

    /**
     * Returns the highest Java, that a bundle on the class path of a JUnit
     * configuration requires.
     *
     * @return the major version, or 0
     */
    public int getClasspathJava() {
        return classpathJava;
    }

    /**
     * Returns the bundle on the class path, that requires
     * {@link #getClasspathJava()}.
     *
     * @return its symbolic name or file, or <code>null</code>
     */
    public String getClasspathBundle() {
        return classpathBundle;
    }

    public CheckedLaunch withClasspathJava(int aJava, String aBundle) {
        classpathJava = aJava;
        classpathBundle = aBundle;
        return this;
    }
}
