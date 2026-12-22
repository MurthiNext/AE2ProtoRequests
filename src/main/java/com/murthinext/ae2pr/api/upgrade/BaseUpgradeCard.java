package com.murthinext.ae2pr.api.upgrade;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.level.ItemLike;

public interface BaseUpgradeCard {

    BaseUpgradeDefinition baseDefinition();

    final class Registry {
        private static final List<ItemLike> CARDS = new CopyOnWriteArrayList<>();

        private Registry() {}

        public static void register(ItemLike card) {
            if (!CARDS.contains(card)) {
                CARDS.add(card);
            }
        }

        public static List<ItemLike> all() {
            return Collections.unmodifiableList(CARDS);
        }
    }
}
