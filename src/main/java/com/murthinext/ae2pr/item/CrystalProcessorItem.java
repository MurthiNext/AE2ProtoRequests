package com.murthinext.ae2pr.item;

import com.murthinext.ae2pr.api.text.Voltage;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class CrystalProcessorItem extends Item {

    private static final String DESC = "tooltip.ae2pr.crystal_processor.desc";

    private final String tier;
    private final Voltage effect;

    public CrystalProcessorItem(Properties properties, String tier, Voltage effect) {
        super(properties);
        this.tier = tier;
        this.effect = effect;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(DESC).withStyle(ChatFormatting.GRAY));
        tooltip.add(CircuitTooltips.circuit(tier, effect));
    }
}
