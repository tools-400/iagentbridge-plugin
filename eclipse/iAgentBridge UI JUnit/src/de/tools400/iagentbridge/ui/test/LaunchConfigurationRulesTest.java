/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import de.tools400.iagentbridge.ui.launches.BundleCatalog;
import de.tools400.iagentbridge.ui.launches.CheckedLaunch;
import de.tools400.iagentbridge.ui.launches.CheckedLaunch.Selection;
import de.tools400.iagentbridge.ui.launches.LaunchConfigurationRules;
import de.tools400.iagentbridge.ui.launches.LaunchConfigurationRules.Finding;
import de.tools400.iagentbridge.ui.launches.LaunchConfigurationRules.Severity;
import de.tools400.iagentbridge.ui.launches.LaunchInfo;

/**
 * The rules L1 to L10 of check_launch, without Eclipse.
 */
public class LaunchConfigurationRulesTest {

    private static final String PROJECT = "iAgentBridge Launches (RDi 9.6)"; //$NON-NLS-1$
    private static final String UI_TOOLS = "-Diagentbridge.port=39196 -Diagentbridge.uiTools=true"; //$NON-NLS-1$
    private static final List<String> BASE = Arrays.asList("org.eclipse.ui@default:default", //$NON-NLS-1$
        "de.tools400.iagentbridge.core.plugin@default:default", "de.tools400.iagentbridge.ui.plugin@default:default"); //$NON-NLS-1$ //$NON-NLS-2$

    @Test
    public void testNoFindings() {
        assertEquals("[]", rules(app("a", UI_TOOLS, PROJECT)).toString()); //$NON-NLS-1$
    }

    @Test
    public void testL1_severalNames() {
        CheckedLaunch launch = app("a", UI_TOOLS, PROJECT); //$NON-NLS-1$
        Map<String, List<String>> places = new HashMap<>();
        places.put("a", Arrays.asList("/p/a.launch", "local")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        List<Finding> findings = LaunchConfigurationRules.check(launch, Arrays.asList(launch), places, catalog());
        assertEquals("[L1]", rules(findings).toString()); //$NON-NLS-1$
        assertTrue(findings.get(0).getText(), findings.get(0).getText().startsWith("2 launch configurations are named \"a\": /p/a.launch, local.")); //$NON-NLS-1$
    }

    @Test
    public void testL2_ownPort() {
        assertEquals("[L2]", rules(app("a", UI_TOOLS, PROJECT).withOwnPort(true)).toString()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Configurations of one project (de and en) may share a port, local ones
     * count as one project; those of different projects without a common
     * plug-in of the workspace may not.
     */
    @Test
    public void testL3_samePort() {
        CheckedLaunch de = app("a (de)", UI_TOOLS, PROJECT); //$NON-NLS-1$
        CheckedLaunch en = app("a (en)", UI_TOOLS, PROJECT); //$NON-NLS-1$
        CheckedLaunch other = app("b (de)", UI_TOOLS, "b Launches"); //$NON-NLS-1$ //$NON-NLS-2$
        CheckedLaunch local1 = app("c", UI_TOOLS, null); //$NON-NLS-1$
        CheckedLaunch local2 = app("d", UI_TOOLS, null); //$NON-NLS-1$

        assertEquals("[]", rules(check(de, Arrays.asList(de, en))).toString()); //$NON-NLS-1$
        assertEquals("[]", rules(check(local1, Arrays.asList(local1, local2))).toString()); //$NON-NLS-1$
        List<Finding> findings = check(de, Arrays.asList(de, en, other));
        assertEquals("[L3]", rules(findings).toString()); //$NON-NLS-1$
        assertTrue(findings.get(0).getText(),
            findings.get(0).getText().startsWith("Port 39196 is the port of \"b (de)\" (/b Launches/b (de).launch) too, which selects none")); //$NON-NLS-1$
    }

    /**
     * A configuration of the same plug-in in another project, e.g. for videos,
     * shares a plug-in of the workspace with it and may have its port; the
     * plug-ins of the UI tools do not count.
     */
    @Test
    public void testL3_samePlugInInOtherProject() {
        CheckedLaunch de = withWorkspace(app("a (de)", UI_TOOLS, PROJECT), LaunchConfigurationRules.WORKSPACE_PLUGINS, //$NON-NLS-1$
            "biz.isphere.base", "de.tools400.iagentbridge.core.plugin"); //$NON-NLS-1$ //$NON-NLS-2$
        CheckedLaunch video = withWorkspace(app("a Video (de)", UI_TOOLS, "a Video"), LaunchConfigurationRules.WORKSPACE_BUNDLES, //$NON-NLS-1$ //$NON-NLS-2$
            "biz.isphere.base", "fragment"); //$NON-NLS-1$ //$NON-NLS-2$
        CheckedLaunch other = withWorkspace(app("b (de)", UI_TOOLS, "b Launches"), LaunchConfigurationRules.WORKSPACE_PLUGINS, //$NON-NLS-1$ //$NON-NLS-2$
            "fragment", "de.tools400.iagentbridge.core.plugin"); //$NON-NLS-1$ //$NON-NLS-2$

        assertEquals("[]", rules(check(de, Arrays.asList(de, video))).toString()); //$NON-NLS-1$
        assertEquals("[]", rules(check(video, Arrays.asList(de, video))).toString()); //$NON-NLS-1$
        assertEquals("[L3]", rules(check(de, Arrays.asList(de, other))).toString()); //$NON-NLS-1$

        // Features: its plug-ins are not known.
        CheckedLaunch features = app("c (de)", UI_TOOLS, "c Launches").withSelection(Selection.FEATURES); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("[]", rules(check(de, Arrays.asList(de, features))).toString()); //$NON-NLS-1$

        CheckedLaunch empty = app("d (de)", UI_TOOLS, "d Launches"); //$NON-NLS-1$ //$NON-NLS-2$
        List<Finding> findings = check(de, Arrays.asList(de, other, empty));
        assertEquals("[L3]", rules(findings).toString()); //$NON-NLS-1$
        assertTrue(findings.get(0).getText(), findings.get(0).getText().startsWith(
            "Port 39196 is the port of \"b (de)\" (/b Launches/b (de).launch), \"d (de)\" (/d Launches/d (de).launch) too, which select none")); //$NON-NLS-1$
        // Both select de.tools400.iagentbridge.core.plugin, so the text names
        // the exception.
        assertTrue(findings.get(0).getText(),
            findings.get(0).getText().contains(
                "none of the plug-ins of the workspace, that this configuration selects, apart from those of iAgentBridge and iAgentBridge UI, " //$NON-NLS-1$
                    + "so they belong to another plug-in")); //$NON-NLS-1$

        // All plug-ins: it shares those of the workspace with every other one.
        CheckedLaunch all = app("e (de)", UI_TOOLS, "e Launches").withSelection(Selection.ALL); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("[]", rules(check(de, Arrays.asList(de, all))).toString()); //$NON-NLS-1$
    }

    /**
     * With 'automaticAdd' a configuration starts the plug-ins of the workspace,
     * that it does not deselect; without PDE they are not known.
     */
    @Test
    public void testL3_automaticAdd() {
        CheckedLaunch automatic = app("a (de)", UI_TOOLS, PROJECT).withAutomaticAdd(true); //$NON-NLS-1$
        CheckedLaunch same = withWorkspace(app("b (de)", UI_TOOLS, "b Launches"), LaunchConfigurationRules.WORKSPACE_PLUGINS, //$NON-NLS-1$ //$NON-NLS-2$
            "biz.isphere.base"); //$NON-NLS-1$
        CheckedLaunch deselected = app("c (de)", UI_TOOLS, "c Launches").withAutomaticAdd(true) //$NON-NLS-1$ //$NON-NLS-2$
            .withDeselectedWorkspaceBundles(Arrays.asList("biz.isphere.base@default:default")); //$NON-NLS-1$

        assertEquals("[]", rules(check(automatic, Arrays.asList(automatic, same))).toString()); //$NON-NLS-1$
        assertEquals("[L3]", rules(check(automatic, Arrays.asList(automatic, deselected))).toString()); //$NON-NLS-1$
        assertEquals("[]", rules(LaunchConfigurationRules.check(automatic, Arrays.asList(automatic, deselected), noPlaces(), BundleCatalog.NONE)) //$NON-NLS-1$
            .toString());
    }

    @Test
    public void testL4_uiTools() {
        assertEquals("[L4]", rules(app("a", "-Diagentbridge.uiTools=true", PROJECT)).toString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        // A port from a variable is only known after the start.
        assertEquals("[]", rules(app("a", "-Diagentbridge.port=${env_var:IAB_PORT} -Diagentbridge.uiTools=true", PROJECT)).toString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        // A port without the UI tools is allowed.
        assertEquals("[]", rules(app("a", "-Diagentbridge.port=39196", PROJECT)).toString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        CheckedLaunch withoutUi = app("a", UI_TOOLS, PROJECT).withList(LaunchConfigurationRules.TARGET_PLUGINS, //$NON-NLS-1$
            Arrays.asList("org.eclipse.ui@default:default", "de.tools400.iagentbridge.core.plugin@default:default")); //$NON-NLS-1$ //$NON-NLS-2$
        List<Finding> findings = check(withoutUi, Arrays.asList(withoutUi));
        assertEquals("[L4]", rules(findings).toString()); //$NON-NLS-1$
        assertTrue(findings.get(0).getText(), findings.get(0).getText().contains("lack de.tools400.iagentbridge.ui.plugin.")); //$NON-NLS-1$
    }

    @Test
    public void testL5_argumentFile() {
        assertEquals("[L5]", rules(app("a", UI_TOOLS, PROJECT).withArgumentFile(true)).toString()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("[]", rules(app("a", "", PROJECT).withArgumentFile(true)).toString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("[L5]", rules(app("a", "-Diagentbridge.port=${env_var:IAB_PORT}", PROJECT).withArgumentFile(true)).toString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testL6_dialogs() {
        assertEquals("[L6]", rules(app("a", UI_TOOLS + " -Dx=${string_prompt}", PROJECT)).toString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        CheckedLaunch clear = new CheckedLaunch(new LaunchInfo("a", LaunchInfo.TYPE_ECLIPSE_APPLICATION, PROJECT, UI_TOOLS, "", null, true, true), //$NON-NLS-1$ //$NON-NLS-2$
            "/p/a.launch").withList(LaunchConfigurationRules.TARGET_PLUGINS, BASE); //$NON-NLS-1$
        List<Finding> findings = check(clear, Arrays.asList(clear));
        assertEquals("[L6]", rules(findings).toString()); //$NON-NLS-1$
        assertEquals(Severity.WARNING, findings.get(0).getSeverity());
    }

    /**
     * RDi 9.6 reads only *_plugins, 9.8 and 9.9 copy it into *_bundles.
     */
    @Test
    public void testL7_listsDiffer() {
        CheckedLaunch equal = app("a", UI_TOOLS, PROJECT).withList(LaunchConfigurationRules.TARGET_BUNDLES, BASE); //$NON-NLS-1$
        assertEquals("[]", rules(equal).toString()); //$NON-NLS-1$

        List<String> more = new ArrayList<>(BASE);
        more.add("biz.isphere.base@default:default"); //$NON-NLS-1$
        CheckedLaunch differ = app("a", UI_TOOLS, PROJECT).withList(LaunchConfigurationRules.TARGET_BUNDLES, more); //$NON-NLS-1$
        List<Finding> findings = check(differ, Arrays.asList(differ));
        assertEquals("[L7]", rules(findings).toString()); //$NON-NLS-1$
        assertTrue(findings.get(0).getText(), findings.get(0).getText()
            .endsWith("at the start; only in selected_target_bundles: biz.isphere.base@default:default. Make both lists equal.")); //$NON-NLS-1$
    }

    @Test
    public void testL8_unknownBundle() {
        CheckedLaunch launch = withBundles("org.apache.sshd.osgi@default:default"); //$NON-NLS-1$
        List<Finding> findings = check(launch, Arrays.asList(launch));
        assertEquals("[L8]", rules(findings).toString()); //$NON-NLS-1$
        assertEquals(Severity.WARNING, findings.get(0).getSeverity());
        assertTrue(findings.get(0).getText(), findings.get(0).getText()
            .startsWith("Bundles, that this RDi does not have, are selected, so PDE leaves them out: org.apache.sshd.osgi.")); //$NON-NLS-1$
    }

    /**
     * The case of 28.12.2026: CMOne without iSphere.
     */
    @Test
    public void testL9_requiredBundleMissing() {
        CheckedLaunch launch = withBundles("de.taskforce.cmoneng*6.1.24@default:default"); //$NON-NLS-1$
        List<Finding> findings = check(launch, Arrays.asList(launch));
        assertEquals("[L9]", rules(findings).toString()); //$NON-NLS-1$
        assertEquals(Severity.ERROR, findings.get(0).getSeverity());
        assertTrue(findings.get(0).getText(), findings.get(0).getText().contains("de.taskforce.cmoneng requires biz.isphere.base.")); //$NON-NLS-1$

        // The required bundle selected, or the system bundle.
        assertEquals("[]", rules(withBundles("de.taskforce.cmoneng@default:default", "biz.isphere.base@default:default")).toString()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("[]", rules(withBundles("fragment@default:false")).toString()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testL9_automaticAddAndIncludeRequirements() {
        CheckedLaunch add = withBundles("de.taskforce.cmoneng@default:default").withAutomaticAdd(true) //$NON-NLS-1$
            .withDeselectedWorkspaceBundles(Arrays.asList("biz.isphere.base")); //$NON-NLS-1$
        List<Finding> findings = check(add, Arrays.asList(add));
        assertEquals("[L9]", rules(findings).toString()); //$NON-NLS-1$
        assertEquals(Severity.WARNING, findings.get(0).getSeverity());

        assertEquals("[]", rules(withBundles("de.taskforce.cmoneng@default:default").withIncludeRequirements(true)).toString()); //$NON-NLS-1$ //$NON-NLS-2$

        // RDi 9.6 and 9.8 ignore the attribute: L9 says so.
        CheckedLaunch ignored = withBundles("de.taskforce.cmoneng@default:default").withIncludeRequirementsIgnored(true); //$NON-NLS-1$
        findings = check(ignored, Arrays.asList(ignored));
        assertEquals("[L9]", rules(findings).toString()); //$NON-NLS-1$
        assertTrue(findings.get(0).getText(),
            findings.get(0).getText().endsWith(" This RDi ignores 'automaticIncludeRequirements', which only PDE of RDi 9.9 knows.")); //$NON-NLS-1$
    }

    /**
     * With 'automaticAdd' the plug-ins of the workspace count, without the
     * ones, that are deselected.
     */
    @Test
    public void testAutomaticAdd() {
        // biz.isphere.base is a plug-in of the workspace of the catalog.
        CheckedLaunch launch = withBundles("de.taskforce.cmoneng@default:default").withAutomaticAdd(true); //$NON-NLS-1$
        assertEquals("[]", rules(launch).toString()); //$NON-NLS-1$
        assertEquals("[L9]", rules(launch.withDeselectedWorkspaceBundles(Arrays.asList("biz.isphere.base"))).toString()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testWithoutPde() {
        CheckedLaunch launch = withBundles("de.taskforce.cmoneng@default:default", "unknown@default:default"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("[]", rules(LaunchConfigurationRules.check(launch, Arrays.asList(launch), noPlaces(), BundleCatalog.NONE)).toString()); //$NON-NLS-1$
    }

    @Test
    public void testL10_javaOfThePlugins() {
        CheckedLaunch launch = withBundles("org.eclipse.jface.text@default:default").withJreContainer(true).withJava(8); //$NON-NLS-1$
        List<Finding> findings = check(launch, Arrays.asList(launch));
        assertEquals("[L10]", rules(findings).toString()); //$NON-NLS-1$
        assertTrue(findings.get(0).getText(), findings.get(0).getText().startsWith("Its JRE is Java 8, but org.eclipse.jface.text requires Java 11")); //$NON-NLS-1$

        // Without a JRE of its own PDE chooses one after the plug-ins.
        assertEquals("[]", rules(withBundles("org.eclipse.jface.text@default:default").withJava(8)).toString()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("[]", rules(withBundles("org.eclipse.jface.text@default:default").withJreContainer(true).withJava(11)).toString()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * The case of 27.12.2026: a JUnit configuration on Java 8 with
     * org.eclipse.jface.text of RDi 9.8 on its class path.
     */
    @Test
    public void testL10_javaOfTheClasspath() {
        CheckedLaunch junit = new CheckedLaunch(new LaunchInfo("Markdown Editor JUnit", CheckedLaunch.TYPE_JUNIT, "Markdown Editor JUnit", "", "", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            null, false, true), "/Markdown Editor JUnit/launches/Markdown Editor JUnit.launch").withJava(8).withClasspathJava(11, //$NON-NLS-1$
                "org.eclipse.jface.text"); //$NON-NLS-1$
        List<Finding> findings = check(junit, Arrays.asList(junit));
        assertEquals("[L10]", rules(findings).toString()); //$NON-NLS-1$
        assertTrue(findings.get(0).getText(), findings.get(0).getText().contains("UnsupportedClassVersionError")); //$NON-NLS-1$
        assertEquals("[]", rules(check(junit.withJava(11), Arrays.asList(junit))).toString()); //$NON-NLS-1$
    }

    @Test
    public void testFeatures() {
        CheckedLaunch features = withBundles("de.taskforce.cmoneng@default:default", "unknown@default:default").withSelection(Selection.FEATURES); //$NON-NLS-1$ //$NON-NLS-2$
        List<Finding> findings = check(features, Arrays.asList(features));
        assertEquals(1, findings.size());
        assertEquals(Severity.NOTE, findings.get(0).getSeverity());
        assertEquals("note: It selects features, so its plug-ins are not checked.", findings.get(0).describe()); //$NON-NLS-1$
    }

    /**
     * Errors come first.
     */
    @Test
    public void testOrder() {
        CheckedLaunch launch = withBundles("org.apache.sshd.osgi@default:default", "de.taskforce.cmoneng@default:default"); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("[L9, L8]", rules(launch).toString()); //$NON-NLS-1$
    }

    @Test
    public void testIds() {
        assertEquals(Arrays.asList("a", "b", "c"), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            LaunchConfigurationRules.ids(Arrays.asList("a@default:default", "b*1.0.0@4:true", " c "))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static CheckedLaunch app(String aName, String aVmArguments, String aProject) {
        LaunchInfo info = new LaunchInfo(aName, LaunchInfo.TYPE_ECLIPSE_APPLICATION, aProject, aVmArguments, "", null, false, true); //$NON-NLS-1$
        return new CheckedLaunch(info, aProject == null ? "local" : "/" + aProject + "/" + aName + ".launch") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            .withList(LaunchConfigurationRules.TARGET_PLUGINS, BASE);
    }

    private static CheckedLaunch withBundles(String... anEntries) {
        List<String> entries = new ArrayList<>(BASE);
        entries.addAll(Arrays.asList(anEntries));
        return app("a", UI_TOOLS, PROJECT).withList(LaunchConfigurationRules.TARGET_PLUGINS, entries); //$NON-NLS-1$
    }

    private static CheckedLaunch withWorkspace(CheckedLaunch aLaunch, String anAttribute, String... anIds) {
        List<String> entries = new ArrayList<>();
        for (String id : anIds) {
            entries.add(id + "@default:default"); //$NON-NLS-1$
        }
        return aLaunch.withList(anAttribute, entries);
    }

    private static List<Finding> check(CheckedLaunch aLaunch, List<CheckedLaunch> anAll) {
        return LaunchConfigurationRules.check(aLaunch, anAll, noPlaces(), catalog());
    }

    private static List<String> rules(CheckedLaunch aLaunch) {
        return rules(check(aLaunch, Arrays.asList(aLaunch)));
    }

    private static List<String> rules(List<Finding> aFindings) {
        List<String> rules = new ArrayList<>();
        for (Finding finding : aFindings) {
            rules.add(finding.getRule());
        }
        return rules;
    }

    private static Map<String, List<String>> noPlaces() {
        return Collections.emptyMap();
    }

    /**
     * The bundles of a workspace and a target platform: CMOne requires iSphere,
     * jface.text Java 11, a fragment the system bundle.
     */
    private static BundleCatalog catalog() {

        Map<String, List<String>> required = new HashMap<>();
        required.put("de.taskforce.cmoneng", Arrays.asList("org.eclipse.ui", "biz.isphere.base")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        required.put("fragment", Arrays.asList("system.bundle")); //$NON-NLS-1$ //$NON-NLS-2$
        required.put("de.tools400.iagentbridge.ui.plugin", Arrays.asList("de.tools400.iagentbridge.core.plugin")); //$NON-NLS-1$ //$NON-NLS-2$
        Set<String> existing = new HashSet<>(Arrays.asList("org.eclipse.ui", "de.tools400.iagentbridge.core.plugin", //$NON-NLS-1$ //$NON-NLS-2$
            "de.tools400.iagentbridge.ui.plugin", "de.taskforce.cmoneng", "biz.isphere.base", "fragment", "org.eclipse.jface.text")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$

        return new BundleCatalog() {

            @Override
            public boolean isAvailable() {
                return true;
            }

            @Override
            public boolean exists(String anId) {
                return existing.contains(anId);
            }

            @Override
            public List<String> required(String anId) {
                return required.getOrDefault(anId, Collections.<String> emptyList());
            }

            @Override
            public int requiredJava(String anId) {
                return "org.eclipse.jface.text".equals(anId) ? 11 : 8; //$NON-NLS-1$
            }

            @Override
            public Set<String> workspaceBundles() {
                return new HashSet<>(Arrays.asList("biz.isphere.base")); //$NON-NLS-1$
            }
        };
    }
}
