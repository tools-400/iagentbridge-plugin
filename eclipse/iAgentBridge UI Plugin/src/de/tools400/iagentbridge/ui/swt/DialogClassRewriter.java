/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Changes FileDialog and DirectoryDialog of SWT with ASM, for
 * {@link DialogWeaver}: the method open() is renamed to open$native(), as it
 * is, with its body and its frames, and a new open() is added:
 *
 * <pre>
 * public String open() {
 *     Display display = Display.getCurrent();
 *     if (display != null) {
 *         Object function = display.getData(KEY);
 *         if (function instanceof Function) {
 *             Object answer = ((Function)function).apply(this);
 *             if (answer != null) {
 *                 Object[] values = (Object[])answer;
 *                 fileNames = (String[])values[1]; // FileDialog only
 *                 return (String)values[0];
 *             }
 *         }
 *         Object before = display.getData(OPEN_KEY);
 *         display.setData(OPEN_KEY, this);
 *         try {
 *             return open$native();
 *         } finally {
 *             display.setData(OPEN_KEY, before);
 *         }
 *     }
 *     return open$native();
 * }
 * </pre>
 *
 * So SWT depends on no package of iAgentBridge, only on the JDK and on itself.
 * The note in OPEN_KEY lets NativeDialogs find a native dialog, that SWT does
 * not register; a dialog, that opens in the event loop of another one, ends
 * before it, so the value before is set back. The ClassWriter does not compute
 * the frames; the frames at the targets of the jumps and at the handler of the
 * new method are written explicitly. The API of ASM 5 is used, the version of
 * RDi 9.6; RDi 9.8 and 9.9 have ASM 9.2 and 9.9.1. Loaded only after
 * DialogWeaver found ASM.
 */
final class DialogClassRewriter {

    private static final String OPEN = "open"; //$NON-NLS-1$
    private static final String OPEN_NATIVE = "open$native"; //$NON-NLS-1$
    private static final String STRING_RESULT = "()Ljava/lang/String;"; //$NON-NLS-1$
    private static final String FILE_NAMES = "fileNames"; //$NON-NLS-1$
    private static final String STRINGS = "[Ljava/lang/String;"; //$NON-NLS-1$
    private static final String DISPLAY = "org/eclipse/swt/widgets/Display"; //$NON-NLS-1$
    private static final String FUNCTION = "java/util/function/Function"; //$NON-NLS-1$
    private static final String OBJECT = "java/lang/Object"; //$NON-NLS-1$
    private static final String THROWABLE = "java/lang/Throwable"; //$NON-NLS-1$
    private static final String GET_DATA = "getData"; //$NON-NLS-1$
    private static final String GET_DATA_DESCRIPTOR = "(Ljava/lang/String;)Ljava/lang/Object;"; //$NON-NLS-1$

    private DialogClassRewriter() {
    }

    /**
     * Changes a class.
     *
     * @param aName - {@link DialogWeaver#FILE_DIALOG} or
     *        {@link DialogWeaver#DIRECTORY_DIALOG}
     * @param aBytes - the bytes of the class
     * @return the changed bytes
     * @throws IllegalStateException if the class has no method open(), that
     *         returns a String, has already a method open$native(), or, as a
     *         FileDialog, has no field fileNames
     */
    static byte[] rewrite(String aName, byte[] aBytes) {

        String owner = aName.replace('.', '/');
        boolean fileDialog = DialogWeaver.FILE_DIALOG.equals(aName);
        ClassReader reader = new ClassReader(aBytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        Visitor visitor = new Visitor(writer, owner, fileDialog);
        reader.accept(visitor, 0);

        return writer.toByteArray();
    }

    /**
     * Renames open() and adds the new one at the end, after it checked the
     * members, that it needs.
     */
    private static final class Visitor extends ClassVisitor {

        private final String owner;
        private final boolean fileDialog;
        private boolean open;
        private boolean openNative;
        private boolean fileNames;

        Visitor(ClassVisitor aWriter, String anOwner, boolean aFileDialog) {
            super(Opcodes.ASM5, aWriter);
            owner = anOwner;
            fileDialog = aFileDialog;
        }

        @Override
        public FieldVisitor visitField(int anAccess, String aName, String aDescriptor, String aSignature, Object aValue) {
            if (FILE_NAMES.equals(aName) && STRINGS.equals(aDescriptor) && (anAccess & Opcodes.ACC_STATIC) == 0) {
                fileNames = true;
            }
            return super.visitField(anAccess, aName, aDescriptor, aSignature, aValue);
        }

        @Override
        public MethodVisitor visitMethod(int anAccess, String aName, String aDescriptor, String aSignature, String[] anExceptions) {
            if (OPEN_NATIVE.equals(aName)) {
                openNative = true;
            }
            if (OPEN.equals(aName) && STRING_RESULT.equals(aDescriptor) && (anAccess & Opcodes.ACC_STATIC) == 0) {
                open = true;
                return super.visitMethod(anAccess, OPEN_NATIVE, aDescriptor, aSignature, anExceptions);
            }
            return super.visitMethod(anAccess, aName, aDescriptor, aSignature, anExceptions);
        }

        @Override
        public void visitEnd() {
            String name = owner.replace('/', '.');
            if (!open) {
                throw new IllegalStateException(name + " has no method String open()"); //$NON-NLS-1$
            }
            if (openNative) {
                throw new IllegalStateException(name + " has a method " + OPEN_NATIVE + " already"); //$NON-NLS-1$ //$NON-NLS-2$
            }
            if (fileDialog && !fileNames) {
                throw new IllegalStateException(name + " has no field String[] " + FILE_NAMES); //$NON-NLS-1$
            }
            writeOpen(super.visitMethod(Opcodes.ACC_PUBLIC, OPEN, STRING_RESULT, null, null));
            super.visitEnd();
        }

        /**
         * Writes the new open(): locals 0 this, 1 display, 2 function, 3
         * answer, 4 values, 5 the note before, 6 the result or the exception of
         * open$native().
         */
        private void writeOpen(MethodVisitor aMethod) {

            Label noDisplay = new Label();
            Label noAnswer = new Label();
            Label nativeStart = new Label();
            Label nativeEnd = new Label();
            Label nativeFailed = new Label();
            aMethod.visitCode();
            // ASM 5 wants the block before its labels are visited.
            aMethod.visitTryCatchBlock(nativeStart, nativeEnd, nativeFailed, null);
            aMethod.visitMethodInsn(Opcodes.INVOKESTATIC, DISPLAY, "getCurrent", "()L" + DISPLAY + ";", false); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            aMethod.visitVarInsn(Opcodes.ASTORE, 1);
            aMethod.visitVarInsn(Opcodes.ALOAD, 1);
            aMethod.visitJumpInsn(Opcodes.IFNULL, noDisplay);
            aMethod.visitVarInsn(Opcodes.ALOAD, 1);
            aMethod.visitLdcInsn(DialogWeaver.KEY);
            aMethod.visitMethodInsn(Opcodes.INVOKEVIRTUAL, DISPLAY, GET_DATA, GET_DATA_DESCRIPTOR, false);
            aMethod.visitVarInsn(Opcodes.ASTORE, 2);
            aMethod.visitVarInsn(Opcodes.ALOAD, 2);
            aMethod.visitTypeInsn(Opcodes.INSTANCEOF, FUNCTION);
            aMethod.visitJumpInsn(Opcodes.IFEQ, noAnswer);
            aMethod.visitVarInsn(Opcodes.ALOAD, 2);
            aMethod.visitTypeInsn(Opcodes.CHECKCAST, FUNCTION);
            aMethod.visitVarInsn(Opcodes.ALOAD, 0);
            aMethod.visitMethodInsn(Opcodes.INVOKEINTERFACE, FUNCTION, "apply", "(Ljava/lang/Object;)Ljava/lang/Object;", true); //$NON-NLS-1$ //$NON-NLS-2$
            aMethod.visitVarInsn(Opcodes.ASTORE, 3);
            aMethod.visitVarInsn(Opcodes.ALOAD, 3);
            aMethod.visitJumpInsn(Opcodes.IFNULL, noAnswer);
            aMethod.visitVarInsn(Opcodes.ALOAD, 3);
            aMethod.visitTypeInsn(Opcodes.CHECKCAST, "[Ljava/lang/Object;"); //$NON-NLS-1$
            aMethod.visitVarInsn(Opcodes.ASTORE, 4);
            if (fileDialog) {
                aMethod.visitVarInsn(Opcodes.ALOAD, 0);
                aMethod.visitVarInsn(Opcodes.ALOAD, 4);
                aMethod.visitInsn(Opcodes.ICONST_1);
                aMethod.visitInsn(Opcodes.AALOAD);
                aMethod.visitTypeInsn(Opcodes.CHECKCAST, STRINGS);
                aMethod.visitFieldInsn(Opcodes.PUTFIELD, owner, FILE_NAMES, STRINGS);
            }
            aMethod.visitVarInsn(Opcodes.ALOAD, 4);
            aMethod.visitInsn(Opcodes.ICONST_0);
            aMethod.visitInsn(Opcodes.AALOAD);
            aMethod.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String"); //$NON-NLS-1$
            aMethod.visitInsn(Opcodes.ARETURN);

            // No function or no answer: the real dialog, noted while it is
            // open. 'this' and the display are the locals, whose types both
            // ways share.
            aMethod.visitLabel(noAnswer);
            aMethod.visitFrame(Opcodes.F_FULL, 2, new Object[] { owner, DISPLAY }, 0, new Object[0]);
            aMethod.visitVarInsn(Opcodes.ALOAD, 1);
            aMethod.visitLdcInsn(DialogWeaver.OPEN_KEY);
            aMethod.visitMethodInsn(Opcodes.INVOKEVIRTUAL, DISPLAY, GET_DATA, GET_DATA_DESCRIPTOR, false);
            aMethod.visitVarInsn(Opcodes.ASTORE, 5);
            writeNote(aMethod, 0);
            aMethod.visitLabel(nativeStart);
            aMethod.visitVarInsn(Opcodes.ALOAD, 0);
            aMethod.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, OPEN_NATIVE, STRING_RESULT, false);
            aMethod.visitVarInsn(Opcodes.ASTORE, 6);
            aMethod.visitLabel(nativeEnd);
            writeNote(aMethod, 5);
            aMethod.visitVarInsn(Opcodes.ALOAD, 6);
            aMethod.visitInsn(Opcodes.ARETURN);

            // open$native() failed: the note before is set back, and the
            // exception is thrown again. The locals 2 to 4 are not set on
            // every way to it.
            aMethod.visitLabel(nativeFailed);
            aMethod.visitFrame(Opcodes.F_FULL, 6, new Object[] { owner, DISPLAY, Opcodes.TOP, Opcodes.TOP, Opcodes.TOP, OBJECT }, 1,
                new Object[] { THROWABLE });
            aMethod.visitVarInsn(Opcodes.ASTORE, 6);
            writeNote(aMethod, 5);
            aMethod.visitVarInsn(Opcodes.ALOAD, 6);
            aMethod.visitInsn(Opcodes.ATHROW);

            // No display: the real dialog without a note.
            aMethod.visitLabel(noDisplay);
            aMethod.visitFrame(Opcodes.F_FULL, 2, new Object[] { owner, DISPLAY }, 0, new Object[0]);
            aMethod.visitVarInsn(Opcodes.ALOAD, 0);
            aMethod.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, OPEN_NATIVE, STRING_RESULT, false);
            aMethod.visitInsn(Opcodes.ARETURN);
            aMethod.visitMaxs(3, 7);
            aMethod.visitEnd();
        }

        /**
         * Writes display.setData(OPEN_KEY, local): with the local 0 the dialog
         * itself, with 5 the note before.
         */
        private void writeNote(MethodVisitor aMethod, int aLocal) {
            aMethod.visitVarInsn(Opcodes.ALOAD, 1);
            aMethod.visitLdcInsn(DialogWeaver.OPEN_KEY);
            aMethod.visitVarInsn(Opcodes.ALOAD, aLocal);
            aMethod.visitMethodInsn(Opcodes.INVOKEVIRTUAL, DISPLAY, "setData", "(Ljava/lang/String;Ljava/lang/Object;)V", false); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }
}
