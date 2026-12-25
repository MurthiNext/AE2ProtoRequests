package com.murthinext.ae2pr.mixin.minecraft.world.entity.player;

import com.murthinext.ae2pr.effect.echo.EchoAudio;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 为携带回响效果的玩家放大行走脚步声音量（覆盖 {@code Player} 对 {@code playSound} 的重写）。
 *
 * <ul>
 *     <li>{@code playSound(SoundEvent, float, float)}（ModifyVariable {@code volume} at HEAD）：在脚步声上下文中通过 {@link EchoAudio#amplifyStep} 放大音量。</li>
 * </ul>
 */
@Mixin(Player.class)
public abstract class PlayerEchoMixin {

    @ModifyVariable(
            method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0)
    private float ae2pr$amplifyEchoStep(float volume) {
        return EchoAudio.amplifyStep((Player) (Object) this, volume);
    }
}
