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

/**
 * 折叠升级卡悬浮提示中的适用机器列表，改为按住 Shift 时展开。
 *
 * <ul>
 *     <li>{@code appendHoverText}（ModifyExpressionValue on {@code Upgrades#getTooltipLinesForCard}）：当启用对应客户端配置且未按住 Shift 时返回空列表，并向提示行追加按 Shift 展开说明。</li>
 * </ul>
 */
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
        if (ClientConfig.UPGRADE_CARD_SHIFT_FOR_SUPPORTED.get() && !original.isEmpty() && !Screen.hasShiftDown()) {
            lines.add(Component.translatable("tooltip.ae2pr.upgrade_card.shift_for_supported"));
            return List.of();
        }
        return original;
    }
}
