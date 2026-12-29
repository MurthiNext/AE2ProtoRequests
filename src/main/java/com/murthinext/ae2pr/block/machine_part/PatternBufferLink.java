package com.murthinext.ae2pr.block.machine_part;

import appeng.api.implementations.items.IMemoryCard;
import appeng.api.implementations.items.MemoryCardMessages;
import appeng.core.localization.GuiText;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class PatternBufferLink {

    static final String SETTINGS_NAME = "block.ae2pr.me_pattern_buffer";
    private static final String TAG_DIMENSION = "ae2pr_buffer_dim";
    private static final String TAG_POS = "ae2pr_buffer_pos";

    private PatternBufferLink() {}

    static boolean isBlank(IMemoryCard card, ItemStack stack) {
        String name = card.getSettingsName(stack);
        return name == null
                || name.isEmpty()
                || GuiText.Blank.getTranslationKey().equals(name);
    }

    static void saveToCard(IMemoryCard card, ItemStack stack, Player player, GlobalPos target) {
        CompoundTag data = new CompoundTag();
        writeGlobalPos(data, target);
        card.setMemoryCardContents(stack, SETTINGS_NAME, data);
        card.notifyUser(player, MemoryCardMessages.SETTINGS_SAVED);
    }

    @Nullable
    public static GlobalPos readFromCard(IMemoryCard card, ItemStack stack) {
        if (!SETTINGS_NAME.equals(card.getSettingsName(stack))) {
            return null;
        }
        return readGlobalPos(card.getData(stack));
    }

    static void writeGlobalPos(CompoundTag tag, GlobalPos pos) {
        tag.putString(TAG_DIMENSION, pos.dimension().location().toString());
        tag.putLong(TAG_POS, pos.pos().asLong());
    }

    @Nullable
    static GlobalPos readGlobalPos(CompoundTag tag) {
        if (!tag.contains(TAG_DIMENSION, Tag.TAG_STRING) || !tag.contains(TAG_POS, Tag.TAG_LONG)) {
            return null;
        }
        ResourceLocation dimId = ResourceLocation.tryParse(tag.getString(TAG_DIMENSION));
        if (dimId == null) {
            return null;
        }
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dimId);
        return GlobalPos.of(dimension, BlockPos.of(tag.getLong(TAG_POS)));
    }

    static void writeToBuf(FriendlyByteBuf buf, @Nullable GlobalPos pos) {
        buf.writeBoolean(pos != null);
        if (pos != null) {
            buf.writeResourceLocation(pos.dimension().location());
            buf.writeBlockPos(pos.pos());
        }
    }

    @Nullable
    static GlobalPos readFromBuf(FriendlyByteBuf buf) {
        if (!buf.readBoolean()) {
            return null;
        }
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, buf.readResourceLocation());
        return GlobalPos.of(dimension, buf.readBlockPos());
    }

    public static Component formatTarget(GlobalPos pos, @Nullable ResourceKey<Level> viewerDimension) {
        BlockPos blockPos = pos.pos();
        if (viewerDimension != null && viewerDimension.equals(pos.dimension())) {
            return Component.translatable(
                    "gui.ae2pr.me_pattern_buffer_mirror.bound_pos", blockPos.getX(), blockPos.getY(), blockPos.getZ());
        }
        return Component.translatable(
                "gui.ae2pr.me_pattern_buffer_mirror.bound_pos_dim",
                blockPos.getX(),
                blockPos.getY(),
                blockPos.getZ(),
                pos.dimension().location().toString());
    }

    public static Component formatCardTooltip(GlobalPos pos) {
        BlockPos blockPos = pos.pos();
        return Component.translatable(
                        "tooltip.ae2pr.me_pattern_buffer_mirror.card_target",
                        blockPos.getX(),
                        blockPos.getY(),
                        blockPos.getZ(),
                        pos.dimension().location().toString())
                .withStyle(ChatFormatting.GRAY);
    }
}
