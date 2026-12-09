package com.murthinext.ae2pr.mixin.minecraft.world.entity;

import com.murthinext.ae2pr.effect.echo.EchoAudio;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityEchoMixin {

    @Inject(method = "walkingStepSound", at = @At("HEAD"))
    private void ae2pr$beginEchoStep(BlockPos pos, BlockState state, CallbackInfo ci) {
        EchoAudio.beginStep();
    }

    @Inject(method = "walkingStepSound", at = @At("RETURN"))
    private void ae2pr$endEchoStep(BlockPos pos, BlockState state, CallbackInfo ci) {
        EchoAudio.endStep();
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
