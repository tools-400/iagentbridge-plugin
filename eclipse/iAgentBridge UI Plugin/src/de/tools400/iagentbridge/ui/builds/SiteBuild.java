/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.builds;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.jobs.Job;
import org.osgi.framework.Bundle;

/**
 * The job of <i>PDE Tools > Build Site</i>. PDE has no API for it, so the class
 * calls the internal one by reflection, like BuildSiteAction of PDE; RDi 9.6,
 * 9.8 and 9.9 have the same.
 */
public final class SiteBuild {

    private static final String PDE_CORE = "org.eclipse.pde.core"; //$NON-NLS-1$
    private static final String INTERNAL = "org.eclipse.pde.internal.core."; //$NON-NLS-1$

    private final Job job;

    private SiteBuild(Job aJob) {
        job = aJob;
    }

    /**
     * Creates the job, that builds an update site.
     *
     * @param aSiteFile - the site.xml
     * @param aFeatures - projects of its features
     * @param aName - name of the job
     * @return the build
     * @throws ReflectiveOperationException if this RDi has no PDE or another
     *         one
     */
    public static SiteBuild create(IFile aSiteFile, List<IProject> aFeatures, String aName) throws ReflectiveOperationException {

        Bundle pde = Platform.getBundle(PDE_CORE);
        if (pde == null) {
            throw new ClassNotFoundException("RDi has no plug-in " + PDE_CORE); //$NON-NLS-1$
        }

        try {
            Object core = pde.loadClass(INTERNAL + "PDECore").getMethod("getDefault").invoke(null); //$NON-NLS-1$ //$NON-NLS-2$
            Object manager = core.getClass().getMethod("getFeatureModelManager").invoke(core); //$NON-NLS-1$

            Class<?> featureModel = pde.loadClass(INTERNAL + "ifeature.IFeatureModel"); //$NON-NLS-1$
            Object features = Array.newInstance(featureModel, aFeatures.size());
            for (int i = 0; i < aFeatures.size(); i++) {
                Object feature = manager.getClass().getMethod("getFeatureModel", IProject.class).invoke(manager, aFeatures.get(i)); //$NON-NLS-1$
                if (feature == null) {
                    throw new IllegalArgumentException("PDE knows no feature in project '" + aFeatures.get(i).getName() //$NON-NLS-1$
                        + "'. Check its nature and its feature.xml."); //$NON-NLS-1$
                }
                Array.set(features, i, feature);
            }

            Object site = pde.loadClass(INTERNAL + "site.WorkspaceSiteModel").getConstructor(IFile.class).newInstance(aSiteFile); //$NON-NLS-1$
            site.getClass().getMethod("load").invoke(site); //$NON-NLS-1$

            Class<?> siteModel = pde.loadClass(INTERNAL + "isite.ISiteModel"); //$NON-NLS-1$
            return new SiteBuild((Job)pde.loadClass(INTERNAL + "exports.SiteBuildOperation") //$NON-NLS-1$
                .getConstructor(features.getClass(), siteModel, String.class).newInstance(features, site, aName));
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException) {
                throw (RuntimeException)e.getCause();
            }
            throw e;
        }
    }

    /**
     * Returns the job.
     *
     * @return job, that has not been scheduled
     */
    public Job getJob() {
        return job;
    }

    /**
     * Returns whether the Ant scripts of the ended build reported errors, e.g.
     * a compile error. The status of the job does not tell it.
     *
     * @return <code>true</code>, if they did
     * @throws ReflectiveOperationException if this RDi has another PDE
     */
    public boolean hasErrors() throws ReflectiveOperationException {
        return Boolean.TRUE.equals(job.getClass().getMethod("hasAntErrors").invoke(job)); //$NON-NLS-1$
    }
}
