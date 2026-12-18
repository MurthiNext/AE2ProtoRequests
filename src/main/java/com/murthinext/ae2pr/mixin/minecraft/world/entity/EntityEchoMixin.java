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
