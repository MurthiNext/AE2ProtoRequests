package com.murthinext.ae2pr.mixin.minecraft.world.level.gameevent;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.murthinext.ae2pr.effect.echo.EchoVibrations;
import net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListenerRegistry;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 当游戏事件（振动）由携带回响效果的生物产生时，扩大幽匿感测体等监听器的接收半径。
 *
 * <ul>
 *     <li>{@code visitInRangeListeners}（WrapMethod）：在遍历监听器前后通过 {@link EchoVibrations#begin} / {@link EchoVibrations#end} 维护当前事件源的回响上下文栈。</li>
 *     <li>{@code getPostableListenerPosition}（ModifyExpressionValue on {@code GameEventListener#getListenerRadius}）：处于回响事件上下文时通过 {@link EchoVibrations#expandRadius} 扩大监听半径。</li>
 * </ul>
 */
@Mixin(EuclideanGameEventListenerRegistry.class)
public abstract class EuclideanGameEventListenerRegistryMixin {

    @WrapMethod(method = "visitInRangeListeners")
    private boolean ae2pr$wrapEchoVibration(
            GameEvent event,
            Vec3 source,
            GameEvent.Context context,
            GameEventListenerRegistry.ListenerVisitor visitor,
            Operation<Boolean> original) {
        EchoVibrations.begin(context);
        try {
            return original.call(event, source, context, visitor);
        } finally {
            EchoVibrations.end();
        }
    }

    @ModifyExpressionValue(
            method = "getPostableListenerPosition",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/level/gameevent/GameEventListener;getListenerRadius()I"))
    private static int ae2pr$expandEchoListenerRadius(int original) {
        return EchoVibrations.expandRadius(original);
    }
}
