package com.murthinext.ae2pr.mixin.minecraft.accessor;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露 {@link Slot} 坐标字段的写访问器，用于界面动态调整或隐藏槽位位置。
 *
 * <ul>
 *     <li>{@code x}（Mutable Accessor）：修改槽位的 X 坐标。</li>
 *     <li>{@code y}（Mutable Accessor）：修改槽位的 Y 坐标。</li>
 * </ul>
 */
@Mixin(Slot.class)
public interface SlotAccessor {

    @Accessor("x")
    @Mutable
    void ae2pr$setX(int x);

    @Accessor("y")
    @Mutable
    void ae2pr$setY(int y);
}
