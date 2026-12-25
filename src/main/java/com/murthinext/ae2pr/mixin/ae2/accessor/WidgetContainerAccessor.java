package com.murthinext.ae2pr.mixin.ae2.accessor;

import appeng.client.gui.ICompositeWidget;
import appeng.client.gui.WidgetContainer;
import java.util.Map;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露 {@link WidgetContainer} 内部的控件注册表，用于在追加升级面板前检查同名控件。
 *
 * <ul>
 *     <li>{@code widgets}（Accessor）：读取普通控件映射表。</li>
 *     <li>{@code compositeWidgets}（Accessor）：读取复合控件映射表。</li>
 * </ul>
 */
@Mixin(value = WidgetContainer.class, remap = false)
public interface WidgetContainerAccessor {

    @Accessor("widgets")
    Map<String, AbstractWidget> ae2pr$getWidgets();

    @Accessor("compositeWidgets")
    Map<String, ICompositeWidget> ae2pr$getCompositeWidgets();
}
