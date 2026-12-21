package com.murthinext.ae2pr.device.computation_controller;

import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridVisitor;
import com.murthinext.ae2pr.api.computation.ComputationControllerState;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class ComputationControllerValidator implements IGridVisitor {

    static final int MAX_SIZE = 7;

    record ValidationResult(ComputationControllerState state, int sizeX, int sizeY, int sizeZ) {
        static final ValidationResult EMPTY = new ValidationResult(ComputationControllerState.NO_CONTROLLER, 0, 0, 0);
        static final ValidationResult CONFLICTED = new ValidationResult(ComputationControllerState.CONFLICTED, 0, 0, 0);
    }

    private boolean valid = true;
    private int found;
    private int minX;
    private int minY;
    private int minZ;
    private int maxX;
    private int maxY;
    private int maxZ;

    private ComputationControllerValidator(BlockPos pos) {
        this.minX = pos.getX();
        this.maxX = pos.getX();
        this.minY = pos.getY();
        this.maxY = pos.getY();
        this.minZ = pos.getZ();
        this.maxZ = pos.getZ();
    }

    static ValidationResult validate(Collection<ComputationControllerBlockEntity> controllers) {
        if (controllers.isEmpty()) {
            return ValidationResult.EMPTY;
        }

        ComputationControllerBlockEntity first = controllers.iterator().next();
        IGridNode startNode = first.getGridNode();
        if (startNode == null) {
            return ValidationResult.CONFLICTED;
        }

        ComputationControllerValidator validator = new ComputationControllerValidator(first.getBlockPos());
        startNode.beginVisit(validator);

        if (!validator.valid || validator.found != controllers.size() || hasCross(controllers)) {
            return ValidationResult.CONFLICTED;
        }

        return new ValidationResult(
                ComputationControllerState.ONLINE,
                validator.maxX - validator.minX + 1,
                validator.maxY - validator.minY + 1,
                validator.maxZ - validator.minZ + 1);
    }

    @Override
    public boolean visitNode(IGridNode node) {
        if (valid && node.getOwner() instanceof ComputationControllerBlockEntity controller) {
            BlockPos pos = controller.getBlockPos();
            minX = Math.min(pos.getX(), minX);
            maxX = Math.max(pos.getX(), maxX);
            minY = Math.min(pos.getY(), minY);
            maxY = Math.max(pos.getY(), maxY);
            minZ = Math.min(pos.getZ(), minZ);
            maxZ = Math.max(pos.getZ(), maxZ);

            if (maxX - minX < MAX_SIZE && maxY - minY < MAX_SIZE && maxZ - minZ < MAX_SIZE) {
                found++;
                return true;
            }
            valid = false;
        }
        return false;
    }

    private static boolean hasCross(Collection<ComputationControllerBlockEntity> controllers) {
        Set<BlockPos> positions = new HashSet<>(controllers.size());
        for (ComputationControllerBlockEntity controller : controllers) {
            positions.add(controller.getBlockPos().immutable());
        }

        for (BlockPos pos : positions) {
            boolean northSouth =
                    positions.contains(pos.relative(Direction.NORTH)) && positions.contains(pos.relative(Direction.SOUTH));
            boolean eastWest =
                    positions.contains(pos.relative(Direction.EAST)) && positions.contains(pos.relative(Direction.WEST));
            boolean upDown =
                    positions.contains(pos.relative(Direction.UP)) && positions.contains(pos.relative(Direction.DOWN));

            if ((northSouth ? 1 : 0) + (eastWest ? 1 : 0) + (upDown ? 1 : 0) > 1) {
                return true;
            }
        }
        return false;
    }
}
