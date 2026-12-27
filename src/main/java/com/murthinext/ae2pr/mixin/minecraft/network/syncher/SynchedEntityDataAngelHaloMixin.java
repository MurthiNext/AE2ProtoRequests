package com.murthinext.ae2pr.mixin.minecraft.network.syncher;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import java.util.Objects;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * 在天使之环 5 级及以上保护生效时，于 {@link SynchedEntityData} 底层拦截直接向玩家生命值同步项写入降血、归零或非法浮点值的行为。
 *
 * <ul>
 *     <li>{@code set(EntityDataAccessor, Object, boolean)}（WrapMethod）：5 级及以上对受保护玩家的生命值键进行安全钳制。</li>
 *     <li>{@code assignValue}（WrapMethod）：5 级及以上在同步数据包写入实体数据时同样钳制生命值键。</li>
 * </ul>
 */
@Mixin(SynchedEntityData.class)
abstract class SynchedEntityDataAngelHaloMixin {

    @Shadow
    @Final
    private Entity entity;

    @WrapMethod(method = "set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;Z)V")
    private <T> void ae2pr$guardHealthDataSet(
            EntityDataAccessor<T> key, T value, boolean force, Operation<Void> original) {
        if (this.entity instanceof Player player
                && AngelHaloProtection.isHealthDataKey(key)
                && AngelHaloProtection.hasProtection(player, AngelHaloProtection.LEVEL_DEEP_DATA)) {
            @SuppressWarnings("unchecked")
            T safe = (T) AngelHaloProtection.sanitizeHealthObject(player, value);
            original.call(key, safe, force);
            return;
        }
        original.call(key, value, force);
    }

    @WrapMethod(method = "assignValue")
    private <T> void ae2pr$guardHealthDataAssign(
            SynchedEntityData.DataItem<T> item, SynchedEntityData.DataValue<?> value, Operation<Void> original) {
        if (this.entity instanceof Player player
                && AngelHaloProtection.isHealthDataKey(item.getAccessor())
                && AngelHaloProtection.hasProtection(player, AngelHaloProtection.LEVEL_DEEP_DATA)
                && Objects.equals(value.serializer(), item.getAccessor().getSerializer())) {
            @SuppressWarnings("unchecked")
            T safe = (T) AngelHaloProtection.sanitizeHealthObject(player, value.value());
            item.setValue(safe);
            return;
        }
        original.call(item, value);
    }
}
