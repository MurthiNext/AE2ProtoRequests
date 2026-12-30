package com.murthinext.ae2pr.mixin.minecraft.client.renderer;

import appeng.items.tools.powered.MatterCannonItem;
import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.item.laser_pointer.LaserPointerItem;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 屏蔽部分手持工具的原版第一人称使用回弹动画，避免与自定义握持或后坐力表现冲突。
 *
 * <ul>
 *     <li>{@code itemUsed}（HEAD）：对应手持有 {@link LaserPointerItem}，或在启用物质炮手感优化时持有 {@link MatterCannonItem}，取消原版手臂下沉回弹。</li>
 * </ul>
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Shadow
    private ItemStack mainHandItem;

    @Shadow
    private ItemStack offHandItem;

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void ae2pr$skipCustomToolItemUsed(InteractionHand hand, CallbackInfo ci) {
        ItemStack stack = hand == InteractionHand.MAIN_HAND ? this.mainHandItem : this.offHandItem;
        if (stack.getItem() instanceof LaserPointerItem) {
            ci.cancel();
            return;
        }
        if (ServerConfig.ENABLE_BETTER_MATTER_CANNON.get() && stack.getItem() instanceof MatterCannonItem) {
            ci.cancel();
        }
    }
}
