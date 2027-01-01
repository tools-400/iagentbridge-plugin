/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.junit.Test;
import org.osgi.framework.hooks.weaving.WovenClass;

/**
 * The weaver of FileDialog, DirectoryDialog and MessageBox: the rebuild of the
 * real classes of the SWT of this RDi, which the JVM must verify, the answers
 * of the changed open() and its note of an open dialog, a class, that cannot be
 * changed, a class, whose linking fails, the check for ASM and the one
 * registration. The test lies in the package of the weaver, because it calls
 * its package visible methods.
 */
public class DialogWeaverTest {

    /** A note in OPEN_KEY before an open() */
    private static final Object MARKER = new Object();

    /**
     * The changed classes of the SWT, with which the test runs, link: the JVM
     * verifies them, so that a missing or wrong frame fails as a VerifyError.
     * The changed class is defined by a class loader, that defines only it and
     * leaves all other classes to the class loader, that has SWT already: a
     * class loader, that loads the signed jar of SWT child first, fails with a
     * SecurityException (plan review, round 2).
     */
    @Test
    public void testChangedClassesLink() throws Exception {
        for (String name : new String[] { DialogWeaver.FILE_DIALOG, DialogWeaver.DIRECTORY_DIALOG, DialogWeaver.MESSAGE_BOX }) {
            Class<?> changed = defineChanged(name, DialogClassRewriter.rewrite(name, bytesOf(name)));

            Method open = changed.getDeclaredMethod("open"); //$NON-NLS-1$
            Method openNative = changed.getDeclaredMethod("open$native"); //$NON-NLS-1$
            Class<?> result = DialogWeaver.MESSAGE_BOX.equals(name) ? int.class : String.class;
            assertEquals(name, result, open.getReturnType());
            assertEquals(name, result, openNative.getReturnType());
            assertTrue(name, Modifier.isPublic(open.getModifiers()));
            assertTrue(name, Modifier.isPublic(openNative.getModifiers()));
            assertTrue(name, Dialog.class.isAssignableFrom(changed));
            if (DialogWeaver.FILE_DIALOG.equals(name)) {
                Field fileNames = changed.getDeclaredField("fileNames"); //$NON-NLS-1$
                assertEquals(String[].class, fileNames.getType());
            }
        }
    }

    /**
     * The changed open() asks the function in the data of the display: it gets
     * the dialog itself, and its answer is what open() returns, for a file
     * dialog with the file names. A dialog, that is answered, is not noted as
     * open: the note in OPEN_KEY stays as it was. The dialogs are made without
     * their constructors, which need a shell, and the function always answers,
     * so that open$native() never runs; if a broken open() called it, it would
     * fail at once: in the class loader of the test its first access to a
     * package visible field of Dialog throws an IllegalAccessError, before a
     * window is shown (plan review of the note, round 1).
     */
    @Test
    public void testChangedOpenAnswers() throws Exception {

        Display display = Display.getCurrent();
        boolean ownDisplay = display == null;
        if (ownDisplay) {
            display = new Display();
        }
        try {
            List<Object> asked = new ArrayList<>();
            List<Object> notes = new ArrayList<>();
            display.setData(DialogWeaver.OPEN_KEY, MARKER);
            Object file = allocate(
                defineChanged(DialogWeaver.FILE_DIALOG, DialogClassRewriter.rewrite(DialogWeaver.FILE_DIALOG, bytesOf(DialogWeaver.FILE_DIALOG))));
            display.setData(DialogWeaver.KEY, answer(asked, notes, "C:\\x\\a.txt", new String[] { "a.txt", "b.txt" })); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            assertEquals("C:\\x\\a.txt", open(file)); //$NON-NLS-1$
            assertArrayEquals(new String[] { "a.txt", "b.txt" }, fileNames(file)); //$NON-NLS-1$ //$NON-NLS-2$

            display.setData(DialogWeaver.KEY, answer(asked, notes, null, new String[0]));
            assertNull("Cancel", open(file)); //$NON-NLS-1$
            assertArrayEquals(new String[0], fileNames(file));

            Object directory = allocate(defineChanged(DialogWeaver.DIRECTORY_DIALOG,
                DialogClassRewriter.rewrite(DialogWeaver.DIRECTORY_DIALOG, bytesOf(DialogWeaver.DIRECTORY_DIALOG))));
            display.setData(DialogWeaver.KEY, answer(asked, notes, "C:\\x", null)); //$NON-NLS-1$
            assertEquals("C:\\x", open(directory)); //$NON-NLS-1$

            assertEquals(3, asked.size());
            assertTrue("the function gets the dialog", asked.get(0) == file && asked.get(1) == file && asked.get(2) == directory); //$NON-NLS-1$
            assertEquals(Arrays.asList(MARKER, MARKER, MARKER), notes);
            assertTrue("the note after", display.getData(DialogWeaver.OPEN_KEY) == MARKER); //$NON-NLS-1$
        } finally {
            display.setData(DialogWeaver.KEY, null);
            display.setData(DialogWeaver.OPEN_KEY, null);
            if (ownDisplay) {
                display.dispose();
            }
        }
    }

    /**
     * The changed open() of a MessageBox asks the function like a dialog: it
     * gets the box itself, and its answer, an Integer, is the button, that
     * open() returns as an int. The note in OPEN_KEY stays as it was. The box
     * is made without its constructor, like the dialogs above.
     */
    @Test
    public void testChangedMessageBoxAnswers() throws Exception {

        Display display = Display.getCurrent();
        boolean ownDisplay = display == null;
        if (ownDisplay) {
            display = new Display();
        }
        try {
            List<Object> asked = new ArrayList<>();
            List<Object> notes = new ArrayList<>();
            display.setData(DialogWeaver.OPEN_KEY, MARKER);
            Object box = allocate(
                defineChanged(DialogWeaver.MESSAGE_BOX, DialogClassRewriter.rewrite(DialogWeaver.MESSAGE_BOX, bytesOf(DialogWeaver.MESSAGE_BOX))));
            for (int button : new int[] { SWT.NO, SWT.YES, SWT.CANCEL }) {
                display.setData(DialogWeaver.KEY, (Function<Object, Object>)aDialog -> {
                    asked.add(aDialog);
                    notes.add(Display.getCurrent().getData(DialogWeaver.OPEN_KEY));
                    return Integer.valueOf(button);
                });
                assertEquals(Integer.valueOf(button), open(box));
            }

            assertEquals(Arrays.asList(box, box, box), asked);
            assertEquals(Arrays.asList(MARKER, MARKER, MARKER), notes);
            assertTrue("the note after", display.getData(DialogWeaver.OPEN_KEY) == MARKER); //$NON-NLS-1$
        } finally {
            display.setData(DialogWeaver.KEY, null);
            display.setData(DialogWeaver.OPEN_KEY, null);
            if (ownDisplay) {
                display.dispose();
            }
        }
    }

    /**
     * Without an answer - no function, or a function, that answers
     * <code>null</code> - the changed open() notes the dialog in the data
     * OPEN_KEY of the display, while open$native() runs, and sets the value
     * before back afterwards, also when open$native() throws; the exception
     * comes out as it is. A real dialog would show a window, so a probe with a
     * method open() is changed like the dialogs; it remembers the note, when
     * its own open() runs as open$native(). The same for an open(), that
     * returns an int like that of a MessageBox.
     */
    @Test
    public void testChangedOpenNotesTheDialog() throws Exception {

        Display display = Display.getCurrent();
        boolean ownDisplay = display == null;
        if (ownDisplay) {
            display = new Display();
        }
        try {
            String name = WovenOpenProbe.class.getName();
            assertNotes(display, defineChanged(name, DialogClassRewriter.rewrite(name, bytesOf(WovenOpenProbe.class.getClassLoader(), name))),
                "native"); //$NON-NLS-1$

            name = WovenIntOpenProbe.class.getName();
            assertNotes(display,
                defineChanged(name, DialogClassRewriter.rewrite(name, bytesOf(WovenIntOpenProbe.class.getClassLoader(), name), true)),
                Integer.valueOf(WovenIntOpenProbe.NATIVE));
        } finally {
            display.setData(DialogWeaver.KEY, null);
            display.setData(DialogWeaver.OPEN_KEY, null);
            if (ownDisplay) {
                display.dispose();
            }
        }
    }

    /**
     * Calls open() of a changed probe without an answer and with a function,
     * that answers <code>null</code>, with and without a note before, and
     * checks the note while open$native() runs and afterwards, also when it
     * throws.
     */
    private static void assertNotes(Display aDisplay, Class<?> aProbe, Object aNative) throws Exception {

        Field noted = aProbe.getField("noted"); //$NON-NLS-1$
        Field failing = aProbe.getField("failing"); //$NON-NLS-1$
        Object dialog = aProbe.getConstructor().newInstance();
        Function<Object, Object> noAnswer = aDialog -> null;

        for (Object function : new Object[] { null, noAnswer }) {
            for (Object before : new Object[] { MARKER, null }) {
                String text = aProbe.getSimpleName() + ", " + (function == null ? "no function" : "no answer") + ", note before " + before; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                aDisplay.setData(DialogWeaver.KEY, function);
                aDisplay.setData(DialogWeaver.OPEN_KEY, before);

                failing.setBoolean(null, false);
                noted.set(null, null);
                assertEquals(text, aNative, open(dialog));
                assertTrue(text + ": noted while open$native() runs", noted.get(null) == dialog); //$NON-NLS-1$
                assertTrue(text + ": the note after", aDisplay.getData(DialogWeaver.OPEN_KEY) == before); //$NON-NLS-1$

                failing.setBoolean(null, true);
                noted.set(null, null);
                try {
                    open(dialog);
                    fail(text + ": open$native() throws"); //$NON-NLS-1$
                } catch (InvocationTargetException e) {
                    assertEquals(text, IllegalStateException.class, e.getCause().getClass());
                    assertEquals(text, "open$native() failed", e.getCause().getMessage()); //$NON-NLS-1$
                }
                assertTrue(text + ": noted while open$native() runs, when it throws", noted.get(null) == dialog); //$NON-NLS-1$
                assertTrue(text + ": the note after the exception", aDisplay.getData(DialogWeaver.OPEN_KEY) == before); //$NON-NLS-1$
            }
        }
    }

    /**
     * A class, that was changed already, or one without open(), stays as it is:
     * the rebuild fails with a reason. A MessageBox needs an open(), that
     * returns an int.
     */
    @Test
    public void testRewriteChecksTheClass() throws Exception {
        String reason = rewriteFailure(DialogWeaver.FILE_DIALOG,
            DialogClassRewriter.rewrite(DialogWeaver.FILE_DIALOG, bytesOf(DialogWeaver.FILE_DIALOG)));
        assertEquals("org.eclipse.swt.widgets.FileDialog has a method open$native already", reason); //$NON-NLS-1$

        reason = rewriteFailure(DialogWeaver.DIRECTORY_DIALOG, bytesOf(Dialog.class.getName()));
        assertEquals("org.eclipse.swt.widgets.DirectoryDialog has no method String open()", reason); //$NON-NLS-1$

        // DirectoryDialog has no field fileNames, as FileDialog needs it.
        reason = rewriteFailure(DialogWeaver.FILE_DIALOG, bytesOf(DialogWeaver.DIRECTORY_DIALOG));
        assertEquals("org.eclipse.swt.widgets.FileDialog has no field String[] fileNames", reason); //$NON-NLS-1$

        reason = rewriteFailure(DialogWeaver.MESSAGE_BOX, DialogClassRewriter.rewrite(DialogWeaver.MESSAGE_BOX, bytesOf(DialogWeaver.MESSAGE_BOX)));
        assertEquals("org.eclipse.swt.widgets.MessageBox has a method open$native already", reason); //$NON-NLS-1$

        // The open() of a DirectoryDialog returns a String.
        reason = rewriteFailure(DialogWeaver.MESSAGE_BOX, bytesOf(DialogWeaver.DIRECTORY_DIALOG));
        assertEquals("org.eclipse.swt.widgets.MessageBox has no method int open()", reason); //$NON-NLS-1$
    }

    /**
     * The hook changes the class and remembers it; after the class linked, it
     * is woven. A class, that the hook did not see, was loaded before. Other
     * classes the hook leaves alone.
     */
    @Test
    public void testWeaveAndLink() throws Exception {
        DialogWeaver weaver = new DialogWeaver(DialogWeaverTest.class.getClassLoader());
        AtomicReference<byte[]> set = new AtomicReference<>();

        weaver.weave(woven(DialogWeaver.FILE_DIALOG, bytesOf(DialogWeaver.FILE_DIALOG), set));
        assertNotNull(set.get());
        assertEquals(DialogWeaver.State.Kind.CHANGED, weaver.getState(DialogWeaver.FILE_DIALOG).getKind());
        assertEquals("FileDialog is changed, but not linked yet", weaver.getState(DialogWeaver.FILE_DIALOG).getReason(DialogWeaver.FILE_DIALOG)); //$NON-NLS-1$

        weaver.link(DialogWeaver.FILE_DIALOG, Dialog.class.getClassLoader());
        assertTrue(weaver.getState(DialogWeaver.FILE_DIALOG).isWoven());
        assertNull(weaver.getState(DialogWeaver.FILE_DIALOG).getReason(DialogWeaver.FILE_DIALOG));

        weaver.link(DialogWeaver.DIRECTORY_DIALOG, Dialog.class.getClassLoader());
        assertEquals(DialogWeaver.State.ALREADY_LOADED, weaver.getState(DialogWeaver.DIRECTORY_DIALOG));
        assertEquals("DirectoryDialog was loaded, before iAgentBridge could change it", //$NON-NLS-1$
            weaver.getState(DialogWeaver.DIRECTORY_DIALOG).getReason(DialogWeaver.DIRECTORY_DIALOG));

        weaver.weave(woven(DialogWeaver.MESSAGE_BOX, bytesOf(DialogWeaver.MESSAGE_BOX), set));
        assertEquals(DialogWeaver.State.Kind.CHANGED, weaver.getState(DialogWeaver.MESSAGE_BOX).getKind());
        assertTrue("each class has a state of its own", weaver.getState(DialogWeaver.FILE_DIALOG).isWoven()); //$NON-NLS-1$

        set.set(null);
        weaver.weave(woven(Dialog.class.getName(), bytesOf(Dialog.class.getName()), set));
        assertNull(set.get());
    }

    /**
     * An exception of the rebuild leaves the class as it is and remembers the
     * reason: an exception of the hook would let the loading fail, and Equinox
     * would never call the hook again.
     */
    @Test
    public void testFailingWeaveLeavesTheClass() throws Exception {
        DialogWeaver weaver = new DialogWeaver(DialogWeaverTest.class.getClassLoader());
        AtomicReference<byte[]> set = new AtomicReference<>();

        weaver.weave(woven(DialogWeaver.DIRECTORY_DIALOG, bytesOf(Dialog.class.getName()), set));
        assertNull(set.get());
        DialogWeaver.State state = weaver.getState(DialogWeaver.DIRECTORY_DIALOG);
        assertEquals(DialogWeaver.State.Kind.FAILED, state.getKind());
        assertEquals(
            "changing DirectoryDialog failed: java.lang.IllegalStateException: org.eclipse.swt.widgets.DirectoryDialog has no method String open()", //$NON-NLS-1$
            state.getReason(DialogWeaver.DIRECTORY_DIALOG));

        weaver.weave(woven(DialogWeaver.FILE_DIALOG, new byte[] { 1, 2, 3 }, set));
        assertNull(set.get());
        assertEquals(DialogWeaver.State.Kind.FAILED, weaver.getState(DialogWeaver.FILE_DIALOG).getKind());

        // The linking keeps the failure.
        weaver.link(DialogWeaver.DIRECTORY_DIALOG, Dialog.class.getClassLoader());
        assertEquals(state, weaver.getState(DialogWeaver.DIRECTORY_DIALOG));
    }

    /**
     * A VerifyError, when the class is linked, makes it unusable: the state
     * says so, and ui_file_dialog refuses.
     */
    @Test
    public void testVerifyErrorAtTheLink() throws Exception {
        DialogWeaver weaver = new DialogWeaver(DialogWeaverTest.class.getClassLoader());
        weaver.weave(woven(DialogWeaver.FILE_DIALOG, bytesOf(DialogWeaver.FILE_DIALOG), new AtomicReference<>()));

        ClassLoader failing = new ClassLoader(null) {
            @Override
            protected Class<?> loadClass(String aName, boolean aResolve) throws ClassNotFoundException {
                throw new VerifyError("Expecting a stackmap frame at branch target 63"); //$NON-NLS-1$
            }
        };
        weaver.link(DialogWeaver.FILE_DIALOG, failing);

        DialogWeaver.State state = weaver.getState(DialogWeaver.FILE_DIALOG);
        assertEquals(DialogWeaver.State.Kind.FAILED, state.getKind());
        assertFalse(state.isWoven());
        assertEquals("FileDialog could not be loaded and linked: java.lang.VerifyError: Expecting a stackmap frame at branch target 63", //$NON-NLS-1$
            state.getReason(DialogWeaver.FILE_DIALOG));
    }

    /**
     * Without ASM nothing is registered, and the state names it.
     */
    @Test
    public void testWithoutAsm() {
        DialogWeaver weaver = new DialogWeaver(new URLClassLoader(new URL[0], null));
        List<Object> registered = new ArrayList<>();

        assertFalse(weaver.hasAsm());
        assertTrue(weaver.register(registered::add, Dialog.class.getClassLoader()));
        assertTrue(registered.isEmpty());
        assertEquals(DialogWeaver.State.NO_ASM, weaver.getState(DialogWeaver.FILE_DIALOG));
        assertEquals(DialogWeaver.State.NO_ASM, weaver.getState(DialogWeaver.DIRECTORY_DIALOG));
        assertEquals(DialogWeaver.State.NO_ASM, weaver.getState(DialogWeaver.MESSAGE_BOX));
        assertEquals("the bundle org.objectweb.asm is missing in the test instance", //$NON-NLS-1$
            weaver.getState(DialogWeaver.FILE_DIALOG).getReason(DialogWeaver.FILE_DIALOG));
    }

    /**
     * The hook is registered once per lifetime of the bundle, e.g. not again,
     * when the server restarts and creates the tools again. Here the classes of
     * SWT were loaded without the hook.
     */
    @Test
    public void testRegisteredOnce() {
        DialogWeaver weaver = new DialogWeaver(DialogWeaverTest.class.getClassLoader());
        List<Object> registered = new ArrayList<>();

        assertEquals(DialogWeaver.State.NOT_REGISTERED, weaver.getState(DialogWeaver.FILE_DIALOG));
        assertTrue(weaver.hasAsm());
        assertTrue(weaver.register(registered::add, Dialog.class.getClassLoader()));
        assertFalse(weaver.register(registered::add, Dialog.class.getClassLoader()));

        assertEquals(1, registered.size());
        assertTrue(registered.get(0) == weaver);
        assertEquals(DialogWeaver.State.ALREADY_LOADED, weaver.getState(DialogWeaver.FILE_DIALOG));
        assertEquals(DialogWeaver.State.ALREADY_LOADED, weaver.getState(DialogWeaver.DIRECTORY_DIALOG));
        assertEquals(DialogWeaver.State.ALREADY_LOADED, weaver.getState(DialogWeaver.MESSAGE_BOX));
        assertEquals("MessageBox was loaded, before iAgentBridge could change it", //$NON-NLS-1$
            weaver.getState(DialogWeaver.MESSAGE_BOX).getReason(DialogWeaver.MESSAGE_BOX));
    }

    /**
     * Outside of OSGi the weaver of the bundle registers nothing.
     */
    @Test
    public void testNoRegistrationOutsideOfOsgi() {
        assertFalse(DialogWeaver.get().register());
        assertEquals("only a test instance with -Diagentbridge.uiTools=true and the JUnit runner of the scripts answer dialogs", //$NON-NLS-1$
            DialogWeaver.State.NOT_REGISTERED.getReason(DialogWeaver.FILE_DIALOG));
    }

    /**
     * Returns a function, that remembers the dialog, that asks it, and the note
     * in OPEN_KEY at that moment, and gives the same answer every time.
     */
    private static Function<Object, Object> answer(List<Object> anAsked, List<Object> aNotes, String aResult, String[] aFileNames) {
        return aDialog -> {
            anAsked.add(aDialog);
            aNotes.add(Display.getCurrent().getData(DialogWeaver.OPEN_KEY));
            return new Object[] { aResult, aFileNames };
        };
    }

    private static Object open(Object aDialog) throws Exception {
        return aDialog.getClass().getMethod("open").invoke(aDialog); //$NON-NLS-1$
    }

    private static String[] fileNames(Object aDialog) throws Exception {
        Field field = aDialog.getClass().getDeclaredField("fileNames"); //$NON-NLS-1$
        field.setAccessible(true);
        return (String[])field.get(aDialog);
    }

    /**
     * Makes an object of a class without its constructor, with sun.misc.Unsafe,
     * which the JVMs of RDi 9.6, 9.8 and 9.9 have.
     */
    private static Object allocate(Class<?> aType) throws Exception {
        Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe"); //$NON-NLS-1$ //$NON-NLS-2$
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, aType); //$NON-NLS-1$
    }

    /**
     * Returns the reason, why the rebuild of a class fails.
     */
    private static String rewriteFailure(String aName, byte[] aBytes) {
        try {
            DialogClassRewriter.rewrite(aName, aBytes);
        } catch (IllegalStateException e) {
            return e.getMessage();
        }
        return null;
    }

    /**
     * Defines the changed class in a class loader, that defines only it and
     * leaves all other classes to the class loader of SWT, and links it.
     */
    private static Class<?> defineChanged(String aName, byte[] aBytes) throws Exception {

        ClassLoader swt = Dialog.class.getClassLoader();
        ClassLoader loader = new ClassLoader(swt) {
            @Override
            protected synchronized Class<?> loadClass(String aClass, boolean aResolve) throws ClassNotFoundException {
                if (!aName.equals(aClass)) {
                    return super.loadClass(aClass, aResolve);
                }
                Class<?> type = findLoadedClass(aClass);
                return type != null ? type : defineClass(aClass, aBytes, 0, aBytes.length);
            }
        };

        Class<?> type = loader.loadClass(aName);
        // Links the class: the JVM verifies it.
        type.getDeclaredMethods();
        assertTrue(aName, type.getClassLoader() == loader);

        return type;
    }

    /**
     * Returns the bytes of a class of SWT, through the class loader of SWT.
     */
    private static byte[] bytesOf(String aName) throws IOException {
        return bytesOf(Dialog.class.getClassLoader(), aName);
    }

    /**
     * Returns the bytes of a class through a class loader.
     */
    private static byte[] bytesOf(ClassLoader aLoader, String aName) throws IOException {

        try (InputStream in = aLoader.getResourceAsStream(aName.replace('.', '/') + ".class")) { //$NON-NLS-1$
            assertNotNull(aName, in);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        }
    }

    /**
     * Returns a class, that the hook gets, with its name and bytes; the bytes,
     * that the hook sets, go to the reference.
     */
    private static WovenClass woven(String aName, byte[] aBytes, AtomicReference<byte[]> aSet) {
        return (WovenClass)Proxy.newProxyInstance(DialogWeaverTest.class.getClassLoader(), new Class<?>[] { WovenClass.class },
            (aProxy, aMethod, anArguments) -> {
                switch (aMethod.getName()) {
                case "getClassName": //$NON-NLS-1$
                    return aName;
                case "getBytes": //$NON-NLS-1$
                    return aBytes.clone();
                case "setBytes": //$NON-NLS-1$
                    aSet.set((byte[])anArguments[0]);
                    return null;
                default:
                    throw new UnsupportedOperationException(aMethod.getName());
                }
            });
    }
}
