package com.murthinext.ae2pr.requester.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露 {@link Slot} 坐标字段的写访问器，供请求器界面 {@code RequestSlot} 随滚动偏移调整槽位位置。
 *
 * <ul>
 *     <li>{@code x}（Accessor）：设置槽位的 X 坐标。</li>
 *     <li>{@code y}（Accessor）：设置槽位的 Y 坐标。</li>
 * </ul>
 */
@SuppressWarnings("ALL")
@Mixin(Slot.class)
public interface SlotMixin {
    @Accessor("x")
    void ae2pr$setX(int x);

    @Accessor("y")
    void ae2pr$setY(int y);
}
