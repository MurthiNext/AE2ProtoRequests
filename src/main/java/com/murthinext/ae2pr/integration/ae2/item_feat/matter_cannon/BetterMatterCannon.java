package com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon;

import com.murthinext.ae2pr.core.network.ModNetwork;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class BetterMatterCannon {

    private static final int DEFAULT_MISS_LENGTH = 32;
    private static final int MIN_WAVE_LENGTH = 2;
    private static final int MAX_WAVE_LENGTH = 64;
    private static final double BROADCAST_RANGE = 256.0D;

    private static final ThreadLocal<ShotContext> ACTIVE_SHOT = new ThreadLocal<>();

    private BetterMatterCannon() {}

    public static void beginShot(Player player, ItemStack stack) {
        int shooterId = -1;
        boolean mainHand = true;
        if (player.getMainHandItem() == stack) {
            shooterId = player.getId();
        } else if (player.getOffhandItem() == stack) {
            shooterId = player.getId();
            mainHand = false;
        }
        ACTIVE_SHOT.set(new ShotContext(shooterId, mainHand));
    }

    public static void recordWave(
            Level level, @Nullable Player player, double x, double y, double z, Vec3 direction, HitResult hit) {
        int length = hit.getType() == HitResult.Type.MISS
                ? DEFAULT_MISS_LENGTH
                : Mth.clamp(
                        (int) Math.ceil(hit.getLocation().distanceTo(new Vec3(x, y, z))) + 1,
                        MIN_WAVE_LENGTH,
                        MAX_WAVE_LENGTH);
        ShotContext context = ACTIVE_SHOT.get();
        if (context == null) {
            int shooterId = player != null ? player.getId() : -1;
            sendPacket(level, x, y, z, direction, length, shooterId, true);
            return;
        }
        context.level = level;
        context.x = x;
        context.y = y;
        context.z = z;
        context.direction = direction;
        context.maxLength = Math.max(context.maxLength, length);
    }

    public static void finishShot() {
        ShotContext context = ACTIVE_SHOT.get();
        ACTIVE_SHOT.remove();
        if (context != null && context.level != null && context.maxLength > 0 && context.direction != null) {
            sendPacket(
                    context.level,
                    context.x,
                    context.y,
                    context.z,
                    context.direction,
                    context.maxLength,
                    context.shooterId,
                    context.mainHand);
        }
    }

    private static void sendPacket(
            Level level, double x, double y, double z, Vec3 direction, int length, int shooterId, boolean mainHand) {
        ModNetwork.CHANNEL.send(
                PacketDistributor.NEAR.with(
                        () -> new PacketDistributor.TargetPoint(x, y, z, BROADCAST_RANGE, level.dimension())),
                new MatterCannonShotPacket(
                        x,
                        y,
                        z,
                        (float) direction.x,
                        (float) direction.y,
                        (float) direction.z,
                        length,
                        shooterId,
                        mainHand));
    }

    private static final class ShotContext {
        final int shooterId;
        final boolean mainHand;

        @Nullable
        Level level;

        double x;
        double y;
        double z;

        @Nullable
        Vec3 direction;

        int maxLength;

        ShotContext(int shooterId, boolean mainHand) {
            this.shooterId = shooterId;
            this.mainHand = mainHand;
        }
    }
}
