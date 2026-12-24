package com.murthinext.ae2pr.integration.ae2.item_feat;

import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.core.config.ServerConfig;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

public final class FluixPearlHandler {

    private static final double SPEED = 1.5D * 1.5D;
    private static final int MIN_COOLDOWN_TICKS = 20;
    private static final double RAY_STEP = 1.0D;
    private static final double LANDING_PULLBACK = 0.35D;
    private static final int BOUNDARY_SEARCH_STEPS = 10;

    private static final int GUIDE_PARTICLE_COUNT = 11;
    private static final double GUIDE_PARTICLE_START = 0.75D;
    private static final double GUIDE_PARTICLE_STEP = 0.35D;
    private static final double GUIDE_PARTICLE_SPEED = 0.08D;
    private static final int PORTAL_PARTICLE_COUNT = 32;

    private static final Map<UUID, PendingTeleport> PENDING = new HashMap<>();

    private FluixPearlHandler() {}

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!ServerConfig.CHANGE.enableUsableFluixPearl.get()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        Item fluixPearl = AEItems.FLUIX_PEARL.asItem();
        if (!stack.is(fluixPearl)) {
            return;
        }
        Player player = event.getEntity();
        if (player.isSpectator() || player.getCooldowns().isOnCooldown(fluixPearl)) {
            return;
        }

        Level level = event.getLevel();
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
        if (level.isClientSide()
                || !(level instanceof ServerLevel serverLevel)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        Vec3 start = new Vec3(serverPlayer.getX(), serverPlayer.getEyeY() - 0.1D, serverPlayer.getZ());
        Vec3 direction = serverPlayer.getLookAngle().normalize();
        Prediction prediction = predictLanding(serverLevel, serverPlayer, start, direction);

        serverLevel.playSound(
                null,
                serverPlayer.getX(),
                serverPlayer.getY(),
                serverPlayer.getZ(),
                SoundEvents.ENDER_PEARL_THROW,
                SoundSource.NEUTRAL,
                0.5F,
                0.4F / (serverLevel.getRandom().nextFloat() * 0.4F + 0.8F));
        spawnDirectionGuide(serverLevel, start, direction, prediction.hitDistance());

        int cooldownTicks = Math.max(MIN_COOLDOWN_TICKS, prediction.travelTicks());
        serverPlayer.getCooldowns().addCooldown(fluixPearl, cooldownTicks);
        serverPlayer.awardStat(Stats.ITEM_USED.get(fluixPearl));
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }

        PENDING.put(
                serverPlayer.getUUID(),
                new PendingTeleport(
                        serverLevel.dimension(),
                        prediction.target(),
                        prediction.hitResult(),
                        prediction.travelTicks()));
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, PendingTeleport>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, PendingTeleport> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            PendingTeleport pending = entry.getValue();
            if (!isStillValid(player, pending)) {
                iterator.remove();
                continue;
            }
            pending.remainingTicks--;
            if (pending.remainingTicks <= 0) {
                iterator.remove();
                executeTeleport(player, pending);
            }
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    private static boolean isStillValid(ServerPlayer player, PendingTeleport pending) {
        return player != null
                && player.isAlive()
                && !player.isSleeping()
                && player.connection.isAcceptingMessages()
                && player.level().dimension() == pending.dimension;
    }

    private static void executeTeleport(ServerPlayer player, PendingTeleport pending) {
        ServerLevel level = player.serverLevel();
        Vec3 target = pending.target;
        // 若飞行期间目标区块被卸载，放弃传送以避免强制加载区块
        if (!isChunkLoaded(level, target.x, target.z)) {
            return;
        }

        EntityTeleportEvent.EnderPearl event =
                ForgeEventFactory.onEnderPearlLand(player, target.x, target.y, target.z, null, 0.0F, pending.hitResult);
        if (event.isCanceled()) {
            return;
        }

        double targetX = event.getTargetX();
        double targetY = event.getTargetY();
        double targetZ = event.getTargetZ();
        if (!isChunkLoaded(level, targetX, targetZ)) {
            return;
        }

        if (player.isPassenger()) {
            player.dismountTo(targetX, targetY, targetZ);
        } else {
            player.teleportTo(targetX, targetY, targetZ);
        }
        player.resetFallDistance();
        spawnPortalBurst(level, targetX, targetY, targetZ);
        level.playSound(
                null, targetX, targetY, targetZ, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static Prediction predictLanding(ServerLevel level, ServerPlayer player, Vec3 start, Vec3 direction) {
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight();
        double traveled = 0.0D;
        Vec3 current = start;

        while (true) {
            double nextDistance = traveled + RAY_STEP;
            Vec3 next = start.add(direction.scale(nextDistance));

            if (!isPointValid(level, next, minY, maxY) || !isSegmentLoaded(level, current, next)) {
                Vec3 boundary = clampToLoadedBoundary(level, current, next, minY, maxY);
                BlockHitResult clip = isSegmentLoaded(level, current, boundary)
                        ? level.clip(new ClipContext(
                                current, boundary, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                        : null;
                if (clip != null && clip.getType() != HitResult.Type.MISS) {
                    double hitDistance = start.distanceTo(clip.getLocation());
                    Vec3 safePos = adjustSafeLanding(clip.getLocation(), direction, hitDistance);
                    return new Prediction(safePos, computeTicks(hitDistance), hitDistance, clip);
                }
                double totalDistance = start.distanceTo(boundary);
                Vec3 safePos = adjustSafeLanding(boundary, direction, totalDistance);
                HitResult miss = BlockHitResult.miss(
                        safePos,
                        Direction.getNearest(direction.x, direction.y, direction.z),
                        BlockPos.containing(safePos));
                return new Prediction(safePos, computeTicks(totalDistance), totalDistance, miss);
            }

            BlockHitResult clip = level.clip(
                    new ClipContext(current, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (clip.getType() != HitResult.Type.MISS) {
                double hitDistance = start.distanceTo(clip.getLocation());
                Vec3 safePos = adjustSafeLanding(clip.getLocation(), direction, hitDistance);
                return new Prediction(safePos, computeTicks(hitDistance), hitDistance, clip);
            }

            current = next;
            traveled = nextDistance;
        }
    }

    private static Vec3 clampToLoadedBoundary(ServerLevel level, Vec3 validStart, Vec3 invalidEnd, int minY, int maxY) {
        if (!isPointValid(level, validStart, minY, maxY)) {
            return validStart;
        }
        double lo = 0.0D;
        double hi = 1.0D;
        for (int i = 0; i < BOUNDARY_SEARCH_STEPS; i++) {
            double mid = (lo + hi) * 0.5D;
            Vec3 sample = validStart.lerp(invalidEnd, mid);
            if (isPointValid(level, sample, minY, maxY) && isSegmentLoaded(level, validStart, sample)) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return validStart.lerp(invalidEnd, lo);
    }

    private static boolean isPointValid(ServerLevel level, Vec3 pos, int minY, int maxY) {
        return pos.y >= minY
                && pos.y < maxY
                && isChunkLoaded(level, pos.x, pos.z)
                && level.getWorldBorder().isWithinBounds(BlockPos.containing(pos));
    }

    // 检查线段覆盖的完整区块范围，避免斜向穿过未加载区块角落时触发同步加载
    private static boolean isSegmentLoaded(ServerLevel level, Vec3 from, Vec3 to) {
        int minChunkX = SectionPos.blockToSectionCoord(Mth.floor(Math.min(from.x, to.x)));
        int maxChunkX = SectionPos.blockToSectionCoord(Mth.floor(Math.max(from.x, to.x)));
        int minChunkZ = SectionPos.blockToSectionCoord(Mth.floor(Math.min(from.z, to.z)));
        int maxChunkZ = SectionPos.blockToSectionCoord(Mth.floor(Math.max(from.z, to.z)));
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isChunkLoaded(ServerLevel level, double x, double z) {
        int cx = SectionPos.blockToSectionCoord(Mth.floor(x));
        int cz = SectionPos.blockToSectionCoord(Mth.floor(z));
        return level.getChunkSource().getChunkNow(cx, cz) != null;
    }

    private static Vec3 adjustSafeLanding(Vec3 hitPos, Vec3 direction, double hitDistance) {
        double pullback = Math.min(LANDING_PULLBACK, hitDistance);
        return hitPos.subtract(direction.scale(pullback));
    }

    private static int computeTicks(double distance) {
        return Math.max(1, Mth.ceil(distance / SPEED));
    }

    private static void spawnDirectionGuide(ServerLevel level, Vec3 start, Vec3 direction, double maxDistance) {
        for (int i = 0; i < GUIDE_PARTICLE_COUNT; i++) {
            double distance = GUIDE_PARTICLE_START + i * GUIDE_PARTICLE_STEP;
            if (distance > maxDistance) {
                break;
            }
            level.sendParticles(
                    ParticleTypes.DRAGON_BREATH,
                    start.x + direction.x * distance,
                    start.y + direction.y * distance,
                    start.z + direction.z * distance,
                    0,
                    direction.x * GUIDE_PARTICLE_SPEED,
                    direction.y * GUIDE_PARTICLE_SPEED,
                    direction.z * GUIDE_PARTICLE_SPEED,
                    1.0D);
        }
    }

    private static void spawnPortalBurst(ServerLevel level, double x, double y, double z) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < PORTAL_PARTICLE_COUNT; i++) {
            level.sendParticles(
                    ParticleTypes.PORTAL,
                    x,
                    y + random.nextDouble() * 2.0D,
                    z,
                    0,
                    random.nextGaussian(),
                    0.0D,
                    random.nextGaussian(),
                    1.0D);
        }
    }

    private record Prediction(Vec3 target, int travelTicks, double hitDistance, HitResult hitResult) {}

    private static final class PendingTeleport {
        final ResourceKey<Level> dimension;
        final Vec3 target;
        final HitResult hitResult;
        int remainingTicks;

        PendingTeleport(ResourceKey<Level> dimension, Vec3 target, HitResult hitResult, int remainingTicks) {
            this.dimension = dimension;
            this.target = target;
            this.hitResult = hitResult;
            this.remainingTicks = remainingTicks;
        }
    }
}
