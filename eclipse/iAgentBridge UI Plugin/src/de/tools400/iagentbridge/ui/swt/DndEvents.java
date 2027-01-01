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

import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.TransferData;
import org.eclipse.swt.widgets.Event;

/**
 * The events of a drag and drop: the listeners of a DragSource and of a
 * DropTarget cast the event to DNDEvent, whose class, constructor and fields
 * dataType, dataTypes, operations and feedback are package private, like
 * TransferData.sameType(), with which the DropTarget compares the data types.
 * This class reaches them by reflection, like SWTBot 3.1.0 does it; measured in
 * the SWT of RDi 9.6, 9.8 and 9.9. The reflection is checked once; if a later
 * SWT changes the class, ui_drop reports the reason before it does anything.
 * Used in the UI thread only.
 */
final class DndEvents {

    private static final String DND_EVENT = "org.eclipse.swt.dnd.DNDEvent"; //$NON-NLS-1$

    private static final Constructor<?> CONSTRUCTOR;
    private static final Field DATA_TYPE;
    private static final Field DATA_TYPES;
    private static final Field OPERATIONS;
    private static final Field FEEDBACK;
    private static final Method SAME_TYPE;
    private static final String FAILURE;

    static {
        Constructor<?> constructor = null;
        Field dataType = null;
        Field dataTypes = null;
        Field operations = null;
        Field feedback = null;
        Method sameType = null;
        String failure = null;
        try {
            Class<?> eventClass = Class.forName(DND_EVENT, true, DND.class.getClassLoader());
            constructor = eventClass.getDeclaredConstructor();
            dataType = eventClass.getDeclaredField("dataType"); //$NON-NLS-1$
            dataTypes = eventClass.getDeclaredField("dataTypes"); //$NON-NLS-1$
            operations = eventClass.getDeclaredField("operations"); //$NON-NLS-1$
            feedback = eventClass.getDeclaredField("feedback"); //$NON-NLS-1$
            sameType = TransferData.class.getDeclaredMethod("sameType", TransferData.class, TransferData.class); //$NON-NLS-1$
            constructor.setAccessible(true);
            for (Field field : new Field[] { dataType, dataTypes, operations, feedback }) {
                field.setAccessible(true);
            }
            sameType.setAccessible(true);
            if (!Event.class.isAssignableFrom(eventClass)) {
                failure = DND_EVENT + " is no Event"; //$NON-NLS-1$
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failure = e.toString();
        }
        CONSTRUCTOR = constructor;
        DATA_TYPE = dataType;
        DATA_TYPES = dataTypes;
        OPERATIONS = operations;
        FEEDBACK = feedback;
        SAME_TYPE = sameType;
        FAILURE = failure;
    }

    private DndEvents() {
    }

    /**
     * Checks, that the events of a drag and drop can be sent in this SWT.
     *
     * @throws ActionRejectedException if the reflection failed
     */
    static void check() throws ActionRejectedException {
        if (FAILURE != null) {
            throw new ActionRejectedException(unavailable(FAILURE));
        }
    }

    /**
     * Returns the text for an SWT, whose package private classes of drag and
     * drop have changed.
     *
     * @param aReason - the failure of the reflection
     * @return text
     */
    static String unavailable(String aReason) {
        return "ui_drop cannot send the events of a drag and drop in this SWT: " + aReason + ". Nothing was done."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns a new event of a drag and drop, with the time set.
     *
     * @return a DNDEvent
     */
    static Event create() {
        try {
            Event event = (Event)CONSTRUCTOR.newInstance();
            event.time = (int)System.currentTimeMillis();
            return event;
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static TransferData getDataType(Event anEvent) {
        return (TransferData)get(DATA_TYPE, anEvent);
    }

    static void setDataType(Event anEvent, TransferData aDataType) {
        set(DATA_TYPE, anEvent, aDataType);
    }

    static void setDataTypes(Event anEvent, TransferData[] aDataTypes) {
        set(DATA_TYPES, anEvent, aDataTypes);
    }

    static void setOperations(Event anEvent, int anOperations) {
        set(OPERATIONS, anEvent, Integer.valueOf(anOperations));
    }

    static void setFeedback(Event anEvent, int aFeedback) {
        set(FEEDBACK, anEvent, Integer.valueOf(aFeedback));
    }

    /**
     * Compares two data types, like the DropTarget does it.
     *
     * @param aType - a data type
     * @param anOther - another data type, or <code>null</code>
     * @return <code>true</code>, if both are of the same type
     */
    static boolean sameType(TransferData aType, TransferData anOther) {
        try {
            return ((Boolean)SAME_TYPE.invoke(null, aType, anOther)).booleanValue();
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object get(Field aField, Event anEvent) {
        try {
            return aField.get(anEvent);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Field aField, Event anEvent, Object aValue) {
        try {
            aField.set(anEvent, aValue);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
