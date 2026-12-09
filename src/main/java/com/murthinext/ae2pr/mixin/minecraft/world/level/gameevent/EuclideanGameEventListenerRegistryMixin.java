package com.murthinext.ae2pr.mixin.minecraft.world.level.gameevent;

import com.murthinext.ae2pr.effect.echo.EchoVibrations;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.GameEventListenerRegistry;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EuclideanGameEventListenerRegistry.class)
public abstract class EuclideanGameEventListenerRegistryMixin {

    @Inject(method = "visitInRangeListeners", at = @At("HEAD"))
    private void ae2pr$beginEchoVibration(
            GameEvent event,
            Vec3 source,
            GameEvent.Context context,
            GameEventListenerRegistry.ListenerVisitor visitor,
            CallbackInfoReturnable<Boolean> cir) {
        EchoVibrations.begin(context);
    }

    @Inject(method = "visitInRangeListeners", at = @At("RETURN"))
    private void ae2pr$endEchoVibration(
            GameEvent event,
            Vec3 source,
            GameEvent.Context context,
            GameEventListenerRegistry.ListenerVisitor visitor,
            CallbackInfoReturnable<Boolean> cir) {
        EchoVibrations.end();
    }

    @Redirect(
            method = "visitInRangeListeners",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/gameevent/EuclideanGameEventListenerRegistry;getPostableListenerPosition(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEventListener;)Ljava/util/Optional;"))
    private Optional<Vec3> ae2pr$expandEchoListenerRadius(ServerLevel level, Vec3 source, GameEventListener listener) {
        Optional<Vec3> position = listener.getListenerSource().getPosition(level);
        if (position.isEmpty()) {
            return Optional.empty();
        }
        int radius = EchoVibrations.expandRadius(listener.getListenerRadius());
        return position.get().distanceToSqr(source) > (double) (radius * radius) ? Optional.empty() : position;
    }
}
