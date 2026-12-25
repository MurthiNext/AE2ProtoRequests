package com.murthinext.ae2pr.mixin.ae2.accessor;

import appeng.client.Point;
import appeng.client.gui.widgets.CPUSelectionList;
import appeng.menu.me.crafting.CraftingStatusMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 {@link CPUSelectionList} 内部的鼠标命中检测方法。
 *
 * <ul>
 *     <li>{@code hitTestCpu}（Invoker）：根据鼠标坐标定位对应的 CPU 列表条目，供重复订单 tooltip 扩展使用。</li>
 * </ul>
 */
@Mixin(value = CPUSelectionList.class, remap = false)
public interface CPUSelectionListAccessor {

    @Invoker("hitTestCpu")
    CraftingStatusMenu.CraftingCpuListEntry ae2pr$hitTestCpu(Point mousePos);
}
