package com.murthinext.ae2pr.block.machine_part;

import com.murthinext.ae2pr.api.util.StackUtils;
import java.util.function.Supplier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

class DisplaySlot extends Slot {

    private final Supplier<ItemStack> source;

    DisplaySlot(Supplier<ItemStack> source, int x, int y) {
        super(new SimpleContainer(1), 0, x, y);
        this.source = source;
    }

    @Override
    public ItemStack getItem() {
        ItemStack stack = source.get();
        return StackUtils.singleCopy(stack);
    }

    @Override
    public void set(ItemStack stack) {}

    @Override
    public void setChanged() {}

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public boolean mayPickup(Player player) {
        return false;
    }

    @Override
    public ItemStack remove(int amount) {
        return ItemStack.EMPTY;
    }
}
