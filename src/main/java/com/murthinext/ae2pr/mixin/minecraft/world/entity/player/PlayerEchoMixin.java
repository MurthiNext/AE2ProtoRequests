package com.murthinext.ae2pr.mixin.minecraft.world.entity.player;

import com.murthinext.ae2pr.effect.echo.EchoAudio;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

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
