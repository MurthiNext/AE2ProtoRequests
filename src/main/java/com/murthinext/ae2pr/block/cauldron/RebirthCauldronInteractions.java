package com.murthinext.ae2pr.block.cauldron;

import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import java.util.List;
import java.util.Map;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class RebirthCauldronInteractions {

    private static final Map<Item, CauldronInteraction> CAULDRON = CauldronInteraction.newInteractionMap();

    private RebirthCauldronInteractions() {}

    public static Map<Item, CauldronInteraction> interactions() {
        return CAULDRON;
    }

    public static void register() {
        Item bucket = ModMaterials.REBIRTH_CATALYST.fluid().orElseThrow().bucket().get();
        CauldronInteraction fill = (state, level, pos, player, hand, stack) ->
                CauldronInteraction.emptyBucket(
                        level,
                        pos,
                        player,
                        hand,
                        stack,
                        ModBlocks.REBIRTH_CAULDRON.get().defaultBlockState(),
                        SoundEvents.BUCKET_EMPTY);

        CAULDRON.put(Items.BUCKET, (state, level, pos, player, hand, stack) -> CauldronInteraction.fillBucket(
                state,
                level,
                pos,
                player,
                hand,
                stack,
                new ItemStack(bucket),
                currentState -> true,
                SoundEvents.BUCKET_FILL));
        CAULDRON.put(bucket, fill);
        CAULDRON.put(Items.WATER_BUCKET, CauldronInteraction.FILL_WATER);
        CAULDRON.put(Items.LAVA_BUCKET, CauldronInteraction.FILL_LAVA);
        CAULDRON.put(Items.POWDER_SNOW_BUCKET, CauldronInteraction.FILL_POWDER_SNOW);

        for (Map<Item, CauldronInteraction> map : List.of(
                CauldronInteraction.EMPTY,
                CauldronInteraction.WATER,
                CauldronInteraction.LAVA,
                CauldronInteraction.POWDER_SNOW)) {
            map.put(bucket, fill);
        }
    }
}
