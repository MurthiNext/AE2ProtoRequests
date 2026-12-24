package com.murthinext.ae2pr.integration.gtceu;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

final class GtceuHatchBridge {

    private static final String IO_IN = "IN";
    private static final String IO_OUT = "OUT";

    private static volatile boolean initialized;
    private static volatile boolean failed;

    @Nullable
    private static Handles handles;

    private GtceuHatchBridge() {}

    static boolean matches(Level level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity != null && resolveHatch(entity) != null;
    }

    @Nullable
    static MachinePart adapt(BlockEntity entity) {
        ResolvedHatch resolved = resolveHatch(entity);
        if (resolved == null) {
            return null;
        }
        return new GtceuMachinePart(entity, resolved);
    }

    @Nullable
    private static ResolvedHatch resolveHatch(BlockEntity entity) {
        Handles current = handles();
        if (current == null) {
            return null;
        }
        try {
            Object machine = current.extractMachine(entity);
            if (machine == null) {
                return null;
            }
            Class<?> machineClass = machine.getClass();
            boolean isItemBus = machineClass == current.itemBusClass;
            boolean isFluidHatch = machineClass == current.fluidHatchClass;
            boolean isDualHatch = machineClass == current.dualHatchClass;
            if (!isItemBus && !isFluidHatch && !isDualHatch) {
                return null;
            }
            if (isItemBus) {
                ItemAccess items = readItemAccess(current, machine);
                return items == null ? null : new ResolvedHatch(machine, current, items, null);
            }
            if (isFluidHatch) {
                FluidAccess fluids = readFluidAccess(current, machine, false);
                return fluids == null ? null : new ResolvedHatch(machine, current, null, fluids);
            }
            ItemAccess items = readItemAccess(current, machine);
            FluidAccess fluids = readFluidAccess(current, machine, true);
            if (items == null || fluids == null || items.output != fluids.output) {
                return null;
            }
            return new ResolvedHatch(machine, current, items, fluids);
        } catch (ReflectiveOperationException exception) {
            failOnce("Failed to inspect GTCEu hatch at " + entity.getBlockPos(), exception);
            return null;
        }
    }

    @Nullable
    private static ItemAccess readItemAccess(Handles current, Object machine) throws ReflectiveOperationException {
        Object handler = current.itemInventory.read(machine);
        if (handler == null) {
            return null;
        }
        Boolean output = readOutputFlag(current.itemHandlerIo.read(handler));
        if (output == null) {
            return null;
        }
        Object rawStorage = current.itemStorage != null ? current.itemStorage.read(handler) : handler;
        if (!(rawStorage instanceof IItemHandlerModifiable storage)) {
            return null;
        }
        return new ItemAccess(storage, output);
    }

    @Nullable
    private static FluidAccess readFluidAccess(Handles current, Object machine, boolean isDual)
            throws ReflectiveOperationException {
        GtceuReflection.Member tankMember = isDual ? current.dualFluidTank : current.fluidTank;
        Object handler = tankMember.read(machine);
        if (handler == null) {
            return null;
        }
        Boolean output = readOutputFlag(current.fluidHandlerIo.read(handler));
        if (output == null) {
            return null;
        }
        Object rawStorages = current.fluidStorages.read(handler);
        if (!(rawStorages instanceof Object[] array)) {
            return null;
        }
        FluidTank[] tanks = new FluidTank[array.length];
        for (int i = 0; i < array.length; i++) {
            if (!(array[i] instanceof FluidTank tank)) {
                return null;
            }
            tanks[i] = tank;
        }
        return new FluidAccess(handler, tanks, output);
    }

    @Nullable
    private static Boolean readOutputFlag(@Nullable Object ioValue) {
        if (!(ioValue instanceof Enum<?> ioEnum)) {
            return null;
        }
        String name = ioEnum.name();
        if (IO_IN.equals(name)) {
            return Boolean.FALSE;
        }
        if (IO_OUT.equals(name)) {
            return Boolean.TRUE;
        }
        return null;
    }

    @Nullable
    private static Handles handles() {
        if (initialized) {
            return handles;
        }
        synchronized (GtceuHatchBridge.class) {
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
            Class<?> machineBlockEntityClass =
                    GtceuReflection.findClass("com.gregtechceu.gtceu.api.machine.IMachineBlockEntity");
            Method getMetaMachine = machineBlockEntityClass != null
                    ? GtceuReflection.findMethod(machineBlockEntityClass, "getMetaMachine")
                    : null;
            Class<?> metaMachineClass = GtceuReflection.findClass("com.gregtechceu.gtceu.api.machine.MetaMachine");
            Class<?> itemBusClass =
                    GtceuReflection.findClass("com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine");
            Class<?> fluidHatchClass = GtceuReflection.findClass(
                    "com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine");
            Class<?> dualHatchClass = GtceuReflection.findClass(
                    "com.gregtechceu.gtceu.common.machine.multiblock.part.DualHatchPartMachine");
            Class<?> itemHandlerClass = GtceuReflection.findClass(
                    "com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler");
            if (itemHandlerClass == null) {
                itemHandlerClass =
                        GtceuReflection.findClass("com.gregtechceu.gtceu.api.machine.trait.NotifiableItemStackHandler");
            }
            Class<?> fluidHandlerClass = GtceuReflection.findClass(
                    "com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank");
            if (fluidHandlerClass == null) {
                fluidHandlerClass =
                        GtceuReflection.findClass("com.gregtechceu.gtceu.api.machine.trait.NotifiableFluidTank");
            }

            if ((getMetaMachine == null && metaMachineClass == null)
                    || itemBusClass == null
                    || fluidHatchClass == null
                    || dualHatchClass == null
                    || itemHandlerClass == null
                    || fluidHandlerClass == null) {
                failOnce("GTCEu hatch classes were not found; hatch compatibility disabled", null);
                return null;
            }

            GtceuReflection.Member itemInventory = GtceuReflection.findMember(itemBusClass, "getInventory", "inventory");
            GtceuReflection.Member distinctMember = GtceuReflection.findMember(itemBusClass, "isDistinct", "isDistinct");
            Field itemStorageField = GtceuReflection.findField(itemHandlerClass, "storage");
            GtceuReflection.Member itemStorage = itemStorageField != null
                    ? itemStorageField::get
                    : GtceuReflection.findMember(itemHandlerClass, "getStorage", "storage");
            GtceuReflection.Member itemHandlerIo =
                    GtceuReflection.findMember(itemHandlerClass, "getHandlerIO", "handlerIO");

            GtceuReflection.Member fluidTank = GtceuReflection.findMember(fluidHatchClass, "getTank", "tank");
            GtceuReflection.Member dualFluidTank = GtceuReflection.findMember(dualHatchClass, "getTank", "tank");
            GtceuReflection.Member fluidStorages =
                    GtceuReflection.findMember(fluidHandlerClass, "getStorages", "storages");
            GtceuReflection.Member fluidHandlerIo =
                    GtceuReflection.findMember(fluidHandlerClass, "getHandlerIO", "handlerIO");
            Method fluidChanged = GtceuReflection.findMethod(fluidHandlerClass, "onContentsChanged");

            if (itemInventory == null
                    || itemHandlerIo == null
                    || fluidTank == null
                    || dualFluidTank == null
                    || fluidStorages == null
                    || fluidHandlerIo == null) {
                failOnce("GTCEu hatch members were not found; hatch compatibility disabled", null);
                return null;
            }

            return new Handles(
                    machineBlockEntityClass,
                    getMetaMachine,
                    metaMachineClass,
                    itemBusClass,
                    fluidHatchClass,
                    dualHatchClass,
                    itemInventory,
                    distinctMember,
                    itemStorage,
                    itemHandlerIo,
                    fluidTank,
                    dualFluidTank,
                    fluidStorages,
                    fluidHandlerIo,
                    fluidChanged);
        } catch (Throwable throwable) {
            failOnce("Failed to initialize GTCEu hatch compatibility", throwable);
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

    private record ItemAccess(IItemHandlerModifiable storage, boolean output) {}

    private record FluidAccess(Object handler, FluidTank[] tanks, boolean output) {}

    private record ResolvedHatch(
            Object machine, Handles handles, @Nullable ItemAccess items, @Nullable FluidAccess fluids) {

        boolean isDistinct() {
            if (handles.distinctMember == null || items == null) {
                return false;
            }
            try {
                return Boolean.TRUE.equals(handles.distinctMember.read(machine));
            } catch (ReflectiveOperationException exception) {
                return false;
            }
        }
    }

    private record Handles(
            @Nullable Class<?> machineBlockEntityClass,
            @Nullable Method getMetaMachine,
            @Nullable Class<?> metaMachineClass,
            Class<?> itemBusClass,
            Class<?> fluidHatchClass,
            Class<?> dualHatchClass,
            GtceuReflection.Member itemInventory,
            @Nullable GtceuReflection.Member distinctMember,
            @Nullable GtceuReflection.Member itemStorage,
            GtceuReflection.Member itemHandlerIo,
            GtceuReflection.Member fluidTank,
            GtceuReflection.Member dualFluidTank,
            GtceuReflection.Member fluidStorages,
            GtceuReflection.Member fluidHandlerIo,
            @Nullable Method fluidChanged) {

        @Nullable
        Object extractMachine(BlockEntity entity) throws ReflectiveOperationException {
            if (machineBlockEntityClass != null
                    && getMetaMachine != null
                    && machineBlockEntityClass.isInstance(entity)) {
                return getMetaMachine.invoke(entity);
            }
            if (metaMachineClass != null && metaMachineClass.isInstance(entity)) {
                return entity;
            }
            return null;
        }
    }

    private static final class GtceuMachinePart implements MachinePart {

        private final BlockEntity entity;
        private final ResolvedHatch resolved;

        @Nullable
        private final ItemPart itemPart;

        @Nullable
        private final FluidPart fluidPart;

        private GtceuMachinePart(BlockEntity entity, ResolvedHatch resolved) {
            this.entity = entity;
            this.resolved = resolved;
            this.itemPart = resolved.items == null ? null : createItemPart(entity, resolved, resolved.items);
            this.fluidPart = resolved.fluids == null ? null : createFluidPart(entity, resolved, resolved.fluids);
        }

        private static ItemPart createItemPart(BlockEntity entity, ResolvedHatch resolved, ItemAccess access) {
            return new ItemPart() {
                @Override
                public BlockPos getPartPos() {
                    return entity.getBlockPos();
                }

                @Override
                public IItemHandlerModifiable storage() {
                    return access.storage;
                }

                @Override
                public int slotCount() {
                    return access.storage.getSlots();
                }

                @Override
                public boolean isOutput() {
                    return access.output;
                }

                @Override
                public boolean isRecipeIsolated() {
                    return resolved.isDistinct();
                }

                @Override
                public long contentRevision() {
                    long revision = resolved.isDistinct() ? 1L : 0L;
                    int slots = access.storage.getSlots();
                    for (int i = 0; i < slots; i++) {
                        ItemStack stack = access.storage.getStackInSlot(i);
                        revision = revision * 31L + (stack.isEmpty() ? 0 : System.identityHashCode(stack.getItem()));
                        revision = revision * 31L + stack.getCount();
                        revision = revision * 31L + (stack.hasTag() ? System.identityHashCode(stack.getTag()) : 0);
                    }
                    return revision;
                }
            };
        }

        private static FluidPart createFluidPart(BlockEntity entity, ResolvedHatch resolved, FluidAccess access) {
            return new FluidPart() {
                @Override
                public BlockPos getPartPos() {
                    return entity.getBlockPos();
                }

                @Override
                public int tankCount() {
                    return access.tanks.length;
                }

                @Override
                public FluidTank tank(int index) {
                    return access.tanks[index];
                }

                @Override
                public boolean isOutput() {
                    return access.output;
                }

                @Override
                public boolean isRecipeIsolated() {
                    return resolved.isDistinct();
                }

                @Override
                public void markChanged() {
                    entity.setChanged();
                    Method onChanged = resolved.handles.fluidChanged;
                    if (onChanged != null) {
                        try {
                            onChanged.invoke(access.handler);
                        } catch (ReflectiveOperationException exception) {
                            failOnce("Failed to notify GTCEu fluid tank change", exception);
                        }
                    }
                }

                @Override
                public long contentRevision() {
                    long revision = resolved.isDistinct() ? 1L : 0L;
                    for (FluidTank tank : access.tanks) {
                        FluidStack stack = tank.getFluid();
                        revision = revision * 31L + (stack.isEmpty() ? 0 : System.identityHashCode(stack.getFluid()));
                        revision = revision * 31L + stack.getAmount();
                        revision = revision * 31L + (stack.hasTag() ? System.identityHashCode(stack.getTag()) : 0);
                    }
                    return revision;
                }
            };
        }

        @Override
        public BlockPos getPartPos() {
            return entity.getBlockPos();
        }

        @Nullable
        @Override
        public ItemPart items() {
            return itemPart;
        }

        @Nullable
        @Override
        public FluidPart fluids() {
            return fluidPart;
        }

        @Nullable
        @Override
        public NetworkPart network() {
            return null;
        }

        @Override
        public boolean isRecipeIsolated() {
            return resolved.isDistinct();
        }
    }
}
