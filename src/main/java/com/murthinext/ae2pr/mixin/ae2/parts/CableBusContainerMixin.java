package com.murthinext.ae2pr.mixin.ae2.parts;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.parts.CableBusContainer;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.device.sky_dome.SkyDomeAnnihilationPlanePart;
import com.murthinext.ae2pr.device.sky_dome.SkyDomeAnnihilationPlanePartItem;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 限制天穹破坏面板在 AE2 线缆总线中的放置位置与朝向。
 *
 * <ul>
 *     <li>{@code canAddPart}（ModifyReturnValue at RETURN）：当待放置部件为 {@link SkyDomeAnnihilationPlanePartItem} 时，追加 {@link SkyDomeAnnihilationPlanePart#canPlaceAt} 校验。</li>
 *     <li>{@code addPart}（HEAD）：实际添加 {@link SkyDomeAnnihilationPlanePartItem} 前再次校验 {@code canPlaceAt}，不满足条件时拦截并返回 {@code null}。</li>
 * </ul>
 */
@Mixin(value = CableBusContainer.class, remap = false)
public abstract class CableBusContainerMixin {

    @Shadow
    public abstract BlockEntity getBlockEntity();

    @ModifyReturnValue(method = "canAddPart", at = @At("RETURN"))
    private boolean ae2pr$checkSkyDomePlacement(
            boolean original, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) Direction side) {
        if (!original || !(stack.getItem() instanceof SkyDomeAnnihilationPlanePartItem)) {
            return original;
        }
        BlockEntity host = getBlockEntity();
        return SkyDomeAnnihilationPlanePart.canPlaceAt(host.getLevel(), host.getBlockPos(), side);
    }

    @Inject(method = "addPart", at = @At("HEAD"), cancellable = true)
    private <T extends IPart> void ae2pr$restrictSkyDomePlacement(
            IPartItem<T> item, Direction side, Player player, CallbackInfoReturnable<T> cir) {
        if (item instanceof SkyDomeAnnihilationPlanePartItem) {
            var host = getBlockEntity();
            if (!SkyDomeAnnihilationPlanePart.canPlaceAt(host.getLevel(), host.getBlockPos(), side)) {
                cir.setReturnValue(null);
            }
        }
    }
}
