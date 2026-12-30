package com.murthinext.ae2pr.integration.gtceu;

import com.murthinext.ae2pr.api.util.ReflectionUtils;
import com.murthinext.ae2pr.api.util.ReflectiveBridge;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

final class GtceuPollutionBridge {

    private static final ReflectiveBridge<Handles> BRIDGE = new ReflectiveBridge<>(GtceuPollutionBridge::createHandles);

    private GtceuPollutionBridge() {}

    static void emit(ServerLevel level, BlockPos pos, float strength) {
        Handles current = BRIDGE.get();
        if (current == null || !current.isEnvironmentalHazardsEnabled()) {
            return;
        }
        try {
            if (current.tryInsertIntoDuct(level, pos, strength)) {
                return;
            }
            Object savedData = current.getOrCreate(level);
            if (savedData != null) {
                current.addZone(savedData, pos, strength);
            }
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to emit GTCEu pollution at " + pos, throwable);
        }
    }

    @Nullable
    private static Handles createHandles() {
        try {
            Class<?> configClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.config.ConfigHolder");
            Class<?> savedDataClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.common.capability.EnvironmentalHazardSavedData");
            Class<?> triggerClass = ReflectionUtils.findClass(
                    "com.gregtechceu.gtceu.api.data.chemical.material.properties.HazardProperty$HazardTrigger");
            Class<?> conditionClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.medicalcondition.MedicalCondition");
            Class<?> conditionsClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.common.data.GTMedicalConditions");

            if (configClass == null
                    || savedDataClass == null
                    || triggerClass == null
                    || conditionClass == null
                    || conditionsClass == null) {
                BRIDGE.failOnce("GTCEu pollution classes were not found; pollution integration disabled", null);
                return null;
            }

            Field configInstanceField = ReflectionUtils.findField(configClass, "INSTANCE");
            Method configGetInstance = ReflectionUtils.findMethod(configClass, "getInstance");
            Field gameplayField = ReflectionUtils.findField(configClass, "gameplay");
            Field hazardsEnabledField = gameplayField != null
                    ? ReflectionUtils.findField(gameplayField.getType(), "environmentalHazards")
                    : null;

            Method getOrCreate = ReflectionUtils.findMethod(savedDataClass, "getOrCreate", ServerLevel.class);
            Method addZone = ReflectionUtils.findMethod(
                    savedDataClass,
                    "addZone",
                    BlockPos.class,
                    float.class,
                    boolean.class,
                    triggerClass,
                    conditionClass);
            Field inhalationField = ReflectionUtils.findField(triggerClass, "INHALATION");
            Field carbonMonoxideField = ReflectionUtils.findField(conditionsClass, "CARBON_MONOXIDE_POISONING");

            if ((configInstanceField == null && configGetInstance == null)
                    || gameplayField == null
                    || hazardsEnabledField == null
                    || getOrCreate == null
                    || addZone == null
                    || inhalationField == null
                    || carbonMonoxideField == null) {
                BRIDGE.failOnce("GTCEu pollution members were not found; pollution integration disabled", null);
                return null;
            }

            Object inhalationTrigger = inhalationField.get(null);
            Object carbonMonoxide = carbonMonoxideField.get(null);
            if (inhalationTrigger == null || carbonMonoxide == null) {
                BRIDGE.failOnce("GTCEu pollution constants were null; pollution integration disabled", null);
                return null;
            }

            DuctAccess duct = createDuctAccess(conditionClass);
            return new Handles(
                    configInstanceField,
                    ReflectionUtils.unreflectGetter(configInstanceField),
                    configGetInstance,
                    ReflectionUtils.unreflect(configGetInstance),
                    gameplayField,
                    ReflectionUtils.unreflectGetter(gameplayField),
                    hazardsEnabledField,
                    ReflectionUtils.unreflectGetter(hazardsEnabledField),
                    getOrCreate,
                    ReflectionUtils.unreflect(getOrCreate),
                    addZone,
                    ReflectionUtils.unreflect(addZone),
                    inhalationTrigger,
                    carbonMonoxide,
                    duct);
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to initialize GTCEu pollution integration", throwable);
            return null;
        }
    }

    @Nullable
    private static DuctAccess createDuctAccess(Class<?> conditionClass) {
        Class<?> capHelperClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.capability.GTCapabilityHelper");
        Class<?> containerClass =
                ReflectionUtils.findClass("com.gregtechceu.gtceu.api.capability.IHazardParticleContainer");
        if (capHelperClass == null || containerClass == null) {
            return null;
        }
        Method getContainer = ReflectionUtils.findMethod(
                capHelperClass, "getHazardContainer", Level.class, BlockPos.class, Direction.class);
        if (getContainer == null) {
            getContainer = ReflectionUtils.findMethod(
                    capHelperClass, "getHazardContainer", ServerLevel.class, BlockPos.class, Direction.class);
        }
        Method canInsert = ReflectionUtils.findMethod(containerClass, "getHazardCanBeInserted", conditionClass);
        Method addHazard = ReflectionUtils.findMethod(containerClass, "addHazard", conditionClass, float.class);
        if (getContainer == null || canInsert == null || addHazard == null) {
            return null;
        }
        return new DuctAccess(
                getContainer,
                ReflectionUtils.unreflect(getContainer),
                canInsert,
                ReflectionUtils.unreflect(canInsert),
                addHazard,
                ReflectionUtils.unreflect(addHazard));
    }

    private record DuctAccess(
            Method getContainerMethod,
            @Nullable MethodHandle getContainerHandle,
            Method canInsertMethod,
            @Nullable MethodHandle canInsertHandle,
            Method addHazardMethod,
            @Nullable MethodHandle addHazardHandle) {}

    private record Handles(
            @Nullable Field configInstanceField,
            @Nullable MethodHandle configInstanceHandle,
            @Nullable Method configGetInstance,
            @Nullable MethodHandle configGetInstanceHandle,
            Field gameplayField,
            @Nullable MethodHandle gameplayHandle,
            Field hazardsEnabledField,
            @Nullable MethodHandle hazardsEnabledHandle,
            Method getOrCreateMethod,
            @Nullable MethodHandle getOrCreateHandle,
            Method addZoneMethod,
            @Nullable MethodHandle addZoneHandle,
            Object inhalationTrigger,
            Object carbonMonoxide,
            @Nullable DuctAccess duct) {

        boolean isEnvironmentalHazardsEnabled() {
            try {
                Object config = null;
                if (configInstanceHandle != null) {
                    config = configInstanceHandle.invoke();
                } else if (configInstanceField != null) {
                    config = configInstanceField.get(null);
                }
                if (config == null) {
                    if (configGetInstanceHandle != null) {
                        config = configGetInstanceHandle.invoke();
                    } else if (configGetInstance != null) {
                        config = configGetInstance.invoke(null);
                    }
                }
                if (config == null) {
                    return false;
                }
                Object gameplay = gameplayHandle != null ? gameplayHandle.invoke(config) : gameplayField.get(config);
                if (gameplay == null) {
                    return false;
                }
                return hazardsEnabledHandle != null
                        ? (boolean) hazardsEnabledHandle.invoke(gameplay)
                        : hazardsEnabledField.getBoolean(gameplay);
            } catch (Throwable throwable) {
                BRIDGE.failOnce("Failed to read GTCEu environmentalHazards config", throwable);
                return false;
            }
        }

        @Nullable
        Object getOrCreate(ServerLevel level) throws Throwable {
            return getOrCreateHandle != null ? getOrCreateHandle.invoke(level) : getOrCreateMethod.invoke(null, level);
        }

        void addZone(Object savedData, BlockPos pos, float strength) throws Throwable {
            if (addZoneHandle != null) {
                addZoneHandle.invoke(savedData, pos, strength, true, inhalationTrigger, carbonMonoxide);
            } else {
                addZoneMethod.invoke(savedData, pos, strength, Boolean.TRUE, inhalationTrigger, carbonMonoxide);
            }
        }

        boolean tryInsertIntoDuct(ServerLevel level, BlockPos pos, float strength) throws Throwable {
            if (duct == null) {
                return false;
            }
            Object container = duct.getContainerHandle != null
                    ? duct.getContainerHandle.invoke(level, pos.above(), Direction.DOWN)
                    : duct.getContainerMethod.invoke(null, level, pos.above(), Direction.DOWN);
            if (container == null) {
                return false;
            }
            Object space = duct.canInsertHandle != null
                    ? duct.canInsertHandle.invoke(container, carbonMonoxide)
                    : duct.canInsertMethod.invoke(container, carbonMonoxide);
            if (space instanceof Number number && number.floatValue() > strength) {
                if (duct.addHazardHandle != null) {
                    duct.addHazardHandle.invoke(container, carbonMonoxide, strength);
                } else {
                    duct.addHazardMethod.invoke(container, carbonMonoxide, strength);
                }
                return true;
            }
            return false;
        }
    }
}
