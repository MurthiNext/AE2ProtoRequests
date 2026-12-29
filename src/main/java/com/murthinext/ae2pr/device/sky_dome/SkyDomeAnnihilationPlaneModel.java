package com.murthinext.ae2pr.device.sky_dome;

import appeng.api.parts.IPartHost;
import appeng.parts.automation.PlaneConnections;
import appeng.parts.automation.PlaneModel;
import appeng.parts.automation.PlaneModelData;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.murthinext.ae2pr.api.client.ctm.CTMMeshBuilder;
import com.murthinext.ae2pr.api.client.ctm.CTMRegion;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.api.client.ctm.FlowCTM;
import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IQuadTransformer;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
public final class SkyDomeAnnihilationPlaneModel implements IUnbakedGeometry<SkyDomeAnnihilationPlaneModel> {

    private static final float OVERLAY_OFFSET = 0.01F / 16.0F;
    private static final PlaneConnections DEFAULT_CONNECTIONS = PlaneConnections.of(false, false, false, false);
    private static final ModelProperty<FlowCTM.State> FLOW_STATE = new ModelProperty<>();
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    public static final IGeometryLoader<SkyDomeAnnihilationPlaneModel> LOADER =
            SkyDomeAnnihilationPlaneModel::deserialize;

    private final boolean flowBorder;
    private final boolean emissive;

    private SkyDomeAnnihilationPlaneModel(boolean flowBorder, boolean emissive) {
        this.flowBorder = flowBorder;
        this.emissive = emissive;
    }

    private static SkyDomeAnnihilationPlaneModel deserialize(JsonObject json, JsonDeserializationContext context) {
        boolean flowBorder = "flow".equals(GsonHelper.getAsString(json, "border_mode", "static"));
        boolean emissive = GsonHelper.getAsBoolean(json, "emissive", false);
        return new SkyDomeAnnihilationPlaneModel(flowBorder, emissive);
    }

    static ModelData modelData(SkyDomeAnnihilationPlanePart part, PlaneConnections connections) {
        BlockEntity host = part.getBlockEntity();
        Level level = host != null ? host.getLevel() : null;
        FlowCTM.State state = FlowCTM.State.ISOLATED;
        if (level != null) {
            BlockPos origin = host.getBlockPos();
            Direction side = part.getSide();
            int layerY = origin.getY();
            Predicate<BlockPos> member = pos -> pos.getY() == layerY && hasPlane(level, pos, side);
            state = FlowCTM.State.resolve(origin, member, false);
        }
        return ModelData.builder()
                .with(PlaneModelData.CONNECTIONS, connections)
                .with(FLOW_STATE, state)
                .build();
    }

    // 面板增删可能改变整片水平连通域的全局流光主轴，需同步通知连通成员刷新 ModelData
    static void refreshConnected(Level level, BlockPos origin, Direction side, boolean removed) {
        int layerY = origin.getY();
        Predicate<BlockPos> member =
                pos -> (!removed || !pos.equals(origin)) && pos.getY() == layerY && hasPlane(level, pos, side);
        if (!removed) {
            refreshComponent(level, origin, member);
            return;
        }
        for (Direction direction : HORIZONTAL) {
            BlockPos adjacent = origin.relative(direction);
            if (member.test(adjacent)) {
                refreshComponent(level, adjacent, member);
            }
        }
    }

    private static void refreshComponent(Level level, BlockPos start, Predicate<BlockPos> member) {
        List<BlockPos> positions = CTMRegion.collectPlane(
                start, Direction.EAST, Direction.SOUTH, FlowCTM.DEFAULT_MAX_RADIUS, FlowCTM.DEFAULT_MAX_VISIT, member);
        for (BlockPos pos : positions) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null) {
                be.requestModelDataUpdate();
                BlockState state = be.getBlockState();
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static boolean hasPlane(Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof IPartHost host
                && host.getPart(side) instanceof SkyDomeAnnihilationPlanePart;
    }

    @Override
    public BakedModel bake(
            IGeometryBakingContext context,
            ModelBaker baker,
            Function<Material, TextureAtlasSprite> spriteGetter,
            ModelState modelState,
            ItemOverrides overrides,
            ResourceLocation modelLocation) {
        Material front = context.getMaterial("plane");
        Material border = context.getMaterial("border");
        Material sides = context.getMaterial("sides");
        Material back = context.getMaterial("back");
        BakedModel original = new PlaneModel(front.texture(), sides.texture(), back.texture())
                .bake(baker, spriteGetter, modelState, modelLocation);
        return new ConnectedModel(
                original, spriteGetter.apply(front), spriteGetter.apply(border), flowBorder, emissive);
    }

    private static final class ConnectedModel extends BakedModelWrapper<BakedModel> {

        private final Map<PlaneConnections, List<BakedQuad>> baseQuads = new HashMap<>();
        private final Map<PlaneConnections, BakedQuad> borderBaseQuads = new HashMap<>();
        private final Map<PlaneConnections, Direction[]> borderAxes = new HashMap<>();
        private final TextureAtlasSprite borderSprite;
        private final boolean flowBorder;

        private ConnectedModel(
                BakedModel original,
                TextureAtlasSprite frontSprite,
                TextureAtlasSprite borderSprite,
                boolean flowBorder,
                boolean emissive) {
            super(original);
            this.borderSprite = borderSprite;
            this.flowBorder = flowBorder;
            RandomSource random = RandomSource.create(0);
            for (PlaneConnections connections : PlaneConnections.PERMUTATIONS) {
                ModelData data = ModelData.builder()
                        .with(PlaneModelData.CONNECTIONS, connections)
                        .build();
                List<BakedQuad> quads = List.copyOf(original.getQuads(null, null, random, data, null));
                baseQuads.put(connections, quads);
                for (BakedQuad quad : quads) {
                    if (quad.getDirection() == Direction.NORTH) {
                        BakedQuad border = buildBorderBaseQuad(quad, frontSprite, borderSprite, emissive);
                        borderBaseQuads.put(connections, border);
                        borderAxes.put(connections, new Direction[] {
                            toWorld(CTMMeshBuilder.uAxis(border)), toWorld(CTMMeshBuilder.vAxis(border))
                        });
                        break;
                    }
                }
            }
        }

        // 部件在本地朝北空间烘焙；AE2 安装到顶面时本地 -X（右）为东、+Y（上）为北
        @Nullable
        private static Direction toWorld(@Nullable Direction local) {
            if (local == null) {
                return null;
            }
            return switch (local) {
                case WEST -> Direction.EAST;
                case EAST -> Direction.WEST;
                case UP -> Direction.NORTH;
                case DOWN -> Direction.SOUTH;
                default -> local;
            };
        }

        private static BakedQuad buildBorderBaseQuad(
                BakedQuad northQuad,
                TextureAtlasSprite frontSprite,
                TextureAtlasSprite borderSprite,
                boolean emissive) {
            BakedQuad retargeted = CTMMeshBuilder.retarget(northQuad, frontSprite, borderSprite);
            int[] vertices = retargeted.getVertices().clone();
            for (int i = 0; i < 4; i++) {
                int offset = i * IQuadTransformer.STRIDE;
                float z = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION + 2]);
                vertices[offset + IQuadTransformer.POSITION + 2] = Float.floatToRawIntBits(z - OVERLAY_OFFSET);
                if (emissive) {
                    vertices[offset + IQuadTransformer.UV2] = LightTexture.FULL_BRIGHT;
                }
            }
            return new BakedQuad(
                    vertices,
                    retargeted.getTintIndex(),
                    retargeted.getDirection(),
                    borderSprite,
                    !emissive && retargeted.isShade(),
                    !emissive && retargeted.hasAmbientOcclusion());
        }

        @Override
        public List<BakedQuad> getQuads(
                @Nullable BlockState state,
                @Nullable Direction side,
                RandomSource random,
                ModelData data,
                @Nullable RenderType renderType) {
            if (side != null) {
                return List.of();
            }
            PlaneConnections connections = data.get(PlaneModelData.CONNECTIONS);
            if (connections == null) {
                connections = DEFAULT_CONNECTIONS;
            }
            List<BakedQuad> base = baseQuads.get(connections);
            BakedQuad borderQuad = borderBaseQuads.get(connections);
            if (borderQuad == null) {
                return base;
            }

            List<BakedQuad> output = new ArrayList<>(base.size() + 4);
            output.addAll(base);
            TextureAtlasSprite atlas = CTMTextures.atlasFor(borderSprite);
            if (atlas == null) {
                output.add(borderQuad);
                return output;
            }

            FlowCTM.State flowState = data.get(FLOW_STATE);
            if (flowState == null) {
                flowState = FlowCTM.State.ISOLATED;
            }
            Direction[] axes = borderAxes.get(connections);
            if (flowBorder) {
                output.addAll(
                        FlowCTM.build(borderQuad, borderSprite, atlas, flowState, Direction.UP, axes[0], axes[1]));
            } else {
                output.addAll(QuadrantCTMMeshBuilder.build(
                        borderQuad, borderSprite, atlas, flowState.worldMask(), axes[0], axes[1]));
            }
            return output;
        }
    }
}
