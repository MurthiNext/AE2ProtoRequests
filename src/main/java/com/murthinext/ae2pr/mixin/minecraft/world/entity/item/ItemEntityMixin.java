package com.murthinext.ae2pr.mixin.minecraft.world.entity.item;

import com.murthinext.ae2pr.block.cauldron.CauldronKeptEntity;
import com.murthinext.ae2pr.recipe.world_interaction.ComplexWorldInteractions;
import com.murthinext.ae2pr.recipe.world_interaction.WorldInteractionEntity;
import com.murthinext.ae2pr.recipe.world_interaction.WorldInteractionProgress;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 为 {@link ItemEntity} 接入复杂世界交互配方进度、炼药锅保活及特定伤害保护逻辑。
 *
 * <ul>
 *     <li>实现 {@link WorldInteractionEntity}：在物品实体上持有 {@link WorldInteractionProgress} 状态对象。</li>
 *     <li>实现 {@link CauldronKeptEntity#ae2pr$resetAge()}：重置阴影字段 {@code age} 为 0，防止炼药锅内物品过期消失。</li>
 *     <li>{@code tick}（RETURN）：每 tick 调用 {@link ComplexWorldInteractions#onItemTick} 推进复杂世界交互。</li>
 *     <li>{@code hurt}（HEAD）：在受到爆炸或火焰伤害时分别尝试触发爆炸交互或火焰保护，命中时取消伤害并返回 {@code false}。</li>
 * </ul>
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin implements WorldInteractionEntity, CauldronKeptEntity {

    @Shadow
    private int age;

    @Unique
    private final WorldInteractionProgress ae2pr$interactionProgress = new WorldInteractionProgress();

    @Override
    public WorldInteractionProgress ae2pr$getWorldInteractionProgress() {
        return ae2pr$interactionProgress;
    }

    @Override
    public void ae2pr$resetAge() {
        age = 0;
    }

    @Inject(method = "tick()V", at = @At("RETURN"))
    private void ae2pr$onTick(CallbackInfo ci) {
        ComplexWorldInteractions.onItemTick((ItemEntity) (Object) this);
    }

    @Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("HEAD"), cancellable = true)
    private void ae2pr$onHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ItemEntity item = (ItemEntity) (Object) this;
        if ((source.is(DamageTypeTags.IS_EXPLOSION)
                        && ComplexWorldInteractions.tryExplosion(item, source.getDirectEntity()))
                || (source.is(DamageTypeTags.IS_FIRE) && ComplexWorldInteractions.protectFromFire(item))) {
            cir.setReturnValue(false);
        }
    }
}
