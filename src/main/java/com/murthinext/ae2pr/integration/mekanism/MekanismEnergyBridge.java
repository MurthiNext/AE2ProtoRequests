package com.murthinext.ae2pr.integration.mekanism;

import com.murthinext.ae2pr.ae2pr;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import org.jetbrains.annotations.Nullable;

final class MekanismEnergyBridge {

    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();

    private static volatile boolean initialized;
    private static volatile boolean failed;

    @Nullable
    private static Handles handles;

    private MekanismEnergyBridge() {}

    static boolean hasEnergyItem(ItemStack stack) {
        Handles current = handles();
        return current != null && resolveHandler(current, stack) != null;
    }

    static boolean canDrain(ItemStack stack) {
        Handles current = handles();
        if (current == null) {
            return false;
        }
        Object handler = resolveHandler(current, stack);
        if (handler == null) {
            return false;
        }
        try {
            return !collectPoweredContainers(current, handler).isEmpty();
        } catch (Throwable throwable) {
            failOnce("Failed to inspect Mekanism energy item " + stack.getItem(), throwable);
            return false;
        }
    }

    static boolean drain(ItemStack stack, double fraction, RandomSource random) {
        if (fraction <= 0.0D) {
            return false;
        }
        Handles current = handles();
        if (current == null) {
            return false;
        }
        Object handler = resolveHandler(current, stack);
        if (handler == null) {
            return false;
        }
        try {
            List<Integer> powered = collectPoweredContainers(current, handler);
            if (powered.isEmpty()) {
                return false;
            }
            int containerIndex = powered.get(random.nextInt(powered.size()));
            Object stored = current.getEnergy(handler, containerIndex);
            Object max = current.getMaxEnergy(handler, containerIndex);
            if (stored == null || max == null || current.isZero(stored) || current.isZero(max)) {
                return false;
            }

            Object drainAmount = computeDrainAmount(current, max, fraction);
            if (drainAmount == null || current.isZero(drainAmount)) {
                return false;
            }

            Object extractedInternal = current.tryExtractInternal(stack, containerIndex, drainAmount);
            if (extractedInternal != null && !current.isZero(extractedInternal)) {
                return true;
            }

            Object extractedExternal = current.extractEnergy(handler, containerIndex, drainAmount);
            if (extractedExternal != null && !current.isZero(extractedExternal)) {
                return true;
            }

            // 部分 Mekanism 装备禁用外部抽取，兜底直接写入扣减后的电量
            Object remaining = current.greaterThan(stored, drainAmount)
                    ? current.subtract(stored, drainAmount)
                    : current.floatingZero;
            if (remaining != null) {
                current.setEnergy(handler, containerIndex, remaining);
                return true;
            }
            return false;
        } catch (Throwable throwable) {
            failOnce("Failed to drain Mekanism energy item " + stack.getItem(), throwable);
            return false;
        }
    }

    private static List<Integer> collectPoweredContainers(Handles current, Object handler) throws Throwable {
        int count = current.getContainerCount(handler);
        List<Integer> powered = new ArrayList<>(Math.max(1, count));
        for (int i = 0; i < count; i++) {
            Object stored = current.getEnergy(handler, i);
            Object max = current.getMaxEnergy(handler, i);
            if (stored != null && max != null && !current.isZero(stored) && !current.isZero(max)) {
                powered.add(i);
            }
        }
        return powered;
    }

    @Nullable
    private static Object computeDrainAmount(Handles current, Object max, double fraction) throws Throwable {
        Object base = current.copyFloating(max);
        Object scaled = current.multiply(base, fraction);
        if (scaled != null && !current.isZero(scaled)) {
            return scaled;
        }
        double maxDouble = current.doubleValue(max);
        if (maxDouble <= 0.0D) {
            return null;
        }
        return current.createFloating(Math.max(1.0D, maxDouble * fraction));
    }

    @Nullable
    private static Object resolveHandler(Handles current, ItemStack stack) {
        try {
            return stack.getCapability(current.strictEnergyCap).orElse(null);
        } catch (Throwable throwable) {
            failOnce("Failed to resolve Mekanism energy capability for " + stack.getItem(), throwable);
            return null;
        }
    }

    @Nullable
    private static Handles handles() {
        if (initialized) {
            return handles;
        }
        synchronized (MekanismEnergyBridge.class) {
            if (initialized) {
                return handles;
            }
            handles = createHandles();
            initialized = true;
            return handles;
        }
    }

    @Nullable
    private static Handles createHandles() {
        try {
            Class<?> capsClass = findClass("mekanism.common.capabilities.Capabilities");
            Class<?> handlerClass = findClass("mekanism.api.energy.IStrictEnergyHandler");
            Class<?> floatingClass = findClass("mekanism.api.math.FloatingLong");
            Class<?> floatingSupplierClass = findClass("mekanism.api.math.FloatingLongSupplier");
            Class<?> actionClass = findClass("mekanism.api.Action");

            if (capsClass == null || handlerClass == null || floatingClass == null || actionClass == null) {
                failOnce("Mekanism energy classes were not found; Mekanism energy integration disabled", null);
                return null;
            }

            Field capField = findField(capsClass, "STRICT_ENERGY");
            Object rawCap = capField != null ? capField.get(null) : null;
            if (!(rawCap instanceof Capability<?> strictEnergyCap)) {
                failOnce("Mekanism STRICT_ENERGY capability was not found; Mekanism energy integration disabled", null);
                return null;
            }

            Field executeField = findField(actionClass, "EXECUTE");
            Object executeAction = executeField != null ? executeField.get(null) : null;
            Field zeroField = findField(floatingClass, "ZERO");
            Object floatingZero = zeroField != null ? zeroField.get(null) : null;

            Method getContainerCount = findMethod(handlerClass, "getEnergyContainerCount");
            Method getEnergy = findMethod(handlerClass, "getEnergy", int.class);
            Method getMaxEnergy = findMethod(handlerClass, "getMaxEnergy", int.class);
            Method extractEnergy = findMethod(handlerClass, "extractEnergy", int.class, floatingClass, actionClass);
            Method setEnergy = findMethod(handlerClass, "setEnergy", int.class, floatingClass);

            Method isZero = findMethod(floatingClass, "isZero");
            Method doubleValue = findMethod(floatingClass, "doubleValue");
            Method createFloating = findMethod(floatingClass, "create", double.class);
            Method copyFloating = findMethod(floatingClass, "copy");
            Method multiply = findMethod(floatingClass, "multiply", double.class);
            Method subtract = findFloatingOp(floatingClass, floatingSupplierClass, "subtract");
            Method greaterThan = findFloatingOp(floatingClass, floatingSupplierClass, "greaterThan");

            if (executeAction == null
                    || floatingZero == null
                    || getContainerCount == null
                    || getEnergy == null
                    || getMaxEnergy == null
                    || extractEnergy == null
                    || setEnergy == null
                    || isZero == null
                    || doubleValue == null
                    || createFloating == null
                    || multiply == null
                    || subtract == null
                    || greaterThan == null) {
                failOnce("Mekanism energy methods were not found; Mekanism energy integration disabled", null);
                return null;
            }

            InternalContainerAccess internal = createInternalAccess(floatingClass, actionClass);

            return new Handles(
                    strictEnergyCap,
                    executeAction,
                    floatingZero,
                    getContainerCount,
                    unreflect(getContainerCount),
                    getEnergy,
                    unreflect(getEnergy),
                    getMaxEnergy,
                    unreflect(getMaxEnergy),
                    extractEnergy,
                    unreflect(extractEnergy),
                    setEnergy,
                    unreflect(setEnergy),
                    isZero,
                    unreflect(isZero),
                    doubleValue,
                    unreflect(doubleValue),
                    createFloating,
                    unreflect(createFloating),
                    copyFloating,
                    unreflect(copyFloating),
                    multiply,
                    unreflect(multiply),
                    subtract,
                    unreflect(subtract),
                    greaterThan,
                    unreflect(greaterThan),
                    internal);
        } catch (Throwable throwable) {
            failOnce("Failed to initialize Mekanism energy integration", throwable);
            return null;
        }
    }

    @Nullable
    private static InternalContainerAccess createInternalAccess(Class<?> floatingClass, Class<?> actionClass) {
        try {
            Class<?> storageUtilsClass = findClass("mekanism.common.util.StorageUtils");
            Class<?> containerClass = findClass("mekanism.api.energy.IEnergyContainer");
            Class<?> automationClass = findClass("mekanism.api.AutomationType");
            if (storageUtilsClass == null || containerClass == null || automationClass == null) {
                return null;
            }
            Field internalField = findField(automationClass, "INTERNAL");
            Object internalType = internalField != null ? internalField.get(null) : null;
            Method getContainer = findMethod(storageUtilsClass, "getEnergyContainer", ItemStack.class, int.class);
            Method extract = findMethod(containerClass, "extract", floatingClass, actionClass, automationClass);
            if (internalType == null || getContainer == null || extract == null) {
                return null;
            }
            return new InternalContainerAccess(
                    internalType, getContainer, unreflect(getContainer), extract, unreflect(extract));
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    private static Method findFloatingOp(
            Class<?> floatingClass, @Nullable Class<?> floatingSupplierClass, String name) {
        if (floatingSupplierClass != null) {
            Method method = findMethod(floatingClass, name, floatingSupplierClass);
            if (method != null) {
                return method;
            }
        }
        return findMethod(floatingClass, name, floatingClass);
    }

    @Nullable
    private static Class<?> findClass(String name) {
        try {
            return Class.forName(name, false, MekanismEnergyBridge.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            return null;
        }
    }

    @Nullable
    private static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            Method method = owner.getMethod(name, parameters);
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException exception) {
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
    }

    @Nullable
    private static Field findField(Class<?> owner, String name) {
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
    private static MethodHandle unreflect(@Nullable Method method) {
        if (method == null) {
            return null;
        }
        try {
            return LOOKUP.unreflect(method);
        } catch (IllegalAccessException exception) {
            return null;
        }
    }

    private static void failOnce(String message, @Nullable Throwable throwable) {
        if (failed) {
            return;
        }
        failed = true;
        if (throwable != null) {
            ae2pr.LOGGER.warn(message, throwable);
        } else {
            ae2pr.LOGGER.warn(message);
        }
    }

    private record InternalContainerAccess(
            Object internalAutomation,
            Method getContainerMethod,
            @Nullable MethodHandle getContainerHandle,
            Method extractMethod,
            @Nullable MethodHandle extractHandle) {}

    private record Handles(
            Capability<?> strictEnergyCap,
            Object executeAction,
            Object floatingZero,
            Method getContainerCountMethod,
            @Nullable MethodHandle getContainerCountHandle,
            Method getEnergyMethod,
            @Nullable MethodHandle getEnergyHandle,
            Method getMaxEnergyMethod,
            @Nullable MethodHandle getMaxEnergyHandle,
            Method extractEnergyMethod,
            @Nullable MethodHandle extractEnergyHandle,
            Method setEnergyMethod,
            @Nullable MethodHandle setEnergyHandle,
            Method isZeroMethod,
            @Nullable MethodHandle isZeroHandle,
            Method doubleValueMethod,
            @Nullable MethodHandle doubleValueHandle,
            Method createFloatingMethod,
            @Nullable MethodHandle createFloatingHandle,
            @Nullable Method copyFloatingMethod,
            @Nullable MethodHandle copyFloatingHandle,
            Method multiplyMethod,
            @Nullable MethodHandle multiplyHandle,
            Method subtractMethod,
            @Nullable MethodHandle subtractHandle,
            Method greaterThanMethod,
            @Nullable MethodHandle greaterThanHandle,
            @Nullable InternalContainerAccess internal) {

        int getContainerCount(Object handler) throws Throwable {
            Object value = getContainerCountHandle != null
                    ? getContainerCountHandle.invoke(handler)
                    : getContainerCountMethod.invoke(handler);
            return value instanceof Number number ? number.intValue() : 0;
        }

        @Nullable
        Object getEnergy(Object handler, int container) throws Throwable {
            return getEnergyHandle != null
                    ? getEnergyHandle.invoke(handler, container)
                    : getEnergyMethod.invoke(handler, container);
        }

        @Nullable
        Object getMaxEnergy(Object handler, int container) throws Throwable {
            return getMaxEnergyHandle != null
                    ? getMaxEnergyHandle.invoke(handler, container)
                    : getMaxEnergyMethod.invoke(handler, container);
        }

        @Nullable
        Object extractEnergy(Object handler, int container, Object amount) throws Throwable {
            return extractEnergyHandle != null
                    ? extractEnergyHandle.invoke(handler, container, amount, executeAction)
                    : extractEnergyMethod.invoke(handler, container, amount, executeAction);
        }

        void setEnergy(Object handler, int container, Object amount) throws Throwable {
            if (setEnergyHandle != null) {
                setEnergyHandle.invoke(handler, container, amount);
            } else {
                setEnergyMethod.invoke(handler, container, amount);
            }
        }

        @Nullable
        Object tryExtractInternal(ItemStack stack, int container, Object amount) throws Throwable {
            if (internal == null) {
                return null;
            }
            Object energyContainer = internal.getContainerHandle != null
                    ? internal.getContainerHandle.invoke(stack, container)
                    : internal.getContainerMethod.invoke(null, stack, container);
            if (energyContainer == null) {
                return null;
            }
            return internal.extractHandle != null
                    ? internal.extractHandle.invoke(energyContainer, amount, executeAction, internal.internalAutomation)
                    : internal.extractMethod.invoke(
                            energyContainer, amount, executeAction, internal.internalAutomation);
        }

        boolean isZero(Object floating) throws Throwable {
            Object value = isZeroHandle != null ? isZeroHandle.invoke(floating) : isZeroMethod.invoke(floating);
            return Boolean.TRUE.equals(value);
        }

        double doubleValue(Object floating) throws Throwable {
            Object value =
                    doubleValueHandle != null ? doubleValueHandle.invoke(floating) : doubleValueMethod.invoke(floating);
            return value instanceof Number number ? number.doubleValue() : 0.0D;
        }

        @Nullable
        Object createFloating(double value) throws Throwable {
            return createFloatingHandle != null
                    ? createFloatingHandle.invoke(value)
                    : createFloatingMethod.invoke(null, value);
        }

        Object copyFloating(Object floating) throws Throwable {
            if (copyFloatingHandle != null) {
                Object copied = copyFloatingHandle.invoke(floating);
                return copied != null ? copied : floating;
            }
            if (copyFloatingMethod != null) {
                Object copied = copyFloatingMethod.invoke(floating);
                return copied != null ? copied : floating;
            }
            return floating;
        }

        @Nullable
        Object multiply(Object floating, double factor) throws Throwable {
            return multiplyHandle != null
                    ? multiplyHandle.invoke(floating, factor)
                    : multiplyMethod.invoke(floating, factor);
        }

        @Nullable
        Object subtract(Object left, Object right) throws Throwable {
            Object copied = copyFloating(left);
            return subtractHandle != null
                    ? subtractHandle.invoke(copied, right)
                    : subtractMethod.invoke(copied, right);
        }

        boolean greaterThan(Object left, Object right) throws Throwable {
            Object value = greaterThanHandle != null
                    ? greaterThanHandle.invoke(left, right)
                    : greaterThanMethod.invoke(left, right);
            return Boolean.TRUE.equals(value);
        }
    }
}
