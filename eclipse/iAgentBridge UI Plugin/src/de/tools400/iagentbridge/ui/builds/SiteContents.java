/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.Manifest;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.osgi.framework.Version;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * The features of a site.xml and their plug-ins, with the open projects, that
 * they come from.
 * <p>
 * Build Site leaves out a feature, that has no project of the version of the
 * site.xml, and packs the installed plug-in of RDi instead of one, whose
 * project is closed - both without a message (executed in RDi 9.6, 9.8 and
 * 9.9). So everything of the site must have an open project here - and only
 * one: with a second project of the same plug-in, a build failed after a change
 * of its version, and with it every later one until the end of RDi (executed in
 * RDi 9.6).
 */
public final class SiteContents {

    private final Map<SiteUnit, String> features;
    private final Map<SiteUnit, String> plugins;

    private SiteContents() {
        features = new LinkedHashMap<>();
        plugins = new LinkedHashMap<>();
    }

    /**
     * Reads the contents of an update site from disk.
     *
     * @param aSiteFile - the site.xml
     * @param anOpenProjects - names and folders of the open projects of the
     *        workspace
     * @return the contents
     * @throws IllegalArgumentException if a file cannot be parsed, if the site
     *         has no features, or if something of it has no open project or
     *         several ones
     * @throws IOException if a file cannot be read
     */
    public static SiteContents read(File aSiteFile, Map<String, File> anOpenProjects) throws IOException {

        Workspace workspace = new Workspace(anOpenProjects);
        SiteContents contents = new SiteContents();
        List<String> missing = new ArrayList<>();

        contents.addFeatures(parse(aSiteFile), "feature", workspace, missing); //$NON-NLS-1$

        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Build Site takes the features and plug-ins of a site.xml from open projects of the workspace " //$NON-NLS-1$
                + "and says nothing about a missing one. There is no open project of: " + String.join(", ", missing) //$NON-NLS-1$ //$NON-NLS-2$
                + ". Open or import the projects, or correct the versions, e.g. with an Ant target of the project."); //$NON-NLS-1$
        }
        if (contents.features.isEmpty()) {
            throw new IllegalArgumentException(aSiteFile.getPath() + " has no features."); //$NON-NLS-1$
        }

        return contents;
    }

    /**
     * Returns the names of the projects of the features, in the order of the
     * site.xml.
     *
     * @return names
     */
    public List<String> getFeatureProjects() {
        return new ArrayList<>(features.values());
    }

    /**
     * Returns the names of the projects of the plug-ins.
     *
     * @return names
     */
    public List<String> getPluginProjects() {
        return new ArrayList<>(plugins.values());
    }

    /**
     * Returns all features and plug-ins.
     *
     * @return units
     */
    public List<SiteUnit> getUnits() {
        List<SiteUnit> units = new ArrayList<>(features.keySet());
        units.addAll(plugins.keySet());
        return units;
    }

    private void addFeatures(Element aParent, String aTag, Workspace aWorkspace, List<String> aMissing) throws IOException {

        for (Element reference : children(aParent, aTag)) {
            SiteUnit feature = aWorkspace.find(aWorkspace.features, reference, "feature", aMissing); //$NON-NLS-1$
            if (feature == null || features.containsKey(feature)) {
                continue;
            }
            String project = aWorkspace.features.get(feature);
            features.put(feature, project);

            Element root = parse(featureFile(aWorkspace.projects.get(project)));
            for (Element plugin : children(root, "plugin")) { //$NON-NLS-1$
                SiteUnit unit = aWorkspace.find(aWorkspace.plugins, plugin, "plug-in", aMissing); //$NON-NLS-1$
                if (unit != null) {
                    plugins.put(unit, aWorkspace.plugins.get(unit));
                }
            }
            addFeatures(root, "includes", aWorkspace, aMissing); //$NON-NLS-1$
        }
    }

    private static File featureFile(File aProject) {
        return new File(aProject, "feature.xml"); //$NON-NLS-1$
    }

    private static Element parse(File aFile) throws IOException {
        try {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(aFile).getDocumentElement();
        } catch (SAXException | ParserConfigurationException e) {
            throw new IllegalArgumentException(aFile.getPath() + " cannot be parsed: " + e.getMessage(), e); //$NON-NLS-1$
        }
    }

    private static List<Element> children(Element aParent, String aTag) {
        List<Element> elements = new ArrayList<>();
        NodeList nodes = aParent.getElementsByTagName(aTag);
        for (int i = 0; i < nodes.getLength(); i++) {
            elements.add((Element)nodes.item(i));
        }
        return elements;
    }

    private static Version version(String aVersion) {
        try {
            return Version.parseVersion(aVersion);
        } catch (IllegalArgumentException e) {
            return Version.emptyVersion;
        }
    }

    /**
     * The features and plug-ins of the open projects.
     */
    private static final class Workspace {

        private final Map<String, File> projects;
        private final Map<SiteUnit, String> features;
        private final Map<SiteUnit, String> plugins;

        Workspace(Map<String, File> anOpenProjects) throws IOException {
            projects = anOpenProjects;
            features = new LinkedHashMap<>();
            plugins = new LinkedHashMap<>();
            for (Map.Entry<String, File> project : anOpenProjects.entrySet()) {
                File feature = featureFile(project.getValue());
                if (feature.isFile()) {
                    Element root = parse(feature);
                    features.put(new SiteUnit(SiteUnit.FEATURES, root.getAttribute("id"), version(root.getAttribute("version"))), project.getKey()); //$NON-NLS-1$ //$NON-NLS-2$
                }
                File manifest = new File(project.getValue(), "META-INF/MANIFEST.MF"); //$NON-NLS-1$
                if (manifest.isFile()) {
                    addPlugin(manifest, project.getKey());
                }
            }
        }

        private void addPlugin(File aManifest, String aProject) {
            Attributes headers;
            try (InputStream in = Files.newInputStream(aManifest.toPath())) {
                headers = new Manifest(in).getMainAttributes();
            } catch (IOException e) {
                // The message of a broken manifest does not name the file.
                throw new IllegalArgumentException(aManifest.getPath() + " cannot be read: " + e.getMessage(), e); //$NON-NLS-1$
            }
            String name = headers.getValue("Bundle-SymbolicName"); //$NON-NLS-1$
            if (name != null) {
                String id = name.split(";", 2)[0].trim(); //$NON-NLS-1$
                plugins.put(new SiteUnit(SiteUnit.PLUGINS, id, version(headers.getValue("Bundle-Version"))), aProject); //$NON-NLS-1$
            }
        }

        /**
         * Returns the unit, that a reference means.
         *
         * @return unit, or <code>null</code>, if no open project has it; then
         *         it is added to the missing ones
         * @throws IllegalArgumentException if several open projects have it
         */
        private SiteUnit find(Map<SiteUnit, String> aUnits, Element aReference, String aKind, List<String> aMissing) {

            String id = aReference.getAttribute("id"); //$NON-NLS-1$
            Version version = version(aReference.getAttribute("version")); //$NON-NLS-1$

            SiteUnit found = null;
            List<String> matching = new ArrayList<>();
            List<String> others = new ArrayList<>();
            for (Map.Entry<SiteUnit, String> unit : aUnits.entrySet()) {
                if (unit.getKey().getId().equals(id)) {
                    boolean matches = unit.getKey().hasVersion(version);
                    if (matches) {
                        found = unit.getKey();
                    }
                    (matches ? matching : others).add("'" + unit.getValue() + "' has " + unit.getKey().getVersion()); //$NON-NLS-1$ //$NON-NLS-2$
                }
            }

            if (matching.size() > 1) {
                throw new IllegalArgumentException("Several open projects have the " + aKind + " " + id + ": " + String.join(", ", matching) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                    + ". Close all of them but one (close_projects)."); //$NON-NLS-1$
            }
            if (found != null) {
                return found;
            }

            aMissing.add(aKind + " " + id + (Version.emptyVersion.equals(version) ? "" : " " + version) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + (others.isEmpty() ? "" : " (project " + String.join(", ", others) + ")")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            return null;
        }
    }
}
