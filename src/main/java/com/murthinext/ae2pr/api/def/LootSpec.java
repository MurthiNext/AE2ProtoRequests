package com.murthinext.ae2pr.api.def;

import java.util.function.Supplier;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

/**
 * 方块掉落表声明：默认掉自己，矿表、精准采集与自定义表由 datagen 展开。
 */
public sealed interface LootSpec {

    static LootSpec self() {
        return new Self();
    }

    static LootSpec none() {
        return new None();
    }

    static LootSpec ore(Supplier<? extends ItemLike> drop) {
        return new Ore(drop);
    }

    static LootSpec copperOre() {
        return new CopperOre();
    }

    static LootSpec lapisOre() {
        return new LapisOre();
    }

    static LootSpec silkTouch(Supplier<? extends ItemLike> drop) {
        return new SilkTouch(drop);
    }

    static LootSpec silkTouchFortune(Supplier<? extends ItemLike> drop, int count) {
        return new SilkTouchFortune(drop, count);
    }

    static LootSpec single(Supplier<? extends ItemLike> drop) {
        return new Single(drop);
    }

    static LootSpec budding(Supplier<? extends Block> fallback) {
        return new Budding(fallback);
    }

    static LootSpec custom() {
        return new Custom();
    }

    record Self() implements LootSpec {}

    record None() implements LootSpec {}

    record Ore(Supplier<? extends ItemLike> drop) implements LootSpec {}

    record CopperOre() implements LootSpec {}

    record LapisOre() implements LootSpec {}

    record SilkTouch(Supplier<? extends ItemLike> drop) implements LootSpec {}

    record SilkTouchFortune(Supplier<? extends ItemLike> drop, int count) implements LootSpec {

        public SilkTouchFortune {
            if (count < 1) {
                throw new IllegalArgumentException("Silk touch fortune count must be positive");
            }
        }
    }

    record Budding(Supplier<? extends Block> fallback) implements LootSpec {}

    record Single(Supplier<? extends ItemLike> drop) implements LootSpec {}

    record Custom() implements LootSpec {}
}
