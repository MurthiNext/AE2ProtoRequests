package com.murthinext.ae2pr.item.cell.collapsed;

import appeng.api.parts.IPart;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.murthinext.ae2pr.api.util.ThreadLocalScope;
import com.murthinext.ae2pr.core.config.ServerConfig;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

public final class CollapseHandler {

    private static final BigInteger MAX_CELL_AMOUNT = BigInteger.valueOf(Long.MAX_VALUE);
    private static final ThreadLocalScope<BiConsumer<AEItemKey, BigInteger>> ACTIVE_COLLECTOR =
            new ThreadLocalScope<>();

    private CollapseHandler() {}

    public static boolean isCapturing() {
        return ACTIVE_COLLECTOR.isActive();
    }

    public static CaptureScope beginCapture(BiConsumer<AEItemKey, BigInteger> collector) {
        ThreadLocalScope.Scope scope = ACTIVE_COLLECTOR.enter(collector);
        return scope::close;
    }

    public static void extractAndClear(BlockEntity blockEntity, BiConsumer<AEItemKey, BigInteger> collector) {
        List<Source> sources = Sources.of(blockEntity);
        for (Source source : sources) {
            for (GenericStack stack : source.read()) {
                if (stack != null && stack.what() instanceof AEItemKey item && stack.amount() > 0) {
                    collector.accept(item, BigInteger.valueOf(stack.amount()));
                }
            }
            source.clear();
        }
    }

    public static List<ItemStack> createCollapsedCells(Map<AEItemKey, BigInteger> items) {
        List<ItemStack> cells = new ArrayList<>();
        List<GenericStack> contents = new ArrayList<>();
        long remaining = Long.MAX_VALUE;
        for (Map.Entry<AEItemKey, BigInteger> entry : items.entrySet()) {
            AEItemKey item = entry.getKey();
            BigInteger amount = entry.getValue();
            while (amount.signum() > 0) {
                BigInteger taken = amount.min(BigInteger.valueOf(remaining));
                contents.add(new GenericStack(item, taken.longValueExact()));
                amount = amount.subtract(taken);
                remaining -= taken.longValueExact();
                if (remaining == 0) {
                    cells.add(CollapsedCellItem.create(contents));
                    contents.clear();
                    remaining = Long.MAX_VALUE;
                }
            }
        }
        if (!contents.isEmpty()) {
            cells.add(CollapsedCellItem.create(contents));
        }
        return cells;
    }

    public interface CaptureScope extends AutoCloseable {
        @Override
        void close();
    }

    @Nullable
    public static ItemStack tryCollapse(BlockEntity blockEntity) {
        return collapse(Sources.of(blockEntity));
    }

    @Nullable
    public static ItemStack tryCollapse(ResourceLocation id, IItemHandler handler) {
        return Matcher.allows(id) ? collapse(List.of(Source.of(id, handler))) : null;
    }

    public static void dropBufferedContents(
            Level level, BlockPos pos, ResourceLocation id, Map<AEKey, BigInteger> keys) {
        BiConsumer<AEItemKey, BigInteger> collector = ACTIVE_COLLECTOR.current();
        if (collector != null) {
            for (Map.Entry<AEKey, BigInteger> entry : keys.entrySet()) {
                if (entry.getKey() instanceof AEItemKey item && entry.getValue().signum() > 0) {
                    collector.accept(item, entry.getValue());
                }
            }
            return;
        }
        boolean collapsed = collapseBufferedItems(id, keys, stack -> Block.popResource(level, pos, stack));
        for (var entry : keys.entrySet()) {
            var key = entry.getKey();
            var amount = entry.getValue();
            if (key instanceof AEItemKey item) {
                if (collapsed) {
                    continue;
                }
                var limit = BigInteger.valueOf(Math.max(1, item.getMaxStackSize()));
                while (amount.signum() > 0) {
                    var taken = amount.min(limit);
                    Block.popResource(level, pos, item.toStack(taken.intValueExact()));
                    amount = amount.subtract(taken);
                }
            } else {
                while (amount.signum() > 0) {
                    var taken = amount.min(MAX_CELL_AMOUNT);
                    var drops = new ArrayList<ItemStack>();
                    key.addDrops(taken.longValueExact(), drops, level, pos);
                    drops.forEach(stack -> Block.popResource(level, pos, stack));
                    amount = amount.subtract(taken);
                }
            }
        }
    }

    private static boolean collapseBufferedItems(
            ResourceLocation id, Map<AEKey, BigInteger> keys, Consumer<ItemStack> drop) {
        if (!ServerConfig.ENABLE_COLLAPSE.get() || !Matcher.allows(id)) {
            return false;
        }
        BigInteger total = BigInteger.ZERO;
        for (var entry : keys.entrySet()) {
            if (entry.getKey() instanceof AEItemKey) {
                total = total.add(entry.getValue());
            }
        }
        if (total.compareTo(BigInteger.valueOf(ServerConfig.COLLAPSE_THRESHOLD.get())) < 0) {
            return false;
        }
        var contents = new ArrayList<GenericStack>();
        long remaining = Long.MAX_VALUE;
        for (var entry : keys.entrySet()) {
            if (!(entry.getKey() instanceof AEItemKey item)) {
                continue;
            }
            var amount = entry.getValue();
            while (amount.signum() > 0) {
                var taken = amount.min(BigInteger.valueOf(remaining));
                contents.add(new GenericStack(item, taken.longValueExact()));
                amount = amount.subtract(taken);
                remaining -= taken.longValueExact();
                if (remaining == 0) {
                    drop.accept(CollapsedCellItem.create(contents));
                    contents.clear();
                    remaining = Long.MAX_VALUE;
                }
            }
        }
        if (!contents.isEmpty()) {
            drop.accept(CollapsedCellItem.create(contents));
        }
        return true;
    }

    public static boolean collapseInto(BlockEntity blockEntity, List<ItemStack> drops) {
        if (ACTIVE_COLLECTOR.isActive()) {
            return false;
        }
        ItemStack cell = tryCollapse(blockEntity);
        if (cell == null) {
            return false;
        }
        drops.add(cell);
        return true;
    }

    @Nullable
    static ResourceLocation idOf(@Nullable Object owner) {
        if (owner instanceof IPart part) {
            return BuiltInRegistries.ITEM.getKey(part.getPartItem().asItem());
        }
        if (owner instanceof BlockEntity blockEntity) {
            return BuiltInRegistries.BLOCK.getKey(blockEntity.getBlockState().getBlock());
        }
        return null;
    }

    @Nullable
    private static ItemStack collapse(List<Source> sources) {
        if (!ServerConfig.ENABLE_COLLAPSE.get() || sources.isEmpty()) {
            return null;
        }
        var stacks = new ArrayList<GenericStack>();
        var accepted = new ArrayList<Source>(sources.size());
        for (var source : sources) {
            if (Matcher.allows(source.id())) {
                accepted.add(source);
                stacks.addAll(source.read());
            }
        }
        var cell = buildCell(stacks);
        if (cell == null) {
            return null;
        }
        for (var source : accepted) {
            source.clear();
        }
        return cell;
    }

    @Nullable
    private static ItemStack buildCell(List<GenericStack> stacks) {
        Map<AEKey, BigInteger> merged = new LinkedHashMap<>();
        BigInteger total = BigInteger.ZERO;
        for (GenericStack stack : stacks) {
            if (stack != null && stack.what() instanceof AEItemKey && stack.amount() > 0) {
                BigInteger amount = BigInteger.valueOf(stack.amount());
                merged.merge(stack.what(), amount, BigInteger::add);
                total = total.add(amount);
            }
        }
        if (total.compareTo(BigInteger.valueOf(ServerConfig.COLLAPSE_THRESHOLD.get())) < 0) {
            return null;
        }
        List<GenericStack> contents = new ArrayList<>(merged.size());
        for (Map.Entry<AEKey, BigInteger> entry : merged.entrySet()) {
            BigInteger remaining = entry.getValue();
            while (remaining.signum() > 0) {
                BigInteger chunk = remaining.min(MAX_CELL_AMOUNT);
                contents.add(new GenericStack(entry.getKey(), chunk.longValueExact()));
                remaining = remaining.subtract(chunk);
            }
        }
        return CollapsedCellItem.create(contents);
    }
}
