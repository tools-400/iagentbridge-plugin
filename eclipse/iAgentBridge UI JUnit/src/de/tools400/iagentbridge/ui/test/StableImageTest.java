/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import de.tools400.iagentbridge.ui.model.StableImage;

/**
 * ui_screenshot with file takes its image, when the jobs of the workbench are
 * idle and two pictures one after the other are the same, at most 2 s.
 */
public class StableImageTest {

    @Test
    public void testIdleAndSameAtOnce() throws Exception {
        Clock clock = new Clock(0);
        Camera camera = new Camera(clock, "a", "a"); //$NON-NLS-1$ //$NON-NLS-2$

        StableImage.Result<String> result = StableImage.take(camera, clock);

        assertEquals("a", result.getPicture()); //$NON-NLS-1$
        assertTrue(result.isStable());
        assertTrue(result.isIdle());
        assertEquals(2, result.getPictures());
        assertNull(result.getHint());
        assertEquals("one pause between the pictures", Arrays.asList(100L), clock.sleeps); //$NON-NLS-1$
    }

    /**
     * The pictures are taken, when the jobs are idle.
     */
    @Test
    public void testWaitsForTheJobs() throws Exception {
        Clock clock = new Clock(3);
        Camera camera = new Camera(clock, "a", "a"); //$NON-NLS-1$ //$NON-NLS-2$

        StableImage.Result<String> result = StableImage.take(camera, clock);

        assertTrue(result.isIdle());
        assertEquals("taken after the jobs", Arrays.asList(150L, 250L), camera.takenAt); //$NON-NLS-1$
    }

    /**
     * Jobs, that do not end, hold the pictures up for 1 s; then only the
     * comparison decides.
     */
    @Test
    public void testJobsDoNotEnd() throws Exception {
        Clock clock = new Clock(Integer.MAX_VALUE);
        Camera camera = new Camera(clock, "a", "a"); //$NON-NLS-1$ //$NON-NLS-2$

        StableImage.Result<String> result = StableImage.take(camera, clock);

        assertTrue(result.isStable());
        assertFalse(result.isIdle());
        assertNull("stable: no hint", result.getHint()); //$NON-NLS-1$
        assertEquals(Arrays.asList(1000L, 1100L), camera.takenAt);
    }

    /**
     * A picture, that differs from the one before, is compared with the next
     * one; the last one of the two same ones is taken.
     */
    @Test
    public void testChangesOnce() throws Exception {
        Clock clock = new Clock(0);
        Camera camera = new Camera(clock, "a", "b", "b"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        StableImage.Result<String> result = StableImage.take(camera, clock);

        assertEquals("b", result.getPicture()); //$NON-NLS-1$
        assertTrue(result.isStable());
        assertEquals(3, result.getPictures());
    }

    /**
     * An image, that still changes after 2 s, is the last picture with a hint.
     */
    @Test
    public void testDoesNotBecomeStable() throws Exception {
        Clock clock = new Clock(Integer.MAX_VALUE);
        List<String> pictures = new ArrayList<>();
        for (int i = 1; i <= 50; i++) {
            pictures.add(String.valueOf(i));
        }
        Camera camera = new Camera(clock, pictures.toArray(new String[pictures.size()]));

        StableImage.Result<String> result = StableImage.take(camera, clock);

        assertFalse(result.isStable());
        assertEquals("1 s for the jobs, then a picture every 100 ms", "11", result.getPicture()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(2000L, clock.now);
        assertEquals("The image still changed after 2 s (11 pictures, jobs of the workbench still ran): the last picture is taken; look at it.", //$NON-NLS-1$
            result.getHint());

        clock = new Clock(0);
        result = StableImage.take(new Camera(clock, pictures.toArray(new String[pictures.size()])), clock);
        assertEquals("The image still changed after 2 s (21 pictures): the last picture is taken; look at it.", result.getHint()); //$NON-NLS-1$
    }

    /**
     * A picture, that failed, ends the pictures at once.
     */
    @Test
    public void testFailedPicture() throws Exception {
        Clock clock = new Clock(0);
        StableImage.Result<String> result = StableImage.take(new Camera(clock, "failed"), clock); //$NON-NLS-1$
        assertEquals("failed", result.getPicture()); //$NON-NLS-1$
        assertEquals(1, result.getPictures());
        assertTrue(result.isStable());

        clock = new Clock(0);
        result = StableImage.take(new Camera(clock, "a", "failed"), clock); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("failed", result.getPicture()); //$NON-NLS-1$
        assertEquals(2, result.getPictures());
    }

    /**
     * A clock, that the pauses move on, and jobs, that are idle after some
     * looks.
     */
    private static final class Clock implements StableImage.Environment {

        private final int busyLooks;
        private int looks;
        private long now;
        private final List<Long> sleeps = new ArrayList<>();

        private Clock(int aBusyLooks) {
            busyLooks = aBusyLooks;
        }

        @Override
        public long currentMillis() {
            return now;
        }

        @Override
        public void sleep(long aMillis) {
            if (looks > busyLooks) {
                sleeps.add(aMillis);
            }
            now += aMillis;
        }

        @Override
        public boolean isIdle() {
            return looks++ >= busyLooks;
        }
    }

    /**
     * Takes the pictures one after the other; "failed" is a failed picture.
     */
    private static final class Camera implements StableImage.Camera<String> {

        private final Clock clock;
        private final List<String> pictures;
        private final List<Long> takenAt = new ArrayList<>();

        private Camera(Clock aClock, String... aPictures) {
            clock = aClock;
            pictures = new ArrayList<>(Arrays.asList(aPictures));
        }

        @Override
        public String take() {
            takenAt.add(clock.now);
            return pictures.remove(0);
        }

        @Override
        public boolean isSame(String aFirst, String aSecond) {
            return aFirst.equals(aSecond);
        }

        @Override
        public boolean isFinal(String aPicture) {
            return "failed".equals(aPicture); //$NON-NLS-1$
        }
    }
}
