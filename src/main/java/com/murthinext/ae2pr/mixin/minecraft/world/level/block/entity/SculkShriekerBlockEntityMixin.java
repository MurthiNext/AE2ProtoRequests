package com.murthinext.ae2pr.mixin.minecraft.world.level.block.entity;

import com.murthinext.ae2pr.block.sculk.SculkInfection;
import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SculkShriekerBlockEntity.class)
public abstract class SculkShriekerBlockEntityMixin {

    @Inject(method = "shriek", at = @At("TAIL"))
    private void ae2pr$convertFlawedBudding(ServerLevel level, @Nullable Entity source, CallbackInfo ci) {
        SculkShriekerBlockEntity shrieker = (SculkShriekerBlockEntity) (Object) this;
        BlockPos above = shrieker.getBlockPos().above();
        if (!level.getBlockState(above).is(ModBlocks.FLAWED_BUDDING_SCULK_CRYSTAL.get())) {
            return;
        }
        if (ServerConfig.SCULK.shriekerRequiresCanSummon.get()
                && !shrieker.getBlockState().getValue(SculkShriekerBlock.CAN_SUMMON)) {
            return;
        }
        if (level.getRandom().nextInt(SculkInfection.SHRIEKER_UPGRADE_CHANCE) != 0) {
            return;
        }
        level.setBlockAndUpdate(
                above, ModBlocks.FLAWLESS_BUDDING_SCULK_CRYSTAL.get().defaultBlockState());
        SculkInfection.playConversionEffects(level, above);
    }
}
