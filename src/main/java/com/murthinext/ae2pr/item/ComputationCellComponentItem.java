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

public class ComputationCellComponentItem extends Item {

    public static final int AEV_TIER = 0;

    private static final String DESC = "tooltip.ae2pr.computation_cell_component.desc";
    private static final String LIMIT_DESC = "tooltip.ae2pr.computation_cell_component_256tops.desc";

    private final int tier;
    private final String circuit;

    public ComputationCellComponentItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        this.circuit = tier == AEV_TIER ? "aev" : "aev_d" + tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(tier == AEV_TIER ? LIMIT_DESC : DESC)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Voltage.circuit(circuit));
    }
}
