package com.murthinext.ae2pr.api.machine.multiblock;

import com.murthinext.ae2pr.api.machine.DataStat;
import com.murthinext.ae2pr.api.multiblock.module.ModuleInstance;
import com.murthinext.ae2pr.api.multiblock.module.ModuleSnapshot;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import com.murthinext.ae2pr.api.text.AmountText;
import java.util.Objects;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.IntToDoubleFunction;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class MultiblockBonus {

    public record Context(int repeatSlices, int minRepeatSlices, ModuleSnapshot modules) {

        public int extraRepeatSlices() {
            return Math.max(0, repeatSlices - minRepeatSlices);
        }
    }

    @FunctionalInterface
    public interface Modifier {
        double apply(double current, Context context);
    }

    private final DataStat stat;
    private final Modifier modifier;
    private final Function<Context, Component> label;

    @Nullable
    private final Supplier<Component> tooltip;

    private MultiblockBonus(DataStat stat, Modifier modifier, Function<Context, Component> label) {
        this(stat, modifier, label, null);
    }

    private MultiblockBonus(
            DataStat stat,
            Modifier modifier,
            Function<Context, Component> label,
            @Nullable Supplier<Component> tooltip) {
        this.stat = Objects.requireNonNull(stat, "stat");
        this.modifier = Objects.requireNonNull(modifier, "modifier");
        this.label = Objects.requireNonNull(label, "label");
        this.tooltip = tooltip;
    }

    public static MultiblockBonus of(DataStat stat, Modifier modifier, Function<Context, Component> label) {
        return new MultiblockBonus(stat, modifier, label);
    }

    public static MultiblockBonus additive(
            DataStat stat, ToDoubleFunction<Context> delta, Function<Context, Component> label) {
        Objects.requireNonNull(delta, "delta");
        return new MultiblockBonus(stat, (current, context) -> current + delta.applyAsDouble(context), label);
    }

    public static MultiblockBonus multiplicative(
            DataStat stat, ToDoubleFunction<Context> multiplier, Function<Context, Component> label) {
        Objects.requireNonNull(multiplier, "multiplier");
        return new MultiblockBonus(
                stat,
                (current, context) -> {
                    double product = current * multiplier.applyAsDouble(context);
                    return product == Double.POSITIVE_INFINITY ? Double.MAX_VALUE : product;
                },
                label);
    }

    public static MultiblockBonus repeatSlice(DataStat stat, DoubleSupplier perSlice) {
        Objects.requireNonNull(perSlice, "perSlice");
        return additive(
                stat,
                context -> context.extraRepeatSlices() * perSlice.getAsDouble(),
                context -> Component.translatable("gui.ae2pr.multiblock.data.structure"));
    }

    public static MultiblockBonus repeatSliceParallel(IntSupplier perSlice) {
        Objects.requireNonNull(perSlice, "perSlice");
        return repeatSlice(DataStat.PARALLEL, perSlice::getAsInt)
                .withTooltip(() -> Component.translatable(
                                "tooltip.ae2pr.multiblock.repeat_slice_parallel_bonus",
                                Component.literal(AmountText.exact(1)).withStyle(ChatFormatting.WHITE),
                                Component.literal("+" + AmountText.exact(perSlice.getAsInt()))
                                        .withStyle(ChatFormatting.WHITE))
                        .withStyle(ChatFormatting.GRAY));
    }

    public static MultiblockBonus repeatSliceSpeed(DoubleSupplier perSlice) {
        return repeatSlice(DataStat.SPEED, perSlice);
    }

    public static MultiblockBonus moduleCount(DataStat stat, ModuleType module, DoubleSupplier perModule) {
        Objects.requireNonNull(module, "module");
        Objects.requireNonNull(perModule, "perModule");
        return additive(
                stat,
                context -> context.modules().count(module) * perModule.getAsDouble(),
                context -> moduleLabel(module, context));
    }

    public static MultiblockBonus moduleLevel(DataStat stat, ModuleType module, IntToDoubleFunction bonusByLevel) {
        Objects.requireNonNull(module, "module");
        Objects.requireNonNull(bonusByLevel, "bonusByLevel");
        return additive(
                stat,
                context -> {
                    int level = context.modules().level(module);
                    return level <= 0 ? 0.0 : bonusByLevel.applyAsDouble(level);
                },
                context -> moduleLabel(module, context));
    }

    public static MultiblockBonus moduleLevelMultiplier(
            DataStat stat, ModuleType module, IntToDoubleFunction multiplierByLevel) {
        Objects.requireNonNull(module, "module");
        Objects.requireNonNull(multiplierByLevel, "multiplierByLevel");
        return multiplicative(
                stat,
                context -> {
                    int level = context.modules().level(module);
                    return level <= 0 ? 1.0 : multiplierByLevel.applyAsDouble(level);
                },
                context -> moduleLabel(module, context));
    }

    public static MultiblockBonus moduleLevelExponential(
            DataStat stat, ModuleType module, int baseLevel, double factorPerLevel) {
        return moduleLevelMultiplier(
                stat, module, level -> level <= baseLevel ? 1.0 : Math.pow(factorPerLevel, level - baseLevel));
    }

    // 按同类型每个已安装模块的各自等级累加增益，支持多格与不同等级混装
    public static MultiblockBonus moduleLevelSum(DataStat stat, ModuleType module, IntToDoubleFunction bonusByLevel) {
        Objects.requireNonNull(module, "module");
        Objects.requireNonNull(bonusByLevel, "bonusByLevel");
        return additive(
                stat,
                context -> {
                    double total = 0.0;
                    for (ModuleInstance instance : context.modules().modules()) {
                        if (instance.definition().type() == module) {
                            total += bonusByLevel.applyAsDouble(
                                    instance.definition().level());
                        }
                    }
                    return total;
                },
                context -> moduleLabel(module, context));
    }

    private static Component moduleLabel(ModuleType module, Context context) {
        return Component.translatable(
                "gui.ae2pr.multiblock.data.modules",
                Component.translatable(module.translationKey()),
                AmountText.exact(context.modules().count(module)));
    }

    public DataStat stat() {
        return stat;
    }

    public double apply(double current, Context context) {
        return stat.clamp(modifier.apply(current, context));
    }

    public Component label(Context context) {
        return label.apply(context);
    }

    public MultiblockBonus withTooltip(Supplier<Component> tooltip) {
        return new MultiblockBonus(stat, modifier, label, Objects.requireNonNull(tooltip, "tooltip"));
    }

    @Nullable
    public Component tooltip() {
        return tooltip == null ? null : tooltip.get();
    }
}
