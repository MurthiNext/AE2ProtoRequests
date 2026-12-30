package com.murthinext.ae2pr.integration.gtceu;

import com.murthinext.ae2pr.api.util.ReflectionUtils;
import com.murthinext.ae2pr.api.util.ReflectiveBridge;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

final class GtceuElectricBridge {

    private static final ReflectiveBridge<Handles> BRIDGE = new ReflectiveBridge<>(GtceuElectricBridge::createHandles);

    private GtceuElectricBridge() {}

    static boolean hasElectricItem(ItemStack stack) {
        return getElectricItem(stack) != null;
    }

    static boolean canDrain(ItemStack stack) {
        Handles current = BRIDGE.get();
        if (current == null) {
            return false;
        }
        Object electricItem = getElectricItem(current, stack);
        if (electricItem == null) {
            return false;
        }
        try {
            long charge = current.getCharge(electricItem);
            long maxCharge = current.getMaxCharge(electricItem);
            if (charge <= 0L || maxCharge <= 0L) {
                return false;
            }
            return current.discharge(electricItem, 1L, true) > 0L;
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to inspect GTCEu electric item " + stack.getItem(), throwable);
            return false;
        }
    }

    static boolean drain(ItemStack stack, double fraction) {
        if (fraction <= 0.0D) {
            return false;
        }
        Handles current = BRIDGE.get();
        if (current == null) {
            return false;
        }
        Object electricItem = getElectricItem(current, stack);
        if (electricItem == null) {
            return false;
        }
        try {
            long charge = current.getCharge(electricItem);
            long maxCharge = current.getMaxCharge(electricItem);
            if (charge <= 0L || maxCharge <= 0L) {
                return false;
            }
            long amount = Math.max(1L, (long) Math.ceil(maxCharge * fraction));
            return current.discharge(electricItem, amount, false) > 0L;
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to discharge GTCEu electric item " + stack.getItem(), throwable);
            return false;
        }
    }

    @Nullable
    private static Object getElectricItem(ItemStack stack) {
        Handles current = BRIDGE.get();
        if (current == null) {
            return null;
        }
        return getElectricItem(current, stack);
    }

    @Nullable
    private static Object getElectricItem(Handles current, ItemStack stack) {
        try {
            return current.getElectricItem(stack);
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to resolve GTCEu electric item capability for " + stack.getItem(), throwable);
            return null;
        }
    }

    @Nullable
    private static Handles createHandles() {
        try {
            Class<?> helperClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.capability.GTCapabilityHelper");
            Class<?> electricClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.capability.IElectricItem");
            if (helperClass == null || electricClass == null) {
                BRIDGE.failOnce("GTCEu electric item classes were not found; electric item integration disabled", null);
                return null;
            }

            Method getElectricItem = ReflectionUtils.findMethod(helperClass, "getElectricItem", ItemStack.class);
            Method getCharge = ReflectionUtils.findMethod(electricClass, "getCharge");
            Method getMaxCharge = ReflectionUtils.findMethod(electricClass, "getMaxCharge");
            Method discharge = ReflectionUtils.findMethod(
                    electricClass, "discharge", long.class, int.class, boolean.class, boolean.class, boolean.class);

            if (getElectricItem == null || getCharge == null || getMaxCharge == null || discharge == null) {
                BRIDGE.failOnce("GTCEu electric item methods were not found; electric item integration disabled", null);
                return null;
            }

            return new Handles(
                    getElectricItem,
                    ReflectionUtils.unreflect(getElectricItem),
                    getCharge,
                    ReflectionUtils.unreflect(getCharge),
                    getMaxCharge,
                    ReflectionUtils.unreflect(getMaxCharge),
                    discharge,
                    ReflectionUtils.unreflect(discharge));
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to initialize GTCEu electric item integration", throwable);
            return null;
        }
    }

    private record Handles(
            Method getElectricItemMethod,
            @Nullable MethodHandle getElectricItemHandle,
            Method getChargeMethod,
            @Nullable MethodHandle getChargeHandle,
            Method getMaxChargeMethod,
            @Nullable MethodHandle getMaxChargeHandle,
            Method dischargeMethod,
            @Nullable MethodHandle dischargeHandle) {

        @Nullable
        Object getElectricItem(ItemStack stack) throws Throwable {
            return getElectricItemHandle != null
                    ? getElectricItemHandle.invoke(stack)
                    : getElectricItemMethod.invoke(null, stack);
        }

        long getCharge(Object electricItem) throws Throwable {
            Object value = getChargeHandle != null
                    ? getChargeHandle.invoke(electricItem)
                    : getChargeMethod.invoke(electricItem);
            return value instanceof Number number ? number.longValue() : 0L;
        }

        long getMaxCharge(Object electricItem) throws Throwable {
            Object value = getMaxChargeHandle != null
                    ? getMaxChargeHandle.invoke(electricItem)
                    : getMaxChargeMethod.invoke(electricItem);
            return value instanceof Number number ? number.longValue() : 0L;
        }

        long discharge(Object electricItem, long amount, boolean simulate) throws Throwable {
            // externally = false 以兼容电动工具与能量护甲等非电池设备
            Object value = dischargeHandle != null
                    ? dischargeHandle.invoke(electricItem, amount, Integer.MAX_VALUE, true, false, simulate)
                    : dischargeMethod.invoke(
                            electricItem, amount, Integer.MAX_VALUE, Boolean.TRUE, Boolean.FALSE, simulate);
            return value instanceof Number number ? number.longValue() : 0L;
        }
    }
}
