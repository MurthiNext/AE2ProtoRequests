package com.murthinext.ae2pr.api.machine.multiblock;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.api.machine.DataStat;
import com.murthinext.ae2pr.api.machine.MachineStat;
import com.murthinext.ae2pr.api.machine.MachineStats;
import com.murthinext.ae2pr.api.machine.MachineTuningHook;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelRequest;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelStatus;
import com.murthinext.ae2pr.api.machine.multiblock.port.ControllerHost;
import com.murthinext.ae2pr.api.machine.multiblock.port.InputGroup;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.api.machine.multiblock.port.PartInventory;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.ExternalPartHook;
import com.murthinext.ae2pr.api.multiblock.Mirror;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import com.murthinext.ae2pr.api.multiblock.StructureValidator;
import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.api.multiblock.module.ModuleInstance;
import com.murthinext.ae2pr.api.multiblock.module.ModuleSnapshot;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import com.murthinext.ae2pr.api.recipe.ChancedOutput;
import com.murthinext.ae2pr.api.recipe.FluidInput;
import com.murthinext.ae2pr.api.recipe.FluidOutput;
import com.murthinext.ae2pr.api.recipe.ItemInput;
import com.murthinext.ae2pr.api.recipe.ItemOutput;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeCard;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeDefinition;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeHost;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeType;
import com.murthinext.ae2pr.api.upgrade.UpgradeKind;
import com.murthinext.ae2pr.api.upgrade.UpgradeModifierHook;
import com.murthinext.ae2pr.api.util.EnumUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.api.util.NbtUtils;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractMultiblockControllerBlockEntity extends BlockEntity
        implements ControllerHost, IUpgradeableObject, BaseUpgradeHost {

    public enum Error {
        NONE(null),
        POWER("power"),
        OUTPUT("output"),
        DURABILITY("durability"),
        NETWORK("network");

        private final String key;

        Error(String key) {
            this.key = key;
        }

        // 无错误返回 null，其余返回共享错误文案的 key 后缀
        public String key() {
            return key;
        }
    }

    private enum Phase {
        IDLE(false, false, false, false),
        RUNNING(true, false, false, false),
        PAUSED_MANUAL_IDLE(false, true, false, false),
        PAUSED_MANUAL_JOB(true, true, false, false),
        PAUSE_PENDING(true, true, true, false),
        PAUSED_ERROR_IDLE(false, false, false, true),
        PAUSED_ERROR_JOB(true, false, false, true),
        PAUSED_ERROR_MANUAL_IDLE(false, true, false, true),
        PAUSED_ERROR_MANUAL_JOB(true, true, false, true),
        PAUSED_ERROR_PAUSE_PENDING(true, true, true, true);

        final boolean hasJob;
        final boolean workPaused;
        final boolean pending;
        final boolean hasError;
        final boolean paused;

        Phase(boolean hasJob, boolean workPaused, boolean pending, boolean hasError) {
            this.hasJob = hasJob;
            this.workPaused = workPaused;
            this.pending = pending;
            this.hasError = hasError;
            this.paused = hasError || (workPaused && !(pending && hasJob));
        }

        static Phase resolve(boolean hasJob, boolean workPaused, boolean pending, boolean hasError) {
            boolean pendingValid = pending && workPaused && hasJob;
            if (hasError) {
                if (!workPaused) {
                    return hasJob ? PAUSED_ERROR_JOB : PAUSED_ERROR_IDLE;
                }
                if (pendingValid) {
                    return PAUSED_ERROR_PAUSE_PENDING;
                }
                return hasJob ? PAUSED_ERROR_MANUAL_JOB : PAUSED_ERROR_MANUAL_IDLE;
            }
            if (!workPaused) {
                return hasJob ? RUNNING : IDLE;
            }
            if (pendingValid) {
                return PAUSE_PENDING;
            }
            return hasJob ? PAUSED_MANUAL_JOB : PAUSED_MANUAL_IDLE;
        }
    }

    private static final int CHECK_INTERVAL = 20;
    private static final int RETRY_INTERVAL = 20;

    private static final String JOB_RECIPE_ID = "jobRecipe";
    private static final String JOB_TICKS_ID = "jobTicks";
    private static final String JOB_TOTAL_TICKS_ID = "jobTotalTicks";
    private static final String JOB_PARALLEL_ID = "jobParallel";
    private static final String JOB_ME_OUTPUT = "jobMeOutput";
    private static final String ME_OUTPUT_QUEUE = "meOutputQueue";
    private static final String MIRROR_SIDE_ID = "mirrorSide";
    private static final String MIRROR_FRONT_ID = "mirrorFront";
    private static final String FORMED_CELLS_ID = "formedCells";
    private static final String MODULES_ID = "modules";
    private static final String MODULE_POS_ID = "pos";
    private static final String MODULE_BLOCK_ID = "block";
    private static final String MODULE_TYPE_ID = "type";
    private static final String MODULE_LEVEL_ID = "level";
    private static final String TAG_UPGRADES = "upgrades";
    private static final String TAG_BASE_UPGRADE = "baseUpgrade";
    private static final String WORK_PAUSED_ID = "workPaused";
    private static final String PAUSE_AFTER_ROUND_ID = "pauseAfterRound";
    private static final String ERROR_ID = "error";

    protected final StructureValidator structure;
    private final AbstractStructureFacade structureFacade;
    private final IUpgradeInventory upgrades;
    private final ItemStackHandler baseUpgrade;

    protected final List<MachinePart.ItemPart> inputBuses = new ArrayList<>();
    protected final List<MachinePart.ItemPart> outputBuses = new ArrayList<>();
    protected final List<MachinePart.FluidPart> inputHatches = new ArrayList<>();
    protected final List<MachinePart.FluidPart> outputHatches = new ArrayList<>();
    private final List<MachinePart.PatternPart> patternBuffers = new ArrayList<>();
    protected final List<MachinePart.DataLinkPart> dataLinkHatches = new ArrayList<>();
    private final List<MachinePart> attachedParts = new ArrayList<>();
    private final ChannelRequest channelRequest;
    private final List<ChannelRequest> partChannelRequests = new ArrayList<>();
    private final List<GenericStack> meOutput = new ArrayList<>();

    @Nullable
    private MachinePart.NetworkPart networkAccessHatch;

    protected Mirror mirror = Mirror.NONE;

    // 上一次成型时覆盖的方块
    private List<BlockPos> formedCells = List.of();
    private int repeatSlices;
    protected ModuleSnapshot modules = ModuleSnapshot.EMPTY;

    private int tickCounter;
    private int retryTicks;
    private boolean validating;
    private boolean partsInitialized;
    private boolean revisionsTracked;
    private long lastCheckedInputRevision;
    private long lastCheckedOutputRevision;

    @Nullable
    private RecipeManager cachedRecipeManager;

    @Nullable
    private RecipeType<?> cachedRecipeType;

    private List<MultiblockRecipe> cachedRecipes = List.of();

    protected int jobTicksLeft;
    protected int jobTotalTicks;
    protected int jobParallel;
    private boolean jobMeOutput;
    private Phase phase = Phase.IDLE;
    private Error error = Error.NONE;

    @Nullable
    private ResourceLocation jobRecipeId;

    private final MultiblockMachineDefinition<?> definition;

    protected AbstractMultiblockControllerBlockEntity(
            MultiblockMachineDefinition<?> definition, BlockPos pos, BlockState state) {
        super(definition.blockEntityType(), pos, state);
        this.definition = definition;
        this.structureFacade = definition.structure();
        this.structure = new StructureValidator(structureFacade.pattern());
        this.upgrades = UpgradeInventories.forMachine(
                definition.item(),
                definition.hasUpgradesTab() ? MultiblockMachineDefinition.UPGRADE_SLOTS : 0,
                this::onUpgradesChanged);
        this.baseUpgrade = createBaseUpgradeInventory(
                definition.hasUpgradesTab() ? MultiblockMachineDefinition.BASE_UPGRADE_SLOTS : 0);
        this.channelRequest = createChannelRequest();
    }

    protected ChannelRequest createChannelRequest() {
        return new ChannelRequest(this, 1);
    }

    protected int repeatSlices() {
        return repeatSlices;
    }

    public String machineKey() {
        return definition.id();
    }

    protected final MultiblockMachineDefinition<?> definition() {
        return definition;
    }

    protected RecipeType<?> recipeType() {
        return definition.recipeType();
    }

    private ItemStackHandler createBaseUpgradeInventory(int slots) {
        return new ItemStackHandler(slots) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.getItem() instanceof BaseUpgradeCard;
            }

            @Override
            protected void onContentsChanged(int slot) {
                onUpgradesChanged();
            }
        };
    }

    @Override
    public IItemHandler getBaseUpgrade() {
        return baseUpgrade;
    }

    protected final ItemStack getBaseUpgradeStack() {
        return baseUpgrade.getSlots() > 0 ? baseUpgrade.getStackInSlot(0) : ItemStack.EMPTY;
    }

    protected final BaseUpgradeDefinition getBaseUpgradeDefinition() {
        if (definition.isUpgradeDisabled(UpgradeKind.BASE)) {
            return BaseUpgradeDefinition.DEFAULT;
        }
        ItemStack stack = getBaseUpgradeStack();
        return stack.getItem() instanceof BaseUpgradeCard card ? card.baseDefinition() : BaseUpgradeDefinition.DEFAULT;
    }

    protected final int cardParallelBase() {
        return getBaseUpgradeDefinition().parallelBase();
    }

    protected final double cardSpeedBase() {
        return getBaseUpgradeDefinition().speedBase();
    }

    protected final double cardEnergyBase() {
        return getBaseUpgradeDefinition().energyBase();
    }

    private MultiblockBonus.Context bonusContext() {
        return new MultiblockBonus.Context(
                repeatSlices, structureFacade.pattern().minRepeatSlices(), modules);
    }

    private double applyBonuses(DataStat stat, double base, @Nullable List<MachineStat.Source> sources) {
        double current = stat.clamp(base);
        List<MultiblockBonus> bonuses = definition.bonuses();
        if (bonuses.isEmpty()) {
            return current;
        }
        MultiblockBonus.Context context = bonusContext();
        for (MultiblockBonus bonus : bonuses) {
            if (bonus.stat() != stat) {
                continue;
            }
            double next = bonus.apply(current, context);
            if (next != current) {
                if (sources != null) {
                    sources.add(new MachineStat.Source(bonus.label(context), current, next));
                }
                current = next;
            }
        }
        return current;
    }

    public int maxParallel() {
        double base = applyBonuses(DataStat.PARALLEL, cardParallelBase(), null);
        return (int)
                UpgradeModifierHook.apply(upgrades, FormulaUpgradeType.PARALLEL, base, definition.disabledUpgrades());
    }

    @Nullable
    protected Match findMatch() {
        List<MultiblockRecipe> candidates = recipes();
        if (candidates.isEmpty()) {
            return null;
        }
        List<InputGroup> groups = inputGroups();
        PartInventory.InputView[] views = new PartInventory.InputView[groups.size()];
        for (int i = 0; i < groups.size(); i++) {
            views[i] = PartInventory.view(groups.get(i));
        }
        int maximum = maxParallel();
        for (MultiblockRecipe recipe : candidates) {
            if (!isRecipeApplicable(recipe)) {
                continue;
            }
            Match match = matchGroups(recipe, groups, views, maximum);
            if (match != null) {
                return match;
            }
        }
        return null;
    }

    protected int capParallel(MultiblockRecipe recipe, int parallel) {
        return parallel;
    }

    protected Error parallelShortageError() {
        return Error.OUTPUT;
    }

    protected void onJobStarted(Match match) {}

    protected void onJobFinished(MultiblockRecipe recipe, int parallel) {}

    protected void outputProducts(MultiblockRecipe recipe, int parallel) {
        if (level == null) {
            return;
        }
        List<ItemStack> itemLeftovers =
                PartInventory.insertItemOutputs(outputBuses, rolledItemOutputs(recipe, parallel));
        for (ItemStack remaining : itemLeftovers) {
            // 启动前已检查，兜底掉落避免产物丢失
            Log.LOGGER.warn("{} output could not be inserted into output buses, dropped {}", machineKey(), remaining);
            Block.popResource(level, worldPosition, remaining);
        }
        List<FluidStack> fluidLeftovers =
                PartInventory.insertFluidOutputs(outputHatches, rolledFluidOutputs(recipe, parallel));
        for (FluidStack remaining : fluidLeftovers) {
            // 启动前已检查，兜底记录避免产物丢失
            Log.LOGGER.warn("{} output could not be stored in output hatches, discarded {}", machineKey(), remaining);
        }
    }

    protected List<ItemStack> rolledItemOutputs(MultiblockRecipe recipe, int parallel) {
        if (level == null) {
            return List.of();
        }
        List<ItemOutput> outputs = recipe.getItemOutputs();
        if (outputs.isEmpty()) {
            return List.of();
        }
        List<ItemStack> produced = new ArrayList<>(outputs.size());
        for (ItemOutput output : outputs) {
            int rolled = rollCount(output, parallel);
            if (rolled > 0) {
                produced.add(output.stack()
                        .copyWithCount(
                                MathUtils.saturateInt((long) output.stack().getCount() * rolled)));
            }
        }
        return produced;
    }

    private List<FluidStack> rolledFluidOutputs(MultiblockRecipe recipe, int parallel) {
        if (level == null) {
            return List.of();
        }
        List<FluidOutput> outputs = recipe.getFluidOutputs();
        if (outputs.isEmpty()) {
            return List.of();
        }
        List<FluidStack> produced = new ArrayList<>(outputs.size());
        for (FluidOutput output : outputs) {
            int rolled = rollCount(output, parallel);
            if (rolled > 0) {
                FluidStack stack = output.stack().copy();
                stack.setAmount(MathUtils.saturateInt((long) output.stack().getAmount() * rolled));
                produced.add(stack);
            }
        }
        return produced;
    }

    // 确定产物直接按并行取满，小并行逐份判定，大并行按二项/泊松分布 O(1) 采样
    private int rollCount(ChancedOutput output, int parallel) {
        if (output.certain() || level == null || parallel <= 0) {
            return Math.max(0, parallel);
        }
        if (parallel <= 256) {
            int rolled = 0;
            for (int i = 0; i < parallel; i++) {
                if (output.roll(level.random)) {
                    rolled++;
                }
            }
            return rolled;
        }
        double probability = output.chance();
        double mean = parallel * probability;
        double complementMean = parallel * (1.0 - probability);
        if (mean >= 20.0 && complementMean >= 20.0) {
            double stdDev = Math.sqrt(mean * (1.0 - probability));
            long sampled = Math.round(mean + level.random.nextGaussian() * stdDev);
            return (int) Math.max(0L, Math.min(parallel, sampled));
        }
        double lambda = Math.min(mean, complementMean);
        double limit = Math.exp(-lambda);
        double product = 1.0;
        int k = 0;
        do {
            k++;
            product *= level.random.nextDouble();
        } while (product > limit && k <= parallel);
        int rareCount = Math.min(parallel, k - 1);
        return mean <= complementMean ? rareCount : parallel - rareCount;
    }

    public void serverTick() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (++tickCounter >= CHECK_INTERVAL) {
            tickCounter = 0;
            validateStructure();
        }
        updateNetworkAccess();
        flushMEOutput();
        tickMachine();
        tickJob();
    }

    protected void tickMachine() {}

    // 作业状态机

    private boolean hasJob() {
        return phase.hasJob;
    }

    private void updatePhase(boolean hasJob, boolean workPaused, boolean pending) {
        updatePhase(hasJob, workPaused, pending, error);
    }

    private void updatePhase(boolean hasJob, boolean workPaused, boolean pending, Error nextError) {
        this.error = nextError;
        this.phase = Phase.resolve(hasJob, workPaused, pending, nextError != Error.NONE);
    }

    private void applyPauseChange(boolean wasPaused, boolean hadError) {
        if (wasPaused != phase.paused || hadError) {
            applyControllerState();
        }
    }

    private void holdForWorkPause() {
        boolean wasPaused = phase.paused;
        updatePhase(phase.hasJob, true, false);
        if (!wasPaused) {
            applyControllerState();
        }
    }

    private void tickJob() {
        if (!isFormed()) {
            cancelJob();
            return;
        }
        if (!isNetworkConnected()) {
            if (!phase.paused || error != Error.NETWORK) {
                updatePhase(phase.hasJob, phase.workPaused, phase.pending, Error.NETWORK);
                applyControllerState();
            }
            return;
        }
        if (error == Error.NETWORK) {
            clearPause();
            wakeUpJobSearch();
        }
        if (phase.workPaused && !phase.pending) {
            holdForWorkPause();
            return;
        }
        if (hasJob()) {
            // 配方被移除或不再适用时立即中止
            if (currentRecipe() == null) {
                cancelJob();
                return;
            }
            if (--jobTicksLeft == 0) {
                finishJob();
            }
            return;
        }
        boolean woke = false;
        if (revisionsTracked) {
            if (error == Error.OUTPUT) {
                woke = currentOutputRevision() != lastCheckedOutputRevision;
            } else if (error == Error.NONE) {
                woke = currentInputRevision() != lastCheckedInputRevision;
            } else {
                woke = currentInputRevision() != lastCheckedInputRevision
                        || currentOutputRevision() != lastCheckedOutputRevision;
            }
        }
        if (!woke && retryTicks > 0) {
            retryTicks--;
            return;
        }
        retryTicks = RETRY_INTERVAL;
        tryStartJob();
    }

    protected final void wakeUpJobSearch() {
        retryTicks = 0;
        revisionsTracked = false;
    }

    private void onUpgradesChanged() {
        wakeUpJobSearch();
        markStateChanged();
    }

    private long currentInputRevision() {
        long revision = meOutput.isEmpty() ? 1L : 0L;
        for (MachinePart.ItemPart bus : inputBuses) {
            revision = revision * 31L + bus.contentRevision();
        }
        for (MachinePart.FluidPart hatch : inputHatches) {
            revision = revision * 31L + hatch.contentRevision();
        }
        for (MachinePart.PatternPart buffer : patternBuffers) {
            revision = revision * 31L + buffer.contentRevision();
        }
        return revision;
    }

    private long currentOutputRevision() {
        long revision = 0L;
        for (MachinePart.ItemPart bus : outputBuses) {
            revision = revision * 31L + bus.contentRevision();
        }
        for (MachinePart.FluidPart hatch : outputHatches) {
            revision = revision * 31L + hatch.contentRevision();
        }
        return revision;
    }

    private void tryStartJob() {
        if (level == null) {
            return;
        }
        if (phase.workPaused) {
            holdForWorkPause();
            return;
        }
        if (!isNetworkConnected()) {
            pause(Error.NETWORK);
            return;
        }
        lastCheckedInputRevision = currentInputRevision();
        lastCheckedOutputRevision = currentOutputRevision();
        revisionsTracked = true;
        Match match = findBufferedMatch();
        if (match == null) {
            match = findMatch();
        }
        if (match == null) {
            clearPause();
            return;
        }
        // 机器专属的并行上限，例如熔岩冶炼炉的配方耐久
        int capped = capParallel(match.recipe(), match.parallel());
        if (capped <= 0) {
            pause(parallelShortageError());
            return;
        }
        match = new Match(match.recipe(), capped, match.group());
        // 输入够但产物放不下时单独提示，避免与“没有可用配方”混淆
        boolean meJob = match.group().pattern() != null;
        int parallel = meJob ? match.parallel() : outputParallel(match.recipe(), match.parallel());
        if (parallel <= 0) {
            pause(Error.OUTPUT);
            return;
        }
        match = new Match(match.recipe(), parallel, match.group());
        // 能量按并行数与耗能倍率从接入仓网络一次性扣除
        double cost = energyCost(match);
        if (cost > 0) {
            if (extractNetworkEnergy(cost, true) < cost) {
                pause(Error.POWER);
                return;
            }
            extractNetworkEnergy(cost, false);
        }
        if (!consumeInputs(match)) {
            pause(Error.OUTPUT);
            return;
        }
        onJobStarted(match);

        jobRecipeId = match.recipe().getRecipeId();
        jobParallel = match.parallel();
        jobMeOutput = meJob;
        jobTotalTicks = scaledDuration(match.recipe().getDuration());
        jobTicksLeft = jobTotalTicks;
        retryTicks = 0;
        revisionsTracked = false;
        updatePhase(true, false, false, Error.NONE);
        // 作业内容通过方块实体数据同步到客户端
        markStateChanged();
        applyControllerState();
    }

    protected boolean consumeInputs(Match match) {
        MachinePart.BufferedPattern pattern = match.group().pattern();
        if (pattern != null) {
            return pattern.consume(match.recipe(), match.parallel(), false);
        }
        return PartInventory.consumeDirect(match.group(), match.recipe(), match.parallel());
    }

    protected double energyCost(Match match) {
        double perParallel = match.recipe().getEnergyPerParallel();
        return MathUtils.clamp(perParallel * getEnergyMultiplier() * match.parallel(), 0.0D, (double) Long.MAX_VALUE);
    }

    public double getEnergyMultiplier() {
        double base = applyBonuses(DataStat.ENERGY, cardEnergyBase(), null);
        return UpgradeModifierHook.apply(
                upgrades, FormulaUpgradeType.ENERGY, base, 0.0D, definition.disabledUpgrades(), null);
    }

    private void finishJob() {
        MultiblockRecipe recipe = currentRecipe();
        int parallel = jobParallel;
        boolean returnToME = jobMeOutput;
        clearJobFields();
        updatePhase(false, phase.workPaused, false);
        if (recipe != null) {
            if (returnToME) {
                queueMEProducts(recipe, parallel);
                flushMEOutput();
            } else {
                outputProducts(recipe, parallel);
            }
            onJobFinished(recipe, parallel);
        }
        boolean holdPaused = phase.workPaused;
        if (isFormed() && !holdPaused) {
            tryStartJob();
        }
        // 仅在未立即续接下一次作业时同步空闲或暂停状态，避免连跑时状态闪烁与重复发包
        if (!hasJob()) {
            markStateChanged();
            applyControllerState();
        }
    }

    protected void cancelJob() {
        if (phase == Phase.IDLE) {
            return;
        }
        boolean wasPaused = phase.paused;
        boolean hadError = phase.hasError;
        clearJobFields();
        updatePhase(false, phase.workPaused, false, Error.NONE);
        applyPauseChange(wasPaused, hadError);
    }

    private void clearJobFields() {
        jobTicksLeft = 0;
        jobTotalTicks = 0;
        jobParallel = 0;
        jobRecipeId = null;
        jobMeOutput = false;
    }

    private void queueMEProducts(MultiblockRecipe recipe, int parallel) {
        for (ItemStack stack : rolledItemOutputs(recipe, parallel)) {
            var key = AEItemKey.of(stack);
            if (key != null) {
                meOutput.add(new GenericStack(key, stack.getCount()));
            }
        }
        for (FluidOutput output : recipe.getFluidOutputs()) {
            int rolled = rollCount(output, parallel);
            var key = AEFluidKey.of(output.stack());
            if (rolled > 0 && key != null) {
                meOutput.add(new GenericStack(key, (long) output.stack().getAmount() * rolled));
            }
        }
    }

    private void flushMEOutput() {
        var hatch = networkAccessHatch;
        if (meOutput.isEmpty() || hatch == null || !hatch.isNetworkConnected(this)) {
            return;
        }
        for (var it = meOutput.listIterator(); it.hasNext(); ) {
            GenericStack stack = it.next();
            long inserted = hatch.insertProduct(this, stack.what(), stack.amount());
            if (inserted <= 0) {
                continue;
            }
            if (inserted >= stack.amount()) {
                it.remove();
            } else {
                it.set(new GenericStack(stack.what(), stack.amount() - inserted));
            }
            setChanged();
        }
    }

    private void dropMEOutput() {
        if (level == null || meOutput.isEmpty()) {
            return;
        }
        var drops = new LinkedHashMap<AEKey, BigInteger>();
        for (GenericStack stack : meOutput) {
            drops.merge(stack.what(), BigInteger.valueOf(stack.amount()), BigInteger::add);
        }
        CollapseHook.dropBufferedContents(
                level,
                worldPosition,
                BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock()),
                drops);
        meOutput.clear();
    }

    private void pause(Error reason) {
        clearJobFields();
        updatePhase(false, phase.workPaused, false, reason);
        applyControllerState();
    }

    protected void clearPause() {
        boolean wasPaused = phase.paused;
        boolean hadError = phase.hasError;
        updatePhase(phase.hasJob, phase.workPaused, phase.pending, Error.NONE);
        applyPauseChange(wasPaused, hadError);
    }

    public boolean pressWorkSwitch(boolean delayed) {
        if (level == null || level.isClientSide) {
            return false;
        }
        if (!phase.workPaused) {
            updatePhase(phase.hasJob, true, delayed && hasJob());
            onWorkPausedChanged(true);
            applyControllerState();
            markStateChanged();
            return true;
        }
        if (delayed) {
            return false;
        }
        updatePhase(phase.hasJob, false, false);
        onWorkPausedChanged(false);
        wakeUpJobSearch();
        applyControllerState();
        markStateChanged();
        return true;
    }

    protected void onWorkPausedChanged(boolean workPaused) {}

    @Nullable
    protected MultiblockRecipe currentRecipe() {
        if (level == null || jobRecipeId == null) {
            return null;
        }
        MultiblockRecipe recipe = resolveRecipe(jobRecipeId);
        return recipe != null && isRecipeApplicable(recipe) ? recipe : null;
    }

    // 作业配方解析入口，包装配方在此适配为 MultiblockRecipe
    @Nullable
    protected MultiblockRecipe resolveRecipe(ResourceLocation id) {
        if (level == null) {
            return null;
        }
        Recipe<?> recipe = level.getRecipeManager().byKey(id).orElse(null);
        return recipe instanceof MultiblockRecipe multiblock ? multiblock : null;
    }

    protected boolean isRecipeApplicable(MultiblockRecipe recipe) {
        return modules.satisfies(recipe.getModuleRequirements());
    }

    // 逐个过滤为多方块配方，避免对非本模组配方类型做强转
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected List<MultiblockRecipe> recipes() {
        if (level == null || !definition.hasRecipe()) {
            return List.of();
        }
        RecipeManager manager = level.getRecipeManager();
        RecipeType<?> type = recipeType();
        if (manager == cachedRecipeManager && type == cachedRecipeType) {
            return cachedRecipes;
        }
        List<? extends Recipe<?>> found =
                (List<? extends Recipe<?>>) (List<?>) manager.getAllRecipesFor((RecipeType) type);
        List<MultiblockRecipe> sorted = new ArrayList<>(found.size());
        for (Recipe<?> recipe : found) {
            if (recipe instanceof MultiblockRecipe multiblock) {
                sorted.add(multiblock);
            }
        }
        // 原料种类多的配方更具体，优先尝试可避免泛用配方在满仓时抢料
        sorted.sort(AbstractMultiblockControllerBlockEntity::compareRecipePriority);
        cachedRecipeManager = manager;
        cachedRecipeType = type;
        cachedRecipes = List.copyOf(sorted);
        return cachedRecipes;
    }

    protected static int compareRecipePriority(MultiblockRecipe left, MultiblockRecipe right) {
        int result = Integer.compare(inputKinds(right), inputKinds(left));
        if (result != 0) {
            return result;
        }
        result = Long.compare(itemInputAmount(right), itemInputAmount(left));
        if (result != 0) {
            return result;
        }
        result = Long.compare(fluidInputAmount(right), fluidInputAmount(left));
        if (result != 0) {
            return result;
        }
        return left.getRecipeId().compareTo(right.getRecipeId());
    }

    private static int inputKinds(MultiblockRecipe recipe) {
        return recipe.getItemInputs().size() + recipe.getFluidInputs().size();
    }

    private static long itemInputAmount(MultiblockRecipe recipe) {
        long total = 0;
        for (ItemInput input : recipe.getItemInputs()) {
            total += input.count();
        }
        return total;
    }

    private static long fluidInputAmount(MultiblockRecipe recipe) {
        long total = 0;
        for (FluidInput input : recipe.getFluidInputs()) {
            total += input.stack().getAmount();
        }
        return total;
    }

    protected int inputParallel(InputGroup group, MultiblockRecipe recipe, int maximum) {
        return PartInventory.maxInputParallel(group, recipe, outputCountBound(recipe, maximum));
    }

    protected int outputParallel(MultiblockRecipe recipe, int maximum) {
        return PartInventory.maxOutputParallel(outputBuses, outputHatches, recipe, outputCountBound(recipe, maximum));
    }

    @Nullable
    private Match findBufferedMatch() {
        if (patternBuffers.isEmpty() || !meOutput.isEmpty()) {
            return null;
        }
        List<MachinePart.BufferedPattern> pending = new ArrayList<>();
        for (MachinePart.PatternPart buffer : patternBuffers) {
            pending.addAll(buffer.bufferedPatterns(this));
        }
        if (pending.isEmpty()) {
            return null;
        }
        int maximum = maxParallel();
        for (MultiblockRecipe recipe : recipes()) {
            if (!isRecipeApplicable(recipe)) {
                continue;
            }
            int bound = outputCountBound(recipe, maximum);
            for (MachinePart.BufferedPattern pattern : pending) {
                if (pattern.matchesOutputs(recipe)) {
                    int parallel = pattern.maxParallel(recipe, bound);
                    if (parallel > 0) {
                        return new Match(recipe, parallel, new InputGroup(pattern));
                    }
                }
            }
        }
        return null;
    }

    // 逐组试算，组间取最大并行而不相加
    @Nullable
    protected Match matchGroups(MultiblockRecipe recipe) {
        List<InputGroup> groups = inputGroups();
        PartInventory.InputView[] views = new PartInventory.InputView[groups.size()];
        for (int i = 0; i < groups.size(); i++) {
            views[i] = PartInventory.view(groups.get(i));
        }
        return matchGroups(recipe, groups, views, maxParallel());
    }

    @Nullable
    private Match matchGroups(
            MultiblockRecipe recipe, List<InputGroup> groups, PartInventory.InputView[] views, int maximum) {
        int bound = outputCountBound(recipe, maximum);
        InputGroup best = null;
        int bestParallel = 0;
        for (int i = 0; i < groups.size(); i++) {
            int parallel = views[i].maxParallel(recipe, bound);
            if (parallel > bestParallel) {
                best = groups.get(i);
                bestParallel = parallel;
            }
        }
        return best == null ? null : new Match(recipe, bestParallel, best);
    }

    // 隔离部件各自成组，未隔离部件组成共享池并排在最后
    protected List<InputGroup> inputGroups() {
        Map<BlockPos, InputGroup> isolated = new LinkedHashMap<>();
        InputGroup shared = new InputGroup();
        for (MachinePart.ItemPart bus : inputBuses) {
            if (bus.isRecipeIsolated()) {
                isolatedGroup(isolated, bus.getPartPos()).addBus(bus);
            } else {
                shared.addBus(bus);
            }
        }
        for (MachinePart.FluidPart hatch : inputHatches) {
            // 双仓的物品与流体归属同一个组
            if (hatch.isRecipeIsolated()) {
                isolatedGroup(isolated, hatch.getPartPos()).addHatch(hatch);
            } else {
                shared.addHatch(hatch);
            }
        }
        List<InputGroup> groups = new ArrayList<>(isolated.values());
        // 共享池始终存在，保持无输入部件时零输入配方的原有行为
        groups.add(shared);
        return groups;
    }

    private static InputGroup isolatedGroup(Map<BlockPos, InputGroup> groups, BlockPos owner) {
        return groups.computeIfAbsent(owner, key -> new InputGroup());
    }

    private static int outputCountBound(MultiblockRecipe recipe, int maximum) {
        int high = maximum;
        for (ItemOutput output : recipe.getItemOutputs()) {
            high = Math.min(high, Integer.MAX_VALUE / Math.max(1, output.stack().getCount()));
        }
        for (FluidOutput output : recipe.getFluidOutputs()) {
            high = Math.min(high, Integer.MAX_VALUE / Math.max(1, output.stack().getAmount()));
        }
        return Math.max(0, high);
    }

    public record Match(MultiblockRecipe recipe, int parallel, InputGroup group) {}

    // 加速卡与电力

    public double getSpeedMultiplier() {
        double base = applyBonuses(DataStat.SPEED, cardSpeedBase(), null);
        return UpgradeModifierHook.apply(
                upgrades,
                FormulaUpgradeType.SPEED,
                base,
                base * MachineTuningHook.speedPerCard(),
                definition.disabledUpgrades(),
                null);
    }

    private Component baseSourceName() {
        ItemStack baseStack = getBaseUpgradeStack();
        return baseStack.isEmpty() || definition.isUpgradeDisabled(UpgradeKind.BASE)
                ? Component.translatable("gui.ae2pr.multiblock.data.base_default")
                : Component.translatable("gui.ae2pr.multiblock.data.base_card", baseStack.getHoverName());
    }

    public MachineStats getMachineStats() {
        Component baseName = baseSourceName();
        return new MachineStats(
                computeMachineStat(DataStat.SPEED, cardSpeedBase(), baseName),
                computeMachineStat(DataStat.ENERGY, cardEnergyBase(), baseName),
                computeMachineStat(DataStat.PARALLEL, cardParallelBase(), baseName));
    }

    private MachineStat computeMachineStat(DataStat stat, double cardBase, Component baseName) {
        if (definition.isDataDisabled(stat)) {
            return new MachineStat(1.0, List.of());
        }
        List<MachineStat.Source> sources = new ArrayList<>();
        sources.add(new MachineStat.Source(baseName, cardBase, cardBase));
        double base = applyBonuses(stat, cardBase, sources);
        double speedPerCard = stat == DataStat.SPEED ? base * MachineTuningHook.speedPerCard() : 0.0D;
        double value = UpgradeModifierHook.apply(
                upgrades, stat.formulaType(), base, speedPerCard, definition.disabledUpgrades(), statRecorder(sources));
        return new MachineStat(value, sources);
    }

    private static UpgradeModifierHook.StatRecorder statRecorder(List<MachineStat.Source> sources) {
        return (label, before, after) -> sources.add(new MachineStat.Source(label, before, after));
    }

    // 速度倍率封顶 INT MAX，单次作业至少 1 tick
    protected int scaledDuration(int baseTicks) {
        return MathUtils.scaledDuration(baseTicks, getSpeedMultiplier());
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return upgrades;
    }

    protected double extractNetworkEnergy(double amount, boolean simulate) {
        var hatch = networkAccessHatch;
        return hatch != null && hatch.isNetworkConnected(this)
                ? hatch.extractAEPower(this, MathUtils.clamp(amount, 0.0D, (double) Long.MAX_VALUE), simulate)
                : 0;
    }

    @Override
    public ChannelRequest channelRequest() {
        return channelRequest;
    }

    @Override
    public List<ChannelRequest> partChannelRequests() {
        return Collections.unmodifiableList(partChannelRequests);
    }

    public ChannelStatus getChannelStatus() {
        var hatch = networkAccessHatch;
        return hatch != null ? hatch.getChannelStatus(this) : ChannelStatus.NONE;
    }

    public boolean isNetworkConnected() {
        var hatch = networkAccessHatch;
        return hatch != null && hatch.isNetworkConnected(this);
    }

    public double getNetworkStoredPower() {
        var hatch = networkAccessHatch;
        return hatch != null && hatch.isNetworkConnected(this) ? hatch.getAvailableAEPower(this) : 0;
    }

    protected final void refreshNetworkAccess() {
        updateNetworkAccess();
    }

    private void updateNetworkAccess() {
        var hatch = networkAccessHatch;
        if (isFormed() && hatch != null && !hatch.isHatchRemoved()) {
            hatch.updateController(this);
        }
    }

    private void detachNetworkAccess() {
        if (networkAccessHatch != null) {
            networkAccessHatch.detachController(this);
            networkAccessHatch = null;
        }
    }

    // 结构检测

    protected void onStructureChanged(StructureResult result) {}

    public void validateStructure() {
        if (level == null || level.isClientSide || validating) {
            return;
        }
        validating = true;
        try {
            validateStructure(getFacing());
        } finally {
            validating = false;
        }
    }

    private void validateStructure(Direction facing) {
        StructureResult result =
                structure.validate(level, worldPosition, facing, Direction.UP, structureFacade.maxRepeatSlices());
        if (result.formed() && !result.fromCache()) {
            BlockPos blocked = findShareConflict(result);
            if (blocked != null) {
                structure.invalidate();
                result = new StructureResult(
                        false,
                        0,
                        result.mirror(),
                        1,
                        blocked,
                        ' ',
                        level.getBlockState(blocked).getBlock(),
                        List.of(),
                        ModuleSnapshot.EMPTY,
                        false);
            }
        }
        if (result.fromCache()) {
            // 结构未变化，但相邻控制器可能重置过部件外观，此处补回
            if (formedCells.isEmpty()) {
                formedCells = structureFacade.updateFormed(level, result, formedCells, isRunning());
            } else {
                structureFacade.reapply(level, formedCells, isRunning());
            }
            if (!partsInitialized) {
                refreshParts(result);
            }
            return;
        }
        boolean wasFormed = isFormed();
        repeatSlices = result.repeatSlices();
        ModuleSnapshot previousModules = modules;
        modules = result.formed() ? result.modules() : ModuleSnapshot.EMPTY;
        boolean modulesChanged = !modules.modules().equals(previousModules.modules());
        if (hasJob() && currentRecipe() == null) {
            cancelJob();
        }
        onStructureChanged(result);
        boolean mirrorChanged = mirror != result.mirror();
        if (result.formed()) {
            mirror = result.mirror();
        }
        refreshParts(result);
        onPartsRefreshed(result, wasFormed);
        boolean active = shouldShowRunning(result.formed());
        formedCells = structureFacade.updateFormed(level, result, formedCells, active);
        applyControllerState(result.formed());
        // 镜像或模块状态变化时通知客户端更新渲染与作业信息
        if (mirrorChanged || modulesChanged) {
            markStateChanged();
        }
    }

    protected void onPartsRefreshed(StructureResult result, boolean wasFormed) {}

    @Nullable
    private BlockPos findShareConflict(StructureResult result) {
        for (BlockPos pos : result.cells()) {
            if (level.getBlockEntity(pos) instanceof MachinePart part && !part.canAttachController(this)) {
                return pos;
            }
        }
        return null;
    }

    private void detachParts() {
        for (MachinePart part : attachedParts) {
            part.detachController(this);
        }
        attachedParts.clear();
        patternBuffers.clear();
        dataLinkHatches.clear();
    }

    private void refreshParts(StructureResult result) {
        detachParts();
        inputBuses.clear();
        outputBuses.clear();
        inputHatches.clear();
        outputHatches.clear();
        patternBuffers.clear();
        dataLinkHatches.clear();
        partChannelRequests.clear();
        MachinePart.NetworkPart previousAccessHatch = networkAccessHatch;
        networkAccessHatch = null;
        onPartsCleared();
        partsInitialized = false;
        wakeUpJobSearch();
        if (!result.formed() || level == null) {
            if (previousAccessHatch != null) {
                previousAccessHatch.detachController(this);
            }
            return;
        }
        // 按 片 → 行 → 列 排序，保证部件顺序稳定
        List<BlockPos> cells = new ArrayList<>(result.cells());
        cells.sort(structureFacade.pattern().posComparator(getFacing(), Direction.UP, result.mirror()));
        for (BlockPos pos : cells) {
            BlockEntity entity = level.getBlockEntity(pos);
            MachinePart part = entity instanceof MachinePart own ? own : ExternalPartHook.adapt(entity);
            if (part == null) {
                collectExtraPart(pos, entity);
                continue;
            }
            attachedParts.add(part);
            MachinePart.ItemPart items = part.items();
            if (items != null) {
                (items.isOutput() ? outputBuses : inputBuses).add(items);
            }
            MachinePart.FluidPart fluids = part.fluids();
            if (fluids != null) {
                (fluids.isOutput() ? outputHatches : inputHatches).add(fluids);
            }
            MachinePart.NetworkPart network = part.network();
            if (network != null) {
                networkAccessHatch = network;
            }
            MachinePart.PatternPart pattern = part.patternBuffer();
            if (pattern != null) {
                patternBuffers.add(pattern);
            }
            MachinePart.DataLinkPart dataLink = part.dataLink();
            if (dataLink != null) {
                dataLinkHatches.add(dataLink);
            }
            ChannelRequest request = part.channelRequest();
            if (request != null) {
                partChannelRequests.add(request);
            }
            collectExtraPart(pos, entity);
        }
        for (MachinePart part : attachedParts) {
            part.attachController(this);
        }
        if (isDataLinkHost()) {
            for (MachinePart.DataLinkPart dataLink : dataLinkHatches) {
                dataLink.bindController(this, networkAccessHatch);
            }
        } else if (networkAccessHatch == null && !dataLinkHatches.isEmpty()) {
            networkAccessHatch = dataLinkHatches.get(0).asSlaveNetworkPart();
            networkAccessHatch.updateController(this);
        }
        if (previousAccessHatch != null && previousAccessHatch != networkAccessHatch) {
            previousAccessHatch.detachController(this);
        }
        partsInitialized = true;
    }

    protected void collectExtraPart(BlockPos pos, @Nullable BlockEntity blockEntity) {}

    protected void onPartsCleared() {}

    protected Direction getFacing() {
        return getBlockState().getValue(MultiblockControllerBlock.FACING);
    }

    protected void applyControllerState() {
        applyControllerState(isFormed());
    }

    protected boolean shouldShowRunning(boolean formed) {
        return formed && phase.hasJob && !phase.paused;
    }

    protected boolean shouldShowPaused(boolean formed) {
        return formed && phase.paused;
    }

    protected void applyControllerState(boolean formed) {
        if (level == null || level.isClientSide) {
            return;
        }
        boolean showRunning = shouldShowRunning(formed);
        boolean showPaused = shouldShowPaused(formed);
        BlockState state = getBlockState();
        boolean wasRunning = state.getValue(MultiblockControllerBlock.RUNNING);
        BlockState updated = state.setValue(MultiblockControllerBlock.FORMED, formed)
                .setValue(MultiblockControllerBlock.RUNNING, showRunning)
                .setValue(MultiblockControllerBlock.PAUSED, showPaused);
        if (updated != state) {
            level.setBlock(worldPosition, updated, Block.UPDATE_ALL);
        }
        if (formed && showRunning != wasRunning && !formedCells.isEmpty()) {
            structureFacade.reapply(level, formedCells, showRunning);
        }
        onControllerStateChanged(formed, showRunning);
    }

    protected void onControllerStateChanged(boolean formed, boolean running) {}

    public void onControllerRemoved() {
        if (level == null || level.isClientSide) {
            return;
        }
        structure.invalidate();
        dropMEOutput();
        detachParts();
        detachNetworkAccess();
        structureFacade.reset(level, formedCells);
        formedCells = List.of();
        for (ItemStack upgrade : upgrades) {
            Block.popResource(level, worldPosition, upgrade);
        }
        ItemStack baseCard = getBaseUpgradeStack();
        if (!baseCard.isEmpty()) {
            Block.popResource(level, worldPosition, baseCard);
        }
        onControllerRemovedHook();
    }

    protected void onControllerRemovedHook() {}

    @Override
    public void setRemoved() {
        detachParts();
        detachNetworkAccess();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        detachParts();
        detachNetworkAccess();
        super.onChunkUnloaded();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            // 结构状态在加载后重新检测
            tickCounter = CHECK_INTERVAL - 1;
        }
    }

    // 客户端同步

    protected void markStateChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
        // 部件位置仅服务端撤销外观时使用，不同步到客户端
        tag.remove(FORMED_CELLS_ID);
        tag.remove(ME_OUTPUT_QUEUE);
        tag.putBoolean(MIRROR_SIDE_ID, mirror.side());
        tag.putBoolean(MIRROR_FRONT_ID, mirror.front());
        return tag;
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            load(tag);
        }
    }

    // 持久化

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean(MIRROR_SIDE_ID, mirror.side());
        tag.putBoolean(MIRROR_FRONT_ID, mirror.front());
        NbtUtils.putBlockPosList(tag, FORMED_CELLS_ID, formedCells);
        writeModules(tag);
        upgrades.writeToNBT(tag, TAG_UPGRADES);
        if (baseUpgrade.getSlots() > 0 && !baseUpgrade.getStackInSlot(0).isEmpty()) {
            tag.put(TAG_BASE_UPGRADE, baseUpgrade.serializeNBT());
        }
        writeJob(tag);
        if (!meOutput.isEmpty()) {
            var queue = new ListTag();
            meOutput.forEach(stack -> queue.add(GenericStack.writeTag(stack)));
            tag.put(ME_OUTPUT_QUEUE, queue);
        }
        tag.putBoolean(WORK_PAUSED_ID, phase.workPaused);
        if (phase.pending) {
            tag.putBoolean(PAUSE_AFTER_ROUND_ID, true);
        }
        tag.putString(ERROR_ID, error.name());
    }

    private void writeModules(CompoundTag tag) {
        List<ModuleInstance> installed = modules.modules();
        if (installed.isEmpty()) {
            return;
        }
        ListTag list = new ListTag();
        for (ModuleInstance module : installed) {
            CompoundTag entry = new CompoundTag();
            entry.putLong(MODULE_POS_ID, module.pos().asLong());
            entry.putString(
                    MODULE_BLOCK_ID,
                    BuiltInRegistries.BLOCK.getKey(module.block()).toString());
            entry.putString(MODULE_TYPE_ID, module.definition().type().id().toString());
            entry.putInt(MODULE_LEVEL_ID, module.definition().level());
            list.add(entry);
        }
        tag.put(MODULES_ID, list);
    }

    private static ModuleSnapshot readModules(CompoundTag tag) {
        if (!tag.contains(MODULES_ID, Tag.TAG_LIST)) {
            return ModuleSnapshot.EMPTY;
        }
        ListTag list = tag.getList(MODULES_ID, Tag.TAG_COMPOUND);
        if (list.isEmpty()) {
            return ModuleSnapshot.EMPTY;
        }
        List<ModuleInstance> loaded = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ResourceLocation blockId = ResourceLocation.tryParse(entry.getString(MODULE_BLOCK_ID));
            ResourceLocation typeId = ResourceLocation.tryParse(entry.getString(MODULE_TYPE_ID));
            int level = entry.getInt(MODULE_LEVEL_ID);
            if (blockId == null || typeId == null || level < 1) {
                continue;
            }
            Block block = BuiltInRegistries.BLOCK.getOptional(blockId).orElse(null);
            ModuleType type = ModuleType.byId(typeId);
            if (block != null && type != null) {
                loaded.add(new ModuleInstance(
                        BlockPos.of(entry.getLong(MODULE_POS_ID)), block, ModuleDefinition.of(type, level)));
            }
        }
        return ModuleSnapshot.of(loaded);
    }

    private void writeJob(CompoundTag tag) {
        if (!hasJob()) {
            return;
        }
        tag.putString(JOB_RECIPE_ID, jobRecipeId.toString());
        tag.putInt(JOB_TICKS_ID, jobTicksLeft);
        tag.putInt(JOB_TOTAL_TICKS_ID, jobTotalTicks);
        tag.putInt(JOB_PARALLEL_ID, jobParallel);
        if (jobMeOutput) {
            tag.putBoolean(JOB_ME_OUTPUT, true);
        }
    }

    private static Error readError(CompoundTag tag) {
        if (!tag.contains(ERROR_ID, Tag.TAG_STRING)) {
            return Error.NONE;
        }
        return EnumUtils.byName(Error.class, tag.getString(ERROR_ID), Error.NONE);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        mirror = Mirror.of(tag.getBoolean(MIRROR_SIDE_ID), tag.getBoolean(MIRROR_FRONT_ID));
        List<BlockPos> loadedCells = NbtUtils.getBlockPosList(tag, FORMED_CELLS_ID);
        formedCells = loadedCells.isEmpty() ? List.of() : List.copyOf(loadedCells);
        modules = readModules(tag);
        upgrades.readFromNBT(tag, TAG_UPGRADES);
        if (baseUpgrade.getSlots() > 0) {
            if (tag.contains(TAG_BASE_UPGRADE, Tag.TAG_COMPOUND)) {
                baseUpgrade.deserializeNBT(tag.getCompound(TAG_BASE_UPGRADE));
                if (baseUpgrade.getSlots() != 1) {
                    ItemStack preserved = baseUpgrade.getSlots() > 0 ? baseUpgrade.getStackInSlot(0) : ItemStack.EMPTY;
                    baseUpgrade.setSize(1);
                    baseUpgrade.setStackInSlot(0, preserved);
                }
            } else {
                baseUpgrade.setStackInSlot(0, ItemStack.EMPTY);
            }
        }
        ResourceLocation loadedRecipe =
                tag.contains(JOB_RECIPE_ID) ? ResourceLocation.tryParse(tag.getString(JOB_RECIPE_ID)) : null;
        int loadedParallel = Math.max(1, tag.getInt(JOB_PARALLEL_ID));
        int loadedTicks = Math.max(0, tag.getInt(JOB_TICKS_ID));
        int loadedTotal = Math.max(1, tag.getInt(JOB_TOTAL_TICKS_ID));
        boolean loadedMeOutput = tag.getBoolean(JOB_ME_OUTPUT);
        boolean loadedHasJob = loadedRecipe != null && loadedTicks > 0;
        if (loadedHasJob) {
            jobRecipeId = loadedRecipe;
            jobParallel = loadedParallel;
            jobTicksLeft = loadedTicks;
            jobTotalTicks = loadedTotal;
            jobMeOutput = loadedMeOutput;
        } else {
            clearJobFields();
        }
        meOutput.clear();
        ListTag queue = tag.getList(ME_OUTPUT_QUEUE, Tag.TAG_COMPOUND);
        for (int i = 0; i < queue.size(); i++) {
            GenericStack stack = GenericStack.readTag(queue.getCompound(i));
            if (stack != null && stack.amount() > 0) {
                meOutput.add(stack);
            }
        }
        boolean loadedWorkPaused = tag.getBoolean(WORK_PAUSED_ID);
        boolean loadedPending = tag.getBoolean(PAUSE_AFTER_ROUND_ID) && loadedWorkPaused && loadedHasJob;
        updatePhase(loadedHasJob, loadedWorkPaused, loadedPending, readError(tag));
    }

    // 状态查询

    public boolean isFormed() {
        return getBlockState().getValue(MultiblockControllerBlock.FORMED);
    }

    public ModuleSnapshot getModules() {
        return modules;
    }

    @Override
    public BlockPos getControllerPos() {
        return worldPosition;
    }

    @Override
    public boolean isControllerRemoved() {
        return isRemoved();
    }

    public boolean isBusy() {
        return hasJob();
    }

    public boolean isRunning() {
        return shouldShowRunning(isFormed());
    }

    @Override
    public boolean isPaused() {
        return shouldShowPaused(isFormed());
    }

    @Override
    public boolean isWorkPaused() {
        return phase.workPaused;
    }

    public boolean isPauseAfterRound() {
        return phase.pending;
    }

    public Error getError() {
        return error;
    }

    public int getJobElapsed() {
        return jobTicksLeft > 0 ? jobTotalTicks - jobTicksLeft : 0;
    }

    public int getJobDuration() {
        return jobTicksLeft > 0 ? jobTotalTicks : 0;
    }

    public ItemStack getJobItem() {
        MultiblockRecipe recipe = currentRecipe();
        if (recipe == null || jobTicksLeft <= 0 || recipe.getItemOutputs().isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack output = recipe.getItemOutputs().get(0).stack();
        return output.copyWithCount(MathUtils.saturateInt((long) output.getCount() * Math.max(1, jobParallel)));
    }

    public FluidStack getJobFluid() {
        MultiblockRecipe recipe = currentRecipe();
        if (recipe == null || jobTicksLeft <= 0 || recipe.getFluidOutputs().isEmpty()) {
            return FluidStack.EMPTY;
        }
        FluidStack output = recipe.getFluidOutputs().get(0).stack().copy();
        output.setAmount(MathUtils.saturateInt((long) output.getAmount() * Math.max(1, jobParallel)));
        return output;
    }

    public Mirror getMirror() {
        return mirror;
    }

    public boolean isMirrorSide() {
        return mirror.side();
    }

    public boolean isMirrorFront() {
        return mirror.front();
    }
}
