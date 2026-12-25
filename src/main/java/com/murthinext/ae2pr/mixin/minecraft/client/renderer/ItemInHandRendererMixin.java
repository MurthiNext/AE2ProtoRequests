package com.murthinext.ae2pr.mixin.minecraft.client.renderer;

import appeng.items.tools.powered.MatterCannonItem;
import com.murthinext.ae2pr.core.config.ServerConfig;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 开启物质炮手感优化时屏蔽原版第一人称手臂使用回弹动画，避免与自定义后坐力叠加。
 *
 * <ul>
 *     <li>{@code itemUsed}（HEAD）：启用物质炮手感优化且对应手持有 {@link MatterCannonItem} 时取消原版手臂下沉回弹。</li>
 * </ul>
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Shadow
    private ItemStack mainHandItem;

    @Shadow
    private ItemStack offHandItem;

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void ae2pr$skipMatterCannonItemUsed(InteractionHand hand, CallbackInfo ci) {
        if (!ServerConfig.ENABLE_BETTER_MATTER_CANNON.get()) {
            return;
        }
        ItemStack stack = hand == InteractionHand.MAIN_HAND ? this.mainHandItem : this.offHandItem;
        if (stack.getItem() instanceof MatterCannonItem) {
            ci.cancel();
        }
    }
}
