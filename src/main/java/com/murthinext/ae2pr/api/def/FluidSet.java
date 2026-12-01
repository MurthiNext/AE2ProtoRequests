package com.murthinext.ae2pr.api.def;

import java.util.function.Supplier;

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
 * 传入方块时流体可在世界中放置，桶也随之改为原版放置逻辑。
 */
public final class FluidSet implements Supplier<ForgeFlowingFluid> {

    private final String id;
    private final RegistryObject<FluidType> type;
    private final RegistryObject<ForgeFlowingFluid> source;
    private final RegistryObject<ForgeFlowingFluid> flowing;
    private final RegistryObject<BucketItem> bucket;

    @Nullable
    private final RegistryObject<? extends LiquidBlock> block;

    private FluidSet(
            String id,
            DeferredRegister<FluidType> types,
            DeferredRegister<Fluid> fluids,
            DeferredRegister<Item> items,
            Supplier<? extends FluidType> typeFactory,
            @Nullable RegistryObject<? extends LiquidBlock> block) {
        this.id = id;
        this.block = block;
        this.type = types.register(id, typeFactory);
        this.source = fluids.register(id, () -> new ForgeFlowingFluid.Source(properties()));
        this.flowing = fluids.register("flowing_" + id, () -> new ForgeFlowingFluid.Flowing(properties()));
        this.bucket = items.register(
                id + "_bucket",
                () -> block == null
                        ? new NoBlockFluidBucketItem(this, bucketProperties())
                        : new BucketItem(this, bucketProperties()));
    }

    public static FluidSet of(
            String id,
            DeferredRegister<FluidType> types,
            DeferredRegister<Fluid> fluids,
            DeferredRegister<Item> items,
            Supplier<? extends FluidType> typeFactory,
            @Nullable RegistryObject<? extends LiquidBlock> block) {
        return new FluidSet(id, types, fluids, items, typeFactory, block);
    }

    private static Item.Properties bucketProperties() {
        return new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1);
    }

    private ForgeFlowingFluid.Properties properties() {
        ForgeFlowingFluid.Properties properties =
                new ForgeFlowingFluid.Properties(type, source, flowing).bucket(bucket);
        if (block != null) {
            properties.block(block);
        }
        return properties;
    }

    public String id() {
        return id;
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

    @Override
    public ForgeFlowingFluid get() {
        return source.get();
    }
}
