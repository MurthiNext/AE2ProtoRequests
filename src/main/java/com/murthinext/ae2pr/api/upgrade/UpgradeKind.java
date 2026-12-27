package com.murthinext.ae2pr.api.upgrade;

import appeng.core.definitions.AEItems;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public sealed interface UpgradeKind permits UpgradeKind.Base, FormulaUpgradeType {

    enum Base implements UpgradeKind {
        BASE
    }

    UpgradeKind BASE = Base.BASE;
    FormulaUpgradeType SPEED = FormulaUpgradeType.SPEED;
    FormulaUpgradeType PARALLEL = FormulaUpgradeType.PARALLEL;
    FormulaUpgradeType ENERGY = FormulaUpgradeType.ENERGY;

    static List<UpgradeKind> values() {
        return List.of(BASE, SPEED, PARALLEL, ENERGY);
    }

    @Nullable
    static UpgradeKind of(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.getItem() instanceof BaseUpgradeCard) {
            return BASE;
        }
        if (stack.getItem() instanceof FormulaUpgradeCard card) {
            return card.formulaDefinition().type();
        }
        if (AEItems.SPEED_CARD.isSameAs(stack)) {
            return SPEED;
        }
        return null;
    }
}
