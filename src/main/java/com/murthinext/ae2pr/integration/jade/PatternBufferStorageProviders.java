package com.murthinext.ae2pr.integration.jade;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferBlockEntity;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import snownee.jade.addon.universal.FluidStorageProvider;
import snownee.jade.addon.universal.ItemStorageProvider;
import snownee.jade.api.Accessor;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ItemView;
import snownee.jade.api.view.ViewGroup;

final class PatternBufferStorageProviders {

    private static final BigInteger MAX_ITEM_COUNT = BigInteger.valueOf(Integer.MAX_VALUE);
    private static final BigInteger MAX_FLUID_AMOUNT = BigInteger.valueOf(Long.MAX_VALUE);

    private PatternBufferStorageProviders() {}

    static final class Items
            implements IServerExtensionProvider<MEPatternBufferBlockEntity, ItemStack>,
                    IClientExtensionProvider<ItemStack, ItemView> {

        static final ResourceLocation UID = Ids.of("me_pattern_buffer_items");

        @Override
        public List<ViewGroup<ItemStack>> getGroups(
                ServerPlayer player,
                ServerLevel level,
                MEPatternBufferBlockEntity buffer,
                boolean showDetails) {
            List<ItemStack> stacks = new ArrayList<>();
            for (Map.Entry<AEKey, BigInteger> entry : buffer.storedContents().entrySet()) {
                if (!(entry.getKey() instanceof AEItemKey item)) {
                    continue;
                }
                BigInteger amount = entry.getValue();
                if (amount.signum() <= 0) {
                    continue;
                }
                ItemStack stack = item.toStack();
                stack.setCount(amount.min(MAX_ITEM_COUNT).intValue());
                stacks.add(stack);
            }
            return stacks.isEmpty() ? Collections.emptyList() : List.of(new ViewGroup<>(stacks));
        }

        @Override
        public List<ClientViewGroup<ItemView>> getClientGroups(
                Accessor<?> accessor, List<ViewGroup<ItemStack>> groups) {
            return ItemStorageProvider.INSTANCE.getClientGroups(accessor, groups);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    static final class Fluids
            implements IServerExtensionProvider<MEPatternBufferBlockEntity, CompoundTag>,
                    IClientExtensionProvider<CompoundTag, FluidView> {

        static final ResourceLocation UID = Ids.of("me_pattern_buffer_fluids");

        @Override
        public List<ViewGroup<CompoundTag>> getGroups(
                ServerPlayer player,
                ServerLevel level,
                MEPatternBufferBlockEntity buffer,
                boolean showDetails) {
            List<CompoundTag> views = new ArrayList<>();
            for (Map.Entry<AEKey, BigInteger> entry : buffer.storedContents().entrySet()) {
                if (!(entry.getKey() instanceof AEFluidKey fluid)) {
                    continue;
                }
                BigInteger amount = entry.getValue();
                if (amount.signum() <= 0) {
                    continue;
                }
                long clamped = amount.min(MAX_FLUID_AMOUNT).longValueExact();
                views.add(FluidView.writeDefault(
                        JadeFluidObject.of(fluid.getFluid(), clamped, fluid.getTag()), clamped));
            }
            return views.isEmpty() ? Collections.emptyList() : List.of(new ViewGroup<>(views));
        }

        @Override
        public List<ClientViewGroup<FluidView>> getClientGroups(
                Accessor<?> accessor, List<ViewGroup<CompoundTag>> groups) {
            return FluidStorageProvider.INSTANCE.getClientGroups(accessor, groups);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
