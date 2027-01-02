package com.murthinext.ae2pr.api.mining;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public record MiningOutcome(
        ActionType action,
        List<ItemStack> drops,
        boolean shouldBreak,
        int enrichmentMultiplier,
        @Nullable ResourceLocation sampledOreId) {

    public enum ActionType {
        PASS_THROUGH,
        STOP_UNBREAKABLE,
        ENRICHED_ORE,
        SEMI_VOID_ORE,
        SEMI_VOID_SELF,
        CLEAR_OBSTACLE
    }

    public MiningOutcome {
        drops = List.copyOf(drops);
    }

    public static MiningOutcome passThrough() {
        return new MiningOutcome(ActionType.PASS_THROUGH, List.of(), false, 0, null);
    }

    public static MiningOutcome stopUnbreakable() {
        return new MiningOutcome(ActionType.STOP_UNBREAKABLE, List.of(), false, 0, null);
    }
}
