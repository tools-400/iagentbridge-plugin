/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.eclipse.ant.launching.IAntLaunchConstants;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.variables.IValueVariable;
import org.eclipse.core.variables.VariablesPlugin;
import org.eclipse.debug.core.DebugPlugin;
import org.eclipse.debug.core.ILaunchConfiguration;

import de.tools400.iagentbridge.ui.launches.StartChecks;

/**
 * The launch configurations of the type 'Ant Build'.
 */
public final class AntConfigurations {

    /**
     * Attribute with the main class of a separate JRE
     * (IJavaLaunchConfigurationConstants.ATTR_MAIN_TYPE_NAME); the Ant launch
     * configurations have it only, if they do not run in the JRE of the
     * workspace
     */
    private static final String ATTR_MAIN_TYPE = "org.eclipse.jdt.launching.MAIN_TYPE"; //$NON-NLS-1$

    private AntConfigurations() {
    }

    /**
     * Returns the Ant launch configuration of a name.
     *
     * @param aName - name of the configuration
     * @return the configuration
     * @throws IllegalArgumentException if there is none, or if it cannot run
     *         with run_ant
     * @throws CoreException if the configurations cannot be read
     */
    public static ILaunchConfiguration find(String aName) throws CoreException {

        Set<String> names = new TreeSet<>();
        for (ILaunchConfiguration configuration : DebugPlugin.getDefault().getLaunchManager().getLaunchConfigurations()) {
            if (!IAntLaunchConstants.ID_ANT_LAUNCH_CONFIGURATION_TYPE.equals(configuration.getType().getIdentifier())) {
                continue;
            }
            if (configuration.getName().equals(aName)) {
                String rejected = check(aName, configuration.getAttributes(), getVariables());
                if (rejected != null) {
                    throw new IllegalArgumentException(rejected);
                }
                return configuration;
            }
            names.add(configuration.getName());
        }

        throw new IllegalArgumentException(notFound(aName, names));
    }

    /**
     * Checks, whether a configuration can run with run_ant.
     *
     * @param aName - name of the configuration
     * @param anAttributes - its attributes
     * @param aVariables - names and values of the variables, that have a fixed
     *        value
     * @return the reason, why it cannot, or <code>null</code>
     */
    static String check(String aName, Map<String, Object> anAttributes, Map<String, String> aVariables) {
        if (anAttributes.containsKey(ATTR_MAIN_TYPE)) {
            // Without an entry in the log nor an exit value, an error of its
            // build would stay unnoticed.
            return "Launch configuration '" + aName //$NON-NLS-1$
                + "' runs in a separate JRE, in which run_ant cannot tell a failed build from a good one. Ask the developer to " //$NON-NLS-1$
                + "set 'Run in the same JRE as the workspace' on its tab JRE."; //$NON-NLS-1$
        }
        // Any attribute may have variables, e.g. the properties of the tab
        // Properties.
        return StartChecks.checkPrompt(aName, withValues(anAttributes.toString(), aVariables));
    }

    /**
     * Appends the values of the variables, that a text uses, also of those,
     * that only a value uses: RDi resolves them, too, and one of them may ask
     * for a value.
     */
    private static String withValues(String aText, Map<String, String> aVariables) {

        StringBuilder text = new StringBuilder(aText);
        // Each variable only once, so that a cycle ends.
        Map<String, String> unused = new HashMap<>(aVariables);
        boolean found = true;
        while (found) {
            found = false;
            for (Iterator<Map.Entry<String, String>> variables = unused.entrySet().iterator(); variables.hasNext();) {
                Map.Entry<String, String> variable = variables.next();
                if (text.indexOf("${" + variable.getKey() + "}") >= 0) { //$NON-NLS-1$ //$NON-NLS-2$
                    text.append(' ').append(variable.getValue());
                    variables.remove();
                    found = true;
                }
            }
        }

        return text.toString();
    }

    /**
     * Returns the names and values of the variables, that the developer or a
     * plug-in defined on the preference page Run/Debug > String Substitution.
     */
    private static Map<String, String> getVariables() {
        Map<String, String> variables = new HashMap<>();
        for (IValueVariable variable : VariablesPlugin.getDefault().getStringVariableManager().getValueVariables()) {
            variables.put(variable.getName(), variable.getValue());
        }
        return variables;
    }

    /**
     * Returns the text for an unknown name.
     *
     * @param aName - the name
     * @param aNames - the names of the Ant launch configurations
     * @return text
     */
    static String notFound(String aName, Set<String> aNames) {
        String text = "There is no Ant launch configuration '" + aName + "'. "; //$NON-NLS-1$ //$NON-NLS-2$
        if (aNames.isEmpty()) {
            return text + "RDi has no Ant launch configurations."; //$NON-NLS-1$
        }
        return text + "Ant launch configurations of RDi: " + String.join(", ", aNames) + "."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }
}
