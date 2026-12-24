package com.murthinext.ae2pr.integration.gtceu;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.jetbrains.annotations.Nullable;

final class GtceuReflection {

    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();

    private GtceuReflection() {}

    @Nullable
    static Class<?> findClass(String name) {
        try {
            return Class.forName(name, false, GtceuReflection.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            return null;
        }
    }

    @Nullable
    static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            Method method = owner.getMethod(name, parameters);
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException exception) {
            return findDeclaredMethod(owner, name, parameters);
        }
    }

    @Nullable
    static Method findDeclaredMethod(Class<?> owner, String name, Class<?>... parameters) {
        for (Class<?> current = owner; current != null; current = current.getSuperclass()) {
            try {
                Method method = current.getDeclaredMethod(name, parameters);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                // 继续向上查找父类
            }
        }
        return null;
    }

    @Nullable
    static Field findField(Class<?> owner, String name) {
        for (Class<?> current = owner; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // 继续向上查找父类
            }
        }
        return null;
    }

    @Nullable
    static MethodHandle unreflect(@Nullable Method method) {
        if (method == null) {
            return null;
        }
        try {
            return LOOKUP.unreflect(method);
        } catch (IllegalAccessException exception) {
            return null;
        }
    }

    @Nullable
    static MethodHandle unreflectGetter(@Nullable Field field) {
        if (field == null) {
            return null;
        }
        try {
            return LOOKUP.unreflectGetter(field);
        } catch (IllegalAccessException exception) {
            return null;
        }
    }

    @Nullable
    static Member memberOf(@Nullable Field field) {
        if (field == null) {
            return null;
        }
        MethodHandle handle = unreflectGetter(field);
        if (handle != null) {
            return target -> invokeHandle(handle, target);
        }
        return field::get;
    }

    @Nullable
    static Member findMember(Class<?> owner, String methodName, String fieldName) {
        Method method = findMethod(owner, methodName);
        if (method != null) {
            MethodHandle handle = unreflect(method);
            if (handle != null) {
                return target -> invokeHandle(handle, target);
            }
            return method::invoke;
        }
        return memberOf(findField(owner, fieldName));
    }

    @Nullable
    static Object invokeHandle(MethodHandle handle, Object target) throws ReflectiveOperationException {
        try {
            return handle.invoke(target);
        } catch (Error | RuntimeException exception) {
            throw exception;
        } catch (Throwable throwable) {
            throw new InvocationTargetException(throwable);
        }
    }

    @FunctionalInterface
    interface Member {
        @Nullable
        Object read(Object target) throws ReflectiveOperationException;
    }
}
