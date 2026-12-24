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

// 阻止原版物质炮右键触发 itemUsed 导致第一人称手臂下沉回弹，避免与自定义后坐力叠加
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Shadow
    private ItemStack mainHandItem;

    @Shadow
    private ItemStack offHandItem;

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void ae2pr$skipMatterCannonItemUsed(InteractionHand hand, CallbackInfo ci) {
        if (!ServerConfig.CHANGE.enableBetterMatterCannon.get()) {
            return;
        }
        ItemStack stack = hand == InteractionHand.MAIN_HAND ? this.mainHandItem : this.offHandItem;
        if (stack.getItem() instanceof MatterCannonItem) {
            ci.cancel();
        }
    }
}
