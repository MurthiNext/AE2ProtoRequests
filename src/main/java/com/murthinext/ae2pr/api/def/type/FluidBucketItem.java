package com.murthinext.ae2pr.api.def.type;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.capability.wrappers.FluidBucketWrapper;
import org.jetbrains.annotations.Nullable;

/**
 * 流体桶物品，名称由流体类型名套用统一模板生成，tooltip 显示该流体是否存在方块态。
 * BucketItem 只给自身类型补流体 capability，子类必须自己提供。
 */
public class FluidBucketItem extends BucketItem {

    private static final String NAME_KEY = "item.ae2pr.fluid_bucket";

    private final boolean placeable;

    public FluidBucketItem(Supplier<? extends Fluid> fluid, Properties properties, boolean placeable) {
        super(fluid, properties);
        this.placeable = placeable;
    }

    @Override
    public Component getDescription() {
        return bucketName();
    }

    @Override
    public Component getName(ItemStack stack) {
        return bucketName();
    }

    private Component bucketName() {
        return Component.translatable(NAME_KEY, getFluid().getFluidType().getDescription());
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new FluidBucketWrapper(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(
                        placeable ? "tooltip.ae2pr.bucket.placeable" : "tooltip.ae2pr.bucket.unplaceable")
                .withStyle(ChatFormatting.GRAY));
    }
}
