package com.murthinext.ae2pr.machine.naming_factory;

import appeng.core.definitions.AEItems;
import appeng.items.materials.NamePressItem;
import com.murthinext.ae2pr.api.machine.singleblock.AbstractSingleblockMachineBlockEntity;
import com.murthinext.ae2pr.api.machine.singleblock.SingleblockMachineDefinition;
import com.murthinext.ae2pr.api.util.EnumUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.api.util.NbtUtils;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

// 名称压印工厂方块实体
final class Controller extends AbstractSingleblockMachineBlockEntity {

    static final int SLOT_TEMPLATE = 0;
    static final int SLOT_INPUT = 1;
    static final int SLOT_OUTPUT = 2;
    static final int SLOT_COUNT = 3;

    private static final int CHARGE_TICKS = 40;
    private static final int PRESS_TICKS = 10;
    private static final int RETRACT_TICKS = 20;

    private static final float TRAVEL = 6.0F;

    private static final String TAG_STATE = "state";
    private static final String TAG_WORK_START = "workStart";
    private static final String TAG_CHARGE_TICKS = "chargeTicks";
    private static final String TAG_PRESS_TICKS = "pressTicks";
    private static final String TAG_RETRACT_TICKS = "retractTicks";
    private static final String TAG_FROZEN = "frozen";
    private static final String TAG_FROZEN_ELAPSED = "frozenElapsed";

    private enum WorkState {
        IDLE,
        CHARGING,
        PRESSING,
        RETRACTING
    }

    private WorkState state = WorkState.IDLE;
    private long workStart;
    private int chargeTicks = CHARGE_TICKS;
    private int pressTicks = PRESS_TICKS;
    private int retractTicks = RETRACT_TICKS;
    private boolean frozen;
    private int frozenElapsed;

    Controller(SingleblockMachineDefinition<?> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == SLOT_INPUT;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == SLOT_OUTPUT;
    }

    // 模板槽只接受 AE2 名称压印模板
    @Override
    protected boolean isValidForSlot(int slot, ItemStack stack) {
        if (slot == SLOT_TEMPLATE) {
            return AEItems.NAME_PRESS.isSameAs(stack);
        }
        return super.isValidForSlot(slot, stack);
    }

    // 压印阶段输入已被整体结算，禁止再放入；其余阶段都可继续收货
    @Override
    public boolean acceptsInputs() {
        return state != WorkState.PRESSING;
    }

    ItemStack getTemplateStack() {
        return getInternalInventory().getStackInSlot(SLOT_TEMPLATE);
    }

    ItemStack getInputStack() {
        return getInternalInventory().getStackInSlot(SLOT_INPUT);
    }

    ItemStack getOutputStack() {
        return getInternalInventory().getStackInSlot(SLOT_OUTPUT);
    }

    @Nullable
    String getImprintName() {
        ItemStack template = getTemplateStack();
        if (!AEItems.NAME_PRESS.isSameAs(template)) {
            return null;
        }
        CompoundTag tag = template.getTag();
        if (tag == null) {
            return null;
        }
        String name = tag.getString(NamePressItem.TAG_INSCRIBE_NAME);
        return name.isEmpty() ? null : name;
    }

    float getWorkProgress(float partialTicks) {
        if (level == null) {
            return 0;
        }
        float elapsed = currentElapsed(partialTicks);
        return switch (state) {
            case CHARGING -> Mth.clamp(elapsed / chargeTicks, 0, 1);
            case PRESSING -> 1;
            case RETRACTING, IDLE -> 0;
        };
    }

    float getPressOffset(float partialTicks) {
        if (level == null) {
            return 0;
        }
        float elapsed = currentElapsed(partialTicks);
        return switch (state) {
            case PRESSING -> TRAVEL * MathUtils.easeOutCubic(elapsed / pressTicks);
            case RETRACTING -> TRAVEL * (1 - MathUtils.easeInOutCubic(elapsed / retractTicks));
            case CHARGING, IDLE -> 0;
        };
    }

    private float currentElapsed(float partialTicks) {
        return frozen ? frozenElapsed : level.getGameTime() + partialTicks - workStart;
    }

    // 名称压印工厂沿用自身的加速档位，与多方块机器的有损超频不同
    @Override
    public double getSpeedMultiplier() {
        return switch (getSpeedCardCount()) {
            case 1 -> 1.5D;
            case 2 -> 2.5D;
            case 3 -> 5.0D;
            case 4 -> 25.0D;
            default -> 1.0D;
        };
    }

    @Override
    protected boolean hasActiveJob() {
        return state != WorkState.IDLE;
    }

    @Override
    protected void onWorkBlocked() {
        if (state != WorkState.IDLE && !frozen && level != null) {
            frozenElapsed = (int) Math.max(0L, level.getGameTime() - workStart);
            frozen = true;
            setChanged();
            markForUpdate();
        }
    }

    // 服务端每 tick 推进状态机：蓄力 → 下压输出 → 回升
    @Override
    protected void tickMachine() {
        if (frozen) {
            workStart = level.getGameTime() - frozenElapsed;
            frozen = false;
            frozenElapsed = 0;
            setChanged();
            markForUpdate();
        }
        long elapsed = level.getGameTime() - workStart;
        switch (state) {
            case IDLE -> {
                if (canWork() && hasEnergy(cost(getInputStack().getCount()))) {
                    updatePhaseDurations();
                    beginState(WorkState.CHARGING);
                    markWorkStarted();
                }
            }
            case CHARGING -> {
                // 蓄力期间仍可继续收货，时长不重置；压印前按当时数量一次性结算
                if (elapsed >= chargeTicks) {
                    if (canWork() && consumeEnergy(cost(getInputStack().getCount()))) {
                        beginState(WorkState.PRESSING);
                    } else {
                        beginState(WorkState.IDLE);
                        markWorkFinished();
                    }
                }
            }
            case PRESSING -> {
                if (elapsed >= pressTicks) {
                    completeWork();
                    beginState(WorkState.RETRACTING);
                }
            }
            case RETRACTING -> {
                if (elapsed >= retractTicks) {
                    beginState(WorkState.IDLE);
                    markWorkFinished();
                }
            }
        }
    }

    // 加速卡只加速蓄力阶段
    private void updatePhaseDurations() {
        chargeTicks = scaledDuration(CHARGE_TICKS);
        pressTicks = PRESS_TICKS;
        retractTicks = RETRACT_TICKS;
    }

    private static double cost(int parallel) {
        return ExtraConfig.NAMING_FACTORY_ENERGY_PER_ITEM * parallel;
    }

    private boolean canWork() {
        String name = getImprintName();
        if (name == null) {
            return false;
        }
        ItemStack input = getInputStack();
        if (input.isEmpty()) {
            return false;
        }
        ItemStack output = getOutputStack();
        if (output.isEmpty()) {
            return true;
        }
        ItemStack result = renamed(input, name);
        return ItemStack.isSameItemSameTags(output, result)
                && output.getCount() + input.getCount() <= output.getMaxStackSize();
    }

    private void completeWork() {
        String name = getImprintName();
        if (name == null) {
            return;
        }
        ItemStack input = getInputStack();
        if (input.isEmpty()) {
            return;
        }
        ItemStack result = renamed(input, name);
        ItemStack output = getOutputStack();
        if (output.isEmpty()) {
            getInternalInventory().setItemDirect(SLOT_OUTPUT, result);
        } else if (ItemStack.isSameItemSameTags(output, result)) {
            getInternalInventory()
                    .setItemDirect(SLOT_OUTPUT, output.copyWithCount(output.getCount() + result.getCount()));
        } else {
            return;
        }
        getInternalInventory().setItemDirect(SLOT_INPUT, ItemStack.EMPTY);
    }

    private static ItemStack renamed(ItemStack input, String name) {
        ItemStack result = input.copy();
        result.setHoverName(Component.literal(name));
        return result;
    }

    // 进入新状态并记录起点；各阶段时长相对自身起点计算
    private void beginState(WorkState newState) {
        this.state = newState;
        this.workStart = level != null ? level.getGameTime() : 0;
        this.frozen = false;
        this.frozenElapsed = 0;
        setChanged();
        markForUpdate();
    }

    private static WorkState parseState(String name) {
        return EnumUtils.byName(WorkState.class, name, WorkState.IDLE);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.putString(TAG_STATE, state.name());
        tag.putLong(TAG_WORK_START, workStart);
        tag.putInt(TAG_CHARGE_TICKS, chargeTicks);
        tag.putInt(TAG_PRESS_TICKS, pressTicks);
        tag.putInt(TAG_RETRACT_TICKS, retractTicks);
        if (frozen) {
            tag.putBoolean(TAG_FROZEN, true);
            tag.putInt(TAG_FROZEN_ELAPSED, frozenElapsed);
        }
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        if (tag.contains(TAG_STATE)) {
            state = parseState(tag.getString(TAG_STATE));
        }
        workStart = tag.getLong(TAG_WORK_START);
        chargeTicks = NbtUtils.getInt(tag, TAG_CHARGE_TICKS, CHARGE_TICKS);
        pressTicks = NbtUtils.getInt(tag, TAG_PRESS_TICKS, PRESS_TICKS);
        retractTicks = NbtUtils.getInt(tag, TAG_RETRACT_TICKS, RETRACT_TICKS);
        frozen = NbtUtils.getBoolean(tag, TAG_FROZEN, false);
        frozenElapsed = Math.max(0, NbtUtils.getInt(tag, TAG_FROZEN_ELAPSED, 0));
    }

    @Override
    protected void writeMachineStream(FriendlyByteBuf data) {
        data.writeUtf(state.name());
        data.writeVarLong(workStart);
        data.writeVarInt(chargeTicks);
        data.writeVarInt(pressTicks);
        data.writeVarInt(retractTicks);
        data.writeBoolean(frozen);
        data.writeVarInt(frozenElapsed);
    }

    @Override
    protected void readMachineStream(FriendlyByteBuf data) {
        state = parseState(data.readUtf());
        workStart = data.readVarLong();
        chargeTicks = data.readVarInt();
        pressTicks = data.readVarInt();
        retractTicks = data.readVarInt();
        frozen = data.readBoolean();
        frozenElapsed = data.readVarInt();
    }
}
