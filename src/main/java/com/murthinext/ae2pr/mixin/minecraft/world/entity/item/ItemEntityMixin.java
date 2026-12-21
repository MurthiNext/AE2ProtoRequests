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

// 物品实体的复杂世界交互与伤害保护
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
