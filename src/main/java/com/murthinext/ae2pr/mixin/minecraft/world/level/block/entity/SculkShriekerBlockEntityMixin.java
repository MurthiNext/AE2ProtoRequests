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

/**
 * 允许幽匿尖啸体在触发尖啸时，有概率将正上方的有瑕幽匿水晶母岩升级为无瑕幽匿水晶母岩。
 *
 * <ul>
 *     <li>{@code shriek}（TAIL）：校验上方方块、可选的 {@code CAN_SUMMON} 状态及 {@link SculkInfection#SHRIEKER_UPGRADE_CHANCE} 概率，满足条件时替换为无瑕幽匿水晶母岩并播放转化特效。</li>
 * </ul>
 */
@Mixin(SculkShriekerBlockEntity.class)
public abstract class SculkShriekerBlockEntityMixin {

    @Inject(method = "shriek", at = @At("TAIL"))
    private void ae2pr$convertFlawedBudding(ServerLevel level, @Nullable Entity source, CallbackInfo ci) {
        SculkShriekerBlockEntity shrieker = (SculkShriekerBlockEntity) (Object) this;
        BlockPos above = shrieker.getBlockPos().above();
        if (!level.getBlockState(above).is(ModBlocks.FLAWED_BUDDING_SCULK_CRYSTAL.get())) {
            return;
        }
        if (ServerConfig.SHRIEKER_REQUIRES_CAN_SUMMON.get()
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
