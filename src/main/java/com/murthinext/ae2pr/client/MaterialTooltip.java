package com.murthinext.ae2pr.client;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.material.MaterialForm;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import com.murthinext.ae2pr.integration.gtceu.GtceuCompat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * 为本模组自有材料物品与流体桶显示化学式；GregTech Modern 已为同一物品显示化学式时不重复添加。
 */
@Mod.EventBusSubscriber(modid = ae2pr.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
final class MaterialTooltip {

    @Nullable
    private static volatile Map<Item, Material> materialByItem;

    private MaterialTooltip() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        Material material = materialByItem().get(stack.getItem());
        if (material == null || !material.hasFormula()) {
            return;
        }
        List<Component> tooltip = event.getToolTip();
        String formatted = material.formattedFormula();
        if (formatted.isEmpty() || GtceuCompat.displaysMaterialFormula(stack)) {
            return;
        }
        if (containsFormula(tooltip, formatted, material.formula())) {
            return;
        }
        Component line = Component.literal(formatted).withStyle(ChatFormatting.YELLOW);
        tooltip.add(tooltip.isEmpty() ? 0 : Math.min(1, tooltip.size()), line);
    }

    private static boolean containsFormula(List<Component> tooltip, String formatted, String plain) {
        for (Component line : tooltip) {
            String text = line.getString();
            if (text.equals(formatted) || text.equals(plain)) {
                return true;
            }
        }
        return false;
    }

    private static Map<Item, Material> materialByItem() {
        Map<Item, Material> current = materialByItem;
        if (current != null) {
            return current;
        }
        Map<Item, Material> built = new IdentityHashMap<>();
        for (Material material : ModMaterials.ALL) {
            for (MaterialForm form : material.forms()) {
                form.ownItem().ifPresent(item -> built.put(item.get(), material));
            }
            material.fluid().ifPresent(fluid -> built.put(fluid.bucket().get(), material));
        }
        materialByItem = built;
        return built;
    }
}
