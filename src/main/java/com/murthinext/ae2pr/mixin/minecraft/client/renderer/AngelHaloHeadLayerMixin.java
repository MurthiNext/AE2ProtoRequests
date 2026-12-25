package com.murthinext.ae2pr.mixin.minecraft.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.item.angel_halo.AngelHaloMotion;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在玩家头饰渲染层中为天使光环注入延迟跟随缓动变换。
 *
 * <ul>
 *     <li>{@code render}（INVOKE {@code ModelPart#translateAndRotate} 前）：当渲染对象为 {@link AbstractClientPlayer} 时调用 {@link AngelHaloMotion#apply} 叠加光环位移与旋转滞后。</li>
 * </ul>
 */
@Mixin(CustomHeadLayer.class)
abstract class AngelHaloHeadLayerMixin<T extends LivingEntity, M extends EntityModel<T> & HeadedModel>
        extends RenderLayer<T, M> {
    protected AngelHaloHeadLayerMixin(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Inject(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/model/geom/ModelPart;translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void ae2pr$easeAngelHalo(
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            T entity,
            float limbSwing,
            float limbAmount,
            float partialTick,
            float age,
            float relativeHeadYaw,
            float pitch,
            CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player) {
            AngelHaloMotion.apply(player, getParentModel().getHead(), poses, partialTick, relativeHeadYaw);
        }
    }
}
