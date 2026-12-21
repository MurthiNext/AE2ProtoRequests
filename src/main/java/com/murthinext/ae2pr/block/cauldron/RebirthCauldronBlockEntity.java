package com.murthinext.ae2pr.block.cauldron;

import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class RebirthCauldronBlockEntity extends BlockEntity {

    public static final int CYCLE_TICKS = 600;
    public static final int MAX_OUTPUT_PER_CYCLE = 64;
    public static final int DUPLICATION_LIMIT = 640;

    private static final double INTERIOR_MIN = 2.0D / 16.0D;
    private static final double INTERIOR_MAX = 14.0D / 16.0D;
    private static final double FLOOR_HEIGHT = 4.0D / 16.0D;

    private int cycleTicks;

    public RebirthCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REBIRTH_CAULDRON.get(), pos, state);
    }

    public static void serverTick(
            Level level, BlockPos pos, BlockState state, RebirthCauldronBlockEntity blockEntity) {
        if (level instanceof ServerLevel serverLevel) {
            blockEntity.tick(serverLevel);
        }
    }

    private void tick(ServerLevel level) {
        List<ItemEntity> crystals = findCrystals(level);
        if (crystals.isEmpty()) {
            cycleTicks = 0;
            return;
        }
        long total = 0L;
        for (ItemEntity crystal : crystals) {
            ((CauldronKeptEntity) crystal).ae2pr$resetAge();
            total += crystal.getItem().getCount();
        }
        if (total > DUPLICATION_LIMIT) {
            cycleTicks = 0;
            return;
        }
        if (++cycleTicks < CYCLE_TICKS) {
            return;
        }
        cycleTicks = 0;
        spawnCopies(level, (int) Math.min(total, MAX_OUTPUT_PER_CYCLE));
    }

    private List<ItemEntity> findCrystals(ServerLevel level) {
        double minX = worldPosition.getX() + INTERIOR_MIN;
        double maxX = worldPosition.getX() + INTERIOR_MAX;
        double minY = worldPosition.getY() + FLOOR_HEIGHT;
        double maxY = worldPosition.getY() + 1.0D;
        double minZ = worldPosition.getZ() + INTERIOR_MIN;
        double maxZ = worldPosition.getZ() + INTERIOR_MAX;
        AABB searchArea = new AABB(
                minX,
                minY - 0.05D,
                minZ,
                maxX,
                maxY,
                maxZ);
        return level.getEntitiesOfClass(
                ItemEntity.class,
                searchArea,
                entity -> entity.isAlive()
                        && !entity.getItem().isEmpty()
                        && AEItems.CERTUS_QUARTZ_CRYSTAL.isSameAs(entity.getItem())
                        && entity.getX() >= minX
                        && entity.getX() <= maxX
                        && entity.getY() >= minY - 0.05D
                        && entity.getY() < maxY
                        && entity.getZ() >= minZ
                        && entity.getZ() <= maxZ);
    }

    private void spawnCopies(ServerLevel level, int amount) {
        while (amount > 0) {
            int count = Math.min(amount, AEItems.CERTUS_QUARTZ_CRYSTAL.stack().getMaxStackSize());
            ItemEntity output = new ItemEntity(
                    level,
                    worldPosition.getX() + 0.5D,
                    worldPosition.getY() + 0.5D,
                    worldPosition.getZ() + 0.5D,
                    AEItems.CERTUS_QUARTZ_CRYSTAL.stack(count));
            output.setDeltaMovement(0.0D, 0.05D, 0.0D);
            level.addFreshEntity(output);
            amount -= count;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("CycleTicks", cycleTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        cycleTicks = tag.getInt("CycleTicks");
    }
}
