package com.murthinext.ae2pr.item.proto_terminal.multiblock;

import com.murthinext.ae2pr.api.machine.client.MachineStyleHook;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.multiblock.Mirror;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.StructureDiagnostic;
import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.api.multiblock.module.ModuleInstance;
import com.murthinext.ae2pr.api.multiblock.module.ModuleSnapshot;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.nextui.client.GuiTheme;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

// 浮空信息卡诊断条目构建、换行与版面度量
@OnlyIn(Dist.CLIENT)
final class InfoCardContent {

    static final int MIN_CARD_WIDTH = 176;
    static final int MAX_CARD_WIDTH = 244;
    static final int PAD_X = 9;
    static final int PAD_Y = 7;
    static final int LINE_HEIGHT = 10;
    static final int SUB_LINE_HEIGHT = 9;
    static final int TEXT_SECONDARY = 0xC6D6E8;
    static final int ACCENT_FORMED = 0x3CE2A4;

    private static final int MAX_BODY_LINES = 8;
    private static final int TEXT_MUTED = 0x879EB8;
    private static final int ACCENT_GUIDING = 0x5EC2F2;
    private static final int ACCENT_WARNING = 0xFFB84D;
    private static final int ACCENT_ERROR = 0xFF6475;

    private record Entry(Component text, int rgb, boolean indent, int bulletRgb) {}

    record WrappedEntry(FormattedCharSequence text, int rgb, boolean indent, int bulletRgb, boolean firstLine) {}

    record Layout(
            GuiTheme theme,
            int accentRgb,
            Component title,
            Component badge,
            Component progressLine,
            List<WrappedEntry> body,
            int cardWidth,
            int cardHeight,
            int titleSepY,
            int progressStartY,
            int progressBarY,
            int bodyDividerY,
            int bodyStartY) {}

    private InfoCardContent() {}

    static Layout build(
            Font font,
            ClientLevel level,
            BlockPos controllerPos,
            MultiblockControllerBlock<?> machine,
            StructureDiagnostic diagnostic,
            boolean effectiveFormed) {
        int accent = accentColor(diagnostic, effectiveFormed);
        GuiTheme theme = machineTheme(machine);
        Component machineName = machine.definition().block().getName();
        Component title = diagnostic.mirror() != Mirror.NONE
                ? Component.translatable("gui.ae2pr.proto_terminal.inspector.title.mirrored", machineName)
                : machineName;
        Component badge = Component.translatable(
                effectiveFormed
                        ? "gui.ae2pr.proto_terminal.inspector.status.formed"
                        : "gui.ae2pr.proto_terminal.inspector.status.unformed");
        Component progressLine = buildProgressLine(machine, diagnostic, effectiveFormed);

        List<Entry> rawEntries = effectiveFormed
                ? buildFormedEntries(level, controllerPos, machine, diagnostic)
                : buildUnformedEntries(diagnostic);

        int headerMinWidth = font.width(title) + font.width(badge) + 26;
        int contentMaxWidth = Math.max(headerMinWidth, font.width(progressLine) + 8);
        for (Entry entry : rawEntries) {
            int extra = entry.indent() ? 10 : 9;
            contentMaxWidth = Math.max(contentMaxWidth, font.width(entry.text()) + extra);
        }
        int innerWidth = Mth.clamp(contentMaxWidth, MIN_CARD_WIDTH - PAD_X * 2, MAX_CARD_WIDTH - PAD_X * 2);
        int cardWidth = innerWidth + PAD_X * 2;

        List<WrappedEntry> wrapped = wrapEntries(font, rawEntries, innerWidth);
        int bodyHeight = 0;
        for (WrappedEntry line : wrapped) {
            bodyHeight += line.indent() ? SUB_LINE_HEIGHT : LINE_HEIGHT;
        }

        // 卡片高度：标题区 + 标题色条 +（未成型进度条与分割线）+ 详情行
        int titleSepY = PAD_Y + 12;
        int progressStartY = titleSepY + 5;
        int progressBarY = progressStartY + 11;
        int bodyDividerY = progressBarY + 7;
        int bodyStartY = effectiveFormed ? (titleSepY + 6) : (wrapped.isEmpty() ? bodyDividerY : bodyDividerY + 5);
        int cardHeight = bodyStartY + bodyHeight + PAD_Y - 1;

        return new Layout(
                theme,
                accent,
                title,
                badge,
                progressLine,
                wrapped,
                cardWidth,
                cardHeight,
                titleSepY,
                progressStartY,
                progressBarY,
                bodyDividerY,
                bodyStartY);
    }

    static int accentColor(StructureDiagnostic diagnostic, boolean formed) {
        if (formed) {
            return ACCENT_FORMED;
        }
        if (diagnostic.hasCriticalErrors()) {
            return ACCENT_ERROR;
        }
        if (diagnostic.hasBlockingErrors()) {
            return ACCENT_WARNING;
        }
        return ACCENT_GUIDING;
    }

    private static GuiTheme machineTheme(MultiblockControllerBlock<?> machine) {
        return MachineStyleHook.isInstalled()
                ? MachineStyleHook.of(machine.definition()).theme()
                : GuiTheme.DEFAULT;
    }

    private static Component buildProgressLine(
            MultiblockControllerBlock<?> machine, StructureDiagnostic diagnostic, boolean formed) {
        if (formed) {
            return Component.empty();
        }
        MutableComponent line = Component.translatable(
                "gui.ae2pr.proto_terminal.inspector.progress",
                AmountText.exact(diagnostic.matchedCells()),
                AmountText.exact(diagnostic.totalCells()),
                AmountText.percent(diagnostic.completionRatio(), 0));
        MultiblockPattern pattern = machine.definition().structure().pattern();
        if (pattern.maxRepeatSlices() > pattern.minRepeatSlices()) {
            line.append(Component.literal(" · "))
                    .append(Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.slices", AmountText.exact(diagnostic.repeatSlices())));
        }
        return line;
    }

    private static List<Entry> buildFormedEntries(
            ClientLevel level,
            BlockPos controllerPos,
            MultiblockControllerBlock<?> machine,
            StructureDiagnostic diagnostic) {
        List<Entry> entries = new ArrayList<>();
        MultiblockPattern pattern = machine.definition().structure().pattern();
        if (pattern.maxRepeatSlices() > pattern.minRepeatSlices()) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.formed.slices",
                            AmountText.exact(diagnostic.repeatSlices())),
                    TEXT_SECONDARY,
                    false,
                    ACCENT_FORMED));
        }
        if (level.getBlockEntity(controllerPos) instanceof AbstractMultiblockControllerBlockEntity controller) {
            ModuleSnapshot modules =
                    controller.getModules().modules().isEmpty() ? diagnostic.modules() : controller.getModules();
            appendModuleEntries(entries, modules);
            entries.add(buildControllerStateEntry(controller));
        } else {
            appendModuleEntries(entries, diagnostic.modules());
            entries.add(new Entry(
                    Component.translatable("gui.ae2pr.proto_terminal.inspector.formed.ready"),
                    TEXT_SECONDARY,
                    false,
                    ACCENT_FORMED));
        }
        return entries;
    }

    private static Entry buildControllerStateEntry(AbstractMultiblockControllerBlockEntity controller) {
        AbstractMultiblockControllerBlockEntity.Error error = controller.getError();
        if (error != AbstractMultiblockControllerBlockEntity.Error.NONE && error.key() != null) {
            return new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.state.error",
                            Component.translatable("gui.ae2pr.multiblock.error." + error.key())),
                    ColorUtils.blend(ACCENT_ERROR, 0xFFFFFF, 0.22F),
                    false,
                    ACCENT_ERROR);
        }
        if (controller.isWorkPaused()) {
            return new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.state.normal",
                            Component.translatable("gui.ae2pr.multiblock.status.paused")),
                    ColorUtils.blend(ACCENT_WARNING, 0xFFFFFF, 0.25F),
                    false,
                    ACCENT_WARNING);
        }
        if (controller.isRunning()) {
            return new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.state.normal",
                            Component.translatable("gui.ae2pr.multiblock.status.running")),
                    ColorUtils.blend(ACCENT_FORMED, 0xFFFFFF, 0.25F),
                    false,
                    ACCENT_FORMED);
        }
        return new Entry(
                Component.translatable(
                        "gui.ae2pr.proto_terminal.inspector.state.normal",
                        Component.translatable("gui.ae2pr.multiblock.status.idle")),
                TEXT_SECONDARY,
                false,
                ACCENT_FORMED);
    }

    private static void appendModuleEntries(List<Entry> entries, ModuleSnapshot snapshot) {
        List<ModuleInstance> list = snapshot.modules();
        if (list.isEmpty()) {
            return;
        }
        Map<ModuleType, Map<Integer, Integer>> grouped = new LinkedHashMap<>();
        for (ModuleInstance instance : list) {
            ModuleDefinition definition = instance.definition();
            grouped.computeIfAbsent(definition.type(), ignored -> new LinkedHashMap<>())
                    .merge(definition.level(), 1, Integer::sum);
        }
        entries.add(new Entry(
                Component.translatable("gui.ae2pr.proto_terminal.inspector.formed.modules"),
                TEXT_SECONDARY,
                false,
                ACCENT_GUIDING));
        for (Map.Entry<ModuleType, Map<Integer, Integer>> typeEntry : grouped.entrySet()) {
            ModuleType type = typeEntry.getKey();
            List<Map.Entry<Integer, Integer>> levels =
                    new ArrayList<>(typeEntry.getValue().entrySet());
            levels.sort(Comparator.comparingInt(Map.Entry::getKey));
            for (Map.Entry<Integer, Integer> levelEntry : levels) {
                Component moduleLabel = Component.translatable(
                        "gui.ae2pr.proto_terminal.inspector.module.level",
                        Component.translatable(type.translationKey()),
                        AmountText.exact(levelEntry.getKey()));
                Component line = Component.translatable(
                        "gui.ae2pr.proto_terminal.inspector.module.count",
                        moduleLabel,
                        AmountText.exact(levelEntry.getValue()));
                entries.add(new Entry(line, TEXT_MUTED, true, 0));
            }
        }
    }

    private static List<Entry> buildUnformedEntries(StructureDiagnostic diagnostic) {
        List<Entry> entries = new ArrayList<>();

        if (diagnostic.unloadedCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.unloaded",
                            AmountText.exact(diagnostic.unloadedCount())),
                    ColorUtils.blend(ACCENT_WARNING, 0xFFFFFF, 0.25F),
                    false,
                    ACCENT_WARNING));
        }

        appendModuleViolations(entries, diagnostic);
        appendCountViolations(entries, diagnostic);
        appendShareConflicts(entries, diagnostic);
        appendCellErrors(entries, diagnostic);

        if (diagnostic.missingCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.missing",
                            AmountText.exact(diagnostic.missingCount())),
                    ColorUtils.blend(ACCENT_GUIDING, 0xFFFFFF, 0.25F),
                    false,
                    ACCENT_GUIDING));
            Component materials = summarizeMissingBlocks(diagnostic);
            if (materials != null) {
                entries.add(new Entry(materials, TEXT_MUTED, true, 0));
            }
        }
        return entries;
    }

    private static void appendModuleViolations(List<Entry> entries, StructureDiagnostic diagnostic) {
        int shown = 0;
        for (StructureDiagnostic.ModuleViolation violation : diagnostic.moduleViolations()) {
            if (shown++ >= 2) {
                break;
            }
            Component typeName = Component.translatable(violation.type().translationKey());
            if (violation.kind() == ModuleSnapshot.Conflict.Kind.TOO_MANY) {
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.reason.module_too_many",
                                typeName,
                                AmountText.exact(violation.actual()),
                                AmountText.exact(violation.limit())),
                        ColorUtils.blend(ACCENT_ERROR, 0xFFFFFF, 0.25F),
                        false,
                        ACCENT_ERROR));
            } else {
                entries.add(new Entry(
                        Component.translatable("gui.ae2pr.proto_terminal.inspector.reason.module_mixed", typeName),
                        ColorUtils.blend(ACCENT_ERROR, 0xFFFFFF, 0.25F),
                        false,
                        ACCENT_ERROR));
                if (violation.firstBlock() != null && violation.conflictBlock() != null) {
                    entries.add(new Entry(
                            Component.translatable(
                                    "gui.ae2pr.proto_terminal.inspector.detail.module_mixed",
                                    violation.firstBlock().getName(),
                                    violation.conflictBlock().getName()),
                            TEXT_MUTED,
                            true,
                            0));
                }
            }
        }
    }

    private static void appendCountViolations(List<Entry> entries, StructureDiagnostic diagnostic) {
        int shown = 0;
        for (StructureDiagnostic.CountViolation violation : diagnostic.countViolations()) {
            if (shown >= 2) {
                break;
            }
            Component blockName = violation.subjectBlock() != null
                    ? violation.subjectBlock().getName()
                    : Component.translatable("gui.ae2pr.proto_terminal.inspector.unknown_block");
            if (violation.kind() == StructureDiagnostic.CountViolation.Kind.TOO_MANY) {
                shown++;
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.reason.count_too_many",
                                blockName,
                                AmountText.exact(violation.actual()),
                                AmountText.exact(violation.limit())),
                        ColorUtils.blend(ACCENT_ERROR, 0xFFFFFF, 0.25F),
                        false,
                        ACCENT_ERROR));
            } else if (shouldDisplayTooFew(diagnostic, violation)) {
                shown++;
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.reason.count_too_few",
                                blockName,
                                AmountText.exact(violation.actual()),
                                AmountText.exact(violation.limit())),
                        ColorUtils.blend(ACCENT_WARNING, 0xFFFFFF, 0.25F),
                        false,
                        ACCENT_WARNING));
            }
        }
    }

    private static void appendShareConflicts(List<Entry> entries, StructureDiagnostic diagnostic) {
        if (diagnostic.shareConflictCount() <= 0) {
            return;
        }
        entries.add(new Entry(
                Component.translatable(
                        "gui.ae2pr.proto_terminal.inspector.reason.share_conflict",
                        AmountText.exact(diagnostic.shareConflictCount())),
                ColorUtils.blend(ACCENT_ERROR, 0xFFFFFF, 0.25F),
                false,
                ACCENT_ERROR));
        StructureDiagnostic.CellDiagnostic sample =
                firstCell(diagnostic, StructureDiagnostic.CellStatus.SHARE_CONFLICT);
        if (sample != null) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.detail.share_conflict",
                            formatCoords(sample.pos()),
                            sample.actualState().getBlock().getName()),
                    TEXT_MUTED,
                    true,
                    0));
        }
    }

    private static void appendCellErrors(List<Entry> entries, StructureDiagnostic diagnostic) {
        if (diagnostic.wrongBlockCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.wrong_block",
                            AmountText.exact(diagnostic.wrongBlockCount())),
                    ColorUtils.blend(ACCENT_ERROR, 0xFFFFFF, 0.25F),
                    false,
                    ACCENT_ERROR));
            StructureDiagnostic.CellDiagnostic sample =
                    firstCell(diagnostic, StructureDiagnostic.CellStatus.WRONG_BLOCK);
            if (sample != null) {
                Component expected = sample.expectedBlock() != null
                        ? sample.expectedBlock().getName()
                        : Component.translatable("gui.ae2pr.proto_terminal.inspector.unknown_block");
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.detail.wrong_block",
                                formatCoords(sample.pos()),
                                sample.actualState().getBlock().getName(),
                                expected),
                        TEXT_MUTED,
                        true,
                        0));
            }
        }

        if (diagnostic.wrongOrientationCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.wrong_orientation",
                            AmountText.exact(diagnostic.wrongOrientationCount())),
                    ColorUtils.blend(ACCENT_WARNING, 0xFFFFFF, 0.25F),
                    false,
                    ACCENT_WARNING));
            StructureDiagnostic.CellDiagnostic sample =
                    firstCell(diagnostic, StructureDiagnostic.CellStatus.WRONG_ORIENTATION);
            if (sample != null) {
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.detail.position_block",
                                formatCoords(sample.pos()),
                                sample.actualState().getBlock().getName()),
                        TEXT_MUTED,
                        true,
                        0));
            }
        }

        if (diagnostic.pipeDisconnectedCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.pipe_disconnected",
                            AmountText.exact(diagnostic.pipeDisconnectedCount())),
                    ColorUtils.blend(ACCENT_WARNING, 0xFFFFFF, 0.25F),
                    false,
                    ACCENT_WARNING));
            StructureDiagnostic.CellDiagnostic sample =
                    firstCell(diagnostic, StructureDiagnostic.CellStatus.PIPE_DISCONNECTED);
            if (sample != null) {
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.detail.position_block",
                                formatCoords(sample.pos()),
                                sample.actualState().getBlock().getName()),
                        TEXT_MUTED,
                        true,
                        0));
            }
        }
    }

    // 仅在缺失方块填满后仍不足，或已无缺失方块时提示数量下限不足，避免空地预览时冗余刷屏
    private static boolean shouldDisplayTooFew(
            StructureDiagnostic diagnostic, StructureDiagnostic.CountViolation violation) {
        if (diagnostic.missingCount() == 0) {
            return true;
        }
        Block subject = violation.subjectBlock();
        if (subject == null) {
            return false;
        }
        int potential = violation.actual();
        for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
            if (cell.status() == StructureDiagnostic.CellStatus.MISSING
                    && cell.predicate().previewBlocks().contains(subject)) {
                potential++;
            }
        }
        return potential < violation.limit();
    }

    @Nullable
    private static StructureDiagnostic.CellDiagnostic firstCell(
            StructureDiagnostic diagnostic, StructureDiagnostic.CellStatus status) {
        for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
            if (cell.status() == status) {
                return cell;
            }
        }
        return null;
    }

    @Nullable
    private static Component summarizeMissingBlocks(StructureDiagnostic diagnostic) {
        Map<Block, Integer> counts = new LinkedHashMap<>();
        for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
            if (cell.status() == StructureDiagnostic.CellStatus.MISSING && cell.expectedBlock() != null) {
                counts.merge(cell.expectedBlock(), 1, Integer::sum);
            }
        }
        if (counts.isEmpty()) {
            return null;
        }
        List<Map.Entry<Block, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Comparator.<Map.Entry<Block, Integer>>comparingInt(Map.Entry::getValue)
                .reversed());
        MutableComponent summary = Component.empty();
        int shown = Math.min(3, sorted.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                summary.append(Component.literal(" · "));
            }
            Map.Entry<Block, Integer> entry = sorted.get(i);
            summary.append(Component.translatable(
                    "gui.ae2pr.amount.count_named", entry.getKey().getName(), AmountText.exact(entry.getValue())));
        }
        if (sorted.size() > shown) {
            summary.append(Component.translatable(
                    "gui.ae2pr.proto_terminal.inspector.missing_more", AmountText.exact(sorted.size() - shown)));
        }
        return summary;
    }

    private static List<WrappedEntry> wrapEntries(Font font, List<Entry> entries, int innerWidth) {
        List<WrappedEntry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (result.size() >= MAX_BODY_LINES) {
                break;
            }
            int maxWidth = Math.max(40, innerWidth - (entry.indent() ? 8 : 7));
            List<FormattedCharSequence> lines = font.split(entry.text(), maxWidth);
            int limit = Math.min(lines.size(), entry.indent() ? 2 : 1);
            for (int i = 0; i < limit && result.size() < MAX_BODY_LINES; i++) {
                result.add(new WrappedEntry(lines.get(i), entry.rgb(), entry.indent(), entry.bulletRgb(), i == 0));
            }
        }
        return result;
    }

    private static String formatCoords(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
