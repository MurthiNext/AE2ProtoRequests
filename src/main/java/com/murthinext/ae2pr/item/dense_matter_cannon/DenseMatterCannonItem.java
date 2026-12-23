package com.murthinext.ae2pr.item.dense_matter_cannon;

import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.IBasicCellItem;
import appeng.api.storage.cells.StorageCell;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.api.upgrades.Upgrades;
import appeng.api.util.DimensionalBlockPos;
import appeng.core.AEConfig;
import appeng.core.definitions.AEDamageTypes;
import appeng.core.definitions.AEItems;
import appeng.core.localization.PlayerMessages;
import appeng.items.contents.CellConfig;
import appeng.items.tools.powered.powersink.AEBasePoweredItem;
import appeng.me.helpers.PlayerSource;
import appeng.util.ConfigInventory;
import appeng.util.InteractionUtil;
import appeng.util.LookDirection;
import appeng.util.Platform;
import com.murthinext.ae2pr.core.network.ModNetwork;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class DenseMatterCannonItem extends AEBasePoweredItem implements IBasicCellItem {

    public static final int MIN_CHARGE_TICKS = 20;
    public static final int MAX_CHARGE_TICKS = 60;
    private static final int MAX_USE_DURATION = 72_000;

    private static final double DEFAULT_MAX_POWER = 1_600_000.0D;
    private static final int ENERGY_PER_SHOT = 12_800;
    private static final double BASE_CHARGE_RATE = 6_400.0D;

    private static final int BYTES = 4096;
    private static final int BYTES_PER_TYPE = 32;
    private static final int TOTAL_TYPES = 2;
    private static final int UPGRADE_SLOTS = 4;

    private static final float PENETRATION_PER_DAMAGE = 20.0F;
    private static final int SINGULARITY_BASE_DAMAGE = 30;
    private static final float SINGULARITY_BASE_PENETRATION = SINGULARITY_BASE_DAMAGE * PENETRATION_PER_DAMAGE;

    private static final String FUZZY_MODE_TAG = "FuzzyMode";

    public DenseMatterCannonItem(Item.Properties props) {
        super(() -> DEFAULT_MAX_POWER, props);
    }

    public static void registerSupport(DenseMatterCannonItem item) {
        Upgrades.add(AEItems.ENERGY_CARD, item, 2);
        Upgrades.add(AEItems.FUZZY_CARD, item, 1);
        Upgrades.add(AEItems.INVERTER_CARD, item, 1);
        Upgrades.add(AEItems.VOID_CARD, item, 1);
        Upgrades.add(AEItems.SPEED_CARD, item, 4);
        DispenserBlock.registerBehavior(item, new DispenseBehavior());
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(DenseMatterCannonClient.createItemExtensions());
    }

    @Override
    public double getChargeRate(ItemStack stack) {
        return BASE_CHARGE_RATE + BASE_CHARGE_RATE * Upgrades.getEnergyCardMultiplier(getUpgrades(stack));
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag advancedTooltips) {
        super.appendHoverText(stack, level, lines, advancedTooltips);
        addCellInformationToTooltip(stack, lines);
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return getCellTooltipImage(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return MAX_USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        StorageCell inv = StorageCells.getCellInventory(stack, null);
        if (inv == null) {
            return InteractionResultHolder.fail(stack);
        }

        Object2LongMap.Entry<AEKey> req = inv.getAvailableStacks().getFirstEntry(AEItemKey.class);
        if (req == null || !(req.getKey() instanceof AEItemKey)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(PlayerMessages.AmmoDepleted.text(), true);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (getAECurrentPower(stack) < ENERGY_PER_SHOT) {
            return InteractionResultHolder.fail(stack);
        }

        player.startUsingItem(hand);
        if (!level.isClientSide()) {
            level.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.WARDEN_SONIC_CHARGE,
                    SoundSource.PLAYERS,
                    0.85F,
                    1.0F);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        int chargedTicks = getUseDuration(stack) - remainingUseDuration;
        if (level.isClientSide()) {
            DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> DenseMatterCannonClient.onChargeTick(entity, chargedTicks));
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) {
            return;
        }
        int chargedTicks = getUseDuration(stack) - timeLeft;
        if (chargedTicks < MIN_CHARGE_TICKS) {
            return;
        }
        LookDirection direction = InteractionUtil.getPlayerRay(player, 255);
        fireCannon(level, stack, player, direction, chargedTicks, player.getId());
    }

    public boolean fireCannon(Level level, ItemStack stack, Player player, LookDirection dir) {
        return fireCannon(level, stack, player, dir, MAX_CHARGE_TICKS, -1);
    }

    public boolean fireCannon(
            Level level, ItemStack stack, Player player, LookDirection dir, int chargedTicks, int shooterId) {
        StorageCell inv = StorageCells.getCellInventory(stack, null);
        if (inv == null) {
            return false;
        }

        KeyCounter itemList = inv.getAvailableStacks();
        Object2LongMap.Entry<AEKey> req = itemList.getFirstEntry(AEItemKey.class);
        if (req == null || !(req.getKey() instanceof AEItemKey itemKey)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(PlayerMessages.AmmoDepleted.text(), true);
            }
            return true;
        }

        int shotPower = 1;
        IUpgradeInventory upgrades = getUpgrades(stack);
        if (upgrades != null) {
            shotPower += upgrades.getInstalledUpgrades(AEItems.SPEED_CARD);
        }
        shotPower = Math.min(shotPower, (int) Math.min(Integer.MAX_VALUE, req.getLongValue()));

        if (getAECurrentPower(stack) < ENERGY_PER_SHOT) {
            return false;
        }

        shotPower = Math.min(shotPower, (int) (getAECurrentPower(stack) / ENERGY_PER_SHOT));
        if (shotPower <= 0) {
            return false;
        }

        extractAEPower(stack, (double) ENERGY_PER_SHOT * shotPower, Actionable.MODULATE);

        if (level.isClientSide()) {
            return true;
        }

        long extracted = inv.extract(req.getKey(), 1, Actionable.MODULATE, new PlayerSource(player));
        if (extracted == 0) {
            return true;
        }

        // 1s 为 1/3x，3s 为 1x，线性提升，超过 3s 封顶在 1x
        int clampedTicks = Mth.clamp(chargedTicks, MIN_CHARGE_TICKS, MAX_CHARGE_TICKS);
        float timeMultiplier = clampedTicks / (float) MAX_CHARGE_TICKS;
        float chargeProgress = (clampedTicks - MIN_CHARGE_TICKS) / (float) (MAX_CHARGE_TICKS - MIN_CHARGE_TICKS);

        Vec3 rayFrom = dir.getA();
        Vec3 rayTo = dir.getB();
        Vec3 direction = rayTo.subtract(rayFrom).normalize();

        level.playSound(
                null,
                rayFrom.x,
                rayFrom.y,
                rayFrom.z,
                SoundEvents.WARDEN_SONIC_BOOM,
                SoundSource.PLAYERS,
                0.7F + 0.45F * chargeProgress,
                1.35F - 0.3F * chargeProgress);

        float penetration = getPenetration(itemKey) * shotPower * timeMultiplier;
        if (penetration > 0.0F) {
            fireStandardAmmo(
                    penetration,
                    chargeProgress,
                    shooterId,
                    level,
                    player,
                    rayFrom,
                    rayTo,
                    direction,
                    rayFrom.x,
                    rayFrom.y,
                    rayFrom.z);
        }

        return true;
    }

    private void fireStandardAmmo(
            float penetration,
            float chargeProgress,
            int shooterId,
            Level level,
            Player player,
            Vec3 rayFrom,
            Vec3 rayTo,
            Vec3 direction,
            double startX,
            double startY,
            double startZ) {
        boolean hasDestroyed = true;
        int maxWaveLength = 2;
        while (penetration > 0.0F && hasDestroyed) {
            hasDestroyed = false;

            AABB searchBox = new AABB(
                            Math.min(rayFrom.x, rayTo.x),
                            Math.min(rayFrom.y, rayTo.y),
                            Math.min(rayFrom.z, rayTo.z),
                            Math.max(rayFrom.x, rayTo.x),
                            Math.max(rayFrom.y, rayTo.y),
                            Math.max(rayFrom.z, rayTo.z))
                    .inflate(16.0D, 16.0D, 16.0D);

            Entity hitEntity = null;
            Vec3 entityIntersection = null;
            List<Entity> entities =
                    level.getEntities(player, searchBox, entity -> !(entity instanceof ItemEntity) && entity.isAlive());
            double closest = 9999999.0D;

            for (Entity candidate : entities) {
                if (player.isPassenger() && candidate.hasPassenger(player)) {
                    continue;
                }

                AABB boundingBox = candidate.getBoundingBox().inflate(0.3F, 0.3F, 0.3F);
                Vec3 intersection = boundingBox.clip(rayFrom, rayTo).orElse(null);
                if (intersection != null) {
                    double distSqr = rayFrom.distanceToSqr(intersection);
                    if (distSqr < closest) {
                        hitEntity = candidate;
                        entityIntersection = intersection;
                        closest = distSqr;
                    }
                }
            }

            ClipContext rayTraceContext = new ClipContext(rayFrom, rayTo, Block.COLLIDER, Fluid.NONE, player);
            Vec3 origin = new Vec3(startX, startY, startZ);
            HitResult hit = level.clip(rayTraceContext);
            if (hitEntity != null
                    && hit.getType() != Type.MISS
                    && hit.getLocation().distanceToSqr(origin) > closest) {
                hit = new EntityHitResult(hitEntity, entityIntersection);
            } else if (hitEntity != null && hit.getType() == Type.MISS) {
                hit = new EntityHitResult(hitEntity, entityIntersection);
            }

            int waveLength = hit.getType() == Type.MISS
                    ? 36
                    : Mth.clamp((int) Math.ceil(hit.getLocation().distanceTo(origin)) + 1, 2, 64);
            maxWaveLength = Math.max(maxWaveLength, waveLength);

            if (hit.getType() != Type.MISS) {
                DamageSource dmgSrc = new DamageSource(
                        level.registryAccess()
                                .registryOrThrow(Registries.DAMAGE_TYPE)
                                .getHolderOrThrow(AEDamageTypes.MATTER_CANNON),
                        player);

                if (hit instanceof EntityHitResult entityResult) {
                    Entity target = entityResult.getEntity();
                    int dmg = getDamageFromPenetration(penetration);
                    if (target instanceof LivingEntity living) {
                        penetration -= dmg;
                        if (living.hurt(dmgSrc, dmg)) {
                            living.knockback(0, -direction.x, -direction.z);
                            if (!living.isAlive()) {
                                hasDestroyed = true;
                            }
                        }
                    } else if (target instanceof ItemEntity) {
                        hasDestroyed = true;
                        target.discard();
                    } else if (target.hurt(dmgSrc, dmg)) {
                        hasDestroyed = !target.isAlive();
                    }
                } else if (hit instanceof BlockHitResult blockResult) {
                    if (!AEConfig.instance().isMatterCanonBlockDamageEnabled()) {
                        penetration = 0.0F;
                    } else {
                        BlockPos blockPos = blockResult.getBlockPos();
                        BlockState state = level.getBlockState(blockPos);

                        float hardness = state.getDestroySpeed(level, blockPos) * 9.0F;
                        if (hardness >= 0.0F && penetration > hardness && canDestroyBlock(level, blockPos, player)) {
                            hasDestroyed = true;
                            penetration -= hardness;
                            penetration *= 0.60F;
                            level.destroyBlock(blockPos, true);
                        }
                    }
                }
            }
        }

        ModNetwork.CHANNEL.send(
                PacketDistributor.NEAR.with(
                        () -> new PacketDistributor.TargetPoint(startX, startY, startZ, 256.0D, level.dimension())),
                new DenseMatterCannonShotPacket(
                        startX,
                        startY,
                        startZ,
                        (float) direction.x,
                        (float) direction.y,
                        (float) direction.z,
                        maxWaveLength,
                        chargeProgress,
                        shooterId));
    }

    private boolean canDestroyBlock(Level level, BlockPos pos, Player player) {
        if (!Platform.hasPermissions(new DimensionalBlockPos(level, pos), player)) {
            return false;
        }

        BlockState state = level.getBlockState(pos);
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, pos, state, player);
        return !MinecraftForge.EVENT_BUS.post(event);
    }

    public static int getDamageFromPenetration(float penetration) {
        return (int) Math.ceil(penetration / PENETRATION_PER_DAMAGE);
    }

    private float getPenetration(AEItemKey what) {
        if (what.getItem() == AEItems.SINGULARITY.asItem()) {
            return SINGULARITY_BASE_PENETRATION;
        }
        return 0.0F;
    }

    @Override
    public IUpgradeInventory getUpgrades(ItemStack is) {
        return UpgradeInventories.forItem(is, UPGRADE_SLOTS, this::onUpgradesChanged);
    }

    private void onUpgradesChanged(ItemStack stack, IUpgradeInventory upgrades) {
        setAEMaxPowerMultiplier(stack, 1 + Upgrades.getEnergyCardMultiplier(upgrades) * 8);
    }

    @Override
    public ConfigInventory getConfigInventory(ItemStack is) {
        return CellConfig.create(AEItemKey.filter(), is);
    }

    @Override
    public FuzzyMode getFuzzyMode(ItemStack is) {
        String fz = is.getOrCreateTag().getString(FUZZY_MODE_TAG);
        try {
            return FuzzyMode.valueOf(fz);
        } catch (IllegalArgumentException e) {
            return FuzzyMode.IGNORE_ALL;
        }
    }

    @Override
    public void setFuzzyMode(ItemStack is, FuzzyMode fzMode) {
        is.getOrCreateTag().putString(FUZZY_MODE_TAG, fzMode.name());
    }

    @Override
    public int getBytes(ItemStack cellItem) {
        return BYTES;
    }

    @Override
    public int getBytesPerType(ItemStack cellItem) {
        return BYTES_PER_TYPE;
    }

    @Override
    public int getTotalTypes(ItemStack cellItem) {
        return TOTAL_TYPES;
    }

    @Override
    public boolean isBlackListed(ItemStack cellItem, AEKey requestedAddition) {
        if (requestedAddition instanceof AEItemKey itemKey) {
            return getPenetration(itemKey) <= 0.0F;
        }
        return true;
    }

    @Override
    public boolean storableInStorageCell() {
        return true;
    }

    @Override
    public double getIdleDrain() {
        return 0.5D;
    }

    @Override
    public AEKeyType getKeyType() {
        return AEKeyType.items();
    }
}
