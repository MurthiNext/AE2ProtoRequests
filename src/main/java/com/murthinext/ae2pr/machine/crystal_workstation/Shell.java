package com.murthinext.ae2pr.machine.crystal_workstation;

import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import org.jetbrains.annotations.Nullable;

// 晶能工作站成型外观的客户端缓存
final class Shell {

    private static final int PRUNE_INTERVAL = 10;

    record Look(
            Structure.PartRole role,
            @Nullable Direction outward,
            @Nullable Direction depthAxis,
            int panelX,
            int panelY) {}

    private record Snapshot(Map<BlockPos, Look> looks, BlockPos min, BlockPos max, int signature) {}

    private static final Map<BlockPos, Snapshot> MACHINES = new HashMap<>();
    // 区块网格在后台线程构建，索引整体替换后以 volatile 发布
    private static volatile Map<BlockPos, Look> index = Map.of();
    // 指南等非 ClientLevel 场景不会驱动客户端 ticker，按场景反向推导成型外观
    private static final Map<Level, SceneCache> SCENES = new WeakHashMap<>();
    private static final int SCENE_SCAN_RADIUS = 4;

    private static final class SceneCache {
        private final Map<BlockPos, Look> looks = new HashMap<>();
        private final Set<BlockPos> absent = new HashSet<>();
    }

    @Nullable
    private static ClientLevel level;

    private static int pruneTicks;

    private Shell() {}

    // 单元格的成型外观
    @Nullable
    static Look look(BlockAndTintGetter level, BlockPos pos) {
        Look look = index.get(pos);
        if (look != null) {
            return look;
        }
        if (level instanceof Level world && !(world instanceof ClientLevel)) {
            return sceneLook(world, pos);
        }
        return null;
    }

    static boolean isInjection(BlockAndTintGetter level, BlockPos pos) {
        Look look = look(level, pos);
        return look != null && look.role() == Structure.PartRole.INJECTION;
    }

    static boolean isCore(BlockAndTintGetter level, BlockPos pos) {
        Look look = look(level, pos);
        return look != null && look.role() == Structure.PartRole.CORE;
    }

    static boolean bordersInjection(BlockAndTintGetter level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (isInjection(level, pos.relative(direction))) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static Look sceneLook(Level world, BlockPos pos) {
        synchronized (SCENES) {
            SceneCache cache = SCENES.computeIfAbsent(world, ignored -> new SceneCache());
            if (cache.looks.containsKey(pos)) {
                return cache.looks.get(pos);
            }
            if (cache.absent.contains(pos)) {
                return null;
            }
            for (int dx = -SCENE_SCAN_RADIUS; dx <= SCENE_SCAN_RADIUS; dx++) {
                for (int dy = -SCENE_SCAN_RADIUS; dy <= SCENE_SCAN_RADIUS; dy++) {
                    for (int dz = -SCENE_SCAN_RADIUS; dz <= SCENE_SCAN_RADIUS; dz++) {
                        BlockPos controllerPos = pos.offset(dx, dy, dz);
                        BlockState state = world.getBlockState(controllerPos);
                        if (!state.is(CrystalWorkstation.definition().block())
                                || !state.getValue(MultiblockControllerBlock.FORMED)) {
                            continue;
                        }
                        Direction facing = state.getValue(MultiblockControllerBlock.FACING);
                        boolean mirrorSide = false;
                        boolean mirrorFront = false;
                        if (world.getBlockEntity(controllerPos) instanceof Controller controller) {
                            mirrorSide = controller.isMirrorSide();
                            mirrorFront = controller.isMirrorFront();
                        }
                        for (Structure.Part part :
                                Structure.effectParts(controllerPos, facing, mirrorSide, mirrorFront)) {
                            cache.looks.put(
                                    part.pos(),
                                    new Look(
                                            part.role(),
                                            part.outward(),
                                            part.depthAxis(),
                                            part.panelX(),
                                            part.panelY()));
                        }
                        Look found = cache.looks.get(pos);
                        if (found != null) {
                            return found;
                        }
                    }
                }
            }
            cache.absent.add(pos);
            return null;
        }
    }

    static void update(Controller controller) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null || controller.getLevel() != current) {
            return;
        }
        if (level != current) {
            reset();
            level = current;
        }
        BlockPos controllerPos = controller.getBlockPos();
        Snapshot previous = MACHINES.get(controllerPos);
        int signature = signature(controller);
        if (previous != null && previous.signature() == signature) {
            return;
        }
        refresh(controllerPos, previous, controller, signature);
    }

    private static void refresh(
            BlockPos controllerPos, @Nullable Snapshot previous, Controller controller, int signature) {
        Map<BlockPos, Look> looks = controller.isFormed() ? collect(controller) : Map.of();
        if (looks.isEmpty()) {
            if (previous == null) {
                return;
            }
            MACHINES.remove(controllerPos);
            rebuildIndex();
            markDirty(previous, null);
            return;
        }
        Snapshot next = snapshot(looks, signature);
        MACHINES.put(controllerPos, next);
        rebuildIndex();
        markDirty(previous, next);
    }

    private static int signature(Controller controller) {
        int signature = controller.isFormed() ? 1 : 0;
        if (controller.isMirrorSide()) {
            signature |= 2;
        }
        if (controller.isMirrorFront()) {
            signature |= 4;
        }
        return signature
                | controller
                                .getBlockState()
                                .getValue(MultiblockControllerBlock.FACING)
                                .ordinal()
                        << 3;
    }

    private static Map<BlockPos, Look> collect(Controller controller) {
        Direction facing = controller.getBlockState().getValue(MultiblockControllerBlock.FACING);
        Map<BlockPos, Look> looks = new HashMap<>();
        for (Structure.Part part : Structure.effectParts(
                controller.getBlockPos(), facing, controller.isMirrorSide(), controller.isMirrorFront())) {
            looks.put(
                    part.pos(), new Look(part.role(), part.outward(), part.depthAxis(), part.panelX(), part.panelY()));
        }
        return looks;
    }

    private static Snapshot snapshot(Map<BlockPos, Look> looks, int signature) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : looks.keySet()) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        return new Snapshot(
                Map.copyOf(looks), new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ), signature);
    }

    private static void rebuildIndex() {
        Map<BlockPos, Look> merged = new HashMap<>();
        for (Snapshot snapshot : MACHINES.values()) {
            merged.putAll(snapshot.looks());
        }
        index = Map.copyOf(merged);
    }

    static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null) {
            reset();
            return;
        }
        if (level != current) {
            reset();
            level = current;
            return;
        }
        if (MACHINES.isEmpty() || ++pruneTicks < PRUNE_INTERVAL) {
            return;
        }
        pruneTicks = 0;
        for (BlockPos pos : MACHINES.keySet().toArray(BlockPos[]::new)) {
            if (!current.hasChunkAt(pos)) {
                // 区块未加载，保留缓存等待主机重新上报
                continue;
            }
            BlockEntity blockEntity = current.getBlockEntity(pos);
            Snapshot previous = MACHINES.get(pos);
            if (blockEntity instanceof Controller controller) {
                if (controller.isFormed() && previous.signature() == signature(controller)) {
                    continue;
                }
                refresh(pos, previous, controller, signature(controller));
            } else {
                remove(pos, previous);
            }
        }
    }

    private static void remove(BlockPos controllerPos, Snapshot previous) {
        MACHINES.remove(controllerPos);
        rebuildIndex();
        markDirty(previous, null);
    }

    private static void reset() {
        // 切换世界时旧网格区域已失效，无需再触发重建
        MACHINES.clear();
        index = Map.of();
        level = null;
        pruneTicks = 0;
    }

    private static void markDirty(@Nullable Snapshot a, @Nullable Snapshot b) {
        BlockPos min;
        BlockPos max;
        if (a == null) {
            if (b == null) {
                return;
            }
            min = b.min();
            max = b.max();
        } else if (b == null) {
            min = a.min();
            max = a.max();
        } else {
            min = new BlockPos(
                    Math.min(a.min().getX(), b.min().getX()),
                    Math.min(a.min().getY(), b.min().getY()),
                    Math.min(a.min().getZ(), b.min().getZ()));
            max = new BlockPos(
                    Math.max(a.max().getX(), b.max().getX()),
                    Math.max(a.max().getY(), b.max().getY()),
                    Math.max(a.max().getZ(), b.max().getZ()));
        }
        var levelRenderer = Minecraft.getInstance().levelRenderer;
        if (levelRenderer != null) {
            levelRenderer.setBlocksDirty(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
        }
    }
}
