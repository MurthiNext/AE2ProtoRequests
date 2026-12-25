package com.murthinext.ae2pr.item.dense_matter_cannon;

import appeng.core.AEConfig;
import appeng.items.tools.powered.MatterCannonItem;
import com.murthinext.ae2pr.core.config.ServerConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public final class MatterCannonConfig {

    public static final int WORKBENCH_PARTITION_SLOTS = 27;
    public static final String ACTION_SET_BLOCK_DAMAGE = "ae2pr_cannon_block_damage";

    private static final String BLOCK_DAMAGE_TAG = "ae2pr_block_damage";

    private MatterCannonConfig() {}

    public static boolean isEditableInWorkbench(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof DenseMatterCannonItem) {
            return true;
        }
        return stack.getItem() instanceof MatterCannonItem && ServerConfig.ENABLE_EDITABLE_MATTER_CANNON.get();
    }

    public static boolean isServerConfigAllowingBlockDamage(ItemStack stack) {
        if (stack.getItem() instanceof DenseMatterCannonItem) {
            return ServerConfig.DENSE_MATTER_CANNON_ENABLE_BLOCK_DAMAGE.get();
        }
        if (stack.getItem() instanceof MatterCannonItem) {
            return AEConfig.instance().isMatterCanonBlockDamageEnabled();
        }
        return false;
    }

    public static boolean isBlockDamageEnabled(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null || !tag.contains(BLOCK_DAMAGE_TAG) || tag.getBoolean(BLOCK_DAMAGE_TAG);
    }

    public static void setBlockDamageEnabled(ItemStack stack, boolean enabled) {
        if (enabled) {
            stack.removeTagKey(BLOCK_DAMAGE_TAG);
        } else {
            stack.getOrCreateTag().putBoolean(BLOCK_DAMAGE_TAG, false);
        }
    }

    public static boolean canDamageBlocks(ItemStack stack) {
        if (!isServerConfigAllowingBlockDamage(stack)) {
            return false;
        }
        if (stack.getItem() instanceof MatterCannonItem && !ServerConfig.ENABLE_EDITABLE_MATTER_CANNON.get()) {
            return true;
        }
        return isBlockDamageEnabled(stack);
    }

    public interface WorkbenchMenuAccess {
        boolean ae2pr$isCannonConfigAllowingBlockDamage();
    }
}
