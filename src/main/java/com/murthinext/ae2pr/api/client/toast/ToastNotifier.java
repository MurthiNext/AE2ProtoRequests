package com.murthinext.ae2pr.api.client.toast;

import appeng.api.stacks.AEKey;
import appeng.client.gui.me.common.MEStorageScreen;
import appeng.core.AEConfig;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.util.SearchInventoryEvent;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

// 通知门控：终端界面内静默，且要求随身携带已连接的有电无线终端
@OnlyIn(Dist.CLIENT)
public final class ToastNotifier {

    private ToastNotifier() {}

    public static boolean canNotify() {
        var minecraft = Minecraft.getInstance();
        return !(minecraft.screen instanceof MEStorageScreen<?>)
                && minecraft.player != null
                && hasLinkedWirelessTerminal(minecraft.player);
    }

    public static boolean canNotifyCraftingFinished() {
        return AEConfig.instance().isNotifyForFinishedCraftingJobs() && canNotify();
    }

    public static boolean hasLinkedWirelessTerminal(LocalPlayer player) {
        for (var stack : SearchInventoryEvent.getItems(player)) {
            if (!stack.isEmpty()
                    && stack.getItem() instanceof WirelessTerminalItem terminal
                    && terminal.getAECurrentPower(stack) > 0
                    && terminal.getLinkedPosition(stack) != null) {
                return true;
            }
        }
        return false;
    }

    public static void notify(
            boolean enabled, @Nullable AEKey what, Component title, int titleColor, List<Component> bodyLines) {
        if (enabled && canNotify()) {
            AEKeyToast.show(what, title, titleColor, bodyLines);
        }
    }

    public static void notifyCraftingFinished(
            @Nullable AEKey what, Component title, int titleColor, List<Component> bodyLines) {
        if (canNotifyCraftingFinished()) {
            AEKeyToast.show(what, title, titleColor, bodyLines);
        }
    }
}
