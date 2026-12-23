package com.murthinext.ae2pr.api.def;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.RegistryObject;

/**
 * 流体构建器：类型、源、流动、桶与可选方块态在同一条链上完成。
 */
public final class FluidBuilder {

    public static final int NO_TINT = SimpleFluidType.NO_TINT;

    private final FluidRegistry registry;
    private final String id;

    private Supplier<? extends FluidType> typeFactory;
    private FluidFlow flow = FluidFlow.DEFAULT;
    private Function<ForgeFlowingFluid.Properties, ForgeFlowingFluid> sourceFactory = ForgeFlowingFluid.Source::new;
    private Function<ForgeFlowingFluid.Properties, ForgeFlowingFluid> flowingFactory = ForgeFlowingFluid.Flowing::new;
    private float explosionResistance;

    private BlockMode blockMode = new BlockMode.None();

    private boolean registered;

    private sealed interface BlockMode
            permits BlockMode.None, BlockMode.NewBlock, BlockMode.ExistingBlock {

        record None() implements BlockMode {}

        record NewBlock(Supplier<Block.Properties> properties, FluidBlockFactory factory)
                implements BlockMode {}

        record ExistingBlock(Supplier<? extends RegistryObject<? extends LiquidBlock>> block)
                implements BlockMode {}
    }

    FluidBuilder(FluidRegistry registry, String id) {
        this.registry = registry;
        this.id = id;
    }

    public FluidBuilder type(Supplier<? extends FluidType> typeFactory) {
        ensureNotRegistered();
        this.typeFactory = Objects.requireNonNull(typeFactory, "typeFactory");
        return this;
    }

    public FluidBuilder flow(FluidFlow flow) {
        ensureNotRegistered();
        this.flow = Objects.requireNonNull(flow, "flow");
        return this;
    }

    public FluidBuilder flow(int tickRate, int slopeFindDistance, int levelDecreasePerBlock) {
        return flow(new FluidFlow(tickRate, slopeFindDistance, levelDecreasePerBlock));
    }

    public FluidBuilder waterLike(int lightLevel, int density, int viscosity, int temperature) {
        return type(() -> SimpleFluidType.waterLike(id, lightLevel, density, viscosity, temperature));
    }

    public FluidBuilder simpleType(
            boolean lavaLike,
            int lightLevel,
            int density,
            int viscosity,
            int temperature,
            ResourceLocation still,
            ResourceLocation flowing,
            int tint) {
        return type(() -> SimpleFluidType.of(
                SimpleFluidType.fluidProperties(lavaLike, lightLevel, density, viscosity, temperature),
                still,
                flowing,
                tint));
    }

    public FluidBuilder source(Function<ForgeFlowingFluid.Properties, ForgeFlowingFluid> sourceFactory) {
        ensureNotRegistered();
        this.sourceFactory = Objects.requireNonNull(sourceFactory, "sourceFactory");
        return this;
    }

    public FluidBuilder flowing(Function<ForgeFlowingFluid.Properties, ForgeFlowingFluid> flowingFactory) {
        ensureNotRegistered();
        this.flowingFactory = Objects.requireNonNull(flowingFactory, "flowingFactory");
        return this;
    }

    public FluidBuilder explosionResistance(float explosionResistance) {
        ensureNotRegistered();
        this.explosionResistance = explosionResistance;
        return this;
    }

    public FluidBuilder block(MapColor mapColor, int lightLevel) {
        return block(mapColor, lightLevel, LiquidBlock::new);
    }

    public FluidBuilder block(MapColor mapColor, int lightLevel, FluidBlockFactory blockFactory) {
        return block(() -> BlockProperties.fluid(mapColor, lightLevel), blockFactory);
    }

    public FluidBuilder block(Supplier<Block.Properties> blockProperties, FluidBlockFactory blockFactory) {
        ensureNotRegistered();
        this.blockMode = new BlockMode.NewBlock(
                Objects.requireNonNull(blockProperties, "blockProperties"),
                Objects.requireNonNull(blockFactory, "blockFactory"));
        return this;
    }

    public FluidBuilder existingBlock(Supplier<? extends RegistryObject<? extends LiquidBlock>> existingBlock) {
        ensureNotRegistered();
        this.blockMode = new BlockMode.ExistingBlock(
                Objects.requireNonNull(existingBlock, "existingBlock"));
        return this;
    }

    public FluidSet register() {
        ensureNotRegistered();
        registered = true;
        if (typeFactory == null) {
            throw new IllegalStateException("Fluid type was not provided: " + id);
        }
        boolean placeable = blockMode instanceof BlockMode.ExistingBlock
                || blockMode instanceof BlockMode.NewBlock;

        FluidSet set = new FluidSet(
                id,
                registry.types(),
                registry.fluids(),
                registry.items(),
                typeFactory,
                flow,
                placeable,
                sourceFactory,
                flowingFactory,
                explosionResistance);

        if (blockMode instanceof BlockMode.ExistingBlock existing) {
            set.attachBlock(existing.block().get());
        } else if (blockMode instanceof BlockMode.NewBlock newBlock) {
            BlockSet<LiquidBlock> blockSet = registry.blocks()
                    .define(id)
                    .group(BlockGroup.NONE)
                    .properties(newBlock.properties())
                    .block(properties -> newBlock.factory().create(set.source(), properties))
                    .noItem()
                    .model(BlockModel.SIMPLE)
                    .loot(LootSpec.none())
                    .automaticToolTags(false)
                    .register();
            set.attachBlock(blockSet.holder());
        }

        return registry.add(set);
    }

    private void ensureNotRegistered() {
        if (registered) {
            throw new IllegalStateException("Fluid builder already registered: " + id);
        }
    }
}
