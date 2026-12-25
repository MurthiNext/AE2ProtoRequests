package com.murthinext.ae2pr.mixin.ae2.accessor;

import appeng.api.networking.crafting.ICraftingCPU;
import appeng.menu.me.crafting.CraftingStatusMenu;
import com.google.common.collect.ImmutableSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 {@link CraftingStatusMenu} 的 CPU 列表与序号映射方法，用于同步重复订单轮次。
 *
 * <ul>
 *     <li>{@code lastCpuSet}（Accessor）：读取菜单最近一次同步的合成 CPU 集合。</li>
 *     <li>{@code getOrAssignCpuSerial}（Invoker）：获取或分配指定 CPU 的客户端同步序号。</li>
 * </ul>
 */
@Mixin(value = CraftingStatusMenu.class, remap = false)
public interface CraftingStatusMenuAccessor {

    @Accessor("lastCpuSet")
    ImmutableSet<ICraftingCPU> ae2pr$getLastCpuSet();

    @Invoker("getOrAssignCpuSerial")
    int ae2pr$getOrAssignCpuSerial(ICraftingCPU cpu);
}
