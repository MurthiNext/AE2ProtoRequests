package com.murthinext.ae2pr.mixin.minecraft.client.player;

import com.murthinext.ae2pr.effect.echo.EchoAudio;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 为携带回响效果的本地玩家放大脚步声播放音量。
 *
 * <ul>
 *     <li>{@code playSound(SoundEvent, float, float)}（ModifyVariable {@code volume} at HEAD）：在脚步声上下文中通过 {@link EchoAudio#amplifyStep} 调整音量参数。</li>
 * </ul>
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerEchoMixin {

    @ModifyVariable(
            method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0)
    private float ae2pr$amplifyEchoStep(float volume) {
        return EchoAudio.amplifyStep((LocalPlayer) (Object) this, volume);
    }
}
