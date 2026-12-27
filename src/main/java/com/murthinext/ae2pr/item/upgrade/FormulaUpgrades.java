package com.murthinext.ae2pr.item.upgrade;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.api.machine.MachineTuningHook;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeType;
import com.murthinext.ae2pr.api.upgrade.UpgradeKind;
import com.murthinext.ae2pr.api.upgrade.UpgradeModifierHook;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class FormulaUpgrades {
    private FormulaUpgrades() {}

    public static double apply(
            IUpgradeInventory inventory,
            FormulaUpgradeType type,
            double base,
            double speedPerCard,
            Set<UpgradeKind> disabledUpgrades,
            @Nullable UpgradeModifierHook.StatRecorder recorder) {
        double current = type.combine(base, 0.0);
        if (disabledUpgrades.contains(type)) {
            return current;
        }
        boolean speedDisabled = disabledUpgrades.contains(UpgradeKind.SPEED);
        double totalDelta = 0.0;
        int lossyEnergyCards = 0;

        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            boolean formulaCard = stack.getItem() instanceof FormulaUpgradeCardItem card
                    && card.definition().type() == type;
            boolean speedCard =
                    !speedDisabled && AEItems.SPEED_CARD.isSameAs(stack) && type != FormulaUpgradeType.PARALLEL;
            if (!formulaCard && !speedCard) {
                continue;
            }
            if (speedCard && type == FormulaUpgradeType.ENERGY) {
                lossyEnergyCards += stack.getCount();
                continue;
            }
            double before = current;
            double slotDelta = 0.0;
            if (formulaCard && stack.getItem() instanceof FormulaUpgradeCardItem card) {
                slotDelta = card.definition().evaluateDelta(base) * stack.getCount();
            } else if (type == FormulaUpgradeType.SPEED) {
                slotDelta = Math.max(0.0, speedPerCard) * stack.getCount();
            }
            totalDelta += slotDelta;
            current = type.combine(base, totalDelta);
            if (recorder != null) {
                recorder.record(
                        Component.translatable(
                                "gui.ae2pr.multiblock.data.slot", AmountText.exact(slot + 1), stack.getHoverName()),
                        before,
                        current);
            }
        }

        if (type == FormulaUpgradeType.ENERGY && lossyEnergyCards > 0) {
            double before = current;
            double multiplier = Math.pow(MachineTuningHook.energyMultiplierPerCard(), lossyEnergyCards);
            current = Double.isFinite(multiplier) ? Math.max(0.0, current * multiplier) : before;
            if (recorder != null) {
                recorder.record(
                        Component.translatable(
                                "gui.ae2pr.multiblock.data.speed_card_penalty",
                                AEItems.SPEED_CARD.stack().getHoverName(),
                                AmountText.exact(lossyEnergyCards)),
                        before,
                        current);
            }
        }
        return current;
    }
}
