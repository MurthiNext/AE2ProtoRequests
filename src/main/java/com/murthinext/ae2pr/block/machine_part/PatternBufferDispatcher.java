package com.murthinext.ae2pr.block.machine_part;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

final class PatternBufferDispatcher {

    private PatternBufferDispatcher() {}

    @SuppressWarnings("unchecked")
    static boolean dispatch(
            MEPatternBufferBlockEntity master,
            IPatternDetails details,
            KeyCounter[] inputs,
            @Nullable IGrid callingGrid) {
        if (callingGrid == null || !master.isOnline() || master.networkGrid() != callingGrid) {
            return false;
        }
        Object[] matched = matchSlot(master, details);
        if (matched == null) {
            return false;
        }
        int matchedSlot = (Integer) matched[0];
        IPatternDetails baseDetails = (IPatternDetails) matched[1];
        List<Object[]> targets = collectTargets(master, matchedSlot, baseDetails, callingGrid);
        if (targets.isEmpty()) {
            return false;
        }

        Object[] batch = resolveBatch(baseDetails, details, inputs);
        Map<AEKey, BigInteger> unitInputs = (Map<AEKey, BigInteger>) batch[1];
        if (unitInputs.isEmpty()) {
            return false;
        }

        int count = targets.size();
        long batches = (Long) batch[0];
        int start = master.advanceSlotCursor(matchedSlot, count, batches);
        ItemStack patternStack = master.patterns().getStackInSlot(matchedSlot);

        if (batches == 1L || count == 1) {
            Object[] chosen = targets.get(start);
            Map<AEKey, BigInteger> total = scaleBatch(unitInputs, batches);
            accept(chosen, baseDetails, patternStack, total);
            return true;
        }

        long baseShare = batches / count;
        long remainder = batches % count;
        for (int i = 0; i < count; i++) {
            long share = baseShare + (i < remainder ? 1L : 0L);
            if (share <= 0L) {
                continue;
            }
            Object[] chosen = targets.get((start + i) % count);
            Map<AEKey, BigInteger> portion = scaleBatch(unitInputs, share);
            accept(chosen, baseDetails, patternStack, portion);
        }
        return true;
    }

    private static void accept(
            Object[] target, IPatternDetails baseDetails, ItemStack patternStack, Map<AEKey, BigInteger> inputs) {
        ((AbstractPatternBufferBlockEntity) target[0])
                .acceptSlotBatch((Integer) target[1], baseDetails, patternStack, inputs);
    }

    @Nullable
    private static Object[] matchSlot(MEPatternBufferBlockEntity master, IPatternDetails incoming) {
        for (int i = 0; i < AbstractPatternBufferBlockEntity.SIZE; i++) {
            IPatternDetails slotDetails = master.slotDetails(i);
            if (incoming.equals(slotDetails)) {
                return new Object[] {i, slotDetails};
            }
        }
        for (int i = 0; i < AbstractPatternBufferBlockEntity.SIZE; i++) {
            IPatternDetails slotDetails = master.slotDetails(i);
            if (slotDetails != null && incoming.getDefinition().equals(slotDetails.getDefinition())) {
                return new Object[] {i, slotDetails};
            }
        }
        return null;
    }

    private static List<Object[]> collectTargets(
            MEPatternBufferBlockEntity master, int preferredSlot, IPatternDetails baseDetails, IGrid callingGrid) {
        List<Object[]> targets = new ArrayList<>();
        tryAddTarget(targets, master, preferredSlot, baseDetails, callingGrid);
        GlobalPos masterPos = master.globalPos();
        if (masterPos != null) {
            for (MEPatternBufferMirrorBlockEntity mirror : PatternBufferMirrorRegistry.mirrorsOf(masterPos)) {
                tryAddTarget(targets, mirror, preferredSlot, baseDetails, callingGrid);
            }
        }
        return targets;
    }

    private static void tryAddTarget(
            List<Object[]> targets,
            AbstractPatternBufferBlockEntity candidate,
            int preferredSlot,
            IPatternDetails baseDetails,
            IGrid callingGrid) {
        if (!candidate.isOnline() || candidate.networkGrid() != callingGrid || !candidate.isControllerAccepting()) {
            return;
        }
        int slotIndex = candidate.findReceivableSlot(preferredSlot, baseDetails);
        if (slotIndex >= 0) {
            targets.add(new Object[] {candidate, slotIndex});
        }
    }

    // 仅当入料为原样板精确整数倍且全部原料可整除时才按整份拆分，绝不拆解单份样板内部材料
    private static Object[] resolveBatch(IPatternDetails baseDetails, IPatternDetails incoming, KeyCounter[] inputs) {
        Map<AEKey, BigInteger> totals = new LinkedHashMap<>();
        incoming.pushInputsToExternalInventory(inputs, (key, amount) -> {
            if (amount > 0L) {
                totals.merge(key, BigInteger.valueOf(amount), BigInteger::add);
            }
        });
        if (totals.isEmpty() || incoming.equals(baseDetails)) {
            return new Object[] {1L, totals};
        }

        long multiplier = detectMultiplier(baseDetails, incoming, inputs);
        if (multiplier <= 1L) {
            return new Object[] {1L, totals};
        }

        BigInteger factor = BigInteger.valueOf(multiplier);
        Map<AEKey, BigInteger> unit = new LinkedHashMap<>(totals.size());
        for (Map.Entry<AEKey, BigInteger> entry : totals.entrySet()) {
            BigInteger[] divRem = entry.getValue().divideAndRemainder(factor);
            if (divRem[0].signum() <= 0 || divRem[1].signum() != 0) {
                return new Object[] {1L, totals};
            }
            unit.put(entry.getKey(), divRem[0]);
        }
        return new Object[] {multiplier, unit};
    }

    private static long detectMultiplier(IPatternDetails baseDetails, IPatternDetails incoming, KeyCounter[] inputs) {
        IPatternDetails.IInput[] baseInputs = baseDetails.getInputs();
        IPatternDetails.IInput[] scaledInputs = incoming.getInputs();
        if (baseInputs.length == 0 || baseInputs.length != scaledInputs.length || inputs.length != baseInputs.length) {
            return 1L;
        }
        long multiplier = -1L;
        for (int i = 0; i < baseInputs.length; i++) {
            long baseMult = baseInputs[i].getMultiplier();
            long scaledMult = scaledInputs[i].getMultiplier();
            if (baseMult <= 0L || scaledMult <= baseMult || scaledMult % baseMult != 0L) {
                return 1L;
            }
            long ratio = scaledMult / baseMult;
            if (multiplier < 0L) {
                multiplier = ratio;
            } else if (multiplier != ratio) {
                return 1L;
            }
        }
        return multiplier > 1L ? multiplier : 1L;
    }

    private static Map<AEKey, BigInteger> scaleBatch(Map<AEKey, BigInteger> unitInputs, long count) {
        if (count == 1L) {
            return unitInputs;
        }
        BigInteger factor = BigInteger.valueOf(count);
        Map<AEKey, BigInteger> scaled = new LinkedHashMap<>(unitInputs.size());
        for (Map.Entry<AEKey, BigInteger> entry : unitInputs.entrySet()) {
            scaled.put(entry.getKey(), entry.getValue().multiply(factor));
        }
        return scaled;
    }
}
