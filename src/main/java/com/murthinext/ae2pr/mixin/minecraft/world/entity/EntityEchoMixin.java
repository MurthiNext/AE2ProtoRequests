package com.murthinext.ae2pr.mixin.minecraft.world.entity;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.murthinext.ae2pr.effect.echo.EchoAudio;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 在实体发出行走脚步声期间建立回响音频上下文，并放大携带回响效果实体的脚步声音量。
 *
 * <ul>
 *     <li>{@code walkingStepSound}（WrapMethod）：调用前后维护 {@link EchoAudio#beginStep()} 与 {@link EchoAudio#endStep()} 线程标记。</li>
 *     <li>{@code playSound(SoundEvent, float, float)}（ModifyVariable {@code volume} at HEAD）：在脚步声上下文中调用 {@link EchoAudio#amplifyStep} 放大音量。</li>
 * </ul>
 */
@Mixin(Entity.class)
public abstract class EntityEchoMixin {

    @WrapMethod(method = "walkingStepSound")
    private void ae2pr$wrapEchoStep(BlockPos pos, BlockState state, Operation<Void> original) {
        EchoAudio.beginStep();
        try {
            original.call(pos, state);
        } finally {
            EchoAudio.endStep();
        }
    }

    @ModifyVariable(
            method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0)
    private float ae2pr$amplifyEchoStep(float volume) {
        return EchoAudio.amplifyStep((Entity) (Object) this, volume);
    }
}
