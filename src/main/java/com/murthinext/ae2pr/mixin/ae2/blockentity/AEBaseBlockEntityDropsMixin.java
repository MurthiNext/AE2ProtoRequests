package com.murthinext.ae2pr.mixin.ae2.blockentity;

import appeng.blockentity.AEBaseBlockEntity;
import com.murthinext.ae2pr.item.cell.collapsed.CollapseHandler;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 AE2 方块实体生成额外掉落物前拦截并尝试坍缩其物品库存。
 *
 * <ul>
 *     <li>{@code addAdditionalDrops}（HEAD）：调用 {@link CollapseHandler#collapseInto}，在启用坍缩且物品总量达到阈值时将内容物打包为坍缩元件并清空原库存。</li>
 * </ul>
 */
@Mixin(value = AEBaseBlockEntity.class, priority = 500, remap = false)
public abstract class AEBaseBlockEntityDropsMixin {

    @Inject(method = "addAdditionalDrops", at = @At("HEAD"), remap = false)
    private void ae2pr$collapseContents(Level level, BlockPos pos, List<ItemStack> drops, CallbackInfo ci) {
        CollapseHandler.collapseInto((AEBaseBlockEntity) (Object) this, drops);
    }
}
