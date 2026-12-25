package com.murthinext.ae2pr.mixin.ae2.items.materials;

import appeng.api.parts.IPartHost;
import appeng.api.parts.SelectedPart;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.items.materials.UpgradeCardItem;
import appeng.util.InteractionUtil;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 确保手持升级卡 Shift+右键机器方块或线缆部件时，目标升级库存已提前追加槽位。
 *
 * <ul>
 *     <li>{@code onItemUseFirst}（HEAD）：在潜行交互模式下解析点击的 {@link IUpgradeableObject}（方块实体或选中线缆部件），并调用 {@link SuperStackSupport#appendUpgradeSlot} 补出升级槽。</li>
 * </ul>
 */
@Mixin(UpgradeCardItem.class)
public abstract class UpgradeCardItemUseMixin {

    @Inject(method = "onItemUseFirst", at = @At("HEAD"), remap = false)
    private void ae2pr$appendUpgradeSlot(
            ItemStack stack, UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        var player = context.getPlayer();
        if (player == null || !InteractionUtil.isInAlternateUseMode(player)) {
            return;
        }
        var host = context.getLevel().getBlockEntity(context.getClickedPos());
        IUpgradeableObject upgradable = null;
        if (host instanceof IPartHost partHost) {
            SelectedPart selected = partHost.selectPartWorld(context.getClickLocation());
            if (selected != null && selected.part instanceof IUpgradeableObject part) {
                upgradable = part;
            }
        } else if (host instanceof IUpgradeableObject blockEntity) {
            upgradable = blockEntity;
        }
        if (upgradable != null) {
            SuperStackSupport.appendUpgradeSlot(upgradable.getUpgrades());
        }
    }
}
