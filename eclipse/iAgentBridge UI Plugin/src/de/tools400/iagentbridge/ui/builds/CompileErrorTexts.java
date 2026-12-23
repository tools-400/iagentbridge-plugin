/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.runtime.Platform;
import org.osgi.framework.Bundle;

/**
 * The texts, that the Java compiler of RDi puts into a class with a compile
 * error. It translates them, e.g. to 'Unaufgel&ouml;stes Kompilierungsproblem'
 * in a German RDi.
 */
public final class CompileErrorTexts {

    /**
     * Joined at run time: a constant would be in this class, and in a build of
     * iAgentBridge the class would look like one with a compile error.
     */
    static final String ENGLISH = String.join(" ", "Unresolved", "compilation", "problem"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

    /** Class with the translated texts; JDT has no API for them */
    private static final String MESSAGES = "org.eclipse.jdt.internal.compiler.util.Messages"; //$NON-NLS-1$

    private CompileErrorTexts() {
    }

    /**
     * Returns the texts in the language of this RDi and in English.
     *
     * @return texts; only the English one, if this RDi has another JDT
     */
    public static List<String> get() {

        List<String> texts = new ArrayList<>();
        texts.add(ENGLISH);

        Bundle jdt = Platform.getBundle("org.eclipse.jdt.core"); //$NON-NLS-1$
        if (jdt != null) {
            try {
                Class<?> messages = jdt.loadClass(MESSAGES);
                texts.add(((String)messages.getField("compilation_unresolvedProblem").get(null)).trim()); //$NON-NLS-1$
                texts.add(((String)messages.getField("compilation_unresolvedProblems").get(null)).trim()); //$NON-NLS-1$
            } catch (ReflectiveOperationException | LinkageError e) {
                // The build reports the errors, only the names of the classes
                // may be missing.
            }
        }

        return texts;
    }
}
