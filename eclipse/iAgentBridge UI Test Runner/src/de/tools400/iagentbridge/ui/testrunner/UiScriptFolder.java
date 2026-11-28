/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.testrunner;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The folder of the scripts, that {@link UiScriptRunner} plays: a folder of the
 * bundle of the test class, e.g. <code>@UiScriptFolder("ui-scripts")</code>.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface UiScriptFolder {

    /**
     * Returns the path of the folder in the bundle of the test class.
     *
     * @return path, e.g. 'ui-scripts'
     */
    String value();
}
