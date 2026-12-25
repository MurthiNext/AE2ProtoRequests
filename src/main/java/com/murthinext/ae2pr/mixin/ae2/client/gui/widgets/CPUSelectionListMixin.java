package com.murthinext.ae2pr.mixin.ae2.client.gui.widgets;

import appeng.client.Point;
import appeng.client.gui.Tooltip;
import appeng.client.gui.widgets.CPUSelectionList;
import appeng.menu.me.crafting.CraftingStatusMenu;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.integration.ae2.repeat_order.CpuRoundInfo;
import com.murthinext.ae2pr.integration.ae2.repeat_order.client.ClientRepeatOrderState;
import com.murthinext.ae2pr.mixin.ae2.accessor.CPUSelectionListAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 在合成状态界面的 CPU 列表与悬浮提示中追加重复订单当前轮次信息。
 *
 * <ul>
 *     <li>{@code getCpuName}（ModifyReturnValue at RETURN）：当 CPU 存在重复订单记录时，在名称后追加金色 {@code (当前轮/总轮次)} 文本。</li>
 *     <li>{@code getTooltip}（ModifyReturnValue at RETURN）：根据鼠标命中 CPU 的序号查询重复订单状态，并在原 tooltip 中追加轮次说明行。</li>
 * </ul>
 */
@Mixin(value = CPUSelectionList.class, remap = false)
public abstract class CPUSelectionListMixin {

    @ModifyReturnValue(method = "getCpuName", at = @At("RETURN"))
    private Component ae2pr$appendRoundToName(
            Component original, @Local(argsOnly = true) CraftingStatusMenu.CraftingCpuListEntry cpu) {
        CpuRoundInfo info = ClientRepeatOrderState.get(cpu.serial());
        if (info == null) {
            return original;
        }
        return original.copy()
                .append(Component.literal(
                                " (" + AmountText.exact(info.round()) + "/" + AmountText.exact(info.total()) + ")")
                        .withStyle(ChatFormatting.GOLD));
    }

    @ModifyReturnValue(method = "getTooltip", at = @At("RETURN"))
    private Tooltip ae2pr$appendRepeatTooltip(
            Tooltip original,
            @Local(argsOnly = true, ordinal = 0) int mouseX,
            @Local(argsOnly = true, ordinal = 1) int mouseY) {
        if (original == null) {
            return null;
        }
        CraftingStatusMenu.CraftingCpuListEntry cpu =
                ((CPUSelectionListAccessor) this).ae2pr$hitTestCpu(new Point(mouseX, mouseY));
        if (cpu == null) {
            return original;
        }
        CpuRoundInfo info = ClientRepeatOrderState.get(cpu.serial());
        if (info == null) {
            return original;
        }

        List<Component> lines = new ArrayList<>(original.getContent());
        lines.add(Component.translatable(
                "gui.ae2pr.repeat_order.tooltip.round",
                AmountText.exact(info.round()),
                AmountText.exact(info.total())));

        return new Tooltip(lines);
    }
}
