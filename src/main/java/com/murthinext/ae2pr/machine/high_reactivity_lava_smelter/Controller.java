package com.murthinext.ae2pr.machine.high_reactivity_lava_smelter;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.integration.gtceu.GtceuCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    private static final float LAVA_DAMAGE = 4.0F;
    private static final int POWER_SHORTAGE_INTERVAL = 20;
    private static final ResourceLocation SKY_DUST_ID = ResourceLocation.fromNamespaceAndPath("ae2", "sky_dust");
    private static final String DURABILITY_ID = "durability";
    private static final String DUST_ID = "dust";

    private int powerShortageTicks;
    private int durability;

    private final ItemStackHandler dustSlot = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) {
            return Integer.MAX_VALUE;
        }

        @Override
        protected int getStackLimit(int slot, ItemStack stack) {
            return getSlotLimit(slot);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount == 0) {
                return ItemStack.EMPTY;
            }
            validateSlotIndex(slot);
            ItemStack existing = stacks.get(slot);
            if (existing.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int toExtract = Math.min(amount, existing.getCount());
            if (toExtract >= existing.getCount()) {
                if (!simulate) {
                    stacks.set(slot, ItemStack.EMPTY);
                    onContentsChanged(slot);
                    return existing;
                }
                return existing.copy();
            }
            if (!simulate) {
                stacks.set(slot, existing.copyWithCount(existing.getCount() - toExtract));
                onContentsChanged(slot);
            }
            return existing.copyWithCount(toExtract);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isSkyDust(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public CompoundTag serializeNBT() {
            CompoundTag tag = super.serializeNBT();
            ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                CompoundTag item = items.getCompound(i);
                item.putInt("Count", getStackInSlot(item.getInt("Slot")).getCount());
            }
            return tag;
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
            for (int slot = 0; slot < getSlots(); slot++) {
                setStackInSlot(slot, ItemStack.EMPTY);
            }
            for (int i = 0; i < items.size(); i++) {
                CompoundTag item = items.getCompound(i).copy();
                int slot = item.getInt("Slot");
                if (slot >= 0 && slot < getSlots()) {
                    int count = item.getInt("Count");
                    item.putByte("Count", (byte) 1);
                    ItemStack stack = ItemStack.of(item);
                    stack.setCount(count);
                    setStackInSlot(slot, stack);
                }
            }
        }
    };
    private LazyOptional<IItemHandler> dustCapability = LazyOptional.of(() -> dustSlot);

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected void tickMachine() {
        absorbDust();
        tickPassivePower();
        tickCavityDamage();
    }

    @Override
    protected double energyCost(Match match) {
        // 冶炼炉的电力由被动耗电单独处理
        return 0;
    }

    @Override
    protected int capParallel(MultiblockRecipe recipe, int parallel) {
        int cost = recipe.getExtraRequirement(HighReactivityLavaSmelter.DURABILITY_COST);
        return cost <= 0 ? parallel : Math.min(parallel, durability / cost);
    }

    @Override
    protected Error parallelShortageError() {
        return Error.DURABILITY;
    }

    @Override
    protected void onJobStarted(Match match) {
        int cost = match.recipe().getExtraRequirement(HighReactivityLavaSmelter.DURABILITY_COST);
        durability -= cost * match.parallel();
        setChanged();
    }

    @Override
    protected void onJobFinished(MultiblockRecipe recipe, int parallel) {
        if (level instanceof ServerLevel serverLevel) {
            BlockPos chimney = Structure.chimneyTopPos(worldPosition, getFacing(), mirror.side(), mirror.front());
            GtceuCompat.emitPollution(
                    serverLevel, chimney, ExtraConfig.HIGH_REACTIVITY_LAVA_SMELTER_POLLUTION_STRENGTH);
        }
    }

    // 配方耐久

    // 陨石粉转耐久：投入的全部陨石粉按 1:32 转换，耐久无上限（受 int 上限约束）
    private void absorbDust() {
        ItemStack stack = dustSlot.getStackInSlot(0);
        if (stack.isEmpty() || !isSkyDust(stack)) {
            return;
        }
        int perDust = ExtraConfig.HIGH_REACTIVITY_LAVA_SMELTER_DURABILITY_PER_DUST;
        long added = (long) stack.getCount() * perDust;
        int next = MathUtils.saturateInt((long) durability + added);
        if (next == durability) {
            return;
        }
        dustSlot.extractItem(0, stack.getCount(), false);
        durability = next;
        wakeUpJobSearch();
        markStateChanged();
    }

    private static boolean isSkyDust(ItemStack stack) {
        Item item = ForgeRegistries.ITEMS.getValue(SKY_DUST_ID);
        return item != null && stack.is(item);
    }

    // 炉膛空腔伤害：耐久 > 0 时为熔岩 4 倍，否则 2 倍
    private void tickCavityDamage() {
        Level level = this.level;
        if (level == null || !isFormed()) {
            return;
        }
        AABB cavity = Structure.cavityAabb(worldPosition, getFacing(), mirror.side(), mirror.front());
        float damage = LAVA_DAMAGE * (durability > 0 ? 4.0F : 2.0F);
        for (Player player : level.getEntitiesOfClass(Player.class, cavity)) {
            if (!player.fireImmune()) {
                player.hurt(player.damageSources().lava(), damage);
            }
        }
    }

    // 结构成型后持续抽取固定能量，供给不足时每秒按概率损失 1 点配方耐久
    private void tickPassivePower() {
        if (!isFormed()) {
            powerShortageTicks = 0;
            return;
        }
        double drain = ExtraConfig.HIGH_REACTIVITY_LAVA_SMELTER_PASSIVE_ENERGY;
        if (drain <= 0 || extractNetworkEnergy(drain, false) >= drain) {
            powerShortageTicks = 0;
            return;
        }
        if (++powerShortageTicks < POWER_SHORTAGE_INTERVAL) {
            return;
        }
        powerShortageTicks = 0;
        if (durability > 0
                && level.random.nextDouble() < ExtraConfig.HIGH_REACTIVITY_LAVA_SMELTER_DURABILITY_LOSS_CHANCE) {
            durability--;
            markStateChanged();
        }
    }

    // 能力与持久化

    ItemStackHandler getDustSlot() {
        return dustSlot;
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return dustCapability.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        dustCapability.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        dustCapability = LazyOptional.of(() -> dustSlot);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(DURABILITY_ID, durability);
        tag.put(DUST_ID, dustSlot.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        durability = Math.max(0, tag.getInt(DURABILITY_ID));
        if (tag.contains(DUST_ID)) {
            dustSlot.deserializeNBT(tag.getCompound(DUST_ID));
        }
    }

    @Override
    protected void onControllerRemovedHook() {
        Level level = this.level;
        if (level == null) {
            return;
        }
        ItemStack stack = dustSlot.getStackInSlot(0).copy();
        if (!stack.isEmpty()) {
            dustSlot.setStackInSlot(0, ItemStack.EMPTY);
            while (!stack.isEmpty()) {
                Block.popResource(level, worldPosition, stack.split(stack.getMaxStackSize()));
            }
        }
    }

    int getDurability() {
        return durability;
    }
}
