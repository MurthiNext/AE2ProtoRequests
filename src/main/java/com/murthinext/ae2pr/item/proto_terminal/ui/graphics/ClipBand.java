package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 面板或动态数据流边界的矩形裁剪块
@OnlyIn(Dist.CLIENT)
public record ClipBand(int left, int top, int right, int bottom) {}
