package com.murthinext.ae2pr.item.cell.collapsed;

import appeng.api.behaviors.GenericInternalInventory;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.capabilities.Capabilities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import org.jetbrains.annotations.Nullable;

// 内容来源探测
final class Sources {

    private Sources() {}

    static List<Source> of(BlockEntity blockEntity) {
        if (blockEntity instanceof IPartHost partHost) {
            return ofParts(partHost);
        }
        var source = directSource(blockEntity);
        return source == null ? List.of() : List.of(source);
    }

    @Nullable
    static Source of(IPart part) {
        GenericInternalInventory generic =
                part.getCapability(Capabilities.GENERIC_INTERNAL_INV).orElse(null);
        if (generic == null) {
            return null;
        }
        return Source.of(
                BuiltInRegistries.ITEM.getKey(part.getPartItem().asItem()), generic);
    }

    @Nullable
    private static Source directSource(BlockEntity blockEntity) {
        var id = CollapseHandler.idOf(blockEntity);
        GenericInternalInventory generic = blockEntity
                .getCapability(Capabilities.GENERIC_INTERNAL_INV, null)
                .orElse(null);
        if (generic != null) {
            return Source.of(id, generic);
        }
        var handler =
                blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
        return handler == null ? null : Source.of(id, handler);
    }

    private static List<Source> ofParts(IPartHost partHost) {
        var sources = new ArrayList<Source>(Direction.values().length + 1);
        addPart(partHost.getPart(null), sources);
        for (var side : Direction.values()) {
            addPart(partHost.getPart(side), sources);
        }
        return sources;
    }

    private static void addPart(@Nullable IPart part, List<Source> sources) {
        var source = part == null ? null : of(part);
        if (source != null) {
            sources.add(source);
        }
    }
}
