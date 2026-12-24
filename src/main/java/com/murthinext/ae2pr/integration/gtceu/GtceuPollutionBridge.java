package com.murthinext.ae2pr.integration.gtceu;

import com.murthinext.ae2pr.ae2pr;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

final class GtceuPollutionBridge {

    private static volatile boolean initialized;
    private static volatile boolean failed;

    @Nullable
    private static Handles handles;

    private GtceuPollutionBridge() {}

    static void emit(ServerLevel level, BlockPos pos, float strength) {
        Handles current = handles();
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
            failOnce("Failed to emit GTCEu pollution at " + pos, throwable);
        }
    }

    @Nullable
    private static Handles handles() {
        if (initialized) {
            return handles;
        }
        synchronized (GtceuPollutionBridge.class) {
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
            Class<?> configClass = GtceuReflection.findClass("com.gregtechceu.gtceu.config.ConfigHolder");
            Class<?> savedDataClass =
                    GtceuReflection.findClass("com.gregtechceu.gtceu.common.capability.EnvironmentalHazardSavedData");
            Class<?> triggerClass = GtceuReflection.findClass(
                    "com.gregtechceu.gtceu.api.data.chemical.material.properties.HazardProperty$HazardTrigger");
            Class<?> conditionClass =
                    GtceuReflection.findClass("com.gregtechceu.gtceu.api.data.medicalcondition.MedicalCondition");
            Class<?> conditionsClass =
                    GtceuReflection.findClass("com.gregtechceu.gtceu.common.data.GTMedicalConditions");

            if (configClass == null
                    || savedDataClass == null
                    || triggerClass == null
                    || conditionClass == null
                    || conditionsClass == null) {
                failOnce("GTCEu pollution classes were not found; pollution integration disabled", null);
                return null;
            }

            Field configInstanceField = GtceuReflection.findField(configClass, "INSTANCE");
            Method configGetInstance = GtceuReflection.findMethod(configClass, "getInstance");
            Field gameplayField = GtceuReflection.findField(configClass, "gameplay");
            Field hazardsEnabledField = gameplayField != null
                    ? GtceuReflection.findField(gameplayField.getType(), "environmentalHazards")
                    : null;

            Method getOrCreate = GtceuReflection.findMethod(savedDataClass, "getOrCreate", ServerLevel.class);
            Method addZone = GtceuReflection.findMethod(
                    savedDataClass,
                    "addZone",
                    BlockPos.class,
                    float.class,
                    boolean.class,
                    triggerClass,
                    conditionClass);
            Field inhalationField = GtceuReflection.findField(triggerClass, "INHALATION");
            Field carbonMonoxideField = GtceuReflection.findField(conditionsClass, "CARBON_MONOXIDE_POISONING");

            if ((configInstanceField == null && configGetInstance == null)
                    || gameplayField == null
                    || hazardsEnabledField == null
                    || getOrCreate == null
                    || addZone == null
                    || inhalationField == null
                    || carbonMonoxideField == null) {
                failOnce("GTCEu pollution members were not found; pollution integration disabled", null);
                return null;
            }

            Object inhalationTrigger = inhalationField.get(null);
            Object carbonMonoxide = carbonMonoxideField.get(null);
            if (inhalationTrigger == null || carbonMonoxide == null) {
                failOnce("GTCEu pollution constants were null; pollution integration disabled", null);
                return null;
            }

            DuctAccess duct = createDuctAccess(conditionClass);
            return new Handles(
                    configInstanceField,
                    GtceuReflection.unreflectGetter(configInstanceField),
                    configGetInstance,
                    GtceuReflection.unreflect(configGetInstance),
                    gameplayField,
                    GtceuReflection.unreflectGetter(gameplayField),
                    hazardsEnabledField,
                    GtceuReflection.unreflectGetter(hazardsEnabledField),
                    getOrCreate,
                    GtceuReflection.unreflect(getOrCreate),
                    addZone,
                    GtceuReflection.unreflect(addZone),
                    inhalationTrigger,
                    carbonMonoxide,
                    duct);
        } catch (Throwable throwable) {
            failOnce("Failed to initialize GTCEu pollution integration", throwable);
            return null;
        }
    }

    @Nullable
    private static DuctAccess createDuctAccess(Class<?> conditionClass) {
        Class<?> capHelperClass = GtceuReflection.findClass("com.gregtechceu.gtceu.api.capability.GTCapabilityHelper");
        Class<?> containerClass =
                GtceuReflection.findClass("com.gregtechceu.gtceu.api.capability.IHazardParticleContainer");
        if (capHelperClass == null || containerClass == null) {
            return null;
        }
        Method getContainer = GtceuReflection.findMethod(
                capHelperClass, "getHazardContainer", Level.class, BlockPos.class, Direction.class);
        if (getContainer == null) {
            getContainer = GtceuReflection.findMethod(
                    capHelperClass, "getHazardContainer", ServerLevel.class, BlockPos.class, Direction.class);
        }
        Method canInsert = GtceuReflection.findMethod(containerClass, "getHazardCanBeInserted", conditionClass);
        Method addHazard = GtceuReflection.findMethod(containerClass, "addHazard", conditionClass, float.class);
        if (getContainer == null || canInsert == null || addHazard == null) {
            return null;
        }
        return new DuctAccess(
                getContainer,
                GtceuReflection.unreflect(getContainer),
                canInsert,
                GtceuReflection.unreflect(canInsert),
                addHazard,
                GtceuReflection.unreflect(addHazard));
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
                failOnce("Failed to read GTCEu environmentalHazards config", throwable);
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
