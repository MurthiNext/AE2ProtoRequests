package com.murthinext.ae2pr.mixin.minecraft.world.level.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.murthinext.ae2pr.block.sculk.SculkInfection;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SculkVeinBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 在幽匿催化放置幽匿块或幽匿脉络重新生长后，触发对相邻母岩方块的幽匿感染。
 *
 * <ul>
 *     <li>{@code attemptPlaceSculk}（WrapOperation on {@code LevelAccessor#setBlock}）：服务端放置幽匿块成功后调用 {@link SculkInfection#tryInfectAdjacent}。</li>
 *     <li>{@code regrow}（RETURN）：服务端脉络再生返回 {@code true} 时调用 {@link SculkInfection#tryInfectAdjacent}。</li>
 * </ul>
 */
@Mixin(SculkVeinBlock.class)
public abstract class SculkVeinBlockMixin {

    @WrapOperation(
            method = "attemptPlaceSculk",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/LevelAccessor;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean ae2pr$infectAfterSculkPlacement(
            LevelAccessor level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        boolean placed = original.call(level, pos, state, flags);
        if (placed && level instanceof ServerLevel serverLevel) {
            SculkInfection.tryInfectAdjacent(serverLevel, pos);
        }
        return placed;
    }

    @Inject(method = "regrow", at = @At("RETURN"))
    private static void ae2pr$infectAfterVeinRegrow(
            LevelAccessor level,
            BlockPos pos,
            BlockState state,
            Collection<Direction> facings,
            CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && level instanceof ServerLevel serverLevel) {
            SculkInfection.tryInfectAdjacent(serverLevel, pos);
        }
    }
}
