package com.murthinext.ae2pr.api.machine.multiblock.port;

import appeng.api.stacks.AEKey;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

public interface MachinePart {

    BlockPos getPartPos();

    @Nullable
    ItemPart items();

    @Nullable
    FluidPart fluids();

    @Nullable
    NetworkPart network();

    @Nullable
    default DataLinkPart dataLink() {
        return null;
    }

    @Nullable
    default ChannelRequest channelRequest() {
        return null;
    }

    @Nullable
    default PatternPart patternBuffer() {
        return null;
    }

    boolean isRecipeIsolated();

    default boolean canAttachController(ControllerHost controller) {
        return true;
    }

    default void attachController(ControllerHost controller) {}

    default void detachController(ControllerHost controller) {}

    interface ItemPart {

        BlockPos getPartPos();

        IItemHandlerModifiable storage();

        int slotCount();

        boolean isOutput();

        boolean isRecipeIsolated();

        default boolean respectsMaxStackSize() {
            return false;
        }

        default int slotLimit(int slot, ItemStack stack) {
            int limit = storage().getSlotLimit(slot);
            return respectsMaxStackSize() ? Math.min(limit, stack.getMaxStackSize()) : limit;
        }

        default void beginBatch() {}

        default void endBatch(boolean changed) {}

        default long contentRevision() {
            return 0L;
        }

        default void flushAutoTransfer() {}
    }

    interface FluidPart {

        BlockPos getPartPos();

        int tankCount();

        FluidTank tank(int index);

        boolean isOutput();

        boolean isRecipeIsolated();

        void markChanged();

        default void beginBatch() {}

        default long contentRevision() {
            return 0L;
        }

        default void flushAutoTransfer() {}
    }

    interface NetworkPart {

        void updateController(ControllerHost controller);

        void detachController(ControllerHost controller);

        ChannelStatus getChannelStatus(ControllerHost controller);

        boolean isNetworkConnected(ControllerHost controller);

        double extractAEPower(ControllerHost controller, double amount, boolean simulate);

        double getAvailableAEPower(ControllerHost controller);

        long insertProduct(ControllerHost controller, AEKey key, long amount);

        boolean isHatchRemoved();
    }

    interface DataLinkPart {

        BlockPos getPartPos();

        void bindController(ControllerHost controller, @Nullable NetworkPart hostNetwork);

        void unbindController(ControllerHost controller);

        List<ControllerHost> discoverLinkedControllers(ControllerHost host);

        NetworkPart asSlaveNetworkPart();
    }

    interface PatternPart {

        List<BufferedPattern> bufferedPatterns(ControllerHost host);

        default long contentRevision() {
            return 0L;
        }
    }

    interface BufferedPattern {

        boolean matchesOutputs(MultiblockRecipe recipe);

        boolean consume(MultiblockRecipe recipe, int parallel, boolean simulate);

        default int maxParallel(MultiblockRecipe recipe, int maximum) {
            int low = 0;
            int high = Math.max(0, maximum);
            while (low < high) {
                int middle = low + (int) (((long) high - low + 1) / 2);
                if (consume(recipe, middle, true)) {
                    low = middle;
                } else {
                    high = middle - 1;
                }
            }
            return low;
        }
    }
}
