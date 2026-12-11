package com.murthinext.ae2pr.api.def;

import com.murthinext.ae2pr.api.BlockProperties;
import java.util.Objects;import java.util.function.Function;
import java.util.function.Supplier;

import com.murthinext.ae2pr.api.def.type.SimpleFluidType;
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

    private final FluidRegistry registry;
    private final String id;

    private Supplier<? extends FluidType> typeFactory;
    private FluidFlow flow = FluidFlow.DEFAULT;
    private Function<ForgeFlowingFluid.Properties, ForgeFlowingFluid> sourceFactory = ForgeFlowingFluid.Source::new;
    private Function<ForgeFlowingFluid.Properties, ForgeFlowingFluid> flowingFactory = ForgeFlowingFluid.Flowing::new;
    private float explosionResistance;

    private Supplier<Block.Properties> blockProperties;
    private FluidBlockFactory blockFactory;
    private Supplier<? extends RegistryObject<? extends LiquidBlock>> existingBlock;

    private boolean registered;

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
        this.blockProperties = Objects.requireNonNull(blockProperties, "blockProperties");
        this.blockFactory = Objects.requireNonNull(blockFactory, "blockFactory");
        this.existingBlock = null;
        return this;
    }

    public FluidBuilder existingBlock(Supplier<? extends RegistryObject<? extends LiquidBlock>> existingBlock) {
        ensureNotRegistered();
        this.existingBlock = Objects.requireNonNull(existingBlock, "existingBlock");
        this.blockProperties = null;
        this.blockFactory = null;
        return this;
    }

    public FluidSet register() {
        ensureNotRegistered();
        registered = true;
        if (typeFactory == null) {
            throw new IllegalStateException("Fluid type was not provided: " + id);
        }
        boolean placeable = existingBlock != null || blockFactory != null;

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

        if (existingBlock != null) {
            set.attachBlock(existingBlock.get());
        } else if (blockFactory != null) {
            if (blockProperties == null) {
                throw new IllegalStateException("Fluid block properties were not provided: " + id);
            }
            BlockSet<LiquidBlock> blockSet = registry.blocks()
                    .define(id)
                    .group(BlockGroup.NONE)
                    .properties(blockProperties)
                    .block(properties -> blockFactory.create(set.source(), properties))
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
