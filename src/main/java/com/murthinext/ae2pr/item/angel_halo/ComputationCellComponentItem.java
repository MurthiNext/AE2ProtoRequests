package com.murthinext.ae2pr.item.angel_halo;

import com.murthinext.ae2pr.api.text.Voltage;
import com.murthinext.ae2pr.item.CircuitTooltips;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class ComputationCellComponentItem extends Item {

    public static final String AEV = "aev";

    private static final String DESC = "tooltip.ae2pr.computation_cell_component.desc";
    private static final String LIMIT_DESC = "tooltip.ae2pr.computation_cell_component_256tops.desc";

    private final String circuit;
    private final Voltage effect;

    public ComputationCellComponentItem(Properties properties, String circuit, Voltage effect) {
        super(properties);
        this.circuit = circuit;
        this.effect = effect;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(
                Component.translatable(AEV.equals(circuit) ? LIMIT_DESC : DESC).withStyle(ChatFormatting.GRAY));
        tooltip.add(CircuitTooltips.circuit(circuit, effect));
    }
}
