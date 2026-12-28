package com.murthinext.ae2pr.item.proto_terminal.multiblock;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPreviewLayout;
import com.murthinext.ae2pr.api.multiblock.StructureDiagnostic;
import com.murthinext.ae2pr.api.multiblock.StructureOrientation;
import com.murthinext.ae2pr.block.feature.filter_press.FilterPressPlateBlock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StructureInspector {

    private static final long OPEN_DURATION_MS = 280L;
    private static final long CLOSE_DURATION_MS = 220L;
    private static final long IDLE_TIMEOUT_MS = 60_000L;
    private static final long FORMED_FLASH_MS = 900L;
    private static final int REFRESH_INTERVAL_TICKS = 4;
    private static final float GHOST_ALPHA = 0.54F;
    private static final double MIN_KEEP_DISTANCE = 48.0;
    private static final double DISTANCE_PADDING = 24.0;
    private static final Direction[] DIRECTIONS = Direction.values();

    @Nullable
    private static Session active;

    @Nullable
    private static MultiBufferSource.BufferSource sharedBuffers;

    private static int tickCounter;

    private StructureInspector() {}

    public static void toggle(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MultiblockControllerBlock<?> machine)) {
            return;
        }
        long now = Util.getMillis();
        if (active != null
                && active.dimension.equals(level.dimension())
                && active.controllerPos.equals(pos)
                && active.closingStarted < 0L) {
            active.closingStarted = now;
            playFeedback(minecraft.player, 0.95F);
            return;
        }
        openSession(level, pos.immutable(), machine, state, now);
        playFeedback(minecraft.player, 1.32F);
    }

    public static void refreshIfInspecting(BlockPos pos) {
        if (active != null && active.controllerPos.equals(pos)) {
            active.lastChangeAt = Util.getMillis();
            active.closingStarted = -1L;
            active.forceRefresh = true;
            tickCounter = REFRESH_INTERVAL_TICKS;
        }
    }

    public static void clear() {
        if (active != null) {
            active.dispose();
            active = null;
        }
        tickCounter = 0;
    }

    public static void invalidateMesh() {
        if (active != null) {
            active.meshDirty = true;
        }
    }

    private static void openSession(
            ClientLevel level, BlockPos pos, MultiblockControllerBlock<?> machine, BlockState state, long now) {
        clear();
        Session session =
                new Session(level.dimension(), pos, machine, state.getValue(MultiblockControllerBlock.FACING), now);
        session.evaluate(level, state, now, true);
        active = session;
        tickCounter = 0;
    }

    private static void playFeedback(@Nullable LocalPlayer player, float pitch) {
        if (player != null) {
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, pitch);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || active == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || !active.dimension.equals(level.dimension())) {
            clear();
            return;
        }
        long now = Util.getMillis();
        if (active.closingStarted >= 0L) {
            if (now - active.closingStarted >= CLOSE_DURATION_MS) {
                clear();
            }
            return;
        }
        if (!level.isLoaded(active.controllerPos)) {
            active.closingStarted = now;
            return;
        }
        BlockState state = level.getBlockState(active.controllerPos);
        if (state.getBlock() != active.machine) {
            active.closingStarted = now;
            return;
        }
        double maxDist = Math.max(MIN_KEEP_DISTANCE, diagonal(active.bounds) + DISTANCE_PADDING);
        if (player.position().distanceToSqr(Vec3.atCenterOf(active.controllerPos)) > maxDist * maxDist) {
            active.closingStarted = now;
            return;
        }
        if (now - active.lastChangeAt >= IDLE_TIMEOUT_MS) {
            active.closingStarted = now;
            return;
        }
        if (active.forceRefresh || ++tickCounter >= REFRESH_INTERVAL_TICKS) {
            tickCounter = 0;
            active.forceRefresh = false;
            boolean becameFormed = active.evaluate(level, state, now, false);
            if (becameFormed) {
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.35F, 1.25F);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || active == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !active.dimension.equals(level.dimension())) {
            return;
        }
        Session session = active;
        long now = Util.getMillis();
        float openProgress = easeOutCubic(Mth.clamp((now - session.openedAt) / (float) OPEN_DURATION_MS, 0.0F, 1.0F));
        float closeFade = session.closingStarted < 0L
                ? 1.0F
                : 1.0F
                        - easeOutCubic(
                                Mth.clamp((now - session.closingStarted) / (float) CLOSE_DURATION_MS, 0.0F, 1.0F));
        float visibility = openProgress * closeFade;
        if (visibility <= 0.004F) {
            return;
        }

        float dt = session.lastFrameAt < 0L ? 0.016F : Mth.clamp((now - session.lastFrameAt) / 1000.0F, 0.0F, 0.1F);
        session.lastFrameAt = now;
        float targetCompletion = session.effectiveFormed ? 1.0F : session.diagnostic.completionRatio();
        session.smoothedCompletion =
                Mth.lerp(1.0F - (float) Math.exp(-dt * 12.0F), session.smoothedCompletion, targetCompletion);

        if (session.meshDirty) {
            session.rebuildMesh(level);
        }

        float seconds = (now - session.openedAt) / 1000.0F;
        float formedFlash = session.formedFlashAt < 0L
                ? 0.0F
                : 1.0F - easeOutCubic(Mth.clamp((now - session.formedFlashAt) / (float) FORMED_FLASH_MS, 0.0F, 1.0F));

        PoseStack poseStack = event.getPoseStack();
        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        MultiBufferSource.BufferSource buffers = buffers();

        poseStack.pushPose();
        poseStack.translate(
                session.controllerPos.getX() - camPos.x,
                session.controllerPos.getY() - camPos.y,
                session.controllerPos.getZ() - camPos.z);

        ErrorHighlightRenderer.renderDepthTested(
                poseStack,
                buffers,
                session.controllerPos,
                session.diagnostic,
                session.effectiveFormed,
                session.bounds,
                visibility,
                seconds,
                formedFlash);

        if (!session.effectiveFormed && !session.mesh.isEmpty()) {
            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix())
                    .mul(poseStack.last().pose());
            float relCamX = (float) (camPos.x - session.controllerPos.getX());
            float relCamY = (float) (camPos.y - session.controllerPos.getY());
            float relCamZ = (float) (camPos.z - session.controllerPos.getZ());
            session.mesh.render(
                    modelView, event.getProjectionMatrix(), relCamX, relCamY, relCamZ, GHOST_ALPHA * visibility);
        }

        ErrorHighlightRenderer.renderXrayErrors(
                poseStack,
                buffers,
                session.controllerPos,
                session.diagnostic,
                session.effectiveFormed,
                visibility,
                seconds);
        poseStack.popPose();

        FloatingInfoCardRenderer.render(
                poseStack,
                buffers,
                camera,
                level,
                session.controllerPos,
                session.machine,
                session.facing,
                session.diagnostic,
                session.effectiveFormed,
                visibility,
                openProgress,
                session.smoothedCompletion,
                seconds,
                formedFlash);
    }

    private static MultiBufferSource.BufferSource buffers() {
        RenderSystem.assertOnRenderThread();
        if (sharedBuffers == null) {
            sharedBuffers = MultiBufferSource.immediate(new BufferBuilder(4096));
        }
        return sharedBuffers;
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - inv * inv * inv;
    }

    private static double diagonal(AABB bounds) {
        double dx = bounds.getXsize();
        double dy = bounds.getYsize();
        double dz = bounds.getZsize();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static final class Session {

        private final ResourceKey<Level> dimension;
        private final BlockPos controllerPos;
        private final MultiblockControllerBlock<?> machine;
        private final long openedAt;

        private Direction facing;
        private StructureDiagnostic diagnostic = StructureDiagnostic.EMPTY;
        private Map<BlockPos, BlockState> previewStates = Map.of();
        private AABB bounds;
        private long fingerprint;
        private boolean effectiveFormed;
        private long lastChangeAt;
        private long closingStarted = -1L;
        private long formedFlashAt = -1L;
        private long lastFrameAt = -1L;
        private float smoothedCompletion;
        private boolean forceRefresh;
        private boolean meshDirty = true;
        private GhostPreviewMesh mesh = GhostPreviewMesh.EMPTY;

        private Session(
                ResourceKey<Level> dimension,
                BlockPos controllerPos,
                MultiblockControllerBlock<?> machine,
                Direction facing,
                long now) {
            this.dimension = dimension;
            this.controllerPos = controllerPos;
            this.machine = machine;
            this.facing = facing;
            this.bounds = new AABB(controllerPos);
            this.openedAt = now;
            this.lastChangeAt = now;
        }

        private boolean evaluate(ClientLevel level, BlockState controllerState, long now, boolean initial) {
            Direction nextFacing = controllerState.getValue(MultiblockControllerBlock.FACING);
            AbstractStructureFacade facade = machine.definition().structure();
            StructureDiagnostic nextDiag =
                    facade.pattern().diagnose(level, controllerPos, nextFacing, Direction.UP, facade.maxRepeatSlices());
            boolean nextFormed = nextDiag.formed()
                    || (controllerState.getValue(MultiblockControllerBlock.FORMED) && nextDiag.unloadedCount() > 0);
            long nextFingerprint = computeFingerprint(level, nextFacing, nextFormed, nextDiag);

            if (!initial && nextFingerprint == fingerprint) {
                return false;
            }
            boolean becameFormed = !initial && !effectiveFormed && nextFormed;
            boolean layoutChanged = initial
                    || nextFacing != facing
                    || nextDiag.mirror() != diagnostic.mirror()
                    || nextDiag.repeatSlices() != diagnostic.repeatSlices()
                    || previewStates.isEmpty();

            facing = nextFacing;
            diagnostic = nextDiag;
            effectiveFormed = nextFormed;
            fingerprint = nextFingerprint;
            lastChangeAt = now;
            if (initial) {
                smoothedCompletion = nextFormed ? 1.0F : nextDiag.completionRatio();
            } else if (becameFormed) {
                formedFlashAt = now;
            }
            if (layoutChanged) {
                rebuildPreviewStates();
            }
            meshDirty = true;
            return becameFormed;
        }

        private void rebuildPreviewStates() {
            List<StructureDiagnostic.CellDiagnostic> cells = diagnostic.cells();
            List<BlockPos> positions = new ArrayList<>(cells.size());
            for (StructureDiagnostic.CellDiagnostic cell : cells) {
                positions.add(cell.pos());
            }
            bounds = MultiblockPreviewLayout.computeBounds(positions);
            StructureOrientation orientation = new StructureOrientation(facing, Direction.UP, diagnostic.mirror());
            Map<BlockPos, BlockState> states = new LinkedHashMap<>(cells.size() * 4 / 3 + 1);
            for (StructureDiagnostic.CellDiagnostic cell : cells) {
                Block block = cell.expectedBlock();
                if (block != null) {
                    states.put(
                            cell.pos(),
                            MultiblockPreviewLayout.stateFor(
                                    cell.pos(), controllerPos, bounds, cell.predicate(), block, facing, orientation));
                }
            }
            MultiblockPreviewLayout.applyShapes(states, bounds, FilterPressPlateBlock::connectedShape);
            previewStates = states;
        }

        private void rebuildMesh(ClientLevel level) {
            meshDirty = false;
            mesh.close();
            if (effectiveFormed) {
                mesh = GhostPreviewMesh.EMPTY;
            } else {
                mesh = GhostPreviewMesh.bake(level, controllerPos, diagnostic, previewStates);
            }
        }

        private void dispose() {
            mesh.close();
            mesh = GhostPreviewMesh.EMPTY;
        }

        private static long computeFingerprint(
                ClientLevel level, Direction facing, boolean effectiveFormed, StructureDiagnostic diagnostic) {
            long hash = 1469598103934665603L;
            hash = mix(hash, facing.ordinal());
            hash = mix(hash, effectiveFormed ? 1 : 0);
            hash = mix(hash, diagnostic.repeatSlices());
            hash = mix(hash, diagnostic.mirror().ordinal());
            hash = mix(hash, diagnostic.matchedCells());
            hash = mix(hash, diagnostic.missingCount());
            hash = mix(hash, diagnostic.wrongBlockCount());
            hash = mix(hash, diagnostic.wrongOrientationCount());
            hash = mix(hash, diagnostic.pipeDisconnectedCount());
            hash = mix(hash, diagnostic.maxCountExceededCount());
            hash = mix(hash, diagnostic.moduleConflictCount());
            hash = mix(hash, diagnostic.unloadedCount());
            BlockPos.MutableBlockPos neighborCursor = new BlockPos.MutableBlockPos();
            for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
                hash = mix(hash, cell.status().ordinal());
                hash = mix(hash, Block.getId(cell.actualState()));
                if (cell.status() == StructureDiagnostic.CellStatus.MISSING) {
                    BlockPos pos = cell.pos();
                    for (Direction dir : DIRECTIONS) {
                        neighborCursor.setWithOffset(pos, dir);
                        if (level.isLoaded(neighborCursor)) {
                            hash = mix(hash, Block.getId(level.getBlockState(neighborCursor)));
                        }
                    }
                }
            }
            return hash;
        }

        private static long mix(long hash, long value) {
            return (hash ^ value) * 1099511628211L;
        }
    }
}
