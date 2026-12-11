/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.model;

/**
 * Takes an image for the documentation, when the user interface has become
 * quiet: it waits, until the jobs of the workbench are idle, at most
 * {@link #JOBS_LIMIT_MILLIS}, then takes pictures, until two pictures one after
 * the other are the same; if the jobs do not become idle, only the comparison
 * decides. It compares at least once. After {@link #LIMIT_MILLIS} from the
 * start it keeps the last picture. It has no SWT types, so that a test runs it
 * with a clock of its own.
 */
public final class StableImage {

    /** The most time of the whole wait: for the jobs and for the pictures */
    public static final long LIMIT_MILLIS = 2000;

    /**
     * The most time of the wait for the jobs, so that time for the comparison
     * is left
     */
    static final long JOBS_LIMIT_MILLIS = 1000;

    /** Pause between two looks at the jobs */
    static final long JOBS_PAUSE_MILLIS = 50;

    /** Pause between two pictures, in which the UI thread draws */
    static final long PICTURE_PAUSE_MILLIS = 100;

    private StableImage() {
    }

    /**
     * Takes the pictures.
     *
     * @param aCamera - takes and compares the pictures
     * @param anEnvironment - the clock and the jobs
     * @return the last picture, and whether it was the same as the one before
     * @throws Exception if a picture cannot be taken, or the thread is
     *         interrupted
     */
    public static <T> Result<T> take(Camera<T> aCamera, Environment anEnvironment) throws Exception {

        long start = anEnvironment.currentMillis();
        boolean idle = anEnvironment.isIdle();
        while (!idle && anEnvironment.currentMillis() - start < JOBS_LIMIT_MILLIS) {
            anEnvironment.sleep(JOBS_PAUSE_MILLIS);
            idle = anEnvironment.isIdle();
        }

        T picture = aCamera.take();
        int pictures = 1;
        if (aCamera.isFinal(picture)) {
            return new Result<>(picture, true, idle, pictures);
        }
        while (true) {
            anEnvironment.sleep(PICTURE_PAUSE_MILLIS);
            T next = aCamera.take();
            pictures++;
            if (aCamera.isFinal(next) || aCamera.isSame(picture, next)) {
                return new Result<>(next, true, idle, pictures);
            }
            picture = next;
            if (anEnvironment.currentMillis() - start >= LIMIT_MILLIS) {
                return new Result<>(picture, false, idle, pictures);
            }
        }
    }

    /**
     * Takes and compares the pictures.
     *
     * @param <T> - a picture
     */
    public interface Camera<T> {

        /**
         * Takes a picture.
         *
         * @return the picture
         * @throws Exception if it cannot be taken, e.g. because the UI thread
         *         is busy
         */
        T take() throws Exception;

        /**
         * Returns whether two pictures are the same.
         *
         * @param aFirst - the picture before
         * @param aSecond - the picture after it
         * @return <code>true</code>, if their pixels are the same
         */
        boolean isSame(T aFirst, T aSecond);

        /**
         * Returns whether a picture ends the pictures, e.g. because taking it
         * failed.
         *
         * @param aPicture - the picture
         * @return <code>true</code>, if no picture follows
         */
        boolean isFinal(T aPicture);
    }

    /**
     * The clock and the jobs of the test instance.
     */
    public interface Environment {

        long currentMillis();

        void sleep(long aMillis) throws InterruptedException;

        /**
         * Returns whether the jobs of the workbench are idle.
         *
         * @return <code>true</code>, if no job runs or waits
         */
        boolean isIdle();
    }

    /**
     * The picture, that was taken last, and how it was taken.
     *
     * @param <T> - a picture
     */
    public static final class Result<T> {

        private final T picture;
        private final boolean stable;
        private final boolean idle;
        private final int pictures;

        private Result(T aPicture, boolean aStable, boolean anIdle, int aPictures) {
            picture = aPicture;
            stable = aStable;
            idle = anIdle;
            pictures = aPictures;
        }

        public T getPicture() {
            return picture;
        }

        /**
         * Returns whether the picture was the same as the one before it, or
         * ended the pictures.
         *
         * @return <code>false</code>, if the limit was reached before
         */
        public boolean isStable() {
            return stable;
        }

        /**
         * Returns whether the jobs were idle before the first picture.
         *
         * @return <code>false</code>, if they still ran after
         *         {@link StableImage#JOBS_LIMIT_MILLIS}
         */
        public boolean isIdle() {
            return idle;
        }

        public int getPictures() {
            return pictures;
        }

        /**
         * Returns the hint for the result of the tool, if the picture was not
         * stable.
         *
         * @return text or <code>null</code>
         */
        public String getHint() {
            if (stable) {
                return null;
            }
            return "The image still changed after " + LIMIT_MILLIS / 1000 + " s (" + pictures + " pictures" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                + (idle ? "" : ", jobs of the workbench still ran") + "): the last picture is taken; look at it."; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
    }
}
