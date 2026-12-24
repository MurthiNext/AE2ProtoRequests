package com.murthinext.ae2pr.mixin.ae2.items.materials;

import appeng.items.materials.UpgradeCardItem;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.core.config.ClientConfig;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 升级卡的适用机器列表仅在按住 Shift 时显示
@Mixin(UpgradeCardItem.class)
public abstract class UpgradeCardItemMixin {

    @ModifyExpressionValue(
            method = "appendHoverText",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/api/upgrades/Upgrades;getTooltipLinesForCard(Lnet/minecraft/world/level/ItemLike;)Ljava/util/List;",
                            remap = false))
    private List<Component> ae2pr$collapseSupportedBy(
            List<Component> original, @Local(argsOnly = true) List<Component> lines) {
        if (ClientConfig.TOOLTIP.upgradeCardShiftForSupported.get() && !original.isEmpty() && !Screen.hasShiftDown()) {
            lines.add(Component.translatable("tooltip.ae2pr.upgrade_card.shift_for_supported"));
            return List.of();
        }
        return original;
    }
}
