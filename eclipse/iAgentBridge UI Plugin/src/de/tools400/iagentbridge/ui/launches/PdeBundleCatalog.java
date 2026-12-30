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
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.osgi.service.resolver.BundleDescription;
import org.eclipse.osgi.service.resolver.GenericSpecification;
import org.eclipse.pde.core.plugin.IFragmentModel;
import org.eclipse.pde.core.plugin.IPluginImport;
import org.eclipse.pde.core.plugin.IPluginModelBase;
import org.eclipse.pde.core.plugin.PluginRegistry;

/**
 * The bundles of the workspace and of the target platform, read from the public
 * API of PDE. The only class of the plug-in, that uses types of PDE: the
 * plug-in requires org.eclipse.pde.core only optionally, so that a test
 * instance without PDE still resolves it. Only {@link LaunchFacts} creates it,
 * and only if PDE is installed.
 */
final class PdeBundleCatalog implements BundleCatalog {

    private static final String NAMESPACE_EXECUTION_ENVIRONMENT = "osgi.ee"; //$NON-NLS-1$

    private final Map<String, List<IPluginModelBase>> models = new HashMap<>();
    private final Set<String> workspaceBundles = new LinkedHashSet<>();
    private final Map<String, List<String>> required = new HashMap<>();
    private final Map<String, Integer> requiredJava = new HashMap<>();

    private PdeBundleCatalog() {
    }

    /**
     * Reads the bundles from PDE.
     *
     * @return the catalog
     */
    static BundleCatalog create() {

        PdeBundleCatalog catalog = new PdeBundleCatalog();
        for (IPluginModelBase model : PluginRegistry.getAllModels()) {
            String id = id(model);
            if (id != null) {
                catalog.models.computeIfAbsent(id, anId -> new ArrayList<>()).add(model);
            }
        }
        for (IPluginModelBase model : PluginRegistry.getWorkspaceModels()) {
            String id = id(model);
            if (id != null) {
                catalog.workspaceBundles.add(id);
            }
        }

        return catalog;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean exists(String anId) {
        return models.containsKey(anId);
    }

    /**
     * Returns the required bundles of the model, that PDE prefers: the one of
     * the workspace before the one of the target platform.
     */
    @Override
    public List<String> required(String anId) {

        List<String> names = required.get(anId);
        if (names != null) {
            return names;
        }

        names = new ArrayList<>();
        IPluginModelBase model = PluginRegistry.findModel(anId);
        if (model != null) {
            for (IPluginImport pluginImport : model.getPluginBase().getImports()) {
                if (!pluginImport.isOptional()) {
                    names.add(pluginImport.getId());
                }
            }
            if (model.isFragmentModel() && model instanceof IFragmentModel) {
                names.add(((IFragmentModel)model).getFragment().getPluginId());
            }
        }

        names = Collections.unmodifiableList(names);
        required.put(anId, names);
        return names;
    }

    /**
     * Returns the Java, that the model, that PDE prefers, requires: the state
     * of PDE turns Bundle-RequiredExecutionEnvironment into a requirement of
     * 'osgi.ee', too; of several requirements the highest counts.
     */
    @Override
    public int requiredJava(String anId) {

        Integer java = requiredJava.get(anId);
        if (java != null) {
            return java.intValue();
        }

        int highest = 0;
        IPluginModelBase model = PluginRegistry.findModel(anId);
        BundleDescription description = model == null ? null : model.getBundleDescription();
        if (description != null) {
            String[] environments = description.getExecutionEnvironments();
            if (environments != null && environments.length > 0) {
                highest = JavaVersions.ofExecutionEnvironments(String.join(",", environments)); //$NON-NLS-1$
            }
            GenericSpecification[] requirements = description.getGenericRequires();
            if (requirements != null) {
                for (GenericSpecification requirement : requirements) {
                    if (NAMESPACE_EXECUTION_ENVIRONMENT.equals(requirement.getType())) {
                        highest = Math.max(highest, JavaVersions.ofFilter(requirement.getMatchingFilter()));
                    }
                }
            }
        }

        requiredJava.put(anId, Integer.valueOf(highest));
        return highest;
    }

    @Override
    public Set<String> workspaceBundles() {
        return Collections.unmodifiableSet(workspaceBundles);
    }

    private static String id(IPluginModelBase aModel) {
        BundleDescription description = aModel.getBundleDescription();
        if (description != null) {
            return description.getSymbolicName();
        }
        return aModel.getPluginBase() == null ? null : aModel.getPluginBase().getId();
    }
}
