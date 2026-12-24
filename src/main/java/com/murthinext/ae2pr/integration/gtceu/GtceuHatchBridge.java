package com.murthinext.ae2pr.integration.gtceu;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

final class GtceuHatchBridge {

    private static final String IO_IN = "IN";
    private static final String IO_OUT = "OUT";
    private static final Runnable NO_OP = () -> {};

    private static volatile boolean initialized;
    private static volatile boolean failed;

    @Nullable
    private static Handles handles;

    private GtceuHatchBridge() {}

    static boolean matches(Level level, BlockPos pos, BlockState state) {
        Handles current = handles();
        if (current == null) {
            return false;
        }
        if (current.metaMachineBlockClass != null && !current.metaMachineBlockClass.isInstance(state.getBlock())) {
            return false;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        return entity != null && matchesEntity(current, entity);
    }

    @Nullable
    static MachinePart adapt(BlockEntity entity) {
        ResolvedHatch resolved = resolveHatch(entity);
        if (resolved == null) {
            return null;
        }
        return new GtceuMachinePart(entity, resolved);
    }

    private static boolean matchesEntity(Handles current, BlockEntity entity) {
        try {
            Object machine = current.extractMachine(entity);
            if (machine == null) {
                return false;
            }
            Class<?> machineClass = machine.getClass();
            if (machineClass == current.itemBusClass) {
                return readItemOutputFlag(current, machine) != null;
            }
            if (machineClass == current.fluidHatchClass) {
                return readFluidOutputFlag(current, machine, false) != null;
            }
            if (machineClass == current.dualHatchClass) {
                Boolean itemOut = readItemOutputFlag(current, machine);
                if (itemOut == null) {
                    return false;
                }
                return itemOut.equals(readFluidOutputFlag(current, machine, true));
            }
            return false;
        } catch (ReflectiveOperationException exception) {
            failOnce("Failed to inspect GTCEu hatch at " + entity.getBlockPos(), exception);
            return false;
        }
    }

    @Nullable
    private static Boolean readItemOutputFlag(Handles current, Object machine) throws ReflectiveOperationException {
        Object handler = current.itemInventory.read(machine);
        if (handler == null) {
            return null;
        }
        Boolean output = readOutputFlag(current.itemHandlerIo.read(handler));
        if (output == null) {
            return null;
        }
        Object rawStorage = current.itemStorage != null ? current.itemStorage.read(handler) : handler;
        return rawStorage instanceof IItemHandlerModifiable ? output : null;
    }

    @Nullable
    private static Boolean readFluidOutputFlag(Handles current, Object machine, boolean isDual)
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
        if (array instanceof FluidTank[]) {
            return output;
        }
        for (Object element : array) {
            if (!(element instanceof FluidTank)) {
                return null;
            }
        }
        return output;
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
        return new ItemAccess(handler, storage, output);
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
        FluidTank[] tanks;
        if (array instanceof FluidTank[] direct) {
            tanks = direct;
        } else {
            tanks = new FluidTank[array.length];
            for (int i = 0; i < array.length; i++) {
                if (!(array[i] instanceof FluidTank tank)) {
                    return null;
                }
                tanks[i] = tank;
            }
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
            Class<?> metaMachineBlockClass =
                    GtceuReflection.findClass("com.gregtechceu.gtceu.api.block.MetaMachineBlock");
            Class<?> machineBlockEntityClass =
                    GtceuReflection.findClass("com.gregtechceu.gtceu.api.machine.IMachineBlockEntity");
            Method getMetaMachine = machineBlockEntityClass != null
                    ? GtceuReflection.findMethod(machineBlockEntityClass, "getMetaMachine")
                    : null;
            MethodHandle getMetaMachineHandle = GtceuReflection.unreflect(getMetaMachine);
            Class<?> metaMachineClass = GtceuReflection.findClass("com.gregtechceu.gtceu.api.machine.MetaMachine");
            Class<?> itemBusClass = GtceuReflection.findClass(
                    "com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine");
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
            Class<?> fluidHandlerClass =
                    GtceuReflection.findClass("com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank");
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

            GtceuReflection.Member itemInventory =
                    GtceuReflection.findMember(itemBusClass, "getInventory", "inventory");
            GtceuReflection.Member distinctMember =
                    GtceuReflection.findMember(itemBusClass, "isDistinct", "isDistinct");
            Field itemStorageField = GtceuReflection.findField(itemHandlerClass, "storage");
            GtceuReflection.Member itemStorage = itemStorageField != null
                    ? GtceuReflection.memberOf(itemStorageField)
                    : GtceuReflection.findMember(itemHandlerClass, "getStorage", "storage");
            GtceuReflection.Member itemHandlerIo =
                    GtceuReflection.findMember(itemHandlerClass, "getHandlerIO", "handlerIO");

            Class<?> storageClass = itemStorageField != null
                    ? itemStorageField.getType()
                    : GtceuReflection.findClass("com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler");
            MethodHandle getItemOnChanged = storageClass != null
                    ? GtceuReflection.unreflect(GtceuReflection.findMethod(storageClass, "getOnContentsChanged"))
                    : null;
            MethodHandle setItemOnChanged = storageClass != null
                    ? GtceuReflection.unreflect(
                            GtceuReflection.findMethod(storageClass, "setOnContentsChanged", Runnable.class))
                    : null;
            if (getItemOnChanged == null || setItemOnChanged == null) {
                getItemOnChanged = null;
                setItemOnChanged = null;
            }

            GtceuReflection.Member fluidTank = GtceuReflection.findMember(fluidHatchClass, "getTank", "tank");
            GtceuReflection.Member dualFluidTank = GtceuReflection.findMember(dualHatchClass, "getTank", "tank");
            GtceuReflection.Member fluidStorages =
                    GtceuReflection.findMember(fluidHandlerClass, "getStorages", "storages");
            GtceuReflection.Member fluidHandlerIo =
                    GtceuReflection.findMember(fluidHandlerClass, "getHandlerIO", "handlerIO");
            Method fluidChangedMethod = GtceuReflection.findMethod(fluidHandlerClass, "onContentsChanged");
            MethodHandle fluidChanged = GtceuReflection.unreflect(fluidChangedMethod);

            ListenerAccess itemListener = createListenerAccess(itemHandlerClass);
            ListenerAccess fluidListener = createListenerAccess(fluidHandlerClass);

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
                    metaMachineBlockClass,
                    machineBlockEntityClass,
                    getMetaMachine,
                    getMetaMachineHandle,
                    metaMachineClass,
                    itemBusClass,
                    fluidHatchClass,
                    dualHatchClass,
                    itemInventory,
                    distinctMember,
                    itemStorage,
                    itemHandlerIo,
                    getItemOnChanged,
                    setItemOnChanged,
                    fluidTank,
                    dualFluidTank,
                    fluidStorages,
                    fluidHandlerIo,
                    fluidChangedMethod,
                    fluidChanged,
                    itemListener,
                    fluidListener);
        } catch (Throwable throwable) {
            failOnce("Failed to initialize GTCEu hatch compatibility", throwable);
            return null;
        }
    }

    @Nullable
    private static ListenerAccess createListenerAccess(Class<?> handlerClass) {
        Method addMethod = GtceuReflection.findMethod(handlerClass, "addChangedListener", Runnable.class);
        if (addMethod == null) {
            return null;
        }
        Class<?> subscriptionType = addMethod.getReturnType();
        if (subscriptionType == void.class) {
            return null;
        }
        Method unsubscribeMethod = GtceuReflection.findMethod(subscriptionType, "unsubscribe");
        if (unsubscribeMethod == null) {
            return null;
        }
        return new ListenerAccess(
                addMethod,
                GtceuReflection.unreflect(addMethod),
                unsubscribeMethod,
                GtceuReflection.unreflect(unsubscribeMethod));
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

    private record ListenerAccess(
            Method addMethod,
            @Nullable MethodHandle addHandle,
            Method unsubscribeMethod,
            @Nullable MethodHandle unsubscribeHandle) {

        @Nullable
        Object subscribe(Object handler, Runnable callback) {
            try {
                if (addHandle != null) {
                    return addHandle.invoke(handler, callback);
                }
                return addMethod.invoke(handler, callback);
            } catch (Throwable throwable) {
                failOnce("Failed to subscribe GTCEu hatch change listener", throwable);
                return null;
            }
        }

        void unsubscribe(@Nullable Object subscription) {
            if (subscription == null) {
                return;
            }
            try {
                if (unsubscribeHandle != null) {
                    unsubscribeHandle.invoke(subscription);
                } else {
                    unsubscribeMethod.invoke(subscription);
                }
            } catch (Throwable throwable) {
                failOnce("Failed to unsubscribe GTCEu hatch change listener", throwable);
            }
        }
    }

    private record ItemAccess(Object handler, IItemHandlerModifiable storage, boolean output) {}

    private record FluidAccess(Object handler, FluidTank[] tanks, boolean output) {}

    private record ResolvedHatch(
            Object machine,
            Handles handles,
            @Nullable ItemAccess items,
            @Nullable FluidAccess fluids) {

        boolean isDistinct() {
            if (handles.distinctMember == null || items == null || items.output) {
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
            @Nullable Class<?> metaMachineBlockClass,
            @Nullable Class<?> machineBlockEntityClass,
            @Nullable Method getMetaMachine,
            @Nullable MethodHandle getMetaMachineHandle,
            @Nullable Class<?> metaMachineClass,
            Class<?> itemBusClass,
            Class<?> fluidHatchClass,
            Class<?> dualHatchClass,
            GtceuReflection.Member itemInventory,
            @Nullable GtceuReflection.Member distinctMember,
            @Nullable GtceuReflection.Member itemStorage,
            GtceuReflection.Member itemHandlerIo,
            @Nullable MethodHandle getItemOnChanged,
            @Nullable MethodHandle setItemOnChanged,
            GtceuReflection.Member fluidTank,
            GtceuReflection.Member dualFluidTank,
            GtceuReflection.Member fluidStorages,
            GtceuReflection.Member fluidHandlerIo,
            @Nullable Method fluidChangedMethod,
            @Nullable MethodHandle fluidChanged,
            @Nullable ListenerAccess itemListener,
            @Nullable ListenerAccess fluidListener) {

        @Nullable
        Object extractMachine(BlockEntity entity) throws ReflectiveOperationException {
            if (machineBlockEntityClass != null && machineBlockEntityClass.isInstance(entity)) {
                if (getMetaMachineHandle != null) {
                    return GtceuReflection.invokeHandle(getMetaMachineHandle, entity);
                }
                if (getMetaMachine != null) {
                    return getMetaMachine.invoke(entity);
                }
            }
            if (metaMachineClass != null && metaMachineClass.isInstance(entity)) {
                return entity;
            }
            return null;
        }

        void notifyFluidChanged(Object handler) {
            try {
                if (fluidChanged != null) {
                    fluidChanged.invoke(handler);
                } else if (fluidChangedMethod != null) {
                    fluidChangedMethod.invoke(handler);
                }
            } catch (Throwable throwable) {
                failOnce("Failed to notify GTCEu fluid tank change", throwable);
            }
        }
    }

    private static final class GtceuMachinePart implements MachinePart {

        private final BlockEntity entity;
        private final ResolvedHatch resolved;

        @Nullable
        private final GtceuItemPart itemPart;

        @Nullable
        private final GtceuFluidPart fluidPart;

        private GtceuMachinePart(BlockEntity entity, ResolvedHatch resolved) {
            this.entity = entity;
            this.resolved = resolved;
            this.itemPart = resolved.items == null ? null : new GtceuItemPart(entity, resolved, resolved.items);
            this.fluidPart = resolved.fluids == null ? null : new GtceuFluidPart(entity, resolved, resolved.fluids);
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
            return !entity.isRemoved() && resolved.isDistinct();
        }

        @Override
        public void detach() {
            if (itemPart != null) {
                itemPart.detach();
            }
            if (fluidPart != null) {
                fluidPart.detach();
            }
        }
    }

    private static final class GtceuItemPart implements MachinePart.ItemPart {

        private final BlockEntity entity;
        private final ResolvedHatch resolved;
        private final ItemAccess access;

        @Nullable
        private Object subscription;

        private final boolean subscribed;
        private long revision;
        private int batchDepth;
        private boolean batchChanged;

        @Nullable
        private Runnable savedOnChanged;

        private GtceuItemPart(BlockEntity entity, ResolvedHatch resolved, ItemAccess access) {
            this.entity = entity;
            this.resolved = resolved;
            this.access = access;
            ListenerAccess listener = resolved.handles.itemListener;
            this.subscription = listener != null ? listener.subscribe(access.handler, () -> revision++) : null;
            this.subscribed = this.subscription != null;
        }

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
            return entity.isRemoved() ? 0 : access.storage.getSlots();
        }

        @Override
        public boolean isOutput() {
            return access.output;
        }

        @Override
        public boolean isRecipeIsolated() {
            return !access.output && !entity.isRemoved() && resolved.isDistinct();
        }

        @Override
        public boolean respectsMaxStackSize() {
            return true;
        }

        @Override
        public void beginBatch() {
            if (batchDepth++ > 0 || entity.isRemoved()) {
                return;
            }
            batchChanged = false;
            Handles handles = resolved.handles;
            if (handles.getItemOnChanged == null || handles.setItemOnChanged == null) {
                return;
            }
            try {
                Object current = handles.getItemOnChanged.invoke(access.storage);
                if (current instanceof Runnable callback) {
                    savedOnChanged = callback;
                    handles.setItemOnChanged.invoke(access.storage, NO_OP);
                }
            } catch (Throwable throwable) {
                savedOnChanged = null;
                failOnce("Failed to pause GTCEu item bus listener", throwable);
            }
        }

        @Override
        public void endBatch(boolean changed) {
            if (changed) {
                batchChanged = true;
            }
            if (batchDepth <= 0 || --batchDepth > 0) {
                return;
            }
            Runnable callback = savedOnChanged;
            boolean notify = batchChanged;
            savedOnChanged = null;
            batchChanged = false;
            if (callback == null) {
                return;
            }
            Handles handles = resolved.handles;
            if (handles.setItemOnChanged != null) {
                try {
                    handles.setItemOnChanged.invoke(access.storage, callback);
                } catch (Throwable throwable) {
                    failOnce("Failed to restore GTCEu item bus listener", throwable);
                }
            }
            if (notify && !entity.isRemoved()) {
                callback.run();
            }
        }

        @Override
        public long contentRevision() {
            if (entity.isRemoved()) {
                return -1L;
            }
            if (subscribed) {
                return access.output ? revision : (revision << 1) | (resolved.isDistinct() ? 1L : 0L);
            }
            long hash = !access.output && resolved.isDistinct() ? 1L : 0L;
            int slots = access.storage.getSlots();
            for (int i = 0; i < slots; i++) {
                ItemStack stack = access.storage.getStackInSlot(i);
                hash = hash * 31L + (stack.isEmpty() ? 0 : System.identityHashCode(stack.getItem()));
                hash = hash * 31L + stack.getCount();
                hash = hash * 31L + (stack.hasTag() ? System.identityHashCode(stack.getTag()) : 0);
            }
            return hash;
        }

        private void detach() {
            ListenerAccess listener = resolved.handles.itemListener;
            if (listener != null && subscription != null) {
                listener.unsubscribe(subscription);
                subscription = null;
            }
        }
    }

    private static final class GtceuFluidPart implements MachinePart.FluidPart {

        private final BlockEntity entity;
        private final ResolvedHatch resolved;
        private final FluidAccess access;

        @Nullable
        private Object subscription;

        private final boolean subscribed;
        private long revision;
        private boolean notifiedByTank;

        private GtceuFluidPart(BlockEntity entity, ResolvedHatch resolved, FluidAccess access) {
            this.entity = entity;
            this.resolved = resolved;
            this.access = access;
            ListenerAccess listener = resolved.handles.fluidListener;
            this.subscription = listener != null
                    ? listener.subscribe(access.handler, () -> {
                        revision++;
                        notifiedByTank = true;
                    })
                    : null;
            this.subscribed = this.subscription != null;
        }

        @Override
        public BlockPos getPartPos() {
            return entity.getBlockPos();
        }

        @Override
        public int tankCount() {
            return entity.isRemoved() ? 0 : access.tanks.length;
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
            return !access.output && !entity.isRemoved() && resolved.isDistinct();
        }

        @Override
        public void beginBatch() {
            notifiedByTank = false;
        }

        @Override
        public void markChanged() {
            if (entity.isRemoved()) {
                return;
            }
            entity.setChanged();
            if (notifiedByTank) {
                notifiedByTank = false;
                return;
            }
            resolved.handles.notifyFluidChanged(access.handler);
        }

        @Override
        public long contentRevision() {
            if (entity.isRemoved()) {
                return -1L;
            }
            if (subscribed) {
                boolean tracksDistinct = !access.output && resolved.items != null;
                return tracksDistinct ? (revision << 1) | (resolved.isDistinct() ? 1L : 0L) : revision;
            }
            long hash = !access.output && resolved.isDistinct() ? 1L : 0L;
            for (FluidTank tank : access.tanks) {
                FluidStack stack = tank.getFluid();
                hash = hash * 31L + (stack.isEmpty() ? 0 : System.identityHashCode(stack.getFluid()));
                hash = hash * 31L + stack.getAmount();
                hash = hash * 31L + (stack.hasTag() ? System.identityHashCode(stack.getTag()) : 0);
            }
            return hash;
        }

        private void detach() {
            ListenerAccess listener = resolved.handles.fluidListener;
            if (listener != null && subscription != null) {
                listener.unsubscribe(subscription);
                subscription = null;
            }
        }
    }
}
