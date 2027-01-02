package com.murthinext.ae2pr.api.mining;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record MiningPoolSnapshot(List<Page> pages) {

    public static final MiningPoolSnapshot EMPTY = new MiningPoolSnapshot(List.of());

    public MiningPoolSnapshot {
        pages = List.copyOf(pages);
    }

    public record Page(
            ResourceLocation dimension,
            @Nullable MiningStratum stratum,
            double breakChance,
            double oreChance,
            List<DisplayEntry> entries) {

        public Page {
            entries = List.copyOf(entries);
        }
    }

    public record DisplayEntry(
            ResourceLocation outputItem,
            List<ResourceLocation> sourceBlocks,
            int minY,
            int maxY,
            int peakY,
            double relativeChance,
            boolean biomeBoosted) {

        public DisplayEntry {
            sourceBlocks = List.copyOf(sourceBlocks);
        }
    }

    public void writeToStream(FriendlyByteBuf buffer) {
        buffer.writeVarInt(pages.size());
        for (Page page : pages) {
            buffer.writeResourceLocation(page.dimension());
            buffer.writeBoolean(page.stratum() != null);
            if (page.stratum() != null) {
                buffer.writeUtf(page.stratum().id());
            }
            buffer.writeDouble(page.breakChance());
            buffer.writeDouble(page.oreChance());
            buffer.writeVarInt(page.entries().size());
            for (DisplayEntry entry : page.entries()) {
                buffer.writeResourceLocation(entry.outputItem());
                buffer.writeVarInt(entry.sourceBlocks().size());
                for (ResourceLocation blockId : entry.sourceBlocks()) {
                    buffer.writeResourceLocation(blockId);
                }
                buffer.writeVarInt(entry.minY());
                buffer.writeVarInt(entry.maxY());
                buffer.writeVarInt(entry.peakY());
                buffer.writeDouble(entry.relativeChance());
                buffer.writeBoolean(entry.biomeBoosted());
            }
        }
    }

    public static MiningPoolSnapshot readFromStream(FriendlyByteBuf buffer) {
        int pageCount = buffer.readVarInt();
        List<Page> pages = new ArrayList<>(pageCount);
        for (int i = 0; i < pageCount; i++) {
            ResourceLocation dimension = buffer.readResourceLocation();
            MiningStratum stratum = buffer.readBoolean() ? MiningStratum.byId(buffer.readUtf()) : null;
            double breakChance = buffer.readDouble();
            double oreChance = buffer.readDouble();
            int entryCount = buffer.readVarInt();
            List<DisplayEntry> entries = new ArrayList<>(entryCount);
            for (int j = 0; j < entryCount; j++) {
                ResourceLocation outputItem = buffer.readResourceLocation();
                int sourceCount = buffer.readVarInt();
                List<ResourceLocation> sourceBlocks = new ArrayList<>(sourceCount);
                for (int k = 0; k < sourceCount; k++) {
                    sourceBlocks.add(buffer.readResourceLocation());
                }
                int minY = buffer.readVarInt();
                int maxY = buffer.readVarInt();
                int peakY = buffer.readVarInt();
                double relativeChance = buffer.readDouble();
                boolean biomeBoosted = buffer.readBoolean();
                entries.add(
                        new DisplayEntry(outputItem, sourceBlocks, minY, maxY, peakY, relativeChance, biomeBoosted));
            }
            pages.add(new Page(dimension, stratum, breakChance, oreChance, entries));
        }
        return new MiningPoolSnapshot(pages);
    }
}
