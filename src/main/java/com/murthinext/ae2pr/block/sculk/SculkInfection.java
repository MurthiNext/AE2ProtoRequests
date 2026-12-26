package com.murthinext.ae2pr.block.sculk;

import appeng.core.definitions.AEBlocks;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.server.ServerStoppedEvent;

public final class SculkInfection {

    public static final int SHRIEKER_UPGRADE_CHANCE = 3;

    private static final Map<GlobalPos, Long> LAST_CONVERSION = new HashMap<>();

    private SculkInfection() {}

    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_CONVERSION.clear();
    }

    public static void tryInfectAdjacent(ServerLevel level, BlockPos sculkPos) {
        for (Direction direction : Direction.values()) {
            BlockPos pos = sculkPos.relative(direction);
            BlockState converted = convert(level, pos, level.getBlockState(pos));
            if (converted == null) {
                continue;
            }
            level.setBlock(pos, converted, Block.UPDATE_ALL);
            playConversionEffects(level, pos);
        }
    }

    public static void playConversionEffects(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(
                ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.01);
    }

    @Nullable
    private static BlockState convert(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState converted = conversionResult(state);
        if (converted == null) {
            return null;
        }

        long now = level.getGameTime();
        GlobalPos key = GlobalPos.of(level.dimension(), pos);
        Long last = LAST_CONVERSION.get(key);
        if (last != null && last == now) {
            return null;
        }
        if (LAST_CONVERSION.size() > 4096) {
            LAST_CONVERSION.values().removeIf(time -> now - time > 20);
        }
        LAST_CONVERSION.put(key, now);
        return converted;
    }

    @Nullable
    public static BlockState conversionResult(BlockState state) {
        BlockState converted = convertCertusBudding(state);
        return converted != null ? converted : upgradeSculkBudding(state);
    }

    @Nullable
    private static BlockState convertCertusBudding(BlockState state) {
        if (state.is(AEBlocks.FLAWLESS_BUDDING_QUARTZ.block())) {
            return ModBlocks.FLAWED_BUDDING_SCULK_CRYSTAL.get().defaultBlockState();
        }
        if (state.is(AEBlocks.FLAWED_BUDDING_QUARTZ.block())) {
            return ModBlocks.CHIPPED_BUDDING_SCULK_CRYSTAL.get().defaultBlockState();
        }
        if (state.is(AEBlocks.CHIPPED_BUDDING_QUARTZ.block())) {
            return ModBlocks.DAMAGED_BUDDING_SCULK_CRYSTAL.get().defaultBlockState();
        }
        if (state.is(AEBlocks.DAMAGED_BUDDING_QUARTZ.block())) {
            return ModBlocks.SCULK_CRYSTAL_BLOCK.get().defaultBlockState();
        }
        return null;
    }

    @Nullable
    private static BlockState upgradeSculkBudding(BlockState state) {
        if (state.is(ModBlocks.DAMAGED_BUDDING_SCULK_CRYSTAL.get())) {
            return ModBlocks.CHIPPED_BUDDING_SCULK_CRYSTAL.get().defaultBlockState();
        }
        if (state.is(ModBlocks.CHIPPED_BUDDING_SCULK_CRYSTAL.get())) {
            return ModBlocks.FLAWED_BUDDING_SCULK_CRYSTAL.get().defaultBlockState();
        }
        return null;
    }
}
