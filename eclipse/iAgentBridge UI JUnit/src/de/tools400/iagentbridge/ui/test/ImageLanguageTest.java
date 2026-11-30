/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.ImageLanguage;

/**
 * The language of an image for the documentation by its path: a folder 'nl' and
 * the folder of a language after it, the rule of the Eclipse help. A test
 * instance writes an image of a language only in that language; other paths are
 * free.
 */
public class ImageLanguageTest {

    @Test
    public void testOf() {
        assertEquals("de", ImageLanguage.of("C:/workspace/iRPGUnit Help Plugin/nl/de/html/quickstart/assets/p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("de", ImageLanguage.of("C:\\workspace\\Help\\nl\\de_DE\\html\\p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("pt", ImageLanguage.of("C:/h/nl/pt_BR/html/p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("es", ImageLanguage.of("C:/h/nl/es_419/p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("upper case like Windows", "de", ImageLanguage.of("C:/h/NL/DE/html/p.png")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("the last folder nl counts", "fr", ImageLanguage.of("C:/nl/de/x/nl/fr/p.png")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testOf_noLanguage() {
        assertNull(ImageLanguage.of("C:/workspace/iRPGUnit Help Plugin/html/quickstart/assets/p.png")); //$NON-NLS-1$
        assertNull("a folder nl and then the file", ImageLanguage.of("C:/images/nl/p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull("nl only in a name", ImageLanguage.of("C:/online/nl_images/p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        // Review 1.5: only a folder in the form of a language counts.
        assertNull("a folder nl without a language", ImageLanguage.of("C:/site/nl/images/p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull("a folder nl without a language", ImageLanguage.of("C:/site/nl/de_images/p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        // Review H2.5: a language has two letters, a folder of three is none.
        assertNull("three letters", ImageLanguage.of("C:/site/nl/img/p.png")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(ImageLanguage.of(null));
    }

    @Test
    public void testCheck() {
        assertNull(ImageLanguage.check("C:/h/nl/de/html/p.png", "de")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull("the country does not count", ImageLanguage.check("C:/h/nl/de/html/p.png", "de_DE")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertNull("other paths are free", ImageLanguage.check("C:/h/html/p.png", "de")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull("other paths are free", ImageLanguage.check("C:/repo/images/p.png", "fr")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull("a folder nl without a language", ImageLanguage.check("C:/site/nl/images/p.png", "en_US")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        assertEquals("The image C:/h/nl/de/html/p.png belongs to the language 'de' (folder nl/de), the test instance runs in 'en'. " //$NON-NLS-1$
            + "Write it in a test instance with -nl de.", ImageLanguage.check("C:/h/nl/de/html/p.png", "en_US")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("The image C:\\h\\nl\\de_DE\\p.png belongs to the language 'de' (folder nl/de_DE), the test instance runs in 'fr'. " //$NON-NLS-1$
            + "Write it in a test instance with -nl de.", ImageLanguage.check("C:\\h\\nl\\de_DE\\p.png", "fr")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }
}
