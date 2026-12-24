package com.murthinext.ae2pr.integration.ae2.repeat_order;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.core.localization.GuiText;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.client.toast.ToastNotifier;
import com.murthinext.ae2pr.core.config.ClientConfig;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

// 客户端：重复订单完成与失败的提示声明
@OnlyIn(Dist.CLIENT)
public final class RepeatOrderToasts {

    private static final int FINISHED_TITLE_COLOR = 0xFF500050;
    private static final int FAILED_TITLE_COLOR = 0xFFB00020;
    private static final int ITEM_AMOUNT_MAX_CHARS = 5;
    private static final int FLUID_AMOUNT_MAX_CHARS = 6;

    private RepeatOrderToasts() {}

    public static void finished(@Nullable AEKey what, long amountPerRound, int totalRounds) {
        if (what == null) {
            return;
        }
        ToastNotifier.notifyCraftingFinished(
                what,
                GuiText.ToastCraftingJobFinishedTitle.text(),
                FINISHED_TITLE_COLOR,
                List.of(Component.translatable(
                        "gui.ae2pr.repeat_order.finished.text",
                        amountText(what, amountPerRound),
                        AEKeyRendering.getDisplayName(what),
                        AmountText.exact(totalRounds))));
    }

    public static void failed(
            @Nullable AEKey what, long amountPerRound, int totalRounds, int completedRounds, FailureReason reason) {
        if (what == null) {
            return;
        }
        ToastNotifier.notify(
                ClientConfig.NOTIFICATION.notifyOnFailure.get(),
                what,
                Component.translatable("gui.ae2pr.repeat_order.failed.title"),
                FAILED_TITLE_COLOR,
                List.of(
                        Component.translatable(
                                "gui.ae2pr.repeat_order.failed.text",
                                amountText(what, amountPerRound),
                                AEKeyRendering.getDisplayName(what),
                                AmountText.exact(completedRounds),
                                AmountText.exact(totalRounds)),
                        Component.translatable(
                                "gui.ae2pr.repeat_order.failed.reason", Component.translatable(reasonKey(reason)))));
    }

    private static String amountText(AEKey what, long amount) {
        if (what instanceof AEFluidKey) {
            return AmountText.compactFluid(amount, FLUID_AMOUNT_MAX_CHARS);
        }
        if (what instanceof AEItemKey) {
            return AmountText.compact(amount, ITEM_AMOUNT_MAX_CHARS);
        }
        return what.formatAmount(amount, AmountFormat.SLOT);
    }

    private static String reasonKey(FailureReason reason) {
        return switch (reason) {
            case MISSING_MATERIAL -> "gui.ae2pr.repeat_order.failed.reason.missing";
            case CPU_TOO_SMALL -> "gui.ae2pr.repeat_order.failed.reason.cpu_small";
            case CPU_BUSY -> "gui.ae2pr.repeat_order.failed.reason.cpu_busy";
            case CPU_OFFLINE -> "gui.ae2pr.repeat_order.failed.reason.cpu_offline";
            case NO_CPU -> "gui.ae2pr.repeat_order.failed.reason.no_cpu";
            case UNKNOWN -> "gui.ae2pr.repeat_order.failed.reason.unknown";
        };
    }
}
