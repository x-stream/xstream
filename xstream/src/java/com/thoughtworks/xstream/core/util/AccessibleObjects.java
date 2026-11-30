/*
 * Copyright (C) 2026 XStream Committers.
 * All rights reserved.
 *
 * The software in this package is published under the terms of the BSD
 * style license a copy of which has been included with this distribution in
 * the LICENSE.txt file.
 *
 * Created on 30. November 2026 by Jim Jerald Burton
 */
package com.thoughtworks.xstream.core.util;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import com.thoughtworks.xstream.core.JVM;


/**
 * Gives access to fields, methods and constructors that the module system denies to XStream.
 * <p>
 * Since Java 16 the packages of the Java runtime are no longer open for deep reflection, unless the JVM is started
 * with the matching <i>--add-opens</i> options. {@link AccessibleObject#setAccessible(boolean)} fails then for their
 * members with an InaccessibleObjectException and, since Java 26, {@link Field#set(Object, Object)} fails for their
 * final fields with an IllegalAccessException, even if the field has been made accessible. In these cases the access
 * is done with Burningwave Reflection (org.burningwave:reflection), if it is in the class path together with
 * ToolFactory JVM Driver (io.github.toolfactory:jvm-driver). Both libraries are optional and looked up by reflection.
 * Without them the original exception is thrown.
 * </p>
 *
 * @author Jim Jerald Burton
 * @since 1.4.22
 */
public class AccessibleObjects {

    /**
     * Makes a field, a method or a constructor accessible.
     *
     * @param accessibleObject the member
     * @throws SecurityException if a security manager denies the access
     * @throws RuntimeException if the member cannot be made accessible otherwise
     * @since 1.4.22
     */
    public static void setAccessible(final AccessibleObject accessibleObject) {
        try {
            accessibleObject.setAccessible(true);
        } catch (final SecurityException e) {
            throw e;
        } catch (final RuntimeException e) {
            // InaccessibleObjectException, the package is not open for XStream
            if (!BurningwaveReflection.setAccessible(accessibleObject)) {
                throw e;
            }
        }
    }

    /**
     * Sets the value of an accessible field.
     *
     * @param field the field
     * @param instance the object
     * @param value the new value
     * @throws IllegalAccessException if the field cannot be set
     * @since 1.4.22
     */
    public static void set(final Field field, final Object instance, final Object value)
            throws IllegalAccessException {
        try {
            field.set(instance, value);
        } catch (final IllegalAccessException e) {
            // since Java 26 a final field can be set only if its package is open for XStream
            final int modifiers = field.getModifiers();
            if (!Modifier.isFinal(modifiers)
                || Modifier.isStatic(modifiers)
                || !BurningwaveReflection.setFieldValue(field, instance, value)) {
                throw e;
            }
        }
    }

    /**
     * Burningwave Reflection, looked up when it is needed for the first time.
     */
    private static class BurningwaveReflection {
        private static final Object facade;
        private static final Method setAccessible;
        private static final Method setFieldValue;

        static {
            Object instance = null;
            Method accessibleSetter = null;
            Method valueSetter = null;
            final Class type = JVM.loadClassForName("org.burningwave.reflection.Facade");
            if (type != null) {
                try {
                    final Object candidate = type.getField("INSTANCE").get(null);
                    // the driver is null without ToolFactory JVM Driver
                    if (type.getMethod("getDriver", (Class[])null).invoke(candidate, (Object[])null) != null) {
                        accessibleSetter = type.getMethod("setAccessible", new Class[]{
                            AccessibleObject.class, boolean.class});
                        valueSetter = type.getMethod("setFieldValue", new Class[]{
                            Object.class, Field.class, Object.class});
                        instance = candidate;
                    }
                } catch (final Exception e) {
                    // not usable
                } catch (final LinkageError e) {
                    // not usable
                }
            }
            facade = instance;
            setAccessible = accessibleSetter;
            setFieldValue = valueSetter;
        }

        static boolean setAccessible(final AccessibleObject accessibleObject) {
            return invoke(setAccessible, new Object[]{accessibleObject, Boolean.TRUE});
        }

        static boolean setFieldValue(final Field field, final Object instance, final Object value) {
            return invoke(setFieldValue, new Object[]{instance, field, value});
        }

        private static boolean invoke(final Method method, final Object[] args) {
            if (facade == null) {
                return false;
            }
            try {
                method.invoke(facade, args);
                return true;
            } catch (final Exception e) {
                return false;
            }
        }
    }
}
