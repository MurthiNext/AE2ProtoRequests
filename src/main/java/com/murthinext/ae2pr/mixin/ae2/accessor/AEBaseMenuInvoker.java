package com.murthinext.ae2pr.mixin.ae2.accessor;

import appeng.menu.AEBaseMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 {@link AEBaseMenu} 内部的客户端动作发送方法。
 *
 * <ul>
 *     <li>{@code sendClientAction}（Invoker）：以类型擦除签名暴露 {@code sendClientAction(String, Object)}，供界面 Mixin 向服务端发送自定义菜单动作。</li>
 * </ul>
 */
@Mixin(value = AEBaseMenu.class, remap = false)
public interface AEBaseMenuInvoker {
    @Invoker("sendClientAction")
    void ae2pr$sendClientAction(String action, Object arg);
}
