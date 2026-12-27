package com.murthinext.ae2pr.item.angel_halo;

import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.core.registry.ModDamageTypes;
import com.murthinext.ae2pr.core.registry.ModItems;
import com.murthinext.ae2pr.mixin.minecraft.accessor.LivingEntityAccessor;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.jetbrains.annotations.Nullable;

public final class AngelHaloProtection {

    private static final float MIN_MAX_HEALTH = 1.0F;
    private static final float FALLBACK_HEALTH = 1.0F;
    private static final float DEFAULT_MAX_HEALTH = 20.0F;

    private static final ThreadLocal<Map<ServerPlayer, Integer>> LEGITIMATE_REMOVALS =
            ThreadLocal.withInitial(IdentityHashMap::new);

    private AngelHaloProtection() {}

    public interface State {
        boolean ae2pr$isForcedDeath();

        void ae2pr$setForcedDeath(boolean forcedDeath);

        boolean ae2pr$isDeathProcessed();

        void ae2pr$setDeathProcessed(boolean deathProcessed);

        float ae2pr$getHealthFloor();

        void ae2pr$setHealthFloor(float healthFloor);
    }

    public static void registerEvents(IEventBus forgeBus) {
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onLivingAttack);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onLivingHurt);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onLivingDamage);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onLivingDeath);
        forgeBus.addListener(EventPriority.LOWEST, true, ProtectionEvents::onLivingDeathFinal);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onLivingKnockBack);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onLivingFall);
        forgeBus.addListener(EventPriority.LOWEST, false, ProtectionEvents::onLivingHeal);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onLivingBreathe);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onLivingDrown);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onExplosionDetonate);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onEquipmentChange);
        forgeBus.addListener(EventPriority.HIGHEST, false, ProtectionEvents::onPlayerTick);
        forgeBus.addListener(SeeYouCommand::register);
    }

    public static void registerPacket(SimpleChannel channel, int id) {
        channel.registerMessage(
                id,
                ForcedDeathPacket.class,
                ForcedDeathPacket::encode,
                ForcedDeathPacket::decode,
                ForcedDeathPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static boolean isWearing(@Nullable Player player) {
        if (player == null || player.getInventory() == null || !ModItems.ANGEL_HALO.isPresent()) {
            return false;
        }
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ANGEL_HALO.get());
    }

    public static boolean isForcedDeath(@Nullable Player player) {
        return player instanceof State state && state.ae2pr$isForcedDeath();
    }

    public static boolean isProtected(@Nullable Player player) {
        return isWearing(player) && !isForcedDeath(player);
    }

    public static boolean isProtectedEntity(@Nullable Object candidate) {
        return candidate instanceof Player player && isProtected(player);
    }

    public static boolean isHealthDataKey(EntityDataAccessor<?> key) {
        return key == LivingEntityAccessor.ae2pr$getDataHealthId();
    }

    public static boolean shouldBlockHeal(float amount) {
        return Float.isNaN(amount) || amount <= 0.0F;
    }

    public static float guardMaxHealth(Player player, float rawMax) {
        if (Float.isFinite(rawMax) && rawMax >= MIN_MAX_HEALTH) {
            return rawMax;
        }
        float floor = player instanceof State state ? state.ae2pr$getHealthFloor() : 0.0F;
        if (!Float.isFinite(floor) || floor < DEFAULT_MAX_HEALTH) {
            return DEFAULT_MAX_HEALTH;
        }
        return floor;
    }

    public static float sanitizeHealth(Player player, float incoming) {
        float max = safeMaxHealth(player);
        float floor = ensureHealthFloor(player, max);
        if (Float.isNaN(incoming) || incoming == Float.NEGATIVE_INFINITY) {
            return floor;
        }
        if (incoming == Float.POSITIVE_INFINITY) {
            ((State) player).ae2pr$setHealthFloor(max);
            return max;
        }
        float clamped = Mth.clamp(incoming, floor, max);
        if (clamped > floor) {
            ((State) player).ae2pr$setHealthFloor(clamped);
        }
        return clamped;
    }

    public static Float sanitizeHealthObject(Player player, @Nullable Object value) {
        float incoming = value instanceof Float f ? f : Float.NaN;
        return sanitizeHealth(player, incoming);
    }

    public static float guardReadHealth(Player player, float raw) {
        float max = safeMaxHealth(player);
        float floor = ensureHealthFloor(player, max);
        if (!Float.isFinite(raw) || raw < floor || raw <= 0.0F) {
            return floor;
        }
        if (raw > floor && raw <= max) {
            ((State) player).ae2pr$setHealthFloor(raw);
        }
        return raw;
    }

    public static boolean shouldBlockRemoval(Player player, Entity.RemovalReason reason) {
        if (!isProtected(player)) {
            return false;
        }
        if (reason == Entity.RemovalReason.KILLED) {
            return true;
        }
        if (reason == Entity.RemovalReason.DISCARDED) {
            return !player.level().isClientSide && !isLegitimateRemoval(player);
        }
        return false;
    }

    public static void beginLegitimateRemoval(ServerPlayer player) {
        Map<ServerPlayer, Integer> active = LEGITIMATE_REMOVALS.get();
        active.put(player, active.getOrDefault(player, 0) + 1);
    }

    public static void endLegitimateRemoval(ServerPlayer player) {
        Map<ServerPlayer, Integer> active = LEGITIMATE_REMOVALS.get();
        Integer count = active.get(player);
        if (count == null || count <= 1) {
            active.remove(player);
        } else {
            active.put(player, count - 1);
        }
        if (active.isEmpty()) {
            LEGITIMATE_REMOVALS.remove();
        }
    }

    public static void maintain(Player player) {
        if (!isProtected(player)) {
            resetHealthFloor(player);
            return;
        }
        float raw = rawHealth(player);
        float safe = guardReadHealth(player, raw);
        if (Float.isNaN(raw) || raw != safe) {
            player.getEntityData().set(LivingEntityAccessor.ae2pr$getDataHealthId(), safe);
        }
        player.hurtTime = 0;
        player.hurtDuration = 0;
        player.deathTime = 0;
        ((LivingEntityAccessor) player).ae2pr$setDead(false);
        if (player.getPose() == Pose.DYING) {
            player.setPose(Pose.STANDING);
        }
        if (player.getRemainingFireTicks() > 0) {
            player.clearFire();
        }
        if (player.getTicksFrozen() > 0) {
            player.setTicksFrozen(0);
        }
        if (player.getAirSupply() < player.getMaxAirSupply()) {
            player.setAirSupply(player.getMaxAirSupply());
        }
        if (!Float.isFinite(player.getAbsorptionAmount())) {
            player.setAbsorptionAmount(0.0F);
        }
    }

    static void resetHealthFloor(Player player) {
        if (player instanceof State state) {
            state.ae2pr$setHealthFloor(0.0F);
        }
    }

    static void relatchHealthFloor(Player player) {
        resetHealthFloor(player);
        maintain(player);
    }

    static boolean forceKill(ServerPlayer player) {
        if (!(player instanceof State state) || state.ae2pr$isForcedDeath() || !player.isAlive()) {
            return false;
        }
        state.ae2pr$setForcedDeath(true);
        state.ae2pr$setDeathProcessed(false);
        state.ae2pr$setHealthFloor(0.0F);
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new ForcedDeathPacket(player.getId()));

        DamageSource source = ModDamageTypes.seeyou(player.level());
        player.setAbsorptionAmount(0.0F);
        player.hurt(source, Float.MAX_VALUE);
        if (!state.ae2pr$isDeathProcessed()) {
            player.setAbsorptionAmount(0.0F);
            player.setHealth(0.0F);
            float remaining = rawHealth(player);
            if (!Float.isFinite(remaining) || remaining > 0.0F) {
                player.getEntityData().set(LivingEntityAccessor.ae2pr$getDataHealthId(), 0.0F);
            }
            player.getCombatTracker().recordDamage(source, Float.MAX_VALUE);
            player.die(source);
        }
        player.connection.send(new ClientboundSetHealthPacket(
                0.0F, player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel()));
        return true;
    }

    private static boolean isLegitimateRemoval(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        return LEGITIMATE_REMOVALS.get().getOrDefault(serverPlayer, 0) > 0;
    }

    private static float safeMaxHealth(Player player) {
        if (player.getAttributes() == null) {
            return DEFAULT_MAX_HEALTH;
        }
        AttributeInstance instance = player.getAttribute(Attributes.MAX_HEALTH);
        float rawMax = instance != null ? (float) instance.getValue() : DEFAULT_MAX_HEALTH;
        return guardMaxHealth(player, rawMax);
    }

    private static float ensureHealthFloor(Player player, float max) {
        State state = (State) player;
        float floor = state.ae2pr$getHealthFloor();
        if (!Float.isFinite(floor) || floor <= 0.0F) {
            float raw = rawHealth(player);
            floor = Float.isFinite(raw) && raw > 0.0F ? Math.min(raw, max) : Math.min(FALLBACK_HEALTH, max);
            state.ae2pr$setHealthFloor(floor);
        } else if (floor > max) {
            floor = max;
            state.ae2pr$setHealthFloor(floor);
        }
        return floor;
    }

    private static float rawHealth(Player player) {
        Float value = player.getEntityData().get(LivingEntityAccessor.ae2pr$getDataHealthId());
        return value != null ? value : Float.NaN;
    }
}
