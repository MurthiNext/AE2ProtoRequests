package com.murthinext.ae2pr.api.machine.multiblock.port;

import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import com.murthinext.ae2pr.api.recipe.FluidOutput;
import com.murthinext.ae2pr.api.recipe.ItemOutput;
import com.murthinext.ae2pr.api.util.MathUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

final class OutputAllocator {

    private OutputAllocator() {}

    static int maxParallel(
            List<MachinePart.ItemPart> outputBuses,
            List<MachinePart.FluidPart> outputHatches,
            MultiblockRecipe recipe,
            int maximum) {
        if (maximum <= 0) {
            return 0;
        }
        int bound = maxItemParallel(outputBuses, recipe.getItemOutputs(), maximum);
        if (bound <= 0) {
            return 0;
        }
        return maxFluidParallel(outputHatches, recipe.getFluidOutputs(), bound);
    }

    static List<ItemStack> insertItems(List<MachinePart.ItemPart> outputBuses, List<ItemStack> produced) {
        if (produced.isEmpty()) {
            return List.of();
        }
        if (outputBuses.isEmpty()) {
            return produced;
        }
        List<ItemStack> merged = mergeItems(produced);
        boolean[] touched = new boolean[outputBuses.size()];
        List<ItemStack> leftovers;
        for (MachinePart.ItemPart bus : outputBuses) {
            bus.beginBatch();
        }
        try {
            if (merged.size() == 1) {
                ItemStack remaining = insertSingleItem(outputBuses, merged.get(0), touched);
                leftovers = remaining.isEmpty() ? List.of() : List.of(remaining);
            } else {
                leftovers = insertMultipleItems(outputBuses, merged, touched);
            }
        } finally {
            for (int i = 0; i < outputBuses.size(); i++) {
                outputBuses.get(i).endBatch(touched[i]);
            }
        }
        for (int i = 0; i < outputBuses.size(); i++) {
            if (touched[i]) {
                outputBuses.get(i).flushAutoTransfer();
            }
        }
        return leftovers;
    }

    static List<FluidStack> insertFluids(List<MachinePart.FluidPart> outputHatches, List<FluidStack> produced) {
        if (produced.isEmpty()) {
            return List.of();
        }
        if (outputHatches.isEmpty()) {
            return produced;
        }
        List<FluidStack> merged = mergeFluids(produced);
        boolean[] touched = new boolean[outputHatches.size()];
        List<FluidStack> leftovers;
        if (merged.size() == 1) {
            FluidStack remaining = insertSingleFluid(outputHatches, merged.get(0), touched);
            leftovers = remaining.isEmpty() ? List.of() : List.of(remaining);
        } else {
            leftovers = insertMultipleFluids(outputHatches, merged, touched);
        }
        for (int i = 0; i < outputHatches.size(); i++) {
            if (touched[i]) {
                outputHatches.get(i).flushAutoTransfer();
            }
        }
        return leftovers;
    }

    private static int maxItemParallel(List<MachinePart.ItemPart> outputBuses, List<ItemOutput> outputs, int maximum) {
        if (outputs.isEmpty()) {
            return maximum;
        }
        if (outputBuses.isEmpty()) {
            return 0;
        }
        if (outputs.size() == 1) {
            ItemStack stack = outputs.get(0).stack();
            int perParallel = stack.getCount();
            if (perParallel <= 0) {
                return maximum;
            }
            long totalFree = 0;
            for (MachinePart.ItemPart bus : outputBuses) {
                totalFree = MathUtils.satAdd(totalFree, busAvailableForItem(bus, stack));
            }
            return (int) Math.min(maximum, totalFree / perParallel);
        }

        List<ItemStack> kinds = new ArrayList<>(outputs.size());
        long[] perParallel = new long[outputs.size()];
        int kindCount = 0;
        for (ItemOutput output : outputs) {
            ItemStack stack = output.stack();
            int count = stack.getCount();
            if (count <= 0) {
                continue;
            }
            int found = findSameItem(kinds, kindCount, stack);
            if (found >= 0) {
                perParallel[found] = MathUtils.satAdd(perParallel[found], count);
            } else {
                kinds.add(stack);
                perParallel[kindCount++] = count;
            }
        }
        if (kindCount == 0) {
            return maximum;
        }
        if (kindCount == 1) {
            long totalFree = 0;
            ItemStack only = kinds.get(0);
            for (MachinePart.ItemPart bus : outputBuses) {
                totalFree = MathUtils.satAdd(totalFree, busAvailableForItem(bus, only));
            }
            return (int) Math.min(maximum, totalFree / perParallel[0]);
        }

        long[] sameSpace = new long[kindCount];
        long[] kindEmpty = new long[kindCount];
        int[] kindMaxStack = new int[kindCount];
        for (int k = 0; k < kindCount; k++) {
            kindMaxStack[k] = kinds.get(k).getMaxStackSize();
        }
        int totalSlots = 0;
        for (MachinePart.ItemPart bus : outputBuses) {
            totalSlots += bus.slotCount();
        }
        int[] emptyLimits = new int[totalSlots];
        boolean[][] emptyAccepts = null;
        boolean[] emptyRespectsStack = null;
        boolean[] slotMask = new boolean[kindCount];
        int emptyCount = 0;
        long totalEmpty = 0;
        for (MachinePart.ItemPart bus : outputBuses) {
            IItemHandlerModifiable storage = bus.storage();
            boolean respectsStackLimit = bus.respectsMaxStackSize();
            int slots = bus.slotCount();
            for (int slot = 0; slot < slots; slot++) {
                ItemStack existing = storage.getStackInSlot(slot);
                int limit = storage.getSlotLimit(slot);
                if (existing.isEmpty()) {
                    if (limit <= 0) {
                        continue;
                    }
                    int accepted = 0;
                    int maxCap = 0;
                    boolean limitedForSlot = false;
                    for (int k = 0; k < kindCount; k++) {
                        int capK = respectsStackLimit ? Math.min(limit, kindMaxStack[k]) : limit;
                        boolean valid = capK > 0 && storage.isItemValid(slot, kinds.get(k));
                        slotMask[k] = valid;
                        if (valid) {
                            accepted++;
                            if (capK > maxCap) {
                                maxCap = capK;
                            }
                            if (capK < limit) {
                                limitedForSlot = true;
                            }
                        }
                    }
                    if (accepted == 0) {
                        continue;
                    }
                    emptyLimits[emptyCount] = limit;
                    if (accepted < kindCount) {
                        if (emptyAccepts == null) {
                            emptyAccepts = new boolean[totalSlots][];
                        }
                        emptyAccepts[emptyCount] = Arrays.copyOf(slotMask, kindCount);
                    }
                    if (limitedForSlot) {
                        if (emptyRespectsStack == null) {
                            emptyRespectsStack = new boolean[totalSlots];
                        }
                        emptyRespectsStack[emptyCount] = true;
                    }
                    for (int k = 0; k < kindCount; k++) {
                        if (slotMask[k]) {
                            int capK = respectsStackLimit ? Math.min(limit, kindMaxStack[k]) : limit;
                            kindEmpty[k] = MathUtils.satAdd(kindEmpty[k], capK);
                        }
                    }
                    emptyCount++;
                    totalEmpty = MathUtils.satAdd(totalEmpty, maxCap);
                } else {
                    int matched = findSameItem(kinds, kindCount, existing);
                    if (matched >= 0 && storage.isItemValid(slot, kinds.get(matched))) {
                        int effectiveLimit = respectsStackLimit ? Math.min(limit, kindMaxStack[matched]) : limit;
                        int space = effectiveLimit - existing.getCount();
                        if (space > 0) {
                            sameSpace[matched] = MathUtils.satAdd(sameSpace[matched], space);
                        }
                    }
                }
            }
        }
        if (emptyAccepts != null || emptyRespectsStack != null) {
            return searchFilteredPackableParallel(
                    perParallel,
                    sameSpace,
                    kindEmpty,
                    kindCount,
                    emptyLimits,
                    emptyAccepts,
                    emptyRespectsStack,
                    kindMaxStack,
                    emptyCount,
                    totalEmpty,
                    maximum);
        }
        return searchPackableParallel(perParallel, sameSpace, kindCount, emptyLimits, emptyCount, totalEmpty, maximum);
    }

    private static int maxFluidParallel(
            List<MachinePart.FluidPart> outputHatches, List<FluidOutput> outputs, int maximum) {
        if (outputs.isEmpty()) {
            return maximum;
        }
        if (outputHatches.isEmpty()) {
            return 0;
        }
        if (outputs.size() == 1) {
            FluidStack stack = outputs.get(0).stack();
            int perParallel = stack.getAmount();
            if (perParallel <= 0) {
                return maximum;
            }
            long totalFree = 0;
            for (MachinePart.FluidPart hatch : outputHatches) {
                totalFree = MathUtils.satAdd(totalFree, hatchAvailableForFluid(hatch, stack));
            }
            return (int) Math.min(maximum, totalFree / perParallel);
        }

        List<FluidStack> kinds = new ArrayList<>(outputs.size());
        long[] perParallel = new long[outputs.size()];
        int kindCount = 0;
        for (FluidOutput output : outputs) {
            FluidStack stack = output.stack();
            int amount = stack.getAmount();
            if (amount <= 0) {
                continue;
            }
            int found = findSameFluid(kinds, kindCount, stack);
            if (found >= 0) {
                perParallel[found] = MathUtils.satAdd(perParallel[found], amount);
            } else {
                kinds.add(stack);
                perParallel[kindCount++] = amount;
            }
        }
        if (kindCount == 0) {
            return maximum;
        }
        if (kindCount == 1) {
            long totalFree = 0;
            FluidStack only = kinds.get(0);
            for (MachinePart.FluidPart hatch : outputHatches) {
                totalFree = MathUtils.satAdd(totalFree, hatchAvailableForFluid(hatch, only));
            }
            return (int) Math.min(maximum, totalFree / perParallel[0]);
        }

        long[] sameSpace = new long[kindCount];
        long[] kindEmpty = new long[kindCount];
        int totalTanks = 0;
        for (MachinePart.FluidPart hatch : outputHatches) {
            totalTanks += hatch.tankCount();
        }
        int[] emptyCapacities = new int[totalTanks];
        boolean[][] emptyAccepts = null;
        boolean[] tankMask = new boolean[kindCount];
        int emptyCount = 0;
        long totalEmpty = 0;
        for (MachinePart.FluidPart hatch : outputHatches) {
            int tanks = hatch.tankCount();
            for (int index = 0; index < tanks; index++) {
                FluidTank tank = hatch.tank(index);
                FluidStack existing = tank.getFluid();
                int capacity = tank.getCapacity();
                if (existing.isEmpty()) {
                    if (capacity <= 0) {
                        continue;
                    }
                    int accepted = 0;
                    for (int k = 0; k < kindCount; k++) {
                        boolean valid = tank.isFluidValid(kinds.get(k));
                        tankMask[k] = valid;
                        if (valid) {
                            accepted++;
                        }
                    }
                    if (accepted == 0) {
                        continue;
                    }
                    emptyCapacities[emptyCount] = capacity;
                    if (accepted < kindCount) {
                        if (emptyAccepts == null) {
                            emptyAccepts = new boolean[totalTanks][];
                        }
                        emptyAccepts[emptyCount] = Arrays.copyOf(tankMask, kindCount);
                    }
                    for (int k = 0; k < kindCount; k++) {
                        if (tankMask[k]) {
                            kindEmpty[k] = MathUtils.satAdd(kindEmpty[k], capacity);
                        }
                    }
                    emptyCount++;
                    totalEmpty = MathUtils.satAdd(totalEmpty, capacity);
                } else {
                    int matched = findSameFluid(kinds, kindCount, existing);
                    if (matched >= 0 && tank.isFluidValid(kinds.get(matched))) {
                        int space = capacity - existing.getAmount();
                        if (space > 0) {
                            sameSpace[matched] = MathUtils.satAdd(sameSpace[matched], space);
                        }
                    }
                }
            }
        }
        if (emptyAccepts != null) {
            return searchFilteredPackableParallel(
                    perParallel,
                    sameSpace,
                    kindEmpty,
                    kindCount,
                    emptyCapacities,
                    emptyAccepts,
                    null,
                    null,
                    emptyCount,
                    totalEmpty,
                    maximum);
        }
        return searchPackableParallel(
                perParallel, sameSpace, kindCount, emptyCapacities, emptyCount, totalEmpty, maximum);
    }

    private static int searchPackableParallel(
            long[] perParallel,
            long[] sameSpace,
            int kindCount,
            int[] emptyCaps,
            int emptyCount,
            long totalEmpty,
            int maximum) {
        int high = maximum;
        long totalPerParallel = 0;
        long totalSameSpace = 0;
        for (int k = 0; k < kindCount; k++) {
            long maxForKind = MathUtils.satAdd(sameSpace[k], totalEmpty) / perParallel[k];
            high = (int) Math.min(high, maxForKind);
            totalPerParallel = MathUtils.satAdd(totalPerParallel, perParallel[k]);
            totalSameSpace = MathUtils.satAdd(totalSameSpace, sameSpace[k]);
        }
        if (totalPerParallel > 0) {
            high = (int) Math.min(high, MathUtils.satAdd(totalSameSpace, totalEmpty) / totalPerParallel);
        }
        if (high <= 0) {
            return 0;
        }
        Arrays.sort(emptyCaps, 0, emptyCount);
        reverse(emptyCaps, emptyCount);

        long[] overflow = new long[kindCount];
        if (canPack(perParallel, sameSpace, kindCount, emptyCaps, emptyCount, high, overflow)) {
            return high;
        }
        if (high == 1 || !canPack(perParallel, sameSpace, kindCount, emptyCaps, emptyCount, 1, overflow)) {
            return 0;
        }
        int low = 1;
        high--;
        while (low < high) {
            int middle = low + (int) (((long) high - low + 1) / 2);
            if (canPack(perParallel, sameSpace, kindCount, emptyCaps, emptyCount, middle, overflow)) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    private static boolean canPack(
            long[] perParallel,
            long[] sameSpace,
            int kindCount,
            int[] emptyDesc,
            int emptyCount,
            int parallel,
            long[] overflow) {
        int count = 0;
        for (int k = 0; k < kindCount; k++) {
            long need = MathUtils.satMul(perParallel[k], parallel);
            if (need > sameSpace[k]) {
                overflow[count++] = need - sameSpace[k];
            }
        }
        if (count == 0) {
            return true;
        }
        if (count > emptyCount) {
            return false;
        }
        Arrays.sort(overflow, 0, count);
        int emptyIdx = 0;
        for (int i = count - 1; i >= 0; i--) {
            long remaining = overflow[i];
            while (remaining > 0) {
                if (emptyIdx >= emptyCount) {
                    return false;
                }
                remaining -= emptyDesc[emptyIdx++];
            }
        }
        return true;
    }

    private static int searchFilteredPackableParallel(
            long[] perParallel,
            long[] sameSpace,
            long[] kindEmpty,
            int kindCount,
            int[] emptyCaps,
            @Nullable boolean[][] emptyAccepts,
            @Nullable boolean[] emptyRespectsStack,
            @Nullable int[] kindMaxStack,
            int emptyCount,
            long totalEmpty,
            int maximum) {
        int high = maximum;
        long totalPerParallel = 0;
        long totalSameSpace = 0;
        for (int k = 0; k < kindCount; k++) {
            long maxForKind = MathUtils.satAdd(sameSpace[k], kindEmpty[k]) / perParallel[k];
            high = (int) Math.min(high, maxForKind);
            totalPerParallel = MathUtils.satAdd(totalPerParallel, perParallel[k]);
            totalSameSpace = MathUtils.satAdd(totalSameSpace, sameSpace[k]);
        }
        if (totalPerParallel > 0) {
            high = (int) Math.min(high, MathUtils.satAdd(totalSameSpace, totalEmpty) / totalPerParallel);
        }
        if (high <= 0) {
            return 0;
        }
        int[] slotOrder = new int[emptyCount];
        long[] slotKeys = new long[emptyCount];
        for (int i = 0; i < emptyCount; i++) {
            slotOrder[i] = i;
            boolean limited = emptyRespectsStack != null && emptyRespectsStack[i];
            slotKeys[i] = ((long) emptyCaps[i] << 1) | (limited ? 0L : 1L);
        }
        sortIndicesDesc(slotOrder, slotKeys, emptyCount);

        int[] kindOrder = new int[kindCount];
        long[] overflow = new long[kindCount];
        boolean[] used = new boolean[emptyCount];
        if (canPackFiltered(
                perParallel,
                sameSpace,
                kindCount,
                emptyCaps,
                emptyAccepts,
                emptyRespectsStack,
                kindMaxStack,
                slotOrder,
                emptyCount,
                high,
                kindOrder,
                overflow,
                used)) {
            return high;
        }
        if (high == 1
                || !canPackFiltered(
                        perParallel,
                        sameSpace,
                        kindCount,
                        emptyCaps,
                        emptyAccepts,
                        emptyRespectsStack,
                        kindMaxStack,
                        slotOrder,
                        emptyCount,
                        1,
                        kindOrder,
                        overflow,
                        used)) {
            return 0;
        }
        int low = 1;
        high--;
        while (low < high) {
            int middle = low + (int) (((long) high - low + 1) / 2);
            if (canPackFiltered(
                    perParallel,
                    sameSpace,
                    kindCount,
                    emptyCaps,
                    emptyAccepts,
                    emptyRespectsStack,
                    kindMaxStack,
                    slotOrder,
                    emptyCount,
                    middle,
                    kindOrder,
                    overflow,
                    used)) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    private static boolean canPackFiltered(
            long[] perParallel,
            long[] sameSpace,
            int kindCount,
            int[] emptyCaps,
            @Nullable boolean[][] emptyAccepts,
            @Nullable boolean[] emptyRespectsStack,
            @Nullable int[] kindMaxStack,
            int[] slotOrder,
            int emptyCount,
            int parallel,
            int[] kindOrder,
            long[] overflow,
            boolean[] used) {
        int count = 0;
        for (int k = 0; k < kindCount; k++) {
            long need = MathUtils.satMul(perParallel[k], parallel);
            if (need > sameSpace[k]) {
                kindOrder[count] = k;
                overflow[count] = need - sameSpace[k];
                count++;
            }
        }
        if (count == 0) {
            return true;
        }
        if (count > emptyCount) {
            return false;
        }
        sortIndicesDesc(kindOrder, overflow, count);
        Arrays.fill(used, 0, emptyCount, false);
        for (int i = 0; i < count; i++) {
            int kind = kindOrder[i];
            long remaining = overflow[i];
            for (int e = 0; e < emptyCount && remaining > 0; e++) {
                if (used[e]) {
                    continue;
                }
                int slot = slotOrder[e];
                boolean[] accepts = emptyAccepts != null ? emptyAccepts[slot] : null;
                if (accepts != null && !accepts[kind]) {
                    continue;
                }
                int cap = emptyRespectsStack != null && emptyRespectsStack[slot]
                        ? Math.min(emptyCaps[slot], kindMaxStack[kind])
                        : emptyCaps[slot];
                if (cap <= 0) {
                    continue;
                }
                remaining -= cap;
                used[e] = true;
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    private static ItemStack insertSingleItem(
            List<MachinePart.ItemPart> outputBuses, ItemStack output, boolean[] touched) {
        int busCount = outputBuses.size();
        int[] order = new int[busCount];
        long[] available = new long[busCount];
        int candidates = 0;
        for (int i = 0; i < busCount; i++) {
            long space = busAvailableForItem(outputBuses.get(i), output);
            if (space > 0) {
                order[candidates] = i;
                available[candidates] = space;
                candidates++;
            }
        }
        sortIndicesDesc(order, available, candidates);

        ItemStack remaining = output.copy();
        for (int c = 0; c < candidates && !remaining.isEmpty(); c++) {
            int busIdx = order[c];
            MachinePart.ItemPart bus = outputBuses.get(busIdx);
            int before = remaining.getCount();
            insertIntoBus(bus, remaining, true);
            if (!remaining.isEmpty()) {
                insertIntoBus(bus, remaining, false);
            }
            if (remaining.getCount() < before) {
                touched[busIdx] = true;
            }
        }
        return remaining;
    }

    private static List<ItemStack> insertMultipleItems(
            List<MachinePart.ItemPart> outputBuses, List<ItemStack> outputs, boolean[] touched) {
        int busCount = outputBuses.size();
        int[] order = new int[busCount];
        long[] available = new long[busCount];
        List<ItemStack> remainingList = new ArrayList<>(outputs.size());
        for (ItemStack stack : outputs) {
            remainingList.add(stack.copy());
        }

        // 第一阶段：先填满所有已有同类物品的槽位，优先可用空间最大的总线
        for (ItemStack remaining : remainingList) {
            if (remaining.isEmpty()) {
                continue;
            }
            int candidates = 0;
            for (int i = 0; i < busCount; i++) {
                long space = busSameItemSpace(outputBuses.get(i), remaining);
                if (space > 0) {
                    order[candidates] = i;
                    available[candidates] = space;
                    candidates++;
                }
            }
            sortIndicesDesc(order, available, candidates);
            for (int c = 0; c < candidates && !remaining.isEmpty(); c++) {
                int busIdx = order[c];
                int before = remaining.getCount();
                insertIntoBus(outputBuses.get(busIdx), remaining, true);
                if (remaining.getCount() < before) {
                    touched[busIdx] = true;
                }
            }
        }

        // 第二阶段：剩余产物按数量降序占用空槽，优先单槽容量及所属总线空余容量最大的槽位
        List<ItemStack> pending = new ArrayList<>();
        for (ItemStack remaining : remainingList) {
            if (!remaining.isEmpty()) {
                pending.add(remaining);
            }
        }
        if (pending.isEmpty()) {
            return List.of();
        }
        pending.sort((left, right) -> Integer.compare(right.getCount(), left.getCount()));

        long[] busEmptyTotals = new long[busCount];
        List<EmptySlot> emptySlots = new ArrayList<>();
        for (int i = 0; i < busCount; i++) {
            MachinePart.ItemPart bus = outputBuses.get(i);
            IItemHandlerModifiable storage = bus.storage();
            boolean respectsStackLimit = bus.respectsMaxStackSize();
            long busEmpty = 0;
            int slots = bus.slotCount();
            for (int slot = 0; slot < slots; slot++) {
                if (storage.getStackInSlot(slot).isEmpty()) {
                    int limit = storage.getSlotLimit(slot);
                    if (limit > 0) {
                        busEmpty = MathUtils.satAdd(busEmpty, limit);
                        emptySlots.add(new EmptySlot(i, slot, limit, respectsStackLimit));
                    }
                }
            }
            busEmptyTotals[i] = busEmpty;
        }
        emptySlots.sort((left, right) -> {
            int cmp = Integer.compare(right.capacity, left.capacity);
            if (cmp != 0) {
                return cmp;
            }
            cmp = Boolean.compare(left.respectsMaxStackSize, right.respectsMaxStackSize);
            if (cmp != 0) {
                return cmp;
            }
            cmp = Long.compare(busEmptyTotals[right.partIndex], busEmptyTotals[left.partIndex]);
            if (cmp != 0) {
                return cmp;
            }
            cmp = Integer.compare(left.partIndex, right.partIndex);
            return cmp != 0 ? cmp : Integer.compare(left.slotIndex, right.slotIndex);
        });

        boolean[] usedEmpty = new boolean[emptySlots.size()];
        for (ItemStack remaining : pending) {
            for (int e = 0; e < emptySlots.size() && !remaining.isEmpty(); e++) {
                if (usedEmpty[e]) {
                    continue;
                }
                EmptySlot target = emptySlots.get(e);
                MachinePart.ItemPart bus = outputBuses.get(target.partIndex);
                int moved = insertIntoItemSlot(bus, bus.storage(), target.slotIndex, remaining, false);
                if (moved > 0) {
                    remaining.shrink(moved);
                    usedEmpty[e] = true;
                    touched[target.partIndex] = true;
                }
            }
        }

        List<ItemStack> leftovers = new ArrayList<>();
        for (ItemStack remaining : pending) {
            if (!remaining.isEmpty()) {
                leftovers.add(remaining);
            }
        }
        return leftovers;
    }

    private static FluidStack insertSingleFluid(
            List<MachinePart.FluidPart> outputHatches, FluidStack output, boolean[] touched) {
        int hatchCount = outputHatches.size();
        int[] order = new int[hatchCount];
        long[] available = new long[hatchCount];
        int candidates = 0;
        for (int i = 0; i < hatchCount; i++) {
            long space = hatchAvailableForFluid(outputHatches.get(i), output);
            if (space > 0) {
                order[candidates] = i;
                available[candidates] = space;
                candidates++;
            }
        }
        sortIndicesDesc(order, available, candidates);

        FluidStack remaining = output.copy();
        for (int c = 0; c < candidates && !remaining.isEmpty(); c++) {
            int hatchIdx = order[c];
            MachinePart.FluidPart hatch = outputHatches.get(hatchIdx);
            int before = remaining.getAmount();
            insertIntoHatch(hatch, remaining, true);
            if (!remaining.isEmpty()) {
                insertIntoHatch(hatch, remaining, false);
            }
            if (remaining.getAmount() < before) {
                touched[hatchIdx] = true;
            }
        }
        return remaining;
    }

    private static List<FluidStack> insertMultipleFluids(
            List<MachinePart.FluidPart> outputHatches, List<FluidStack> outputs, boolean[] touched) {
        int hatchCount = outputHatches.size();
        int[] order = new int[hatchCount];
        long[] available = new long[hatchCount];
        List<FluidStack> remainingList = new ArrayList<>(outputs.size());
        for (FluidStack stack : outputs) {
            remainingList.add(stack.copy());
        }

        for (FluidStack remaining : remainingList) {
            if (remaining.isEmpty()) {
                continue;
            }
            int candidates = 0;
            for (int i = 0; i < hatchCount; i++) {
                long space = hatchSameFluidSpace(outputHatches.get(i), remaining);
                if (space > 0) {
                    order[candidates] = i;
                    available[candidates] = space;
                    candidates++;
                }
            }
            sortIndicesDesc(order, available, candidates);
            for (int c = 0; c < candidates && !remaining.isEmpty(); c++) {
                int hatchIdx = order[c];
                int before = remaining.getAmount();
                insertIntoHatch(outputHatches.get(hatchIdx), remaining, true);
                if (remaining.getAmount() < before) {
                    touched[hatchIdx] = true;
                }
            }
        }

        List<FluidStack> pending = new ArrayList<>();
        for (FluidStack remaining : remainingList) {
            if (!remaining.isEmpty()) {
                pending.add(remaining);
            }
        }
        if (pending.isEmpty()) {
            return List.of();
        }
        pending.sort((left, right) -> Integer.compare(right.getAmount(), left.getAmount()));

        long[] hatchEmptyTotals = new long[hatchCount];
        List<EmptySlot> emptyTanks = new ArrayList<>();
        for (int i = 0; i < hatchCount; i++) {
            MachinePart.FluidPart hatch = outputHatches.get(i);
            long hatchEmpty = 0;
            int tanks = hatch.tankCount();
            for (int index = 0; index < tanks; index++) {
                FluidTank tank = hatch.tank(index);
                if (tank.isEmpty() && tank.getCapacity() > 0) {
                    hatchEmpty = MathUtils.satAdd(hatchEmpty, tank.getCapacity());
                    emptyTanks.add(new EmptySlot(i, index, tank.getCapacity(), false));
                }
            }
            hatchEmptyTotals[i] = hatchEmpty;
        }
        emptyTanks.sort((left, right) -> {
            int cmp = Integer.compare(right.capacity, left.capacity);
            if (cmp != 0) {
                return cmp;
            }
            cmp = Long.compare(hatchEmptyTotals[right.partIndex], hatchEmptyTotals[left.partIndex]);
            if (cmp != 0) {
                return cmp;
            }
            cmp = Integer.compare(left.partIndex, right.partIndex);
            return cmp != 0 ? cmp : Integer.compare(left.slotIndex, right.slotIndex);
        });

        boolean[] usedEmpty = new boolean[emptyTanks.size()];
        for (FluidStack remaining : pending) {
            for (int e = 0; e < emptyTanks.size() && !remaining.isEmpty(); e++) {
                if (usedEmpty[e]) {
                    continue;
                }
                EmptySlot target = emptyTanks.get(e);
                FluidTank tank = outputHatches.get(target.partIndex).tank(target.slotIndex);
                int filled = tank.fill(remaining, IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) {
                    remaining.shrink(filled);
                    usedEmpty[e] = true;
                    touched[target.partIndex] = true;
                }
            }
        }

        List<FluidStack> leftovers = new ArrayList<>();
        for (FluidStack remaining : pending) {
            if (!remaining.isEmpty()) {
                leftovers.add(remaining);
            }
        }
        return leftovers;
    }

    private static void insertIntoBus(MachinePart.ItemPart bus, ItemStack remaining, boolean sameItemOnly) {
        IItemHandlerModifiable storage = bus.storage();
        int slots = bus.slotCount();
        for (int slot = 0; slot < slots && !remaining.isEmpty(); slot++) {
            int moved = insertIntoItemSlot(bus, storage, slot, remaining, sameItemOnly);
            if (moved > 0) {
                remaining.shrink(moved);
            }
        }
    }

    private static int insertIntoItemSlot(
            MachinePart.ItemPart bus,
            IItemHandlerModifiable storage,
            int slot,
            ItemStack remaining,
            boolean sameItemOnly) {
        ItemStack current = storage.getStackInSlot(slot);
        int limit = bus.slotLimit(slot, remaining);
        if (limit <= 0) {
            return 0;
        }
        if (sameItemOnly) {
            if (current.isEmpty()
                    || !ItemStack.isSameItemSameTags(current, remaining)
                    || !storage.isItemValid(slot, remaining)) {
                return 0;
            }
            int space = limit - current.getCount();
            if (space <= 0) {
                return 0;
            }
            int moved = Math.min(remaining.getCount(), space);
            storage.setStackInSlot(slot, current.copyWithCount(current.getCount() + moved));
            return moved;
        }
        if (!current.isEmpty() || !storage.isItemValid(slot, remaining)) {
            return 0;
        }
        int moved = Math.min(remaining.getCount(), limit);
        if (moved <= 0) {
            return 0;
        }
        storage.setStackInSlot(slot, remaining.copyWithCount(moved));
        return moved;
    }

    private static void insertIntoHatch(MachinePart.FluidPart hatch, FluidStack remaining, boolean sameFluidOnly) {
        int tanks = hatch.tankCount();
        for (int index = 0; index < tanks && !remaining.isEmpty(); index++) {
            FluidTank tank = hatch.tank(index);
            FluidStack current = tank.getFluid();
            if (sameFluidOnly ? !current.isFluidEqual(remaining) : !current.isEmpty()) {
                continue;
            }
            int filled = tank.fill(remaining, IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0) {
                remaining.shrink(filled);
            }
        }
    }

    private static long busAvailableForItem(MachinePart.ItemPart bus, ItemStack stack) {
        IItemHandlerModifiable storage = bus.storage();
        int slots = bus.slotCount();
        long available = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack current = storage.getStackInSlot(slot);
            int limit = bus.slotLimit(slot, stack);
            if (limit <= 0) {
                continue;
            }
            if (current.isEmpty()) {
                if (storage.isItemValid(slot, stack)) {
                    available = MathUtils.satAdd(available, limit);
                }
            } else if (ItemStack.isSameItemSameTags(current, stack) && storage.isItemValid(slot, stack)) {
                int space = limit - current.getCount();
                if (space > 0) {
                    available = MathUtils.satAdd(available, space);
                }
            }
        }
        return available;
    }

    private static long busSameItemSpace(MachinePart.ItemPart bus, ItemStack stack) {
        IItemHandlerModifiable storage = bus.storage();
        int slots = bus.slotCount();
        long available = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack current = storage.getStackInSlot(slot);
            if (!current.isEmpty()
                    && ItemStack.isSameItemSameTags(current, stack)
                    && storage.isItemValid(slot, stack)) {
                int space = bus.slotLimit(slot, stack) - current.getCount();
                if (space > 0) {
                    available = MathUtils.satAdd(available, space);
                }
            }
        }
        return available;
    }

    private static long hatchAvailableForFluid(MachinePart.FluidPart hatch, FluidStack stack) {
        int tanks = hatch.tankCount();
        long available = 0;
        for (int index = 0; index < tanks; index++) {
            FluidTank tank = hatch.tank(index);
            FluidStack current = tank.getFluid();
            int capacity = tank.getCapacity();
            if (current.isEmpty()) {
                if (capacity > 0 && tank.isFluidValid(stack)) {
                    available = MathUtils.satAdd(available, capacity);
                }
            } else if (current.isFluidEqual(stack) && tank.isFluidValid(stack)) {
                int space = capacity - current.getAmount();
                if (space > 0) {
                    available = MathUtils.satAdd(available, space);
                }
            }
        }
        return available;
    }

    private static long hatchSameFluidSpace(MachinePart.FluidPart hatch, FluidStack stack) {
        int tanks = hatch.tankCount();
        long available = 0;
        for (int index = 0; index < tanks; index++) {
            FluidTank tank = hatch.tank(index);
            FluidStack current = tank.getFluid();
            if (!current.isEmpty() && current.isFluidEqual(stack) && tank.isFluidValid(stack)) {
                int space = tank.getCapacity() - current.getAmount();
                if (space > 0) {
                    available = MathUtils.satAdd(available, space);
                }
            }
        }
        return available;
    }

    private static List<ItemStack> mergeItems(List<ItemStack> produced) {
        if (produced.size() <= 1) {
            return produced;
        }
        List<ItemStack> merged = new ArrayList<>(produced.size());
        for (ItemStack stack : produced) {
            if (stack.isEmpty()) {
                continue;
            }
            boolean combined = false;
            for (ItemStack existing : merged) {
                if (ItemStack.isSameItemSameTags(existing, stack)
                        && (long) existing.getCount() + stack.getCount() <= Integer.MAX_VALUE) {
                    existing.grow(stack.getCount());
                    combined = true;
                    break;
                }
            }
            if (!combined) {
                merged.add(stack.copy());
            }
        }
        return merged;
    }

    private static List<FluidStack> mergeFluids(List<FluidStack> produced) {
        if (produced.size() <= 1) {
            return produced;
        }
        List<FluidStack> merged = new ArrayList<>(produced.size());
        for (FluidStack stack : produced) {
            if (stack.isEmpty()) {
                continue;
            }
            boolean combined = false;
            for (FluidStack existing : merged) {
                if (existing.isFluidEqual(stack)
                        && (long) existing.getAmount() + stack.getAmount() <= Integer.MAX_VALUE) {
                    existing.grow(stack.getAmount());
                    combined = true;
                    break;
                }
            }
            if (!combined) {
                merged.add(stack.copy());
            }
        }
        return merged;
    }

    private static int findSameItem(List<ItemStack> list, int size, ItemStack target) {
        for (int i = 0; i < size; i++) {
            if (ItemStack.isSameItemSameTags(list.get(i), target)) {
                return i;
            }
        }
        return -1;
    }

    private static int findSameFluid(List<FluidStack> list, int size, FluidStack target) {
        for (int i = 0; i < size; i++) {
            if (list.get(i).isFluidEqual(target)) {
                return i;
            }
        }
        return -1;
    }

    private static void sortIndicesDesc(int[] indices, long[] scores, int length) {
        for (int i = 1; i < length; i++) {
            int idx = indices[i];
            long score = scores[i];
            int j = i - 1;
            while (j >= 0 && scores[j] < score) {
                indices[j + 1] = indices[j];
                scores[j + 1] = scores[j];
                j--;
            }
            indices[j + 1] = idx;
            scores[j + 1] = score;
        }
    }

    private static void reverse(int[] array, int length) {
        for (int left = 0, right = length - 1; left < right; left++, right--) {
            int tmp = array[left];
            array[left] = array[right];
            array[right] = tmp;
        }
    }

    private record EmptySlot(int partIndex, int slotIndex, int capacity, boolean respectsMaxStackSize) {}
}
