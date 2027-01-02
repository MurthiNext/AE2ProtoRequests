package com.murthinext.ae2pr.machine.geo_prospector;

import appeng.api.orientation.RelativeSide;
import appeng.util.SettingsFrom;
import com.murthinext.ae2pr.api.machine.WorkPhase;
import com.murthinext.ae2pr.api.machine.WorkSwitchHost;
import com.murthinext.ae2pr.api.machine.side.SideMode;
import com.murthinext.ae2pr.api.machine.singleblock.AbstractSingleblockMachineBlockEntity;
import com.murthinext.ae2pr.api.machine.singleblock.SingleblockMachineDefinition;
import com.murthinext.ae2pr.api.mining.MiningEngineHook;
import com.murthinext.ae2pr.api.mining.MiningOutcome;
import com.murthinext.ae2pr.api.mining.MiningProfile;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.ae2pr.api.util.EnumUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.api.util.NbtUtils;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

final class Controller extends AbstractSingleblockMachineBlockEntity implements WorkSwitchHost {

    static final int SLOT_COUNT = 9;
    static final int BUTTON_WORK_SWITCH = 100;
    static final int BUTTON_WORK_SWITCH_DELAYED = 101;
    static final int BUTTON_RESCAN = 102;
    static final int BUTTON_CYCLE_REDSTONE = 103;

    private static final int MAX_SCAN_STEPS_PER_TICK = 16;

    private static final DustParticleOptions PULSE_DUST =
            new DustParticleOptions(new Vector3f(0.41F, 0.80F, 0.98F), 0.7F);
    private static final DustParticleOptions ENRICH_DUST =
            new DustParticleOptions(new Vector3f(0.81F, 0.95F, 1.00F), 0.9F);

    private static final String TAG_WORK_PAUSED = "workPaused";
    private static final String TAG_PAUSE_AFTER_ROUND = "pauseAfterRound";
    private static final String TAG_REDSTONE = "redstone";
    private static final String TAG_CURSOR_Y = "cursorY";
    private static final String TAG_CURSOR_INIT = "cursorInit";
    private static final String TAG_PROGRESS = "progress";
    private static final String TAG_CYCLE_TICKS = "cycleTicks";
    private static final String TAG_HALTED = "halted";
    private static final String TAG_PENDING = "pendingOutputs";

    enum RedstoneMode {
        IGNORE,
        HIGH,
        LOW;

        RedstoneMode next() {
            RedstoneMode[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    private WorkPhase phase = WorkPhase.IDLE;
    private RedstoneMode redstoneMode = RedstoneMode.IGNORE;
    private boolean redstoneBlocked;
    private boolean haltedAtBottom;
    private int cursorY;
    private boolean cursorInitialized;
    private int progress;
    private int cycleTicks = ExtraConfig.GEO_PROSPECTOR_BASE_TICKS;
    private int rescanCooldown;

    @Nullable
    private ResourceLocation targetBlockId;

    private MiningEngineHook.TargetKind targetKind = MiningEngineHook.TargetKind.NONE;

    @Nullable
    private MiningStratum targetStratum;

    private double targetBreakChance;
    private double targetOreChance;
    private long lastPulseTime = -100L;
    private boolean lastPulseEnriched;

    private final Deque<ItemStack> pendingOutputs = new ArrayDeque<>();

    Controller(SingleblockMachineDefinition<?> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
        // 采矿机仅输出产物，默认除底面外全部开放输出
        getSideConfig().reset(SideMode.OUTPUT);
        getSideConfig().set(RelativeSide.BOTTOM, SideMode.NONE);
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot >= 0 && slot < SLOT_COUNT;
    }

    @Override
    public boolean acceptsInputs() {
        return false;
    }

    // 4 档加速曲线：1.0x / 1.5x / 2.5x / 4.0x / 8.0x
    @Override
    public double getSpeedMultiplier() {
        return switch (getSpeedCardCount()) {
            case 1 -> 1.5D;
            case 2 -> 2.5D;
            case 3 -> 4.0D;
            case 4 -> 8.0D;
            default -> 1.0D;
        };
    }

    double getCycleEnergy() {
        return ExtraConfig.GEO_PROSPECTOR_BASE_ENERGY * getSpeedMultiplier();
    }

    int getEffectiveCycleTicks() {
        return scaledDuration(ExtraConfig.GEO_PROSPECTOR_BASE_TICKS);
    }

    @Override
    public boolean isWorkPaused() {
        return phase.workPaused();
    }

    @Override
    public boolean isPauseAfterRound() {
        return phase.pending();
    }

    @Override
    public boolean pressWorkSwitch(boolean delayed) {
        if (level == null || level.isClientSide) {
            return false;
        }
        if (!phase.workPaused()) {
            updatePhase(phase.hasJob(), true, delayed && phase.hasJob(), phase.hasError());
            saveChanges();
            markForUpdate();
            return true;
        }
        if (delayed) {
            return false;
        }
        updatePhase(phase.hasJob(), false, false, phase.hasError());
        saveChanges();
        markForUpdate();
        return true;
    }

    boolean isActivelyDrilling() {
        return phase.hasJob() && !phase.paused() && !redstoneBlocked;
    }

    RedstoneMode getRedstoneMode() {
        return redstoneMode;
    }

    int getCursorY() {
        return cursorInitialized ? cursorY : worldPosition.getY() - 1;
    }

    MiningEngineHook.TargetKind getTargetKind() {
        return targetKind;
    }

    @Nullable
    MiningStratum getTargetStratum() {
        return targetStratum;
    }

    double getTargetBreakChance() {
        return targetBreakChance;
    }

    double getTargetOreChance() {
        return targetOreChance;
    }

    float getWorkProgress() {
        if (progress <= 0 || cycleTicks <= 0) {
            return 0.0F;
        }
        return MathUtils.clamp((float) progress / cycleTicks, 0.0F, 1.0F);
    }

    long getLastPulseTime() {
        return lastPulseTime;
    }

    boolean isLastPulseEnriched() {
        return lastPulseEnriched;
    }

    boolean handleControlButton(int id) {
        if (id == BUTTON_WORK_SWITCH || id == BUTTON_WORK_SWITCH_DELAYED) {
            return pressWorkSwitch(id == BUTTON_WORK_SWITCH_DELAYED);
        }
        if (id == BUTTON_RESCAN) {
            resetScanFromTop();
            saveChanges();
            markForUpdate();
            return true;
        }
        if (id == BUTTON_CYCLE_REDSTONE) {
            redstoneMode = redstoneMode.next();
            saveChanges();
            markForUpdate();
            return true;
        }
        return false;
    }

    private void resetScanFromTop() {
        cursorY = worldPosition.getY() - 1;
        cursorInitialized = true;
        progress = 0;
        haltedAtBottom = false;
        rescanCooldown = 0;
        targetBlockId = null;
        targetKind = MiningEngineHook.TargetKind.NONE;
        targetStratum = null;
        targetBreakChance = 0.0D;
        targetOreChance = 0.0D;
        updatePhase(false, phase.workPaused(), false, false);
    }

    @Override
    protected void onUpgradesChanged() {
        cycleTicks = getEffectiveCycleTicks();
        if (progress > cycleTicks) {
            progress = cycleTicks;
        }
        super.onUpgradesChanged();
    }

    @Override
    protected void tickMachine() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!cursorInitialized) {
            cursorY = worldPosition.getY() - 1;
            cursorInitialized = true;
        }

        if (flushPendingOutputs()) {
            setChanged();
        }

        boolean blockedByRedstone = !isRedstoneAllowed(serverLevel);
        if (blockedByRedstone != redstoneBlocked) {
            redstoneBlocked = blockedByRedstone;
            markForUpdate();
        }
        if (blockedByRedstone) {
            return;
        }

        // 手动暂停且非“本轮完成后暂停”时冻结当前进度，恢复后继续
        if (phase.workPaused() && !phase.pending()) {
            updatePhase(phase.hasJob(), true, false, false);
            return;
        }

        if (!pendingOutputs.isEmpty() || !hasFreeOutputSlot()) {
            updatePhase(phase.hasJob(), phase.workPaused(), phase.pending(), true);
            return;
        }

        if (haltedAtBottom) {
            if (rescanCooldown > 0) {
                rescanCooldown--;
                return;
            }
            rescanCooldown = ExtraConfig.GEO_PROSPECTOR_RESCAN_INTERVAL_TICKS;
        }

        MiningProfile profile = currentProfile();
        BlockPos targetPos = locateTarget(serverLevel, profile);
        if (targetPos == null) {
            return;
        }
        haltedAtBottom = false;

        double energyCost = getCycleEnergy();
        if (!hasEnergy(energyCost)) {
            updatePhase(phase.hasJob(), phase.workPaused(), phase.pending(), true);
            return;
        }

        cycleTicks = getEffectiveCycleTicks();
        updatePhase(true, phase.workPaused(), phase.pending(), false);
        progress++;
        if (progress < cycleTicks) {
            if (progress % 2 == 0) {
                markForUpdate();
            }
            return;
        }

        progress = 0;
        if (!consumeEnergy(energyCost)) {
            updatePhase(false, phase.workPaused(), false, true);
            return;
        }

        executeMineStep(serverLevel, targetPos, profile);
    }

    @Nullable
    private BlockPos locateTarget(ServerLevel serverLevel, MiningProfile profile) {
        int minY = serverLevel.getMinBuildHeight();
        int maxY = worldPosition.getY() - 1;
        if (cursorY > maxY) {
            cursorY = maxY;
        }

        for (int step = 0; step < MAX_SCAN_STEPS_PER_TICK; step++) {
            if (cursorY < minY) {
                clearTargetSnapshot();
                haltedAtBottom = true;
                progress = 0;
                updatePhase(false, phase.workPaused(), false, true);
                rescanCooldown = ExtraConfig.GEO_PROSPECTOR_RESCAN_INTERVAL_TICKS;
                return null;
            }
            BlockPos candidate = new BlockPos(worldPosition.getX(), cursorY, worldPosition.getZ());
            MiningEngineHook.TargetInfo info = MiningEngineHook.inspect(serverLevel, candidate, profile);
            if (info.kind() == MiningEngineHook.TargetKind.PASS_THROUGH) {
                cursorY--;
                progress = 0;
                continue;
            }
            updateTargetSnapshot(serverLevel.getBlockState(candidate), info);
            if (info.kind() == MiningEngineHook.TargetKind.UNBREAKABLE) {
                haltedAtBottom = true;
                progress = 0;
                updatePhase(false, phase.workPaused(), false, true);
                rescanCooldown = ExtraConfig.GEO_PROSPECTOR_RESCAN_INTERVAL_TICKS;
                return null;
            }
            return candidate;
        }
        markForUpdate();
        return null;
    }

    private void executeMineStep(ServerLevel serverLevel, BlockPos targetPos, MiningProfile profile) {
        MiningOutcome outcome = MiningEngineHook.mine(serverLevel, targetPos, profile);
        if (outcome.action() == MiningOutcome.ActionType.PASS_THROUGH) {
            cursorY--;
            updatePhase(false, phase.workPaused(), false, false);
            markForUpdate();
            return;
        }
        if (outcome.action() == MiningOutcome.ActionType.STOP_UNBREAKABLE) {
            haltedAtBottom = true;
            updatePhase(false, phase.workPaused(), false, true);
            rescanCooldown = ExtraConfig.GEO_PROSPECTOR_RESCAN_INTERVAL_TICKS;
            return;
        }

        for (ItemStack drop : outcome.drops()) {
            if (!drop.isEmpty()) {
                enqueueOutput(drop.copy());
            }
        }
        flushPendingOutputs();

        if (outcome.shouldBreak()) {
            serverLevel.removeBlock(targetPos, false);
            cursorY--;
        }

        // 本轮结束后保留 workPaused 并清空 pending，实现 Shift+左键“本轮完成后暂停”
        updatePhase(false, phase.workPaused(), false, false);

        boolean enriched =
                outcome.action() == MiningOutcome.ActionType.ENRICHED_ORE && outcome.enrichmentMultiplier() > 1;
        lastPulseTime = serverLevel.getGameTime();
        lastPulseEnriched = enriched;
        spawnMineFeedback(serverLevel, enriched);

        setChanged();
        markForUpdate();
    }

    private void spawnMineFeedback(ServerLevel serverLevel, boolean enriched) {
        double cx = worldPosition.getX() + 0.5D;
        double cy = worldPosition.getY() + 0.15D;
        double cz = worldPosition.getZ() + 0.5D;
        if (enriched) {
            serverLevel.sendParticles(ENRICH_DUST, cx, cy, cz, 5, 0.12D, 0.08D, 0.12D, 0.01D);
            serverLevel.playSound(
                    null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.28F, 1.35F);
        } else {
            serverLevel.sendParticles(PULSE_DUST, cx, cy, cz, 2, 0.08D, 0.04D, 0.08D, 0.0D);
        }
    }

    private boolean isRedstoneAllowed(Level level) {
        boolean powered = level.hasNeighborSignal(worldPosition);
        return switch (redstoneMode) {
            case IGNORE -> true;
            case HIGH -> powered;
            case LOW -> !powered;
        };
    }

    private void enqueueOutput(ItemStack stack) {
        ItemStack remaining = insertIntoOutputSlots(stack);
        if (!remaining.isEmpty()) {
            pendingOutputs.addLast(remaining);
        }
    }

    private boolean flushPendingOutputs() {
        boolean moved = false;
        while (!pendingOutputs.isEmpty()) {
            ItemStack head = pendingOutputs.peekFirst();
            if (head == null || head.isEmpty()) {
                pendingOutputs.pollFirst();
                continue;
            }
            ItemStack leftover = insertIntoOutputSlots(head);
            if (leftover.getCount() == head.getCount()) {
                break;
            }
            moved = true;
            if (leftover.isEmpty()) {
                pendingOutputs.pollFirst();
            } else {
                pendingOutputs.pollFirst();
                pendingOutputs.addFirst(leftover);
                break;
            }
        }
        return moved;
    }

    private ItemStack insertIntoOutputSlots(ItemStack stack) {
        ItemStack remaining = stack;
        for (int slot = 0; slot < SLOT_COUNT && !remaining.isEmpty(); slot++) {
            ItemStack current = getInternalInventory().getStackInSlot(slot);
            if (!current.isEmpty() && ItemStack.isSameItemSameTags(current, remaining)) {
                int space = Math.min(
                                current.getMaxStackSize(),
                                getInternalInventory().getSlotLimit(slot))
                        - current.getCount();
                if (space > 0) {
                    int add = Math.min(space, remaining.getCount());
                    getInternalInventory().setItemDirect(slot, current.copyWithCount(current.getCount() + add));
                    remaining = remaining.copyWithCount(remaining.getCount() - add);
                }
            }
        }
        for (int slot = 0; slot < SLOT_COUNT && !remaining.isEmpty(); slot++) {
            if (getInternalInventory().getStackInSlot(slot).isEmpty()) {
                int limit = Math.min(
                        remaining.getMaxStackSize(), getInternalInventory().getSlotLimit(slot));
                int add = Math.min(limit, remaining.getCount());
                getInternalInventory().setItemDirect(slot, remaining.copyWithCount(add));
                remaining = remaining.copyWithCount(remaining.getCount() - add);
            }
        }
        return remaining;
    }

    private boolean hasFreeOutputSlot() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            if (getInternalInventory().getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void updateTargetSnapshot(BlockState targetState, MiningEngineHook.TargetInfo info) {
        ResourceLocation newId = ForgeRegistries.BLOCKS.getKey(targetState.getBlock());
        boolean changed = !Objects.equals(targetBlockId, newId)
                || targetKind != info.kind()
                || targetStratum != info.stratum()
                || Math.abs(targetBreakChance - info.breakChance()) > 1e-6
                || Math.abs(targetOreChance - info.oreChance()) > 1e-6;
        targetBlockId = newId;
        targetKind = info.kind();
        targetStratum = info.stratum();
        targetBreakChance = info.breakChance();
        targetOreChance = info.oreChance();
        if (changed) {
            markForUpdate();
        }
    }

    private void clearTargetSnapshot() {
        if (targetBlockId != null || targetKind != MiningEngineHook.TargetKind.NONE) {
            targetBlockId = null;
            targetKind = MiningEngineHook.TargetKind.NONE;
            targetStratum = null;
            targetBreakChance = 0.0D;
            targetOreChance = 0.0D;
            markForUpdate();
        }
    }

    private void updatePhase(boolean hasJob, boolean workPaused, boolean pending, boolean hasError) {
        WorkPhase next = WorkPhase.resolve(hasJob, workPaused, pending, hasError);
        if (phase != next) {
            phase = next;
            setChanged();
            markForUpdate();
        }
    }

    private static MiningProfile currentProfile() {
        return new MiningProfile(
                ExtraConfig.GEO_PROSPECTOR_ENRICHMENT_GAMMA,
                ExtraConfig.GEO_PROSPECTOR_ENRICHMENT_MIN,
                ExtraConfig.GEO_PROSPECTOR_ENRICHMENT_MAX,
                ExtraConfig.GEO_PROSPECTOR_ORE_BREAK_CHANCE,
                1.0D);
    }

    ItemStack getTargetDisplayStack() {
        if (targetBlockId == null) {
            return ItemStack.EMPTY;
        }
        Block block = ForgeRegistries.BLOCKS.getValue(targetBlockId);
        if (block == null || block == Blocks.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(block);
    }

    @Override
    protected void exportMachineSettings(SettingsFrom mode, CompoundTag output, @Nullable Player player) {
        if (mode == SettingsFrom.MEMORY_CARD) {
            output.putBoolean(TAG_WORK_PAUSED, phase.workPaused());
            output.putString(TAG_REDSTONE, redstoneMode.name());
        }
    }

    @Override
    protected void importMachineSettings(SettingsFrom mode, CompoundTag input, @Nullable Player player) {
        if (mode == SettingsFrom.MEMORY_CARD) {
            if (input.contains(TAG_WORK_PAUSED)) {
                updatePhase(phase.hasJob(), input.getBoolean(TAG_WORK_PAUSED), false, phase.hasError());
            }
            if (input.contains(TAG_REDSTONE)) {
                redstoneMode = EnumUtils.byName(RedstoneMode.class, input.getString(TAG_REDSTONE), RedstoneMode.IGNORE);
            }
        }
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        for (ItemStack pending : pendingOutputs) {
            if (!pending.isEmpty()) {
                drops.add(pending.copy());
            }
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        pendingOutputs.clear();
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.putBoolean(TAG_WORK_PAUSED, phase.workPaused());
        if (phase.pending()) {
            tag.putBoolean(TAG_PAUSE_AFTER_ROUND, true);
        }
        tag.putString(TAG_REDSTONE, redstoneMode.name());
        tag.putInt(TAG_CURSOR_Y, cursorY);
        tag.putBoolean(TAG_CURSOR_INIT, cursorInitialized);
        tag.putInt(TAG_PROGRESS, progress);
        tag.putInt(TAG_CYCLE_TICKS, cycleTicks);
        if (haltedAtBottom) {
            tag.putBoolean(TAG_HALTED, true);
        }
        if (!pendingOutputs.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack stack : pendingOutputs) {
                if (!stack.isEmpty()) {
                    list.add(stack.save(new CompoundTag()));
                }
            }
            tag.put(TAG_PENDING, list);
        }
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        progress = Math.max(0, NbtUtils.getInt(tag, TAG_PROGRESS, 0));
        cycleTicks = Math.max(1, NbtUtils.getInt(tag, TAG_CYCLE_TICKS, ExtraConfig.GEO_PROSPECTOR_BASE_TICKS));
        haltedAtBottom = NbtUtils.getBoolean(tag, TAG_HALTED, false);
        boolean loadedWorkPaused = NbtUtils.getBoolean(tag, TAG_WORK_PAUSED, false);
        boolean loadedHasJob = progress > 0;
        boolean loadedPending =
                NbtUtils.getBoolean(tag, TAG_PAUSE_AFTER_ROUND, false) && loadedWorkPaused && loadedHasJob;
        phase = WorkPhase.resolve(loadedHasJob, loadedWorkPaused, loadedPending, haltedAtBottom);
        redstoneMode = NbtUtils.getEnum(tag, TAG_REDSTONE, RedstoneMode.class, RedstoneMode.IGNORE);
        cursorY = NbtUtils.getInt(tag, TAG_CURSOR_Y, worldPosition.getY() - 1);
        cursorInitialized = NbtUtils.getBoolean(tag, TAG_CURSOR_INIT, false);
        pendingOutputs.clear();
        if (tag.contains(TAG_PENDING, Tag.TAG_LIST)) {
            ListTag list = tag.getList(TAG_PENDING, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                ItemStack stack = ItemStack.of(list.getCompound(i));
                if (!stack.isEmpty()) {
                    pendingOutputs.addLast(stack);
                }
            }
        }
    }

    @Override
    protected void writeMachineStream(FriendlyByteBuf data) {
        data.writeByte(phase.ordinal());
        data.writeByte(redstoneMode.ordinal());
        data.writeBoolean(redstoneBlocked);
        data.writeVarInt(getCursorY());
        data.writeVarInt(progress);
        data.writeVarInt(cycleTicks);
        data.writeBoolean(targetBlockId != null);
        if (targetBlockId != null) {
            data.writeResourceLocation(targetBlockId);
        }
        data.writeByte(targetKind.ordinal());
        data.writeBoolean(targetStratum != null);
        if (targetStratum != null) {
            data.writeUtf(targetStratum.id());
        }
        data.writeDouble(targetBreakChance);
        data.writeDouble(targetOreChance);
        data.writeVarLong(lastPulseTime);
        data.writeBoolean(lastPulseEnriched);
    }

    @Override
    protected void readMachineStream(FriendlyByteBuf data) {
        WorkPhase[] phases = WorkPhase.values();
        int pIdx = data.readUnsignedByte();
        phase = pIdx < phases.length ? phases[pIdx] : WorkPhase.IDLE;
        RedstoneMode[] modes = RedstoneMode.values();
        int rIdx = data.readUnsignedByte();
        redstoneMode = rIdx < modes.length ? modes[rIdx] : RedstoneMode.IGNORE;
        redstoneBlocked = data.readBoolean();
        cursorY = data.readVarInt();
        cursorInitialized = true;
        progress = data.readVarInt();
        cycleTicks = Math.max(1, data.readVarInt());
        targetBlockId = data.readBoolean() ? data.readResourceLocation() : null;
        MiningEngineHook.TargetKind[] kinds = MiningEngineHook.TargetKind.values();
        int kIdx = data.readUnsignedByte();
        targetKind = kIdx < kinds.length ? kinds[kIdx] : MiningEngineHook.TargetKind.NONE;
        targetStratum = data.readBoolean() ? MiningStratum.byId(data.readUtf()) : null;
        targetBreakChance = data.readDouble();
        targetOreChance = data.readDouble();
        lastPulseTime = data.readVarLong();
        lastPulseEnriched = data.readBoolean();
    }
}
