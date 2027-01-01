/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import org.eclipse.swt.widgets.Display;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.hooks.weaving.WeavingHook;
import org.osgi.framework.hooks.weaving.WovenClass;

/**
 * Lets the test instance and the JUnit runner of the scripts answer the file
 * and directory dialogs and the message boxes of SWT without showing them: a
 * weaving hook of OSGi, with which {@link DialogClassRewriter} renames open()
 * of FileDialog, DirectoryDialog and MessageBox to open$native() and adds a new
 * open(), that first asks the function in the data {@link #KEY} of the display
 * for a prepared answer; without one it notes the dialog in the data
 * {@link #OPEN_KEY}, while the native dialog is open, so that NativeDialogs
 * finds it. The Java side of the three classes is the same in the SWT of RDi
 * 9.6, 9.8 and 9.9. Each class has a state of its own: e.g. a MessageBox, that
 * was loaded before, does not stop ui_file_dialog.
 * <p>
 * The hook is registered once per lifetime of the bundle, and the registration
 * ends with the bundle. Right after it, the three classes are loaded and
 * linked, so that the JVM verifies them now and a failure has a reason. A
 * class, that was loaded before, the hook never sees. An exception of the hook
 * would let the loading of the class fail, and Equinox would never call the
 * hook again: so {@link #weave(WovenClass)} catches every Throwable and leaves
 * the class as it is. A class, whose linking fails, stays unusable until the
 * restart.
 * <p>
 * This class has no types of ASM in its fields and signatures:
 * org.objectweb.asm is imported optionally, and DialogClassRewriter is loaded
 * only after the check, that ASM is wired. The state of the classes is written
 * by the thread, that loads them, and read by the tool in the thread of the
 * server or of the test: it is a ConcurrentHashMap.
 */
public final class DialogWeaver implements WeavingHook {

    public static final String FILE_DIALOG = "org.eclipse.swt.widgets.FileDialog"; //$NON-NLS-1$

    public static final String DIRECTORY_DIALOG = "org.eclipse.swt.widgets.DirectoryDialog"; //$NON-NLS-1$

    public static final String MESSAGE_BOX = "org.eclipse.swt.widgets.MessageBox"; //$NON-NLS-1$

    /** The classes, that the hook changes */
    private static final String[] CLASSES = { FILE_DIALOG, DIRECTORY_DIALOG, MESSAGE_BOX };

    /**
     * Key of the data of the display, whose value, a Function, answers the
     * dialogs: it gets the dialog and returns <code>null</code> for the real
     * dialog, for a FileDialog or a DirectoryDialog an Object[] {what open()
     * returns, the file names}, for a MessageBox an Integer, the button, that
     * open() returns.
     */
    public static final String KEY = "de.tools400.iagentbridge.dialogAnswers"; //$NON-NLS-1$

    /**
     * Key of the data of the display, whose value is the FileDialog,
     * DirectoryDialog or MessageBox, that is open as a native dialog: the
     * changed open() sets it, while open$native() runs, and sets the value
     * before back afterwards. SWT registers a primary modal dialog, e.g. one
     * with SWT.SHEET, not with Display.setModalDialog(), and a DirectoryDialog
     * of the SWT of RDi 9.8 and 9.9 never.
     */
    public static final String OPEN_KEY = "de.tools400.iagentbridge.openDialog"; //$NON-NLS-1$

    private static final String ASM_CLASS = "org.objectweb.asm.ClassReader"; //$NON-NLS-1$

    private static final DialogWeaver INSTANCE = new DialogWeaver(DialogWeaver.class.getClassLoader());

    private final ClassLoader loader;
    private final AtomicBoolean registered = new AtomicBoolean();
    private final Map<String, State> states = new ConcurrentHashMap<>();

    /**
     * Creates a weaver.
     *
     * @param aLoader - the class loader, through which ASM is checked
     */
    DialogWeaver(ClassLoader aLoader) {
        loader = aLoader;
    }

    /**
     * Returns the weaver of this bundle.
     *
     * @return weaver
     */
    public static DialogWeaver get() {
        return INSTANCE;
    }

    /**
     * Registers the hook for the bundle of the UI plug-in, unless it is
     * registered already, and loads and links FileDialog, DirectoryDialog and
     * MessageBox. The test instance calls it, when it creates the UI tools, the
     * JUnit runner of the scripts with its first player. Outside of OSGi, e.g.
     * in a unit test, nothing is registered.
     *
     * @return <code>true</code>, if this call registered the hook
     */
    public boolean register() {

        Bundle bundle;
        try {
            bundle = FrameworkUtil.getBundle(DialogWeaver.class);
        } catch (SecurityException | LinkageError e) {
            // Outside of OSGi the classes of OSGi may come from jars with
            // other signers.
            return false;
        }
        BundleContext context = bundle == null ? null : bundle.getBundleContext();
        if (context == null) {
            return false;
        }

        return register(aHook -> context.registerService(WeavingHook.class, aHook, null), Display.class.getClassLoader());
    }

    /**
     * Registers the hook once, unless ASM is missing, and loads and links the
     * three classes through the class loader of SWT.
     *
     * @param aRegistration - registers the hook
     * @param aSwtLoader - the class loader of SWT
     * @return <code>true</code>, if this call registered the hook, or found,
     *         that ASM is missing
     */
    boolean register(Consumer<WeavingHook> aRegistration, ClassLoader aSwtLoader) {

        if (!registered.compareAndSet(false, true)) {
            return false;
        }

        if (!hasAsm()) {
            for (String name : CLASSES) {
                states.put(name, State.NO_ASM);
            }
            return true;
        }

        aRegistration.accept(this);
        for (String name : CLASSES) {
            link(name, aSwtLoader);
        }

        return true;
    }

    /**
     * Returns whether ASM is wired to the bundle.
     *
     * @return <code>true</code>, if its ClassReader can be loaded
     */
    boolean hasAsm() {
        try {
            Class.forName(ASM_CLASS, false, loader);
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /**
     * Loads and links a class, so that the JVM verifies it: a class, that the
     * hook did not see, was loaded before; one, whose linking fails, stays
     * unusable.
     *
     * @param aName - name of the class
     * @param aLoader - the class loader of SWT
     */
    void link(String aName, ClassLoader aLoader) {

        try {
            Class.forName(aName, false, aLoader).getDeclaredMethods();
        } catch (ClassNotFoundException | LinkageError e) {
            states.put(aName, State.failed(simpleName(aName) + " could not be loaded and linked: " + e)); //$NON-NLS-1$
            return;
        }

        State state = states.get(aName);
        if (state == null) {
            states.put(aName, State.ALREADY_LOADED);
        } else if (state.getKind() == State.Kind.CHANGED) {
            states.put(aName, State.WOVEN);
        }
    }

    @Override
    public void weave(WovenClass aClass) {

        String name = aClass.getClassName();
        if (!FILE_DIALOG.equals(name) && !DIRECTORY_DIALOG.equals(name) && !MESSAGE_BOX.equals(name)) {
            return;
        }

        try {
            aClass.setBytes(transform(name, aClass.getBytes()));
            states.put(name, State.CHANGED);
        } catch (Throwable e) {
            states.put(name, State.failed("changing " + simpleName(name) + " failed: " + e)); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    /**
     * Returns the changed bytes of a class, or throws, if it cannot be changed.
     *
     * @param aName - name of the class
     * @param aBytes - the bytes, that SWT has
     * @return the changed bytes
     * @throws IllegalStateException if the class lacks a method or a field
     */
    byte[] transform(String aName, byte[] aBytes) {
        return DialogClassRewriter.rewrite(aName, aBytes);
    }

    /**
     * Returns the state of a class.
     *
     * @param aName - {@link #FILE_DIALOG}, {@link #DIRECTORY_DIALOG} or
     *        {@link #MESSAGE_BOX}
     * @return the state; {@link State#NOT_REGISTERED}, before the hook was
     *         registered
     */
    public State getState(String aName) {
        State state = states.get(aName);
        return state == null ? State.NOT_REGISTERED : state;
    }

    private static String simpleName(String aName) {
        return aName.substring(aName.lastIndexOf('.') + 1);
    }

    /**
     * The state of a class: whether its open() asks for a prepared answer, and
     * if not, why.
     */
    public static final class State {

        /** The hook is not registered */
        public static final State NOT_REGISTERED = new State(Kind.NOT_REGISTERED, null);

        /** ASM is missing */
        public static final State NO_ASM = new State(Kind.NO_ASM, null);

        /** The class was loaded before the hook was registered */
        public static final State ALREADY_LOADED = new State(Kind.ALREADY_LOADED, null);

        /** The hook changed the class, but it is not linked yet */
        static final State CHANGED = new State(Kind.CHANGED, null);

        /** The class is changed and linked */
        public static final State WOVEN = new State(Kind.WOVEN, null);

        private final Kind kind;
        private final String reason;

        private State(Kind aKind, String aReason) {
            kind = aKind;
            reason = aReason;
        }

        /**
         * Returns the state of a class, that could not be changed or linked.
         *
         * @param aReason - the reason
         * @return state
         */
        static State failed(String aReason) {
            return new State(Kind.FAILED, aReason);
        }

        public Kind getKind() {
            return kind;
        }

        /**
         * Returns whether the open() of the class asks for a prepared answer.
         *
         * @return <code>true</code>, if it is changed and linked
         */
        public boolean isWoven() {
            return kind == Kind.WOVEN;
        }

        /**
         * Returns why the class does not ask for a prepared answer.
         *
         * @param aName - name of the class
         * @return text without a period, or <code>null</code>, if it is woven
         */
        public String getReason(String aName) {
            switch (kind) {
            case WOVEN:
                return null;
            case NOT_REGISTERED:
                return "only a test instance with -Diagentbridge.uiTools=true and the JUnit runner of the scripts answer dialogs"; //$NON-NLS-1$
            case NO_ASM:
                return "the bundle org.objectweb.asm is missing in the test instance"; //$NON-NLS-1$
            case ALREADY_LOADED:
                return simpleName(aName) + " was loaded, before iAgentBridge could change it"; //$NON-NLS-1$
            case CHANGED:
                return simpleName(aName) + " is changed, but not linked yet"; //$NON-NLS-1$
            default:
                return reason;
            }
        }

        /**
         * The kinds of the states.
         */
        public enum Kind {
            NOT_REGISTERED,
            NO_ASM,
            ALREADY_LOADED,
            CHANGED,
            WOVEN,
            FAILED
        }
    }
}
