package com.murthinext.ae2pr.mixin.minecraft.world.level.block.entity;

import com.murthinext.ae2pr.core.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SculkShriekerBlockEntity.class)
public abstract class SculkShriekerBlockEntityMixin {

    @Inject(method = "shriek", at = @At("TAIL"))
    private void ae2pr$convertFlawedBudding(ServerLevel level, @Nullable Entity source, CallbackInfo ci) {
        BlockPos above =
                ((SculkShriekerBlockEntity) (Object) this).getBlockPos().above();
        if (!level.getBlockState(above).is(ModBlocks.FLAWED_BUDDING_SCULK_CRYSTAL.get())) {
            return;
        }
        if (level.getRandom().nextInt(3) != 0) {
            return;
        }
        level.setBlockAndUpdate(
                above, ModBlocks.FLAWLESS_BUDDING_SCULK_CRYSTAL.get().defaultBlockState());
        level.playSound(null, above, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
