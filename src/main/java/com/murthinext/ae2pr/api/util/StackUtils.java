package com.murthinext.ae2pr.api.util;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public final class StackUtils {

    private StackUtils() {}

    public static boolean itemsEqual(ItemStack left, ItemStack right) {
        if (left.isEmpty() && right.isEmpty()) {
            return true;
        }
        return left.getCount() == right.getCount() && ItemStack.isSameItemSameTags(left, right);
    }

    public static boolean itemListsEqual(@Nullable List<ItemStack> left, @Nullable List<ItemStack> right) {
        if (left == null || right == null || left.size() != right.size()) {
            return false;
        }
        for (int i = 0; i < left.size(); i++) {
            if (!ItemStack.matches(left.get(i), right.get(i))) {
                return false;
            }
        }
        return true;
    }

    public static boolean fluidsEqual(FluidStack left, FluidStack right) {
        if (left.isEmpty() || right.isEmpty()) {
            return left.isEmpty() && right.isEmpty();
        }
        return left.getAmount() == right.getAmount() && left.isFluidEqual(right);
    }

    public static boolean fluidListsEqual(@Nullable List<FluidStack> left, @Nullable List<FluidStack> right) {
        if (left == null || right == null || left.size() != right.size()) {
            return false;
        }
        for (int i = 0; i < left.size(); i++) {
            if (!fluidsEqual(left.get(i), right.get(i))) {
                return false;
            }
        }
        return true;
    }

    public static ItemStack singleCopy(ItemStack stack) {
        return stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }
}
