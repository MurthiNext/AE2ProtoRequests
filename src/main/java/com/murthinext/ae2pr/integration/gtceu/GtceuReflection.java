package com.murthinext.ae2pr.integration.gtceu;

import com.murthinext.ae2pr.api.util.ReflectionUtils;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.jetbrains.annotations.Nullable;

final class GtceuReflection {

    private GtceuReflection() {}

    @Nullable
    static Class<?> findClass(String name) {
        return ReflectionUtils.findClass(name, GtceuReflection.class.getClassLoader());
    }

    @Nullable
    static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
        return ReflectionUtils.findMethod(owner, name, parameters);
    }

    @Nullable
    static Method findDeclaredMethod(Class<?> owner, String name, Class<?>... parameters) {
        return ReflectionUtils.findDeclaredMethod(owner, name, parameters);
    }

    @Nullable
    static Field findField(Class<?> owner, String name) {
        return ReflectionUtils.findField(owner, name);
    }

    @Nullable
    static MethodHandle unreflect(@Nullable Method method) {
        return ReflectionUtils.unreflect(method);
    }

    @Nullable
    static MethodHandle unreflectGetter(@Nullable Field field) {
        return ReflectionUtils.unreflectGetter(field);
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
