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

// 合成状态界面：CPU 条目与 tooltip 追加重复轮次信息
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
