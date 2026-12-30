package com.murthinext.ae2pr.machine.crystal_reactor;

import com.murthinext.ae2pr.api.util.NbtUtils;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.registry.BuddingTable;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// 高能核心方块实体，水晶反应器
final class Core extends BlockEntity {

    private static final String PROGRESS_ID = "progress";
    private static final String ELAPSED_ID = "elapsed";
    private static final String DURATION_ID = "duration";

    private record Reaction(int progress, int elapsed, int duration) {}

    private Reaction reaction;

    Core(BlockPos pos, BlockState state) {
        super(CrystalReactor.registered().blockEntityType(), pos, state);
    }

    private boolean isActive() {
        BlockState state = getBlockState();
        return state.is(CrystalReactor.definition().block()) && state.getValue(CoreBlock.LIT);
    }

    // 空手右键触发
    boolean activate() {
        Level level = this.level;
        if (level == null || level.isClientSide || isActive()) {
            return false;
        }
        if (!Structure.matches(level, worldPosition)) {
            return false;
        }
        // 外壳立刻置换为随机母岩，核心自身暂时保留以驱动扩散
        RandomSource random = level.getRandom();
        int soundBudget = ExtraConfig.CRYSTAL_REACTOR_SOUNDS_PER_TICK;
        for (BlockPos offset : Structure.shellOffsets()) {
            soundBudget = replace(level, worldPosition.offset(offset), random, soundBudget);
        }
        reaction = new Reaction(0, 0, Math.max(1, ExtraConfig.CRYSTAL_REACTOR_DURATION_TICKS));
        setChanged();
        level.setBlock(worldPosition, getBlockState().setValue(CoreBlock.LIT, true), Block.UPDATE_ALL);
        level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.0F, 0.7F);
        return true;
    }

    void serverTick() {
        Level level = this.level;
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (!state.is(CrystalReactor.definition().block())) {
            reaction = null;
            return;
        }
        if (!state.getValue(CoreBlock.LIT)) {
            if (reaction != null) {
                reaction = null;
                setChanged();
            }
            return;
        }
        Reaction current = reaction;
        if (current == null) {
            // 方块状态标记运行但缺少进度，熄灭核心恢复一致
            level.setBlock(worldPosition, state.setValue(CoreBlock.LIT, false), Block.UPDATE_ALL);
            return;
        }
        List<BlockPos> offsets = Structure.expansionOffsets();
        int elapsed = current.elapsed() + 1;
        int duration = current.duration();
        int progress = current.progress();
        int target = (int) Math.min(offsets.size(), (long) offsets.size() * elapsed / duration);
        RandomSource random = level.getRandom();
        int soundBudget = ExtraConfig.CRYSTAL_REACTOR_SOUNDS_PER_TICK;
        while (progress < target) {
            BlockPos pos = offsets.get(progress).offset(worldPosition);
            // 未加载的区块留待后续 tick 处理，避免静默跳过
            if (!level.isLoaded(pos)) {
                break;
            }
            soundBudget = replace(level, pos, random, soundBudget);
            progress++;
        }
        if (progress >= offsets.size()) {
            finish(level, random);
            return;
        }
        reaction = new Reaction(progress, elapsed, duration);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.END_ROD,
                    worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.5,
                    worldPosition.getZ() + 0.5,
                    3,
                    1.5,
                    0.5,
                    1.5,
                    0.0);
        }
        setChanged();
    }

    private int replace(Level level, BlockPos pos, RandomSource random, int soundBudget) {
        if (!level.isLoaded(pos)) {
            return soundBudget;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0) {
            return soundBudget;
        }
        if (state.is(CrystalReactor.definition().block())) {
            return soundBudget;
        }
        if (soundBudget > 0) {
            soundBudget--;
            // 以被破坏方块自身的破坏音效回放，音调随机化
            level.playSound(
                    null,
                    pos,
                    state.getSoundType().getBreakSound(),
                    SoundSource.BLOCKS,
                    0.6F,
                    0.8F + random.nextFloat() * 0.4F);
        }
        level.setBlock(pos, rollBudding(random), Block.UPDATE_ALL);
        return soundBudget;
    }

    private void finish(Level level, RandomSource random) {
        reaction = null;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 0.6F);
        // 反应结束：核心自身也转为母岩
        level.setBlock(worldPosition, rollBudding(random), Block.UPDATE_ALL);
    }

    // 全部权重为 0 或目标档位无可用母岩时兜底无瑕赛特斯
    private static BlockState rollBudding(RandomSource random) {
        Block block = BuddingTable.roll(random, Core::tierWeight, Core::materialWeight);
        if (block == null) {
            block = BuddingTable.budding(BuddingTable.Material.CERTUS, BuddingTable.Tier.FLAWLESS);
        }
        return (block != null ? block : Blocks.BUDDING_AMETHYST).defaultBlockState();
    }

    private static int tierWeight(BuddingTable.Tier tier) {
        return switch (tier) {
            case FLAWLESS -> ExtraConfig.CRYSTAL_REACTOR_FLAWLESS_WEIGHT;
            case FLAWED -> ExtraConfig.CRYSTAL_REACTOR_FLAWED_WEIGHT;
            case CHIPPED -> ExtraConfig.CRYSTAL_REACTOR_CHIPPED_WEIGHT;
            case DAMAGED -> ExtraConfig.CRYSTAL_REACTOR_DAMAGED_WEIGHT;
        };
    }

    private static int materialWeight(BuddingTable.Material material) {
        return switch (material) {
            case AMETHYST -> ExtraConfig.CRYSTAL_REACTOR_AMETHYST_WEIGHT;
            case CERTUS -> ExtraConfig.CRYSTAL_REACTOR_CERTUS_WEIGHT;
            case ENERGIZED -> ExtraConfig.CRYSTAL_REACTOR_ENERGIZED_WEIGHT;
            case OVERLOAD -> ExtraConfig.CRYSTAL_REACTOR_OVERLOAD_WEIGHT;
            case SCULK -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (reaction == null || !isActive()) {
            return;
        }
        tag.putInt(PROGRESS_ID, reaction.progress());
        tag.putInt(ELAPSED_ID, reaction.elapsed());
        tag.putInt(DURATION_ID, reaction.duration());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (!tag.contains(PROGRESS_ID, Tag.TAG_INT)
                || !tag.contains(ELAPSED_ID, Tag.TAG_INT)
                || !tag.contains(DURATION_ID, Tag.TAG_INT)) {
            reaction = null;
            return;
        }
        reaction = new Reaction(
                Math.max(0, NbtUtils.getInt(tag, PROGRESS_ID, 0)),
                Math.max(0, NbtUtils.getInt(tag, ELAPSED_ID, 0)),
                Math.max(1, NbtUtils.getInt(tag, DURATION_ID, 1)));
    }
}
