/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.osgi.framework.Version;

/**
 * Checks, which features and plug-ins an update site needs and whether a build
 * wrote them, with files on disk and without RDi.
 */
public class UpdateSiteTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private Map<String, File> projects;
    private File site;

    @Before
    public void createProjects() throws IOException {
        projects = new LinkedHashMap<>();
        feature("Core Feature", "core.feature", "1.1.0.r", "<plugin id=\"core\" version=\"0.0.0\"/>"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        plugin("Core Plugin", "core;singleton:=true", "1.1.0.r"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        plugin("Other Plugin", "other", "1.0.0"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        site = folder.newFolder("site"); //$NON-NLS-1$
    }

    @Test
    public void testContents() throws IOException {

        SiteContents contents = read("<feature id=\"core.feature\" version=\"1.1.0.r\"/>"); //$NON-NLS-1$

        assertEquals(Collections.singletonList("Core Feature"), contents.getFeatureProjects()); //$NON-NLS-1$
        assertEquals(Collections.singletonList("Core Plugin"), contents.getPluginProjects()); //$NON-NLS-1$
        assertEquals("[features/core.feature_1.1.0.r, plugins/core_1.1.0.r]", contents.getUnits().toString()); //$NON-NLS-1$
    }

    @Test
    public void testIncludedFeature() throws IOException {

        feature("All Feature", "all", "2.0.0", "<includes id=\"core.feature\" version=\"0.0.0\"/><plugin id=\"other\" version=\"1.0.0\"/>"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        SiteContents contents = read("<feature id=\"all\" version=\"2.0.0\"/><feature id=\"core.feature\" version=\"1.1.0.r\"/>"); //$NON-NLS-1$

        assertEquals(Arrays.asList("All Feature", "Core Feature"), contents.getFeatureProjects()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Arrays.asList("Other Plugin", "Core Plugin"), contents.getPluginProjects()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testFeatureOfAnotherVersion() throws IOException {
        assertRejected("<feature id=\"core.feature\" version=\"1.0.0.r\"/>", //$NON-NLS-1$
            "There is no open project of: feature core.feature 1.0.0.r (project 'Core Feature' has 1.1.0.r)."); //$NON-NLS-1$
    }

    @Test
    public void testMissingPlugins() throws IOException {

        feature("Bad Feature", "bad", "1.0.0", "<plugin id=\"closed\" version=\"0.0.0\"/><plugin id=\"other\" version=\"2.0.0\"/>"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        assertRejected("<feature id=\"bad\" version=\"1.0.0\"/>", //$NON-NLS-1$
            "There is no open project of: plug-in closed, plug-in other 2.0.0 (project 'Other Plugin' has 1.0.0)."); //$NON-NLS-1$
    }

    @Test
    public void testSeveralProjectsOfAPlugin() throws IOException {

        // The feature takes any version: Build Site packs the highest one.
        plugin("Core Copy", "core", "1.2.0"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        assertRejected("<feature id=\"core.feature\" version=\"1.1.0.r\"/>", //$NON-NLS-1$
            "Several open projects have the plug-in core: 'Core Plugin' has 1.1.0.r, 'Core Copy' has 1.2.0."); //$NON-NLS-1$
    }

    @Test
    public void testSeveralProjectsOfAVersion() throws IOException {

        feature("Bad Feature", "bad", "1.0.0", "<plugin id=\"other\" version=\"1.0.0\"/>"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        plugin("Newer Plugin", "other", "2.0.0"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals(Collections.singletonList("Other Plugin"), read("<feature id=\"bad\" version=\"1.0.0\"/>").getPluginProjects()); //$NON-NLS-1$ //$NON-NLS-2$

        plugin("Same Plugin", "other", "1.0.0"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertRejected("<feature id=\"bad\" version=\"1.0.0\"/>", //$NON-NLS-1$
            "Several open projects have the plug-in other: 'Other Plugin' has 1.0.0, 'Same Plugin' has 1.0.0."); //$NON-NLS-1$
    }

    @Test
    public void testBrokenManifestOfAnotherProject() throws IOException {

        File manifest = new File(project("Broken Plugin"), "META-INF/MANIFEST.MF"); //$NON-NLS-1$ //$NON-NLS-2$
        write(manifest, "Manifest-Version: 1.0\nno header\n"); //$NON-NLS-1$

        assertRejected("<feature id=\"core.feature\" version=\"1.1.0.r\"/>", manifest.getPath() + " cannot be read: "); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testSiteWithoutFeatures() throws IOException {
        assertRejected("", "site.xml has no features."); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testBrokenFile() throws IOException {
        assertRejected("<feature>", "site.xml cannot be parsed: "); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testJarName() {

        SiteUnit release = new SiteUnit(SiteUnit.PLUGINS, "a", new Version("1.2.0.r")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(release.isJar("a_1.2.0.r.jar")); //$NON-NLS-1$
        assertTrue(!release.isJar("a_1.2.0.r2.jar") && !release.isJar("a.b_1.2.0.r.jar")); //$NON-NLS-1$ //$NON-NLS-2$

        SiteUnit qualified = new SiteUnit(SiteUnit.PLUGINS, "a", new Version("1.2.0.qualifier")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(qualified.isJar("a_1.2.0.202612221500.jar")); //$NON-NLS-1$
        assertTrue(!qualified.isJar("a_1.2.1.202612221500.jar")); //$NON-NLS-1$
    }

    @Test
    public void testBuiltFiles() throws IOException {

        SiteFolder siteFolder = new SiteFolder(site);
        assertTrue(siteFolder.getBuiltFiles().isEmpty());

        // The index alone also stops Build Site from writing jars.
        write(new File(site, "artifacts.jar"), ""); //$NON-NLS-1$ //$NON-NLS-2$
        jar("plugins/core_1.1.0.r.jar", "core/A.class", ""); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        write(new File(site, "plugins/readme.txt"), ""); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals(Arrays.asList("plugins/core_1.1.0.r.jar", "artifacts.jar"), siteFolder.getBuiltFiles()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testMissingJars() throws IOException {

        List<SiteUnit> units = read("<feature id=\"core.feature\" version=\"1.1.0.r\"/>").getUnits(); //$NON-NLS-1$
        SiteFolder siteFolder = new SiteFolder(site);
        long start = 1_000_000_500_500L;
        assertEquals("[features/core.feature_1.1.0.r, plugins/core_1.1.0.r]", siteFolder.getMissing(units, start).toString()); //$NON-NLS-1$

        File feature = jar("features/core.feature_1.1.0.r.jar", "feature.xml", ""); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        File plugin = jar("plugins/core_1.1.0.r.jar", "core/A.class", ""); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        // Same second as the start, and the one before.
        assertTrue(feature.setLastModified(1_000_000_500_000L) && plugin.setLastModified(1_000_000_499_000L));

        assertEquals("[plugins/core_1.1.0.r]", siteFolder.getMissing(units, start).toString()); //$NON-NLS-1$
    }

    @Test
    public void testClassesWithErrors() throws IOException {

        // The compiler translates the text; a class file has it in UTF-8.
        jar("plugins/core_1.1.0.r.jar", "core/A.class", "\u00ca\u00fe Unresolved compilation problem: \n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        jar("plugins/other_1.0.0.jar", "other/B.class", "\u00ca\u00fe"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        jar("plugins/third_1.0.0.jar", "third/C.class", "\u00ca\u00fe Unaufgel\u00c3\u00b6stes Kompilierungsproblem: \n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        List<String> texts = Arrays.asList("Unresolved compilation problem", "Unaufgel\u00f6stes Kompilierungsproblem:"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(Arrays.asList("plugins/core_1.1.0.r.jar: core/A.class", "plugins/third_1.0.0.jar: third/C.class"), //$NON-NLS-1$ //$NON-NLS-2$
            new SiteFolder(site).getClassesWithErrors(texts));
    }

    @Test
    public void testClassOfTheTextsHasNoErrors() throws IOException, URISyntaxException {

        // A build of iAgentBridge packs this class, which knows the text.
        Path compiled = Paths.get(CompileErrorTexts.class.getResource("CompileErrorTexts.class").toURI()); //$NON-NLS-1$
        jar("plugins/ui_1.0.0.jar", "ui/CompileErrorTexts.class", new String(Files.readAllBytes(compiled), StandardCharsets.ISO_8859_1)); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("Unresolved compilation problem", CompileErrorTexts.ENGLISH); //$NON-NLS-1$
        assertEquals(Collections.emptyList(), new SiteFolder(site).getClassesWithErrors(Collections.singletonList(CompileErrorTexts.ENGLISH)));
    }

    @Test
    public void testLogsOfAnEarlierBuild() throws IOException {

        SiteFolder siteFolder = new SiteFolder(site);
        assertNull(siteFolder.getLogs(0));

        File logs = new File(site, "logs.zip"); //$NON-NLS-1$
        write(logs, ""); //$NON-NLS-1$
        assertNotNull(siteFolder.getLogs(logs.lastModified()));
        assertNull(siteFolder.getLogs(logs.lastModified() + 5000));
    }

    private void assertRejected(String aFeatures, String aMessage) throws IOException {
        try {
            read(aFeatures);
            fail("IllegalArgumentException expected"); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(aMessage));
        }
    }

    private SiteContents read(String aFeatures) throws IOException {
        File file = new File(site, "site.xml"); //$NON-NLS-1$
        write(file, "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<site>" + aFeatures + "</site>"); //$NON-NLS-1$ //$NON-NLS-2$
        return SiteContents.read(file, projects);
    }

    private void feature(String aProject, String anId, String aVersion, String aContents) throws IOException {
        write(new File(project(aProject), "feature.xml"), //$NON-NLS-1$
            "<feature id=\"" + anId + "\" version=\"" + aVersion + "\">" + aContents + "</feature>"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    private void plugin(String aProject, String aName, String aVersion) throws IOException {
        write(new File(project(aProject), "META-INF/MANIFEST.MF"), //$NON-NLS-1$
            "Manifest-Version: 1.0\nBundle-SymbolicName: " + aName + "\nBundle-Version: " + aVersion + "\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private File project(String aName) throws IOException {
        File project = folder.newFolder(aName);
        projects.put(aName, project);
        return project;
    }

    private File jar(String aPath, String anEntry, String aContents) throws IOException {
        File file = new File(site, aPath);
        Files.createDirectories(file.getParentFile().toPath());
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file.toPath()))) {
            zip.putNextEntry(new ZipEntry(anEntry));
            zip.write(aContents.getBytes(StandardCharsets.ISO_8859_1));
        }
        return file;
    }

    private static void write(File aFile, String aText) throws IOException {
        Files.createDirectories(aFile.getParentFile().toPath());
        Files.write(aFile.toPath(), aText.getBytes(StandardCharsets.UTF_8));
    }
}
