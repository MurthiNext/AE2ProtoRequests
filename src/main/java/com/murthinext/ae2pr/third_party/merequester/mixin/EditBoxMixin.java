package com.murthinext.ae2pr.third_party.merequester.mixin;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露 {@link EditBox} 的可编辑状态字段，供请求器客户端组件查询。
 *
 * <ul>
 *     <li>{@code isEditable}（Accessor）：读取输入框当前是否可编辑。</li>
 * </ul>
 */
@SuppressWarnings("ALL")
@Mixin(EditBox.class)
public interface EditBoxMixin {
    @Accessor("isEditable")
    boolean ae2pr$isEditable();
}
