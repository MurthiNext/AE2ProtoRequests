package com.murthinext.ae2pr.item.dense_matter_cannon;

import appeng.api.stacks.AEItemKey;
import appeng.api.util.DimensionalBlockPos;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.capabilities.Capabilities;
import appeng.util.Platform;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.cell.collapsed.CollapseHandler;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

final class TunnelExcavator {

    private static final int BLOCKS_PER_TICK = 512;
    private static final int MIN_BLOCKS_PER_TICK = 64;
    private static final long MAX_NANOS_PER_TICK = 4_000_000L;

    private static final double MIN_RADIUS = 0.85D;
    private static final double MAX_RADIUS = 7.0D;
    private static final int MIN_LENGTH = 8;
    private static final int MAX_LENGTH = 128;

    private static final List<ExcavationTask> ACTIVE_TASKS = new ArrayList<>();
    private static final ThreadLocal<Consumer<ItemStack>> ACTIVE_ITEM_CAPTURE = new ThreadLocal<>();

    private TunnelExcavator() {}

    static void enqueue(
            ServerLevel level,
            Player shooter,
            BlockPos hitPos,
            Vec3 direction,
            float remainingPower,
            float maxSingleBlockPenetration) {
        if (remainingPower <= 0.0F) {
            return;
        }
        UUID playerId = shooter instanceof ServerPlayer ? shooter.getUUID() : null;
        ExcavationTask task = new ExcavationTask(
                level, playerId, hitPos.immutable(), direction.normalize(), remainingPower, maxSingleBlockPenetration);
        ACTIVE_TASKS.add(task);
    }

    static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE_TASKS.isEmpty()) {
            return;
        }
        long deadline = System.nanoTime() + MAX_NANOS_PER_TICK;
        Iterator<ExcavationTask> iterator = ACTIVE_TASKS.iterator();
        while (iterator.hasNext()) {
            ExcavationTask task = iterator.next();
            boolean finished = task.step(BLOCKS_PER_TICK, deadline);
            if (finished) {
                task.finish();
                iterator.remove();
            }
            if (System.nanoTime() >= deadline) {
                break;
            }
        }
    }

    static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        Consumer<ItemStack> capture = ACTIVE_ITEM_CAPTURE.get();
        if (capture == null || event.getLevel().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof ItemEntity itemEntity) {
            ItemStack stack = itemEntity.getItem();
            if (!stack.isEmpty()) {
                capture.accept(stack);
            }
            event.setCanceled(true);
        }
    }

    static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel unloadedLevel) || ACTIVE_TASKS.isEmpty()) {
            return;
        }
        Iterator<ExcavationTask> iterator = ACTIVE_TASKS.iterator();
        while (iterator.hasNext()) {
            ExcavationTask task = iterator.next();
            if (task.level == unloadedLevel) {
                task.finish();
                iterator.remove();
            }
        }
    }

    static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_TASKS.clear();
        ACTIVE_ITEM_CAPTURE.remove();
    }

    private static final class ExcavationTask {

        private final ServerLevel level;

        @Nullable
        private final UUID playerId;

        private final BlockPos initialHitPos;
        private final double originX;
        private final double originY;
        private final double originZ;
        private final double dirX;
        private final double dirY;
        private final double dirZ;
        private final double perpExtentX;
        private final double perpExtentY;
        private final double perpExtentZ;

        private final double baseRadius;
        private final int maxLength;
        private final double initialBudget;
        private final float maxSingleBlockPenetration;

        private final Map<AEItemKey, BigInteger> collected = new LinkedHashMap<>();
        private final BlockPos.MutableBlockPos cursorPos = new BlockPos.MutableBlockPos();

        @Nullable
        private BlockPos dropPos;

        private boolean initialHitBroken;

        private double remainingBudget;
        private int sliceIndex;
        private boolean sliceInitialized;
        private int minX;
        private int maxX;
        private int minY;
        private int maxY;
        private int minZ;
        private int maxZ;
        private int curX;
        private int curY;
        private int curZ;
        private double tMin;
        private double tMax;
        private double sliceRadius;
        private double sliceRadiusSq;
        private double innerRadiusSq;
        private double sliceHardnessSum;
        private int sliceBrokenSolid;
        private int sliceBlockedSolid;
        private boolean finished;

        ExcavationTask(
                ServerLevel level,
                @Nullable UUID playerId,
                BlockPos hitPos,
                Vec3 direction,
                float power,
                float maxSingleBlockPenetration) {
            this.level = level;
            this.playerId = playerId;
            this.initialHitPos = hitPos;
            this.originX = hitPos.getX() + 0.5D;
            this.originY = hitPos.getY() + 0.5D;
            this.originZ = hitPos.getZ() + 0.5D;
            this.dirX = direction.x;
            this.dirY = direction.y;
            this.dirZ = direction.z;
            this.perpExtentX = Math.sqrt(Math.max(0.0D, 1.0D - dirX * dirX));
            this.perpExtentY = Math.sqrt(Math.max(0.0D, 1.0D - dirY * dirY));
            this.perpExtentZ = Math.sqrt(Math.max(0.0D, 1.0D - dirZ * dirZ));

            double safePower = Math.max(1.0D, power);
            double logScale = Math.max(0.0D, Math.log(safePower / 8.0D) / Math.log(4.0D));
            this.baseRadius = Mth.clamp(MIN_RADIUS + 1.15D * logScale, MIN_RADIUS, MAX_RADIUS);
            this.maxLength =
                    Mth.clamp((int) Math.round(6.0D + 10.0D * Math.pow(1.68D, logScale)), MIN_LENGTH, MAX_LENGTH);
            this.initialBudget = this.maxLength * 1.6D + safePower * 0.08D;
            this.remainingBudget = this.initialBudget;
            this.maxSingleBlockPenetration = maxSingleBlockPenetration;
        }

        boolean step(int maxBlocks, long deadlineNanos) {
            if (finished) {
                return true;
            }
            Player player = resolvePlayer();
            WorldBorder border = level.getWorldBorder();
            int processed = 0;

            try (CollapseHandler.CaptureScope ignored = CollapseHandler.beginCapture(this::addCollected)) {
                while (processed < maxBlocks) {
                    if (!sliceInitialized && !initNextSlice(border)) {
                        return true;
                    }

                    while (curX <= maxX) {
                        while (curY <= maxY) {
                            while (curZ <= maxZ) {
                                int bx = curX;
                                int by = curY;
                                int bz = curZ;
                                curZ++;

                                double px = bx + 0.5D - originX;
                                double py = by + 0.5D - originY;
                                double pz = bz + 0.5D - originZ;
                                double t = px * dirX + py * dirY + pz * dirZ;
                                if (t < tMin || t >= tMax) {
                                    continue;
                                }
                                double distSq = px * px + py * py + pz * pz;
                                double perpSq = distSq - t * t;
                                if (perpSq > sliceRadiusSq) {
                                    continue;
                                }

                                if (level.getChunkSource().getChunkNow(bx >> 4, bz >> 4) == null) {
                                    continue;
                                }
                                cursorPos.set(bx, by, bz);
                                if (!border.isWithinBounds(cursorPos)) {
                                    continue;
                                }

                                BlockState state = level.getBlockState(cursorPos);
                                if (state.isAir()) {
                                    continue;
                                }

                                boolean interior =
                                        sliceIndex > 0 && sliceIndex < maxLength - 1 && perpSq <= innerRadiusSq;
                                int flags =
                                        interior ? (Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE) : Block.UPDATE_ALL;

                                if (isPureFluid(state)) {
                                    if (canDestroyBlock(cursorPos, state, player)) {
                                        level.setBlock(cursorPos.immutable(), Blocks.AIR.defaultBlockState(), flags);
                                        processed++;
                                    }
                                } else {
                                    float destroySpeed = state.getDestroySpeed(level, cursorPos);
                                    if (destroySpeed < 0.0F || destroySpeed * 9.0F > maxSingleBlockPenetration) {
                                        sliceBlockedSolid++;
                                        continue;
                                    }
                                    if (!canDestroyBlock(cursorPos, state, player)) {
                                        sliceBlockedSolid++;
                                        continue;
                                    }

                                    BlockPos immutablePos = cursorPos.immutable();
                                    destroyAndCollect(immutablePos, state, player, flags);
                                    if (immutablePos.equals(initialHitPos)) {
                                        initialHitBroken = true;
                                    } else if (dropPos == null) {
                                        dropPos = immutablePos;
                                    }
                                    sliceBrokenSolid++;
                                    sliceHardnessSum += Math.max(0.2F, destroySpeed);
                                    processed++;
                                }

                                if (processed >= maxBlocks
                                        || (processed >= MIN_BLOCKS_PER_TICK && System.nanoTime() >= deadlineNanos)) {
                                    return false;
                                }
                            }
                            curZ = minZ;
                            curY++;
                        }
                        curY = minY;
                        curX++;
                    }

                    completeCurrentSlice();
                    if (remainingBudget <= 0.0D || sliceIndex >= maxLength) {
                        return true;
                    }
                    if (processed >= MIN_BLOCKS_PER_TICK && System.nanoTime() >= deadlineNanos) {
                        return false;
                    }
                }
            }
            return false;
        }

        private boolean initNextSlice(WorldBorder border) {
            if (sliceIndex >= maxLength || remainingBudget <= 0.0D) {
                return false;
            }
            double centerX = originX + sliceIndex * dirX;
            double centerY = originY + sliceIndex * dirY;
            double centerZ = originZ + sliceIndex * dirZ;
            int minBuildY = level.getMinBuildHeight();
            int maxBuildY = level.getMaxBuildHeight();
            if (centerY < minBuildY || centerY >= maxBuildY) {
                return false;
            }
            int centerBlockX = Mth.floor(centerX);
            int centerBlockZ = Mth.floor(centerZ);
            if (level.getChunkSource().getChunkNow(centerBlockX >> 4, centerBlockZ >> 4) == null) {
                return false;
            }
            if (!border.isWithinBounds(centerBlockX, centerBlockZ)) {
                return false;
            }

            double lengthRatio = (maxLength - sliceIndex) / Math.max(1.0D, maxLength * 0.15D);
            double budgetRatio = remainingBudget / Math.max(1.0D, initialBudget * 0.15D);
            double taper = Mth.clamp(Math.min(lengthRatio, budgetRatio), 0.45D, 1.0D);
            sliceRadius = Math.max(MIN_RADIUS, baseRadius * taper);
            sliceRadiusSq = sliceRadius * sliceRadius;
            double innerRadius = Math.max(0.0D, sliceRadius - 1.5D);
            innerRadiusSq = innerRadius * innerRadius;

            tMin = sliceIndex == 0 ? -0.5D : sliceIndex;
            tMax = sliceIndex + 1.0D;

            double x0 = originX + tMin * dirX;
            double x1 = originX + tMax * dirX;
            double y0 = originY + tMin * dirY;
            double y1 = originY + tMax * dirY;
            double z0 = originZ + tMin * dirZ;
            double z1 = originZ + tMax * dirZ;

            minX = Mth.floor(Math.min(x0, x1) - sliceRadius * perpExtentX) - 1;
            maxX = Mth.floor(Math.max(x0, x1) + sliceRadius * perpExtentX) + 1;
            minY = Math.max(minBuildY, Mth.floor(Math.min(y0, y1) - sliceRadius * perpExtentY) - 1);
            maxY = Math.min(maxBuildY - 1, Mth.floor(Math.max(y0, y1) + sliceRadius * perpExtentY) + 1);
            minZ = Mth.floor(Math.min(z0, z1) - sliceRadius * perpExtentZ) - 1;
            maxZ = Mth.floor(Math.max(z0, z1) + sliceRadius * perpExtentZ) + 1;

            curX = minX;
            curY = minY;
            curZ = minZ;
            sliceHardnessSum = 0.0D;
            sliceBrokenSolid = 0;
            sliceBlockedSolid = 0;
            sliceInitialized = true;
            return true;
        }

        private void completeCurrentSlice() {
            double sliceArea = Math.max(1.0D, Math.PI * sliceRadius * sliceRadius);
            if (sliceBlockedSolid > 0
                    && sliceBrokenSolid == 0
                    && sliceBlockedSolid >= Math.max(1, (int) (sliceArea * 0.5D))) {
                remainingBudget = 0.0D;
            } else if (sliceBrokenSolid > 0) {
                remainingBudget -= Math.max(0.5D, sliceHardnessSum / sliceArea);
            } else {
                remainingBudget -= 0.35D;
            }

            if (sliceBrokenSolid > 0 && sliceIndex % 4 == 0) {
                double fx = originX + (sliceIndex + 0.5D) * dirX;
                double fy = originY + (sliceIndex + 0.5D) * dirY;
                double fz = originZ + (sliceIndex + 0.5D) * dirZ;
                level.sendParticles(
                        ParticleTypes.REVERSE_PORTAL,
                        fx,
                        fy,
                        fz,
                        Math.min(12, Math.max(3, (int) Math.ceil(sliceRadius * 1.5D))),
                        sliceRadius * 0.4D,
                        sliceRadius * 0.4D,
                        sliceRadius * 0.4D,
                        0.02D);
            }

            sliceIndex++;
            sliceInitialized = false;
        }

        private void destroyAndCollect(BlockPos pos, BlockState state, Player player, int flags) {
            BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
            if (state.getBlock().getLootTable() != BuiltInLootTables.EMPTY) {
                List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, player, ItemStack.EMPTY);
                for (ItemStack drop : drops) {
                    addCollectedStack(drop);
                }
            }

            if (blockEntity != null && !(blockEntity instanceof ShulkerBoxBlockEntity)) {
                collectAndClearBlockEntity(blockEntity, pos);
            }

            removeBlockCapturingDrops(pos, flags);
        }

        private void collectAndClearBlockEntity(BlockEntity blockEntity, BlockPos pos) {
            try {
                if (blockEntity instanceof AEBaseBlockEntity
                        || blockEntity
                                .getCapability(Capabilities.GENERIC_INTERNAL_INV, null)
                                .isPresent()) {
                    CollapseHandler.extractAndClear(blockEntity, this::addCollected);
                    return;
                }
                if (blockEntity instanceof Container container) {
                    int size = container.getContainerSize();
                    for (int slot = 0; slot < size; slot++) {
                        ItemStack stack = container.getItem(slot);
                        if (!stack.isEmpty()) {
                            addCollectedStack(stack);
                        }
                    }
                    container.clearContent();
                    return;
                }
                CollapseHandler.extractAndClear(blockEntity, this::addCollected);
            } catch (RuntimeException e) {
                ae2pr.LOGGER.warn("Failed to extract block entity contents at {}", pos, e);
            }
        }

        private void removeBlockCapturingDrops(BlockPos pos, int flags) {
            Consumer<ItemStack> previous = ACTIVE_ITEM_CAPTURE.get();
            ACTIVE_ITEM_CAPTURE.set(this::addCollectedStack);
            try {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
            } finally {
                if (previous == null) {
                    ACTIVE_ITEM_CAPTURE.remove();
                } else {
                    ACTIVE_ITEM_CAPTURE.set(previous);
                }
            }
        }

        private boolean canDestroyBlock(BlockPos pos, BlockState state, Player player) {
            if (!Platform.hasPermissions(new DimensionalBlockPos(level, pos), player)) {
                return false;
            }
            BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, pos, state, player);
            return !MinecraftForge.EVENT_BUS.post(event);
        }

        private static boolean isPureFluid(BlockState state) {
            return state.getBlock() instanceof LiquidBlock
                    || (!state.getFluidState().isEmpty() && state.canBeReplaced());
        }

        private Player resolvePlayer() {
            if (playerId != null) {
                ServerPlayer online = level.getServer().getPlayerList().getPlayer(playerId);
                if (online != null) {
                    return online;
                }
            }
            return Platform.getFakePlayer(level, null);
        }

        private void addCollectedStack(ItemStack stack) {
            if (stack.isEmpty()) {
                return;
            }
            AEItemKey key = AEItemKey.of(stack);
            if (key != null) {
                addCollected(key, BigInteger.valueOf(stack.getCount()));
            }
        }

        private void addCollected(AEItemKey key, BigInteger amount) {
            if (amount.signum() <= 0) {
                return;
            }
            collected.merge(key, amount, BigInteger::add);
        }

        void finish() {
            if (finished) {
                return;
            }
            finished = true;
            if (collected.isEmpty() || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
                return;
            }
            BlockPos spawnPos = initialHitBroken ? initialHitPos : (dropPos != null ? dropPos : initialHitPos);
            if (level.getChunkSource().getChunkNow(spawnPos.getX() >> 4, spawnPos.getZ() >> 4) == null) {
                return;
            }
            List<ItemStack> cells = CollapseHandler.createCollapsedCells(collected);
            double halfHeight = EntityType.ITEM.getHeight() * 0.5D;
            for (ItemStack cell : cells) {
                double x = spawnPos.getX() + 0.5D + Mth.nextDouble(level.random, -0.25D, 0.25D);
                double y = spawnPos.getY() + 0.5D + Mth.nextDouble(level.random, -0.25D, 0.25D) - halfHeight;
                double z = spawnPos.getZ() + 0.5D + Mth.nextDouble(level.random, -0.25D, 0.25D);
                ItemEntity entity = new ItemEntity(level, x, y, z, cell);
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
            }
            level.playSound(
                    null,
                    spawnPos.getX() + 0.5D,
                    spawnPos.getY() + 0.5D,
                    spawnPos.getZ() + 0.5D,
                    SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.BLOCKS,
                    0.85F,
                    0.75F);
            level.sendParticles(
                    ParticleTypes.PORTAL,
                    spawnPos.getX() + 0.5D,
                    spawnPos.getY() + 0.5D,
                    spawnPos.getZ() + 0.5D,
                    16,
                    0.35D,
                    0.35D,
                    0.35D,
                    0.08D);
        }
    }
}
