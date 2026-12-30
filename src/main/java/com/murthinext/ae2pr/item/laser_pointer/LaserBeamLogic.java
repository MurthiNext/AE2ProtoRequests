package com.murthinext.ae2pr.item.laser_pointer;

import com.murthinext.ae2pr.core.registry.ModDamageTypes;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

final class LaserBeamLogic {

    private static final int DAMAGE_INTERVAL_TICKS = 20;
    private static final long EXPOSURE_GRACE_TICKS = 5L;
    private static final long TRACKER_PRUNE_INTERVAL = 200L;
    private static final int EFFECT_REFRESH_THRESHOLD = 10;
    private static final double ENTITY_INFLATE = 0.08D;

    private static final Map<BeamKey, ExposureState> EXPOSURES = new HashMap<>();
    private static long lastPruneGameTime;

    private LaserBeamLogic() {}

    record BeamTrace(Vec3 end, boolean hitSurface, @Nullable LivingEntity target, boolean headHit) {}

    private record BeamKey(UUID shooter, InteractionHand hand) {}

    private static final class ExposureState {
        UUID targetId;
        int ticks;
        long lastGameTime;

        ExposureState(UUID targetId, long gameTime) {
            this.targetId = targetId;
            this.lastGameTime = gameTime;
        }
    }

    static BeamTrace trace(Level level, Player shooter, double maxRange, float partialTick) {
        Vec3 start = shooter.getEyePosition(partialTick);
        Vec3 direction = shooter.getViewVector(partialTick).normalize();
        return trace(level, shooter, start, direction, maxRange);
    }

    static BeamTrace trace(Level level, Player shooter, Vec3 start, Vec3 direction, double maxRange) {
        Vec3 maxEnd = start.add(direction.scale(maxRange));
        BlockHitResult blockHit = clipOpaqueBlocks(level, shooter, start, maxEnd);
        boolean hitBlock = blockHit.getType() == BlockHitResult.Type.BLOCK;
        Vec3 blockEnd = hitBlock ? blockHit.getLocation() : maxEnd;
        double closestDistSqr = start.distanceToSqr(blockEnd);

        AABB searchBox = new AABB(start, blockEnd).inflate(1.0D);
        List<Entity> candidates = level.getEntities(
                shooter,
                searchBox,
                entity -> entity.isAlive()
                        && !entity.isSpectator()
                        && entity.isPickable()
                        && !(shooter.isPassenger() && entity.hasPassenger(shooter)));

        Entity hitEntity = null;
        Vec3 hitPos = blockEnd;
        boolean headHit = false;

        for (Entity candidate : candidates) {
            AABB bodyBox = candidate.getBoundingBox().inflate(ENTITY_INFLATE);
            Vec3 bodyHit = clipBox(bodyBox, start, blockEnd);
            Vec3 headPoint = null;
            if (candidate instanceof LivingEntity living) {
                headPoint = clipBox(computeHeadBox(living), start, blockEnd);
            }

            Vec3 candidateHit = nearestPoint(start, bodyHit, headPoint);
            if (candidateHit == null) {
                continue;
            }
            double distSqr = start.distanceToSqr(candidateHit);
            if (distSqr < closestDistSqr) {
                closestDistSqr = distSqr;
                hitEntity = candidate;
                hitPos = candidateHit;
                headHit = headPoint != null;
            }
        }

        if (hitEntity instanceof LivingEntity living) {
            return new BeamTrace(hitPos, true, living, headHit);
        }
        if (hitEntity != null) {
            return new BeamTrace(hitPos, true, null, false);
        }
        return new BeamTrace(blockEnd, hitBlock, null, false);
    }

    static void tickServerBeam(ServerLevel level, Player player, InteractionHand hand, LaserPointerSpec spec) {
        long gameTime = level.getGameTime();
        pruneStale(gameTime);

        BeamKey key = new BeamKey(player.getUUID(), hand);
        BeamTrace trace = trace(level, player, spec.maxRange(), 1.0F);
        LivingEntity target = trace.target();
        if (target == null || !trace.headHit() || !canAffect(player, target)) {
            EXPOSURES.remove(key);
            return;
        }

        refreshEffect(target, MobEffects.BLINDNESS, spec.blindnessTicks());
        refreshEffect(target, MobEffects.CONFUSION, spec.nauseaTicks());

        ExposureState state = EXPOSURES.get(key);
        if (state == null
                || !state.targetId.equals(target.getUUID())
                || gameTime - state.lastGameTime > EXPOSURE_GRACE_TICKS) {
            state = new ExposureState(target.getUUID(), gameTime);
            EXPOSURES.put(key, state);
        }
        state.lastGameTime = gameTime;
        state.ticks++;

        if (state.ticks >= DAMAGE_INTERVAL_TICKS) {
            state.ticks -= DAMAGE_INTERVAL_TICKS;
            target.hurt(ModDamageTypes.laserPointer(level, player), spec.damagePerSecond());
        }
    }

    static void clearExposure(Player player, InteractionHand hand) {
        EXPOSURES.remove(new BeamKey(player.getUUID(), hand));
    }

    static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID playerId = event.getEntity().getUUID();
        EXPOSURES.keySet().removeIf(key -> key.shooter().equals(playerId));
    }

    static void onServerStopped(ServerStoppedEvent event) {
        EXPOSURES.clear();
        lastPruneGameTime = 0L;
    }

    private static void pruneStale(long gameTime) {
        if (gameTime - lastPruneGameTime < TRACKER_PRUNE_INTERVAL) {
            return;
        }
        lastPruneGameTime = gameTime;
        Iterator<ExposureState> iterator = EXPOSURES.values().iterator();
        while (iterator.hasNext()) {
            if (gameTime - iterator.next().lastGameTime > EXPOSURE_GRACE_TICKS * 4L) {
                iterator.remove();
            }
        }
    }

    private static boolean canAffect(Player shooter, LivingEntity target) {
        if (!target.isAlive() || target.isSpectator()) {
            return false;
        }
        if (target instanceof Player targetPlayer) {
            if (targetPlayer.isCreative() || targetPlayer.isSpectator()) {
                return false;
            }
            return shooter.canHarmPlayer(targetPlayer);
        }
        return true;
    }

    private static void refreshEffect(LivingEntity target, MobEffect effect, int duration) {
        MobEffectInstance current = target.getEffect(effect);
        if (current != null && current.getDuration() >= duration - EFFECT_REFRESH_THRESHOLD) {
            return;
        }
        target.addEffect(new MobEffectInstance(effect, duration, 0, false, true, true));
    }

    private static BlockHitResult clipOpaqueBlocks(Level level, Entity shooter, Vec3 start, Vec3 end) {
        CollisionContext context = CollisionContext.of(shooter);
        return BlockGetter.traverseBlocks(
                start,
                end,
                context,
                (ctx, pos) -> {
                    BlockState state = level.getBlockState(pos);
                    if (isTransparentToLaser(state)) {
                        return null;
                    }
                    VoxelShape shape = state.getVisualShape(level, pos, ctx);
                    if (shape.isEmpty()) {
                        return null;
                    }
                    return level.clipWithInteractionOverride(start, end, pos, shape, state);
                },
                ctx -> {
                    Vec3 delta = start.subtract(end);
                    return BlockHitResult.miss(
                            end, Direction.getNearest(delta.x, delta.y, delta.z), BlockPos.containing(end));
                });
    }

    private static boolean isTransparentToLaser(BlockState state) {
        return state.is(Tags.Blocks.GLASS)
                || state.is(Tags.Blocks.GLASS_PANES)
                || state.getBlock() instanceof AbstractGlassBlock
                || state.getBlock() instanceof HalfTransparentBlock;
    }

    private static AABB computeHeadBox(LivingEntity entity) {
        AABB bb = entity.getBoundingBox();
        double eyeY = entity.getEyeY();
        double width = bb.getXsize();
        double height = bb.getYsize();

        if (height >= width * 1.05D || width <= 0.65D) {
            double crown = Math.max(0.18D, bb.maxY - eyeY);
            double minY = Math.max(bb.minY, eyeY - crown * 1.35D);
            double maxY = bb.maxY + 0.06D;
            return new AABB(
                    bb.minX - ENTITY_INFLATE,
                    minY,
                    bb.minZ - ENTITY_INFLATE,
                    bb.maxX + ENTITY_INFLATE,
                    maxY,
                    bb.maxZ + ENTITY_INFLATE);
        }

        // 横长四足生物的头部位于眼睛高度并偏向前方朝向区域
        Vec3 forward = Vec3.directionFromRotation(0.0F, entity.getYHeadRot());
        double radius = Math.max(0.28D, width * 0.42D);
        double centerX = (bb.minX + bb.maxX) * 0.5D + forward.x * width * 0.32D;
        double centerZ = (bb.minZ + bb.maxZ) * 0.5D + forward.z * width * 0.32D;
        double minY = Math.max(bb.minY, eyeY - radius);
        double maxY = Math.min(bb.maxY + 0.12D, eyeY + radius);
        return new AABB(centerX - radius, minY, centerZ - radius, centerX + radius, maxY, centerZ + radius);
    }

    @Nullable
    private static Vec3 clipBox(AABB box, Vec3 start, Vec3 end) {
        if (box.contains(start)) {
            return start;
        }
        return box.clip(start, end).orElse(null);
    }

    @Nullable
    private static Vec3 nearestPoint(Vec3 origin, @Nullable Vec3 first, @Nullable Vec3 second) {
        if (first == null) {
            return second;
        }
        if (second == null) {
            return first;
        }
        return origin.distanceToSqr(first) <= origin.distanceToSqr(second) ? first : second;
    }
}
