package com.murthinext.ae2pr.api.def;

import java.util.function.Function;
import java.util.function.Supplier;

import com.murthinext.ae2pr.api.def.type.FluidBucketItem;
import com.murthinext.ae2pr.api.def.type.FluidBucketItemWithNoBlock;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * 普通流体的整套注册：类型、源、流动，以及配套的桶。
 * 补上方块态后流体可在世界中放置，桶也随之改为原版放置逻辑。
 */
public final class FluidSet implements Supplier<ForgeFlowingFluid> {

    private final String id;
    private final FluidFlow flow;
    private final float explosionResistance;
    private final RegistryObject<FluidType> type;
    private final RegistryObject<ForgeFlowingFluid> source;
    private final RegistryObject<ForgeFlowingFluid> flowing;
    private final RegistryObject<BucketItem> bucket;

    @Nullable
    private RegistryObject<? extends LiquidBlock> block;

    FluidSet(
            String id,
            DeferredRegister<FluidType> types,
            DeferredRegister<Fluid> fluids,
            DeferredRegister<Item> items,
            Supplier<? extends FluidType> typeFactory,
            FluidFlow flow,
            boolean placeable,
            Function<ForgeFlowingFluid.Properties, ForgeFlowingFluid> sourceFactory,
            Function<ForgeFlowingFluid.Properties, ForgeFlowingFluid> flowingFactory,
            float explosionResistance) {
        this.id = id;
        this.flow = flow;
        this.explosionResistance = explosionResistance;
        this.type = types.register(id, typeFactory);
        this.source = fluids.register(id, () -> sourceFactory.apply(properties()));
        this.flowing = fluids.register("flowing_" + id, () -> flowingFactory.apply(properties()));
        this.bucket = items.register(
                id + "_bucket",
                () -> placeable
                        ? new FluidBucketItem(this, bucketProperties(), true)
                        : new FluidBucketItemWithNoBlock(this, bucketProperties()));
    }

    /**
     * 绑定已注册的方块态；必须在注册事件之前调用，桶类型由构建器在 register 时决定。
     */
    void attachBlock(RegistryObject<? extends LiquidBlock> block) {
        if (this.block != null) {
            throw new IllegalStateException("Fluid block already attached: " + id);
        }
        this.block = block;
    }

    private static Item.Properties bucketProperties() {
        return new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1);
    }

    private ForgeFlowingFluid.Properties properties() {
        ForgeFlowingFluid.Properties properties = new ForgeFlowingFluid.Properties(type, source, flowing)
                .bucket(bucket)
                .tickRate(flow.tickRate())
                .slopeFindDistance(flow.slopeFindDistance())
                .levelDecreasePerBlock(flow.levelDecreasePerBlock());
        if (explosionResistance > 0) {
            properties.explosionResistance(explosionResistance);
        }
        if (block != null) {
            properties.block(block);
        }
        return properties;
    }

    public String id() {
        return id;
    }

    public FluidFlow flow() {
        return flow;
    }

    public RegistryObject<FluidType> type() {
        return type;
    }

    public RegistryObject<ForgeFlowingFluid> source() {
        return source;
    }

    public RegistryObject<ForgeFlowingFluid> flowing() {
        return flowing;
    }

    public RegistryObject<BucketItem> bucket() {
        return bucket;
    }

    @Nullable
    public RegistryObject<? extends LiquidBlock> block() {
        return block;
    }

    @Override
    public ForgeFlowingFluid get() {
        return source.get();
    }
}
