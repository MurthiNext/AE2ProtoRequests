package com.murthinext.ae2pr.block.fluid;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.core.registry.ModFluids;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

// 蓄电站内部模拟流体“AE”（无桶、无世界方块，仅用于流体渲染与展示）
public final class AEEnergyFluid extends Fluid {

    public static final ResourceLocation TEXTURE = Ids.of("block/fluid/ae_still");

    @Override
    public FluidType getFluidType() {
        return ModFluids.AE_ENERGY_TYPE.get();
    }

    @Override
    public Item getBucket() {
        return Items.AIR;
    }

    @Override
    protected boolean canBeReplacedWith(
            FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction) {
        return true;
    }

    @Override
    public Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
        return Vec3.ZERO;
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return 5;
    }

    @Override
    protected float getExplosionResistance() {
        return 100.0F;
    }

    @Override
    public float getHeight(FluidState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public float getOwnHeight(FluidState state) {
        return 1.0F;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        return Blocks.AIR.defaultBlockState();
    }

    @Override
    public boolean isSource(FluidState state) {
        return true;
    }

    @Override
    public int getAmount(FluidState state) {
        return 8;
    }

    @Override
    public VoxelShape getShape(FluidState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    public static final class Type extends FluidType {

        public Type() {
            super(FluidType.Properties.create()
                    .lightLevel(15)
                    .density(0)
                    .viscosity(500)
                    .temperature(300)
                    .canSwim(false)
                    .canDrown(false));
        }

        @Override
        public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
            consumer.accept(new IClientFluidTypeExtensions() {
                @Override
                public ResourceLocation getStillTexture() {
                    return TEXTURE;
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return TEXTURE;
                }
            });
        }
    }
}
