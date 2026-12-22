package com.murthinext.ae2pr.item.upgrade;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.api.machine.MachineStat;
import com.murthinext.ae2pr.api.machine.MachineTuning;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeType;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class FormulaUpgrades {
    private FormulaUpgrades() {}

    public static double apply(IUpgradeInventory inventory, FormulaUpgradeType type, double base) {
        return apply(inventory, type, base, base * MachineTuning.speedPerCard(), null);
    }

    public static double apply(
            IUpgradeInventory inventory,
            FormulaUpgradeType type,
            double base,
            double speedPerCard,
            @Nullable List<MachineStat.Source> sources) {
        double totalDelta = 0.0;
        double current = type.combine(base, 0.0);
        int lossyEnergyCards = 0;

        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            boolean formulaCard = stack.getItem() instanceof FormulaUpgradeCardItem card
                    && card.definition().type() == type;
            boolean speedCard = AEItems.SPEED_CARD.isSameAs(stack) && type != FormulaUpgradeType.PARALLEL;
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
            if (sources != null) {
                sources.add(new MachineStat.Source(
                        Component.translatable(
                                "gui.ae2pr.multiblock.data.slot",
                                AmountText.exact(slot + 1),
                                stack.getHoverName()),
                        before,
                        current));
            }
        }

        if (type == FormulaUpgradeType.ENERGY && lossyEnergyCards > 0) {
            double before = current;
            double multiplier = Math.pow(MachineTuning.energyMultiplierPerCard(), lossyEnergyCards);
            current = Double.isFinite(multiplier) ? Math.max(0.0, current * multiplier) : before;
            if (sources != null) {
                sources.add(new MachineStat.Source(
                        Component.translatable(
                                "gui.ae2pr.multiblock.data.speed_card_penalty",
                                AEItems.SPEED_CARD.stack().getHoverName(),
                                AmountText.exact(lossyEnergyCards)),
                        before,
                        current));
            }
        }
        return current;
    }
}
