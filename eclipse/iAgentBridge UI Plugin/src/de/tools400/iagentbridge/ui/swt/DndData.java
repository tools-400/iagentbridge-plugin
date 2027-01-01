/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui.swt;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.dnd.TransferData;

/**
 * The data of a drag and drop, as the DropTarget of SWT reads it in Drop under
 * Windows: nativeToJava of the transfer of the target reads through the
 * IDataObject of the DragSource, whose GetData sends DragSetData - several
 * times, if it fails - and converts the data with javaToNative. So the target
 * gets the data, a copy, and the failures of the conversion like from SWT, for
 * every transfer; the data types of the events carry the IDataObject like in
 * DropTarget.setEventData(), so that a listener, that calls nativeToJava
 * itself, gets the data, too. DragSource.iDataObject, createCOMInterfaces and
 * releaseCOMInterfaces are private, the address of the COM object internal,
 * TransferData.pIDataObject exists under Windows only, and
 * Transfer.nativeToJava is protected: this class reaches them by reflection,
 * measured in the SWT of RDi 9.6, 9.8 and 9.9. The SWT of RDi 9.6 creates the
 * COM objects of a DragSource in its constructor and frees them, when it is
 * disposed; that of RDi 9.8 and 9.9 creates them in drag() and frees them after
 * the drag. A DragSource without them gets them for the drop and loses them
 * after it. Like the DropTarget from DragEnter to Drop, the drop holds a
 * reference of its own to the IDataObject (the internal wrapper IDataObject
 * with AddRef and Release), so that it lives on, when a listener disposes the
 * source during the drop. The reflection is checked once; if a later SWT
 * changes the classes, ui_drop reports the reason before it does anything. Used
 * in the UI thread only.
 */
final class DndData {

    private static final Field DATA_OBJECT;
    private static final Method CREATE;
    private static final Method RELEASE;
    private static final Method ADDRESS;
    private static final Field POINTER;
    private static final Method NATIVE_TO_JAVA;
    private static final Constructor<?> WRAPPER;
    private static final Method ADD_REF;
    private static final Method RELEASE_REF;
    private static final String FAILURE;

    static {
        Field dataObject = null;
        Method create = null;
        Method release = null;
        Method address = null;
        Field pointer = null;
        Method nativeToJava = null;
        Constructor<?> wrapper = null;
        Method addRef = null;
        Method releaseRef = null;
        String failure = null;
        try {
            dataObject = DragSource.class.getDeclaredField("iDataObject"); //$NON-NLS-1$
            create = DragSource.class.getDeclaredMethod("createCOMInterfaces"); //$NON-NLS-1$
            release = releaseMethod();
            address = dataObject.getType().getMethod("getAddress"); //$NON-NLS-1$
            pointer = TransferData.class.getField("pIDataObject"); //$NON-NLS-1$
            nativeToJava = Transfer.class.getDeclaredMethod("nativeToJava", TransferData.class); //$NON-NLS-1$
            Class<?> wrapperClass = Class.forName("org.eclipse.swt.internal.ole.win32.IDataObject", true, DragSource.class.getClassLoader()); //$NON-NLS-1$
            wrapper = wrapperClass.getConstructor(long.class);
            addRef = wrapperClass.getMethod("AddRef"); //$NON-NLS-1$
            releaseRef = wrapperClass.getMethod("Release"); //$NON-NLS-1$
            dataObject.setAccessible(true);
            create.setAccessible(true);
            if (release != null) {
                release.setAccessible(true);
            }
            nativeToJava.setAccessible(true);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failure = e.toString();
        }
        DATA_OBJECT = dataObject;
        CREATE = create;
        RELEASE = release;
        ADDRESS = address;
        POINTER = pointer;
        NATIVE_TO_JAVA = nativeToJava;
        WRAPPER = wrapper;
        ADD_REF = addRef;
        RELEASE_REF = releaseRef;
        FAILURE = failure;
    }

    private DndData() {
    }

    /**
     * Returns DragSource.releaseCOMInterfaces, which the SWT of RDi 9.6 does
     * not have: it frees the COM objects, when the DragSource is disposed.
     */
    private static Method releaseMethod() {
        try {
            return DragSource.class.getDeclaredMethod("releaseCOMInterfaces"); //$NON-NLS-1$
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Checks, that the data of a drop from a DragSource can be read in this
     * SWT.
     *
     * @param aDragSource - the DragSource
     * @throws ActionRejectedException if the reflection failed, or the
     *         DragSource has no COM objects, and this SWT cannot free them
     */
    static void check(DragSource aDragSource) throws ActionRejectedException {
        if (FAILURE != null) {
            throw new ActionRejectedException(DndEvents.unavailable(FAILURE));
        }
        if (dataObject(aDragSource) == null && RELEASE == null) {
            throw new ActionRejectedException(
                DndEvents.unavailable("the DragSource has no COM objects, and this SWT has no DragSource.releaseCOMInterfaces() to free them")); //$NON-NLS-1$
        }
    }

    /**
     * Gives the DragSource its COM objects, if it has none, like drag() does it
     * in the SWT of RDi 9.8 and 9.9.
     *
     * @param aDragSource - the DragSource
     * @return <code>true</code>, if they were created, and
     *         {@link #close(DragSource)} must free them after the drop
     */
    static boolean open(DragSource aDragSource) {
        if (dataObject(aDragSource) != null) {
            return false;
        }
        invoke(CREATE, aDragSource);
        return true;
    }

    /**
     * Frees the COM objects, that {@link #open(DragSource)} created, like
     * drag() does it after the drag.
     *
     * @param aDragSource - the DragSource
     */
    static void close(DragSource aDragSource) {
        if (!aDragSource.isDisposed()) {
            invoke(RELEASE, aDragSource);
        }
    }

    /**
     * Takes a reference of its own to the IDataObject of the DragSource and
     * gives it to the data types, like DropTarget.DragEnter() and
     * setEventData() do it for the data types of every event, so that a
     * listener, that calls nativeToJava itself, gets the data, also after a
     * listener disposed the source.
     *
     * @param aDragSource - the DragSource, with its COM objects
     * @param aTypes - the data types, that the events of the target get
     * @return the reference, that {@link #detach(Reference, TransferData[])}
     *         gives back
     */
    static Reference attach(DragSource aDragSource, TransferData[] aTypes) {
        try {
            long address = ((Long)ADDRESS.invoke(dataObject(aDragSource))).longValue();
            Object wrapper = WRAPPER.newInstance(Long.valueOf(address));
            ADD_REF.invoke(wrapper);
            Reference reference = new Reference(address, wrapper);
            for (TransferData type : aTypes) {
                POINTER.setLong(type, address);
            }
            return reference;
        } catch (InvocationTargetException e) {
            throw unwrap(e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Takes the IDataObject from the data types again and gives the reference
     * back, before the COM objects of the DragSource may be freed.
     *
     * @param aReference - the reference of
     *        {@link #attach(DragSource, TransferData[])}
     * @param aTypes - the data types
     */
    static void detach(Reference aReference, TransferData[] aTypes) {
        try {
            for (TransferData type : aTypes) {
                POINTER.setLong(type, 0);
            }
            RELEASE_REF.invoke(aReference.wrapper);
        } catch (InvocationTargetException e) {
            throw unwrap(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Reads the data like DropTarget.Drop(): nativeToJava of the transfer of
     * the target through the IDataObject, that the reference holds.
     *
     * @param aReference - the reference of
     *        {@link #attach(DragSource, TransferData[])}
     * @param aTransfer - the transfer of the target for the data type
     * @param aType - the data type
     * @return the data, or <code>null</code>, if the transfer got none
     * @throws RuntimeException the exception of the conversion or, in the SWT
     *         of RDi 9.6, of a listener of DragSetData, which SWT lets leave
     *         DropTarget.Drop
     */
    static Object read(Reference aReference, Transfer aTransfer, TransferData aType) {
        try {
            long before = POINTER.getLong(aType);
            POINTER.setLong(aType, aReference.address);
            try {
                return NATIVE_TO_JAVA.invoke(aTransfer, aType);
            } finally {
                POINTER.setLong(aType, before);
            }
        } catch (InvocationTargetException e) {
            throw unwrap(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object dataObject(DragSource aDragSource) {
        try {
            return DATA_OBJECT.get(aDragSource);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void invoke(Method aMethod, DragSource aDragSource) {
        try {
            aMethod.invoke(aDragSource);
        } catch (InvocationTargetException e) {
            throw unwrap(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static RuntimeException unwrap(InvocationTargetException anException) {
        Throwable cause = anException.getCause();
        if (cause instanceof RuntimeException) {
            return (RuntimeException)cause;
        }
        if (cause instanceof Error) {
            throw (Error)cause;
        }
        return new IllegalStateException(cause);
    }

    /**
     * A reference of the drop to the IDataObject of the DragSource: its address
     * and the wrapper, with which it was taken.
     */
    static final class Reference {

        private final long address;
        private final Object wrapper;

        private Reference(long anAddress, Object aWrapper) {
            address = anAddress;
            wrapper = aWrapper;
        }
    }
}
