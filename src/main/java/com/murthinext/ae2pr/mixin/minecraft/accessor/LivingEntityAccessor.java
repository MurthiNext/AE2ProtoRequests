package com.murthinext.ae2pr.mixin.minecraft.accessor;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露 {@link LivingEntity} 的生命值同步键与死亡标志字段供天使之环保护逻辑读写。
 *
 * <ul>
 *     <li>{@code DATA_HEALTH_ID}（Accessor）：获取生命值对应的 {@link EntityDataAccessor}。</li>
 *     <li>{@code dead}（Accessor）：读写实体的内部死亡标记。</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {

    @Accessor("DATA_HEALTH_ID")
    static EntityDataAccessor<Float> ae2pr$getDataHealthId() {
        throw new AssertionError();
    }

    @Accessor("dead")
    boolean ae2pr$isDead();

    @Accessor("dead")
    void ae2pr$setDead(boolean dead);
}
