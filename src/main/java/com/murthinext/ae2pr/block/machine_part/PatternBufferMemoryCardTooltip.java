package com.murthinext.ae2pr.block.machine_part;

import appeng.api.implementations.items.IMemoryCard;
import com.murthinext.ae2pr.ae2pr;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
final class PatternBufferMemoryCardTooltip {

    private PatternBufferMemoryCardTooltip() {}

    @SubscribeEvent
    static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof IMemoryCard card)) {
            return;
        }
        GlobalPos target = PatternBufferLink.readFromCard(card, stack);
        if (target != null) {
            event.getToolTip().add(PatternBufferLink.formatCardTooltip(target));
        }
    }
}
