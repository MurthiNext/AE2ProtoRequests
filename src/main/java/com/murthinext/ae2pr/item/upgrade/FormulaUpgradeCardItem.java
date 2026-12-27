package com.murthinext.ae2pr.item.upgrade;

import appeng.items.materials.UpgradeCardItem;
import com.murthinext.ae2pr.api.text.Voltage;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeCard;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeDefinition;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class FormulaUpgradeCardItem extends UpgradeCardItem implements FormulaUpgradeCard {
    private final FormulaUpgradeDefinition definition;

    public FormulaUpgradeCardItem(Properties properties, FormulaUpgradeDefinition definition) {
        super(properties);
        this.definition = definition;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Voltage.name(getDescriptionId(stack));
    }

    @Override
    public Component getDescription() {
        return Voltage.name(getDescriptionId());
    }

    public FormulaUpgradeDefinition definition() {
        return definition;
    }

    @Override
    public FormulaUpgradeDefinition formulaDefinition() {
        return definition;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        String key = switch (definition.type()) {
            case SPEED -> "tooltip.ae2pr.machine_upgrade.inscription.speed";
            case PARALLEL -> "tooltip.ae2pr.machine_upgrade.inscription.parallel";
            case ENERGY -> "tooltip.ae2pr.machine_upgrade.inscription.energy";
        };
        lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(
                        "tooltip.ae2pr.machine_upgrade.formula",
                        definition.formula().source())
                .withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, level, lines, flag);
    }
}
