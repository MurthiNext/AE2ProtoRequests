package com.murthinext.ae2pr.integration.gtceu;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.jetbrains.annotations.Nullable;

final class GtceuReflection {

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
    static Member findMember(Class<?> owner, String methodName, String fieldName) {
        Method method = findMethod(owner, methodName);
        if (method != null) {
            return target -> method.invoke(target);
        }
        Field field = findField(owner, fieldName);
        if (field != null) {
            return target -> field.get(target);
        }
        return null;
    }

    @FunctionalInterface
    interface Member {
        @Nullable
        Object read(Object target) throws ReflectiveOperationException;
    }
}
