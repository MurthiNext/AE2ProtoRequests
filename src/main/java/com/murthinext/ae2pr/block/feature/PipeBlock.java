package com.murthinext.ae2pr.block.feature;

import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.wrench.Wrenchable;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * 材质管道：整方块管段，{@link #FACING} 给出轴向，侧面走连接纹理。
 *
 * <p>同材质管道沿自身轴直连，也允许垂直折角相接；并排的平行管各自保留包边。
 * 贴图是灰度分层 + 运行时 tint，颜色取自 {@link #material()}。
 */
public class PipeBlock extends Block implements Wrenchable {

    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    private final Supplier<Material> material;
    private final int ctmFamily;

    public PipeBlock(Properties properties, Supplier<Material> material, int ctmFamily) {
        super(properties);
        this.material = material;
        this.ctmFamily = ctmFamily;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Material material() {
        return material.get();
    }

    // 连接族：同族的管道才相连，不同材质互不相连
    public int ctmFamily() {
        return ctmFamily;
    }

    public static Direction.Axis axis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override
    public DirectionProperty wrenchFacing() {
        return FACING;
    }
}
