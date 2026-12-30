package com.murthinext.ae2pr.api.util;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.jetbrains.annotations.Nullable;

public final class ReflectionUtils {

    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();

    private ReflectionUtils() {}

    @Nullable
    public static Class<?> findClass(String name) {
        return findClass(name, ReflectionUtils.class.getClassLoader());
    }

    @Nullable
    public static Class<?> findClass(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (ClassNotFoundException exception) {
            return null;
        }
    }

    @Nullable
    public static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            Method method = owner.getMethod(name, parameters);
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException exception) {
            return findDeclaredMethod(owner, name, parameters);
        }
    }

    @Nullable
    public static Method findDeclaredMethod(Class<?> owner, String name, Class<?>... parameters) {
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
    public static Field findField(Class<?> owner, String name) {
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
    public static MethodHandle unreflect(@Nullable Method method) {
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
    public static MethodHandle unreflectGetter(@Nullable Field field) {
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
    public static Member memberOf(@Nullable Field field) {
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
    public static Member findMember(Class<?> owner, String methodName, String fieldName) {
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

    public static Object invokeHandle(MethodHandle handle, Object target) throws ReflectiveOperationException {
        try {
            return handle.invoke(target);
        } catch (Error | RuntimeException exception) {
            throw exception;
        } catch (Throwable throwable) {
            throw new InvocationTargetException(throwable);
        }
    }

    @FunctionalInterface
    public interface Member {
        @Nullable
        Object read(Object target) throws ReflectiveOperationException;
    }
}
