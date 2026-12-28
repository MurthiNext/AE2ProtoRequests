package com.murthinext.ae2pr.machine.crystal_workstation;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.client.ctm.CTMMeshBuilder;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.client.ctm.MachineCTM;
import com.murthinext.ae2pr.client.render.scene.SceneBlockAccess;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

// 晶能工作站成型外观：主机换装、隐藏核心、玻璃单面化与两侧 3x3 面板换装连纹
final class ShellCTM {

    private static final ResourceLocation INJECTION_SKIN = Ids.of("block/crystal_energy_injection_casing");
    private static final int STRIDE = 8;
    private static final int UV_OFFSET = 4;

    private ShellCTM() {}

    // 工作站成型外观的完整面重写
    @Nullable
    static List<BakedQuad> appearance(
            List<BakedQuad> quads, @Nullable Direction side, BlockAndTintGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(CrystalWorkstation.definition().block())) {
            return state.getValue(MultiblockControllerBlock.FORMED) ? controller(quads, level, pos) : null;
        }
        if (!state.is(ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get())
                && !state.is(ModBlocks.CRYSTAL_ENERGY_INJECTION_CASING.get())
                && !state.is(ModBlocks.CRYSTAL_GLASS.get())
                && !(state.getBlock() instanceof EnergyCoreBlock)) {
            return null;
        }
        Shell.Look look = Shell.look(level, pos);
        // 与面板或成型主机相邻的机壳并入工作站外观
        boolean shell = look == null
                && state.is(ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get())
                && (Shell.bordersInjection(level, pos) || bordersController(level, pos));
        if (look == null && !shell) {
            return null;
        }
        if (look != null && look.role() == Structure.PartRole.CORE) {
            // 预览世界不执行方块实体渲染，保留核心可见；实世界由方块实体渲染接管
            return level instanceof SceneBlockAccess access && access.isPreviewWorld() ? null : List.of();
        }

        boolean pane = look != null && look.role() == Structure.PartRole.GLASS;
        // 玻璃只保留朝外一面，内侧面不再渲染
        if (pane && side == look.outward().getOpposite()) {
            return List.of();
        }
        boolean panel = look != null && look.role() == Structure.PartRole.INJECTION;
        boolean outer = side == null || (look != null && side == look.outward());
        // 面板外侧换成晶能外壳，内侧换成独立的 3x3 面板纹理
        if (panel) {
            quads = retargetPanel(quads, outer, look);
        }

        int worldMask;
        if (panel) {
            // 外侧与机壳连成一片，内侧只在 3x3 面板内部相连
            worldMask = outer
                    ? MachineCTM.mask(
                            level, pos, (neighbor, neighborState) -> connectsShell(level, neighbor, neighborState))
                    : MachineCTM.mask(
                            level,
                            pos,
                            (neighbor, neighborState) -> isVisibleInjection(level, neighbor, neighborState));
        } else if (shell) {
            worldMask = MachineCTM.mask(
                    level, pos, (neighbor, neighborState) -> connectsShell(level, neighbor, neighborState));
        } else {
            worldMask = MachineCTM.INSTANCE.mask(level, pos, state);
        }
        List<BakedQuad> result = CTMMeshBuilder.rewrite(quads, worldMask, pos);
        if (!pane) {
            return result;
        }
        // 单层玻璃补一份反向绕序，隔着正面玻璃仍能看到另一侧玻璃的贴图
        List<BakedQuad> doubled = new ArrayList<>(result.size() * 2);
        for (BakedQuad quad : result) {
            doubled.add(quad);
            doubled.add(flipped(quad));
        }
        return doubled;
    }

    private static List<BakedQuad> controller(List<BakedQuad> quads, BlockAndTintGetter level, BlockPos pos) {
        TextureAtlasSprite base = CTMTextures.baseSprite(MachineCTM.CRYSTAL_WORKSTATION_CONTROLLER_CASING);
        TextureAtlasSprite facade = CTMTextures.baseSprite(MachinePartFacade.CRYSTAL_ENERGY.texture());
        if (base != null && facade != null && base != facade) {
            quads = CTMMeshBuilder.retarget(quads, base, facade);
        }
        return CTMMeshBuilder.rewrite(
                quads,
                MachineCTM.mask(level, pos, (neighbor, neighborState) -> connectsShell(level, neighbor, neighborState)),
                pos);
    }

    private static List<BakedQuad> retargetPanel(List<BakedQuad> quads, boolean outer, Shell.Look look) {
        TextureAtlasSprite target = CTMTextures.baseSprite(
                outer ? MachinePartFacade.CRYSTAL_ENERGY.texture() : MachineCTM.WORKSTATION_PANEL_INNER);
        if (target == null) {
            return quads;
        }
        List<BakedQuad> result = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            if (!INJECTION_SKIN.equals(quad.getSprite().contents().name())) {
                result.add(quad);
                continue;
            }
            result.add(
                    outer ? CTMMeshBuilder.retarget(quad, quad.getSprite(), target) : panelRegion(quad, target, look));
        }
        return result;
    }

    /**
     * 按方块在 3x3 面板中的位置取样整块面板贴图，使九格拼成一个连续图案。
     * 顶点是方块局部坐标（0~1），直接用它与面板内序号拼出整版面 UV。
     */
    private static BakedQuad panelRegion(BakedQuad quad, TextureAtlasSprite sprite, Shell.Look look) {
        int size = Structure.PANEL_SIZE;
        Direction depth = look.depthAxis();
        int[] src = quad.getVertices();
        int[] out = src.clone();
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        for (int i = 0; i < 4; i++) {
            int offset = i * STRIDE;
            float x = Float.intBitsToFloat(src[offset]);
            float y = Float.intBitsToFloat(src[offset + 1]);
            float z = Float.intBitsToFloat(src[offset + 2]);
            // 面内横向沿结构深度轴，纵向自面板顶端向下
            float across = depth.getStepX() != 0
                    ? (depth.getStepX() > 0 ? x : 1.0F - x)
                    : (depth.getStepZ() > 0 ? z : 1.0F - z);
            float down = 1.0F - y;
            float u = (look.panelX() + across) / size;
            float v = (look.panelY() + down) / size;
            int uv = i * STRIDE + UV_OFFSET;
            out[uv] = Float.floatToRawIntBits(u0 + u * (u1 - u0));
            out[uv + 1] = Float.floatToRawIntBits(v0 + v * (v1 - v0));
        }
        return new BakedQuad(out, quad.getTintIndex(), quad.getDirection(), sprite, quad.isShade());
    }

    private static BakedQuad flipped(BakedQuad quad) {
        int[] src = quad.getVertices();
        int[] out = src.clone();
        System.arraycopy(src, STRIDE, out, STRIDE * 3, STRIDE);
        System.arraycopy(src, STRIDE * 3, out, STRIDE, STRIDE);
        return new BakedQuad(out, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade());
    }

    private static boolean bordersController(BlockAndTintGetter level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockState neighbor = level.getBlockState(pos.relative(direction));
            if (neighbor.is(CrystalWorkstation.definition().block())
                    && neighbor.getValue(MultiblockControllerBlock.FORMED)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isVisibleInjection(BlockAndTintGetter level, BlockPos neighbor, BlockState neighborState) {
        return neighborState.is(ModBlocks.CRYSTAL_ENERGY_INJECTION_CASING.get()) && Shell.isInjection(level, neighbor);
    }

    private static boolean connectsShell(BlockAndTintGetter level, BlockPos neighbor, BlockState neighborState) {
        if (isVisibleInjection(level, neighbor, neighborState)) {
            return true;
        }
        if (neighborState.is(CrystalWorkstation.definition().block())) {
            return neighborState.getValue(MultiblockControllerBlock.FORMED);
        }
        return MachineCTM.connects(
                neighborState, ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get().defaultBlockState());
    }
}
