package com.murthinext.ae2pr.third_party.merequester.compat.mixin;

import appeng.client.gui.widgets.IResizableWidget;
import com.almostreliable.merequester.client.abstraction.RequesterReference;
import com.almostreliable.merequester.client.widgets.NumberField;
import com.almostreliable.merequester.client.widgets.RequestWidget;
import com.almostreliable.merequester.requester.Requests.Request;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 调整 ME Requester 终端中本模组红石请求器行的控件布局，隐藏不适用的并行数量输入框。
 *
 * <ul>
 *     <li>{@code applyRequest}（RETURN）：根据非负 {@code requesterId} 区分本模组条目与 ME Requester 原生条目；对本模组条目隐藏 {@code batchField}、清除其焦点并将 {@code amountField} 拉宽至覆盖原并行栏，复用回原生条目时恢复默认宽度与可见性。</li>
 * </ul>
 */
@Mixin(value = RequestWidget.class, remap = false)
public abstract class RequestWidgetMixin {

    // ME Requester 自身的数量框宽度（构造参数）
    @Unique
    private static final int ae2pr$BATCHED_AMOUNT_WIDTH = 52;
    // 合并并行栏后的宽度：左沿不变，右沿一直伸到提交按钮之前
    @Unique
    private static final int ae2pr$MERGED_AMOUNT_WIDTH = 106;

    @Unique
    private static final int ae2pr$FIELD_HEIGHT = 12;

    @Shadow(remap = false)
    private NumberField amountField;

    @Shadow(remap = false)
    private NumberField batchField;

    @Inject(method = "applyRequest", at = @At("RETURN"), remap = false)
    private void ae2pr$mergeBatchIntoAmount(Request request, CallbackInfo ci) {
        // 本模组请求器的 id 由方块坐标导出，恒为非负；ME Requester 自身的 id 从 Long.MIN_VALUE 递增
        boolean ours = ((RequesterReference) request.getRequesterReference()).getRequesterId() >= 0;
        ((IResizableWidget) this.amountField)
                .resize(ours ? ae2pr$MERGED_AMOUNT_WIDTH : ae2pr$BATCHED_AMOUNT_WIDTH, ae2pr$FIELD_HEIGHT);

        // applyRequest 每次都会把所有子控件设为可见，隐藏要重新施加
        this.batchField.visible = !ours;
        if (ours) {
            this.batchField.setFocused(false);
        }
    }
}
