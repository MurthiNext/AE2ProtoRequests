package com.murthinext.ae2pr.item.cell.collapsed;

import appeng.api.behaviors.GenericInternalInventory;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

final class Source {

    private final ResourceLocation id;
    private final Content content;

    private Source(ResourceLocation id, Content content) {
        this.id = id;
        this.content = content;
    }

    @Nullable
    ResourceLocation id() {
        return id;
    }

    List<GenericStack> read() {
        return content.readContents();
    }

    void clear() {
        content.clearContents();
    }

    static Source of(ResourceLocation id, Content content) {
        return new Source(id, content);
    }

    static Source of(ResourceLocation id, GenericInternalInventory inventory) {
        return of(id, new Content() {
            @Override
            public List<GenericStack> readContents() {
                var stacks = new ArrayList<GenericStack>(inventory.size());
                for (int slot = 0; slot < inventory.size(); slot++) {
                    var stack = inventory.getStack(slot);
                    if (stack != null) {
                        stacks.add(stack);
                    }
                }
                return stacks;
            }

            @Override
            public void clearContents() {
                inventory.beginBatch();
                for (int slot = 0; slot < inventory.size(); slot++) {
                    if (inventory.getStack(slot) != null) {
                        inventory.setStack(slot, null);
                    }
                }
                inventory.endBatchSuppressed();
            }
        });
    }

    static Source of(ResourceLocation id, IItemHandler handler) {
        return of(id, new Content() {
            @Override
            public List<GenericStack> readContents() {
                var stacks = new ArrayList<GenericStack>(handler.getSlots());
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    var stack = handler.getStackInSlot(slot);
                    var key = stack.isEmpty() ? null : AEItemKey.of(stack);
                    if (key != null) {
                        stacks.add(new GenericStack(key, stack.getCount()));
                    }
                }
                return stacks;
            }

            @Override
            public void clearContents() {
                clearItems(handler);
            }
        });
    }

    private static void clearItems(IItemHandler handler) {
        if (handler instanceof IItemHandlerModifiable modifiable) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                modifiable.setStackInSlot(slot, ItemStack.EMPTY);
            }
            return;
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            while (!handler.extractItem(slot, Integer.MAX_VALUE, false).isEmpty()) {
                // 只读库存第一次就返回空，循环立即结束
            }
        }
    }
}
