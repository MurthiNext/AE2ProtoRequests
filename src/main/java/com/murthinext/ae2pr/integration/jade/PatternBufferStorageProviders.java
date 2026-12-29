package com.murthinext.ae2pr.integration.jade;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferMirrorBlockEntity;
import com.murthinext.ae2pr.block.machine_part.PatternBufferLink;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import snownee.jade.addon.universal.FluidStorageProvider;
import snownee.jade.addon.universal.ItemStorageProvider;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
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
            implements IServerExtensionProvider<AbstractPatternBufferBlockEntity, ItemStack>,
                    IClientExtensionProvider<ItemStack, ItemView> {

        static final ResourceLocation UID = Ids.of("me_pattern_buffer_items");

        @Override
        public List<ViewGroup<ItemStack>> getGroups(
                ServerPlayer player, ServerLevel level, AbstractPatternBufferBlockEntity buffer, boolean showDetails) {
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
            implements IServerExtensionProvider<AbstractPatternBufferBlockEntity, CompoundTag>,
                    IClientExtensionProvider<CompoundTag, FluidView> {

        static final ResourceLocation UID = Ids.of("me_pattern_buffer_fluids");

        @Override
        public List<ViewGroup<CompoundTag>> getGroups(
                ServerPlayer player, ServerLevel level, AbstractPatternBufferBlockEntity buffer, boolean showDetails) {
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
                views.add(
                        FluidView.writeDefault(JadeFluidObject.of(fluid.getFluid(), clamped, fluid.getTag()), clamped));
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

    static final class MirrorInfo implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {

        static final ResourceLocation UID = Ids.of("me_pattern_buffer_mirror");

        private static final String KEY_BOUND = "bound";
        private static final String KEY_DIM = "dim";
        private static final String KEY_POS = "pos";
        private static final String KEY_MASTER_LOADED = "masterLoaded";
        private static final String KEY_ONLINE = "online";

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof MEPatternBufferMirrorBlockEntity mirror)) {
                return;
            }
            GlobalPos master = mirror.boundMasterPos();
            data.putBoolean(KEY_BOUND, master != null);
            if (master != null) {
                data.putString(KEY_DIM, master.dimension().location().toString());
                data.putLong(KEY_POS, master.pos().asLong());
                data.putBoolean(KEY_MASTER_LOADED, mirror.isMasterLoaded());
                data.putBoolean(KEY_ONLINE, mirror.isMirrorOnline());
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(KEY_BOUND)) {
                return;
            }
            if (!data.getBoolean(KEY_BOUND)) {
                tooltip.add(Component.translatable("gui.ae2pr.me_pattern_buffer_mirror.unbound")
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            ResourceLocation dimId = ResourceLocation.tryParse(data.getString(KEY_DIM));
            if (dimId == null) {
                return;
            }
            ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dimId);
            GlobalPos master = GlobalPos.of(dimension, BlockPos.of(data.getLong(KEY_POS)));
            tooltip.add(
                    PatternBufferLink.formatTarget(master, accessor.getLevel().dimension())
                            .copy()
                            .withStyle(ChatFormatting.AQUA));
            if (!data.getBoolean(KEY_MASTER_LOADED)) {
                tooltip.add(Component.translatable("gui.ae2pr.me_pattern_buffer_mirror.master_unloaded")
                        .withStyle(ChatFormatting.GRAY));
            } else {
                boolean online = data.getBoolean(KEY_ONLINE);
                tooltip.add(Component.translatable(
                                online ? "gui.ae2pr.me_pattern_buffer.online" : "gui.ae2pr.me_pattern_buffer.offline")
                        .withStyle(online ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
