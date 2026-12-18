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
