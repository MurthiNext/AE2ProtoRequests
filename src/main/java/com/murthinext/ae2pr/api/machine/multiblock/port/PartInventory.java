package com.murthinext.ae2pr.api.machine.multiblock.port;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import com.murthinext.ae2pr.api.recipe.FluidInput;
import com.murthinext.ae2pr.api.recipe.FluidOutput;
import com.murthinext.ae2pr.api.recipe.ItemInput;
import com.murthinext.ae2pr.api.recipe.ItemOutput;
import com.murthinext.ae2pr.api.util.MathUtils;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.LongConsumer;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

/**
 * 总线与流体仓的事务快照与快速匹配工具，用于模拟扣料与产物容纳。
 */
public final class PartInventory {

    private static final BigInteger MAX_INPUT = BigInteger.valueOf(Long.MAX_VALUE);

    private final List<ItemSlot> items = new ArrayList<>();
    private final List<TankSlot> fluids = new ArrayList<>();

    public PartInventory(List<MachinePart.ItemPart> buses, List<MachinePart.FluidPart> hatches) {
        for (MachinePart.ItemPart bus : buses) {
            for (int slot = 0; slot < bus.slotCount(); slot++) {
                items.add(new ItemSlot(bus, bus.storage(), slot));
            }
        }
        for (MachinePart.FluidPart hatch : hatches) {
            for (int tank = 0; tank < hatch.tankCount(); tank++) {
                fluids.add(new TankSlot(hatch, hatch.tank(tank)));
            }
        }
    }

    public static InputView view(InputGroup group) {
        return new InputView(group);
    }

    public static int maxInputParallel(InputGroup group, MultiblockRecipe recipe, int maximum) {
        return new InputView(group).maxParallel(recipe, maximum);
    }

    public static int maxOutputParallel(
            List<MachinePart.ItemPart> outputBuses,
            List<MachinePart.FluidPart> outputHatches,
            MultiblockRecipe recipe,
            int maximum) {
        return OutputAllocator.maxParallel(outputBuses, outputHatches, recipe, maximum);
    }

    public static List<ItemStack> insertItemOutputs(List<MachinePart.ItemPart> outputBuses, List<ItemStack> produced) {
        return OutputAllocator.insertItems(outputBuses, produced);
    }

    public static List<FluidStack> insertFluidOutputs(
            List<MachinePart.FluidPart> outputHatches, List<FluidStack> produced) {
        return OutputAllocator.insertFluids(outputHatches, produced);
    }

    public static boolean consumeDirect(InputGroup group, MultiblockRecipe recipe, int parallel) {
        if (parallel <= 0) {
            return false;
        }
        List<ItemInput> itemInputs = recipe.getItemInputs();
        List<FluidInput> fluidInputs = recipe.getFluidInputs();

        List<ItemSlotRef> itemSlots = collectItemSlotRefs(group.buses(), !itemInputs.isEmpty());
        List<TankSlotRef> fluidSlots = collectTankSlotRefs(group.hatches(), !fluidInputs.isEmpty());

        int[] itemDeduct = planDisjointItemDeduction(itemInputs, itemSlots, parallel);
        int[] fluidDeduct = itemDeduct == null ? null : planDisjointFluidDeduction(fluidInputs, fluidSlots, parallel);
        if (itemDeduct == null || fluidDeduct == null) {
            // 存在重叠匹配或扣料规划回退到事务快照最大流
            PartInventory snapshot = group.inventory();
            if (!snapshot.consume(recipe, parallel)) {
                return false;
            }
            snapshot.commit();
            return true;
        }

        List<MachinePart.ItemPart> buses = group.buses();
        if (!itemSlots.isEmpty()) {
            boolean[] touchedBuses = new boolean[buses.size()];
            for (MachinePart.ItemPart bus : buses) {
                bus.beginBatch();
            }
            try {
                for (int j = 0; j < itemSlots.size(); j++) {
                    int deduct = itemDeduct[j];
                    if (deduct > 0) {
                        ItemSlotRef ref = itemSlots.get(j);
                        int left = ref.stack.getCount() - deduct;
                        ref.storage.setStackInSlot(
                                ref.index, left > 0 ? ref.stack.copyWithCount(left) : ItemStack.EMPTY);
                        touchedBuses[ref.busIndex] = true;
                    }
                }
            } finally {
                for (int i = 0; i < buses.size(); i++) {
                    buses.get(i).endBatch(touchedBuses[i]);
                }
            }
        }
        List<MachinePart.FluidPart> hatches = group.hatches();
        if (!fluidSlots.isEmpty()) {
            boolean[] touchedHatches = new boolean[hatches.size()];
            for (MachinePart.FluidPart hatch : hatches) {
                hatch.beginBatch();
            }
            for (int j = 0; j < fluidSlots.size(); j++) {
                int deduct = fluidDeduct[j];
                if (deduct > 0) {
                    TankSlotRef ref = fluidSlots.get(j);
                    int left = ref.stack.getAmount() - deduct;
                    if (left > 0) {
                        FluidStack updated = ref.stack.copy();
                        updated.setAmount(left);
                        ref.tank.setFluid(updated);
                    } else {
                        ref.tank.setFluid(FluidStack.EMPTY);
                    }
                    touchedHatches[ref.hatchIndex] = true;
                }
            }
            for (int i = 0; i < hatches.size(); i++) {
                if (touchedHatches[i]) {
                    hatches.get(i).markChanged();
                }
            }
        }
        return true;
    }

    public static int maxBufferedParallel(
            MultiblockRecipe recipe,
            int maximum,
            Map<AEKey, BigInteger> keys,
            IItemHandler sharedItems,
            List<FluidTank> sharedFluids) {
        if (maximum <= 0 || !hasConsumableInput(recipe)) {
            return 0;
        }
        List<FluidInput> fluidInputs = recipe.getFluidInputs();
        int bound = maximum;
        if (!fluidInputs.isEmpty()) {
            List<FluidStack> fluidStacks = new ArrayList<>();
            long[] fluidAmounts = new long[sharedFluids.size() + keys.size()];
            boolean[] fluidExtractable = new boolean[sharedFluids.size() + keys.size()];
            int fluidCount = 0;
            for (FluidTank tank : sharedFluids) {
                FluidStack stack = tank.getFluid();
                if (!stack.isEmpty()) {
                    fluidStacks.add(stack);
                    fluidAmounts[fluidCount] = stack.getAmount();
                    fluidExtractable[fluidCount] = false;
                    fluidCount++;
                }
            }
            for (Map.Entry<AEKey, BigInteger> entry : keys.entrySet()) {
                if (entry.getKey() instanceof AEFluidKey fluidKey) {
                    long amount = entry.getValue().min(MAX_INPUT).longValueExact();
                    if (amount > 0) {
                        fluidStacks.add(fluidKey.toStack(1));
                        fluidAmounts[fluidCount] = amount;
                        fluidExtractable[fluidCount] = true;
                        fluidCount++;
                    }
                }
            }
            bound = computeMaxParallel(
                    fluidInputs,
                    fluidStacks,
                    fluidAmounts,
                    fluidExtractable,
                    bound,
                    FluidInput::catalyst,
                    input -> input.stack().getAmount(),
                    (input, stack) -> input.stack().isFluidEqual(stack));
            if (bound <= 0) {
                return 0;
            }
        }

        List<ItemInput> itemInputs = recipe.getItemInputs();
        if (!itemInputs.isEmpty()) {
            List<ItemStack> itemStacks = new ArrayList<>();
            long[] itemAmounts = new long[sharedItems.getSlots() + keys.size()];
            boolean[] itemExtractable = new boolean[sharedItems.getSlots() + keys.size()];
            int itemCount = 0;
            for (int i = 0; i < sharedItems.getSlots(); i++) {
                ItemStack stack = sharedItems.getStackInSlot(i);
                if (!stack.isEmpty()) {
                    itemStacks.add(stack);
                    itemAmounts[itemCount] = stack.getCount();
                    itemExtractable[itemCount] = false;
                    itemCount++;
                }
            }
            for (Map.Entry<AEKey, BigInteger> entry : keys.entrySet()) {
                if (entry.getKey() instanceof AEItemKey itemKey) {
                    long amount = entry.getValue().min(MAX_INPUT).longValueExact();
                    if (amount > 0) {
                        itemStacks.add(itemKey.toStack());
                        itemAmounts[itemCount] = amount;
                        itemExtractable[itemCount] = true;
                        itemCount++;
                    }
                }
            }
            bound = computeMaxParallel(
                    itemInputs,
                    itemStacks,
                    itemAmounts,
                    itemExtractable,
                    bound,
                    ItemInput::catalyst,
                    ItemInput::count,
                    (input, stack) -> input.ingredient().test(stack));
        }
        return bound;
    }

    private static boolean hasConsumableInput(MultiblockRecipe recipe) {
        for (ItemInput input : recipe.getItemInputs()) {
            if (!input.catalyst() && input.count() > 0) {
                return true;
            }
        }
        for (FluidInput input : recipe.getFluidInputs()) {
            if (!input.catalyst() && input.stack().getAmount() > 0) {
                return true;
            }
        }
        return false;
    }

    // 按配方扣除输入；原料与催化剂共享同一最大流，仅非催化剂节点会实际扣除
    public boolean consume(MultiblockRecipe recipe, int parallel) {
        List<InputSlot<ItemStack>> itemSources = new ArrayList<>(items.size());
        for (ItemSlot slot : items) {
            if (!slot.stack.isEmpty()) {
                itemSources.add(new InputSlot<>(slot.stack, slot.stack.getCount(), n -> {
                    slot.stack.shrink((int) n);
                    slot.dirty = true;
                }));
            }
        }
        List<InputSlot<FluidStack>> fluidSources = new ArrayList<>(fluids.size());
        for (TankSlot slot : fluids) {
            if (!slot.stack.isEmpty()) {
                fluidSources.add(new InputSlot<>(slot.stack, slot.stack.getAmount(), n -> {
                    slot.stack.shrink((int) n);
                    slot.dirty = true;
                }));
            }
        }
        return consume(recipe, parallel, itemSources, fluidSources, false, false);
    }

    public static boolean consumeBuffered(
            MultiblockRecipe recipe,
            int parallel,
            Map<AEKey, BigInteger> keys,
            IItemHandler sharedItems,
            List<FluidTank> sharedFluids,
            boolean simulate,
            ObjLongConsumer<AEKey> extract) {
        List<InputSlot<ItemStack>> itemSources = new ArrayList<>();
        List<InputSlot<FluidStack>> fluidSources = new ArrayList<>();
        for (int i = 0; i < sharedItems.getSlots(); i++) {
            ItemStack stack = sharedItems.getStackInSlot(i);
            if (!stack.isEmpty()) {
                itemSources.add(new InputSlot<>(stack, stack.getCount(), null));
            }
        }
        for (FluidTank tank : sharedFluids) {
            FluidStack stack = tank.getFluid();
            if (!stack.isEmpty()) {
                fluidSources.add(new InputSlot<>(stack, stack.getAmount(), null));
            }
        }
        for (Map.Entry<AEKey, BigInteger> entry : keys.entrySet()) {
            AEKey key = entry.getKey();
            long amount = entry.getValue().min(MAX_INPUT).longValueExact();
            if (key instanceof AEItemKey item) {
                itemSources.add(new InputSlot<>(item.toStack(), amount, n -> extract.accept(key, n)));
            } else if (key instanceof AEFluidKey fluid) {
                fluidSources.add(new InputSlot<>(fluid.toStack(1), amount, n -> extract.accept(key, n)));
            }
        }
        return consume(recipe, parallel, itemSources, fluidSources, simulate, true);
    }

    private static boolean consume(
            MultiblockRecipe recipe,
            int parallel,
            List<InputSlot<ItemStack>> items,
            List<InputSlot<FluidStack>> fluids,
            boolean simulate,
            boolean requireConsumption) {
        List<Runnable> deductions = new ArrayList<>();
        if (!allocate(
                        recipe.getItemInputs(),
                        items,
                        parallel,
                        deductions,
                        ItemInput::catalyst,
                        ItemInput::count,
                        (input, stack) -> input.ingredient().test(stack))
                || !allocate(
                        recipe.getFluidInputs(),
                        fluids,
                        parallel,
                        deductions,
                        FluidInput::catalyst,
                        input -> input.stack().getAmount(),
                        (input, stack) -> input.stack().isFluidEqual(stack))
                || (requireConsumption && deductions.isEmpty())) {
            return false;
        }
        if (!simulate) {
            deductions.forEach(Runnable::run);
        }
        return true;
    }

    private static <I, S> int computeMaxParallel(
            List<I> inputs,
            List<S> slots,
            long[] slotAmounts,
            @Nullable boolean[] extractable,
            int maximum,
            Predicate<I> catalyst,
            ToIntFunction<I> count,
            BiPredicate<I, S> matches) {
        int reqs = inputs.size();
        if (reqs == 0) {
            return maximum;
        }
        int slotCount = slots.size();
        if (slotCount == 0) {
            for (I input : inputs) {
                if (count.applyAsInt(input) > 0) {
                    return 0;
                }
            }
            return maximum;
        }

        boolean[] isCatalyst = new boolean[reqs];
        int[] perUnit = new int[reqs];
        long[] supply = new long[reqs];
        int[] slotMatchCount = new int[slotCount];
        boolean[][] matrix = new boolean[reqs][slotCount];
        boolean overlapping = false;

        for (int i = 0; i < reqs; i++) {
            I input = inputs.get(i);
            boolean cat = catalyst.test(input);
            int unit = count.applyAsInt(input);
            isCatalyst[i] = cat;
            perUnit[i] = unit;
            if (unit <= 0) {
                continue;
            }
            long total = 0;
            for (int j = 0; j < slotCount; j++) {
                if ((cat || extractable == null || extractable[j]) && matches.test(input, slots.get(j))) {
                    matrix[i][j] = true;
                    total = satAdd(total, slotAmounts[j]);
                    if (++slotMatchCount[j] > 1) {
                        overlapping = true;
                    }
                }
            }
            if (total < unit) {
                return 0;
            }
            supply[i] = total;
        }

        int high = maximum;
        for (int i = 0; i < reqs; i++) {
            if (!isCatalyst[i] && perUnit[i] > 0) {
                high = (int) Math.min(high, supply[i] / perUnit[i]);
            }
        }
        if (high <= 0 || !overlapping) {
            return high;
        }

        int[][] adj = new int[reqs][];
        for (int i = 0; i < reqs; i++) {
            int degree = 0;
            for (int j = 0; j < slotCount; j++) {
                if (matrix[i][j]) {
                    degree++;
                }
            }
            int[] edges = new int[degree];
            int idx = 0;
            for (int j = 0; j < slotCount; j++) {
                if (matrix[i][j]) {
                    edges[idx++] = j;
                }
            }
            adj[i] = edges;
        }

        if (!flowFeasible(adj, isCatalyst, perUnit, slotAmounts, slotCount, 1)) {
            return 0;
        }
        if (high == 1 || flowFeasible(adj, isCatalyst, perUnit, slotAmounts, slotCount, high)) {
            return high;
        }
        int low = 1;
        high--;
        while (low < high) {
            int middle = low + (int) (((long) high - low + 1) / 2);
            if (flowFeasible(adj, isCatalyst, perUnit, slotAmounts, slotCount, middle)) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    private static boolean flowFeasible(
            int[][] adj, boolean[] isCatalyst, int[] perUnit, long[] slotAmounts, int slotCount, int parallel) {
        int reqs = adj.length;
        int source = reqs + slotCount;
        int sink = source + 1;
        List<List<Edge>> graph = new ArrayList<>(sink + 1);
        for (int i = 0; i <= sink; i++) {
            graph.add(new ArrayList<>());
        }
        for (int i = 0; i < reqs; i++) {
            long amount = (long) perUnit[i] * (isCatalyst[i] ? 1 : parallel);
            if (amount <= 0) {
                continue;
            }
            connect(graph, source, i, amount);
            for (int slotIdx : adj[i]) {
                connect(graph, i, reqs + slotIdx, amount);
            }
        }
        for (int j = 0; j < slotCount; j++) {
            if (slotAmounts[j] > 0) {
                connect(graph, reqs + j, sink, slotAmounts[j]);
            }
        }
        return saturateFlow(graph, source, sink);
    }

    private static boolean saturateFlow(List<List<Edge>> graph, int source, int sink) {
        int[] queue = new int[sink + 1];
        Edge[] parent = new Edge[sink + 1];
        while (true) {
            Arrays.fill(parent, null);
            queue[0] = source;
            int tail = 1;
            for (int head = 0; head < tail && parent[sink] == null; head++) {
                for (Edge edge : graph.get(queue[head])) {
                    if (edge.to != source && parent[edge.to] == null && edge.capacity > 0) {
                        parent[edge.to] = edge;
                        queue[tail++] = edge.to;
                    }
                }
            }
            if (parent[sink] == null) {
                for (Edge edge : graph.get(source)) {
                    if (edge.capacity > 0) {
                        return false;
                    }
                }
                return true;
            }
            long amount = Long.MAX_VALUE;
            for (int to = sink; to != source; to = parent[to].reverse.to) {
                amount = Math.min(amount, parent[to].capacity);
            }
            for (int to = sink; to != source; to = parent[to].reverse.to) {
                parent[to].capacity -= amount;
                parent[to].reverse.capacity += amount;
            }
        }
    }

    @Nullable
    private static int[] planDisjointItemDeduction(List<ItemInput> inputs, List<ItemSlotRef> slots, int parallel) {
        int slotCount = slots.size();
        int[] deduct = new int[slotCount];
        if (inputs.isEmpty()) {
            return deduct;
        }
        int[] owner = new int[slotCount];
        Arrays.fill(owner, -1);
        for (int i = 0; i < inputs.size(); i++) {
            ItemInput input = inputs.get(i);
            long needed = (long) input.count() * (input.catalyst() ? 1 : parallel);
            if (needed <= 0) {
                continue;
            }
            long remaining = needed;
            for (int j = 0; j < slotCount; j++) {
                ItemSlotRef slot = slots.get(j);
                if (!input.ingredient().test(slot.stack)) {
                    continue;
                }
                if (owner[j] != -1) {
                    return null;
                }
                owner[j] = i;
                int available = slot.stack.getCount();
                int take = (int) Math.min(remaining, available);
                if (!input.catalyst()) {
                    deduct[j] = take;
                }
                remaining -= take;
            }
            if (remaining > 0) {
                return null;
            }
        }
        return deduct;
    }

    @Nullable
    private static int[] planDisjointFluidDeduction(List<FluidInput> inputs, List<TankSlotRef> slots, int parallel) {
        int slotCount = slots.size();
        int[] deduct = new int[slotCount];
        if (inputs.isEmpty()) {
            return deduct;
        }
        int[] owner = new int[slotCount];
        Arrays.fill(owner, -1);
        for (int i = 0; i < inputs.size(); i++) {
            FluidInput input = inputs.get(i);
            long needed = (long) input.stack().getAmount() * (input.catalyst() ? 1 : parallel);
            if (needed <= 0) {
                continue;
            }
            long remaining = needed;
            for (int j = 0; j < slotCount; j++) {
                TankSlotRef slot = slots.get(j);
                if (!input.stack().isFluidEqual(slot.stack)) {
                    continue;
                }
                if (owner[j] != -1) {
                    return null;
                }
                owner[j] = i;
                int available = slot.stack.getAmount();
                int take = (int) Math.min(remaining, available);
                if (!input.catalyst()) {
                    deduct[j] = take;
                }
                remaining -= take;
            }
            if (remaining > 0) {
                return null;
            }
        }
        return deduct;
    }

    private static List<ItemSlotRef> collectItemSlotRefs(List<MachinePart.ItemPart> buses, boolean needed) {
        if (!needed || buses.isEmpty()) {
            return List.of();
        }
        List<ItemSlotRef> refs = new ArrayList<>();
        for (int busIndex = 0; busIndex < buses.size(); busIndex++) {
            MachinePart.ItemPart bus = buses.get(busIndex);
            IItemHandlerModifiable storage = bus.storage();
            int slots = bus.slotCount();
            for (int slot = 0; slot < slots; slot++) {
                ItemStack stack = storage.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    refs.add(new ItemSlotRef(busIndex, storage, slot, stack));
                }
            }
        }
        return refs;
    }

    private static List<TankSlotRef> collectTankSlotRefs(List<MachinePart.FluidPart> hatches, boolean needed) {
        if (!needed || hatches.isEmpty()) {
            return List.of();
        }
        List<TankSlotRef> refs = new ArrayList<>();
        for (int hatchIndex = 0; hatchIndex < hatches.size(); hatchIndex++) {
            MachinePart.FluidPart hatch = hatches.get(hatchIndex);
            int tanks = hatch.tankCount();
            for (int index = 0; index < tanks; index++) {
                FluidTank tank = hatch.tank(index);
                FluidStack stack = tank.getFluid();
                if (!stack.isEmpty()) {
                    refs.add(new TankSlotRef(hatchIndex, tank, stack));
                }
            }
        }
        return refs;
    }

    // 原料和催化剂共享库存，但只有原料会被扣除。
    private static <I, S> boolean allocate(
            List<I> inputs,
            List<InputSlot<S>> slots,
            int parallel,
            List<Runnable> deductions,
            Predicate<I> catalyst,
            ToIntFunction<I> count,
            BiPredicate<I, S> matches) {
        int requirements = inputs.size();
        if (requirements == 0) {
            return true;
        }
        int source = requirements + slots.size();
        int sink = source + 1;
        List<List<Edge>> graph = new ArrayList<>(sink + 1);
        for (int i = 0; i <= sink; i++) {
            graph.add(new ArrayList<>());
        }
        boolean[] isCatalyst = new boolean[requirements];
        for (int i = 0; i < requirements; i++) {
            I input = inputs.get(i);
            isCatalyst[i] = catalyst.test(input);
            long amount = (long) count.applyAsInt(input) * (isCatalyst[i] ? 1 : parallel);
            connect(graph, source, i, amount);
            boolean found = false;
            for (int j = 0; j < slots.size(); j++) {
                InputSlot<S> slot = slots.get(j);
                if ((isCatalyst[i] || slot.extract() != null) && matches.test(input, slot.stack())) {
                    connect(graph, i, requirements + j, amount);
                    found = true;
                }
            }
            if (!found && amount > 0) {
                return false;
            }
        }
        for (int j = 0; j < slots.size(); j++) {
            connect(graph, requirements + j, sink, slots.get(j).amount());
        }
        if (!saturateFlow(graph, source, sink)) {
            return false;
        }
        for (int j = 0; j < slots.size(); j++) {
            long deducted = 0;
            for (Edge edge : graph.get(requirements + j)) {
                if (edge.to < requirements && !isCatalyst[edge.to]) {
                    deducted += edge.capacity;
                }
            }
            LongConsumer extract = slots.get(j).extract();
            if (deducted > 0 && extract != null) {
                long amount = deducted;
                deductions.add(() -> extract.accept(amount));
            }
        }
        return true;
    }

    private static void connect(List<List<Edge>> graph, int from, int to, long amount) {
        Edge forward = new Edge(to, amount);
        Edge reverse = new Edge(from, 0);
        forward.reverse = reverse;
        reverse.reverse = forward;
        graph.get(from).add(forward);
        graph.get(to).add(reverse);
    }

    private static long satAdd(long a, long b) {
        return MathUtils.satAdd(a, b);
    }

    // 模拟写入产物，返回全部放得下时为 true；快照需 {@link #commit()} 才生效
    public boolean insert(MultiblockRecipe recipe, int parallel) {
        // 概率产物按全量预留，避免实际产出时溢出掉落
        for (ItemOutput output : recipe.getItemOutputs()) {
            ItemStack stack = output.stack();
            long remaining = (long) stack.getCount() * parallel;
            // 先在同类物品槽位堆叠，再占用空槽位
            for (boolean sameItem : new boolean[] {true, false}) {
                for (ItemSlot slot : items) {
                    if (remaining <= 0) {
                        break;
                    }
                    if (sameItem ? !ItemStack.isSameItemSameTags(slot.stack, stack) : !slot.stack.isEmpty()) {
                        continue;
                    }
                    if (!slot.storage.isItemValid(slot.index, stack)) {
                        continue;
                    }
                    int capacity = slot.bus.slotLimit(slot.index, stack);
                    int moved = (int) Math.min(remaining, Math.max(0, capacity - slot.stack.getCount()));
                    if (moved > 0) {
                        slot.stack = stack.copyWithCount(slot.stack.getCount() + moved);
                        slot.dirty = true;
                        remaining -= moved;
                    }
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        for (FluidOutput output : recipe.getFluidOutputs()) {
            FluidStack stack = output.stack();
            long remaining = (long) stack.getAmount() * parallel;
            for (boolean sameFluid : new boolean[] {true, false}) {
                for (TankSlot slot : fluids) {
                    if (remaining <= 0) {
                        break;
                    }
                    if (sameFluid ? !slot.stack.isFluidEqual(stack) : !slot.stack.isEmpty()) {
                        continue;
                    }
                    if (!slot.tank.isFluidValid(stack)) {
                        continue;
                    }
                    int moved =
                            (int) Math.min(remaining, Math.max(0, slot.tank.getCapacity() - slot.stack.getAmount()));
                    if (moved > 0) {
                        int amount = slot.stack.getAmount() + moved;
                        slot.stack = stack.copy();
                        slot.stack.setAmount(amount);
                        slot.dirty = true;
                        remaining -= moved;
                    }
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    public void commit() {
        List<MachinePart.ItemPart> dirtyBuses = null;
        for (ItemSlot slot : items) {
            if (slot.dirty) {
                if (dirtyBuses == null) {
                    dirtyBuses = new ArrayList<>();
                }
                if (!dirtyBuses.contains(slot.bus)) {
                    dirtyBuses.add(slot.bus);
                    slot.bus.beginBatch();
                }
            }
        }
        try {
            for (ItemSlot slot : items) {
                if (slot.dirty) {
                    slot.storage.setStackInSlot(slot.index, slot.stack);
                }
            }
        } finally {
            if (dirtyBuses != null) {
                for (MachinePart.ItemPart bus : dirtyBuses) {
                    bus.endBatch(true);
                }
            }
        }
        List<MachinePart.FluidPart> dirtyHatches = null;
        for (TankSlot slot : fluids) {
            if (slot.dirty) {
                if (dirtyHatches == null) {
                    dirtyHatches = new ArrayList<>();
                }
                if (!dirtyHatches.contains(slot.hatch)) {
                    dirtyHatches.add(slot.hatch);
                    slot.hatch.beginBatch();
                }
            }
        }
        for (TankSlot slot : fluids) {
            if (slot.dirty) {
                slot.tank.setFluid(slot.stack);
            }
        }
        if (dirtyHatches != null) {
            for (MachinePart.FluidPart hatch : dirtyHatches) {
                hatch.markChanged();
            }
        }
    }

    public static final class InputView {

        private final List<ItemStack> items;
        private final long[] itemAmounts;
        private final List<FluidStack> fluids;
        private final long[] fluidAmounts;

        private InputView(InputGroup group) {
            List<ItemStack> nonEmptyItems = new ArrayList<>();
            for (MachinePart.ItemPart bus : group.buses()) {
                IItemHandlerModifiable storage = bus.storage();
                int slots = bus.slotCount();
                for (int slot = 0; slot < slots; slot++) {
                    ItemStack stack = storage.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        nonEmptyItems.add(stack);
                    }
                }
            }
            this.items = nonEmptyItems;
            this.itemAmounts = new long[nonEmptyItems.size()];
            for (int i = 0; i < nonEmptyItems.size(); i++) {
                this.itemAmounts[i] = nonEmptyItems.get(i).getCount();
            }

            List<FluidStack> nonEmptyFluids = new ArrayList<>();
            for (MachinePart.FluidPart hatch : group.hatches()) {
                int tanks = hatch.tankCount();
                for (int index = 0; index < tanks; index++) {
                    FluidStack stack = hatch.tank(index).getFluid();
                    if (!stack.isEmpty()) {
                        nonEmptyFluids.add(stack);
                    }
                }
            }
            this.fluids = nonEmptyFluids;
            this.fluidAmounts = new long[nonEmptyFluids.size()];
            for (int i = 0; i < nonEmptyFluids.size(); i++) {
                this.fluidAmounts[i] = nonEmptyFluids.get(i).getAmount();
            }
        }

        public int maxParallel(MultiblockRecipe recipe, int maximum) {
            if (maximum <= 0) {
                return 0;
            }
            List<FluidInput> fluidInputs = recipe.getFluidInputs();
            int bound = maximum;
            if (!fluidInputs.isEmpty()) {
                if (fluids.isEmpty()) {
                    return 0;
                }
                bound = computeMaxParallel(
                        fluidInputs,
                        fluids,
                        fluidAmounts,
                        null,
                        bound,
                        FluidInput::catalyst,
                        input -> input.stack().getAmount(),
                        (input, stack) -> input.stack().isFluidEqual(stack));
                if (bound <= 0) {
                    return 0;
                }
            }
            List<ItemInput> itemInputs = recipe.getItemInputs();
            if (!itemInputs.isEmpty()) {
                if (items.isEmpty()) {
                    return 0;
                }
                bound = computeMaxParallel(
                        itemInputs,
                        items,
                        itemAmounts,
                        null,
                        bound,
                        ItemInput::catalyst,
                        ItemInput::count,
                        (input, stack) -> input.ingredient().test(stack));
            }
            return bound;
        }
    }

    private static final class Edge {
        private final int to;
        private long capacity;
        private Edge reverse;

        private Edge(int to, long capacity) {
            this.to = to;
            this.capacity = capacity;
        }
    }

    private record InputSlot<S>(
            S stack, long amount, @Nullable LongConsumer extract) {}

    private record ItemSlotRef(int busIndex, IItemHandlerModifiable storage, int index, ItemStack stack) {}

    private record TankSlotRef(int hatchIndex, FluidTank tank, FluidStack stack) {}

    private static final class ItemSlot {

        private final MachinePart.ItemPart bus;
        private final IItemHandlerModifiable storage;
        private final int index;
        private ItemStack stack;
        private boolean dirty;

        private ItemSlot(MachinePart.ItemPart bus, IItemHandlerModifiable storage, int index) {
            this.bus = bus;
            this.storage = storage;
            this.index = index;
            this.stack = storage.getStackInSlot(index).copy();
        }
    }

    private static final class TankSlot {

        private final MachinePart.FluidPart hatch;
        private final FluidTank tank;
        private FluidStack stack;
        private boolean dirty;

        private TankSlot(MachinePart.FluidPart hatch, FluidTank tank) {
            this.hatch = hatch;
            this.tank = tank;
            this.stack = tank.getFluid().copy();
        }
    }
}
