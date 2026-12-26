package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import com.murthinext.ae2pr.item.proto_terminal.story.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.ProgressStore;
import java.util.function.Predicate;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

final class BuiltinStoryFunctions {

    private BuiltinStoryFunctions() {}

    static void registerAll() {
        // 客户端实时状态（同时附带服务端求值器，供后台节点锁存直接评估）
        StoryFunctions.registerClient(
                "player_name",
                0,
                true,
                "?",
                (context, args) -> context.playerName(),
                (player, args) -> player.getGameProfile().getName());
        StoryFunctions.registerClient(
                "player_health",
                0,
                true,
                0.0F,
                (context, args) -> {
                    Player player = context.player();
                    return player == null ? 0.0F : player.getHealth();
                },
                (player, args) -> player.getHealth());
        StoryFunctions.registerClient(
                "player_max_health",
                0,
                true,
                20.0F,
                (context, args) -> {
                    Player player = context.player();
                    return player == null ? 20.0F : player.getMaxHealth();
                },
                (player, args) -> player.getMaxHealth());
        StoryFunctions.registerClient(
                "player_exp_level",
                0,
                true,
                0,
                (context, args) -> {
                    Player player = context.player();
                    return player == null ? 0 : player.experienceLevel;
                },
                (player, args) -> player.experienceLevel);
        StoryFunctions.registerClient(
                "player_dimension",
                0,
                true,
                "minecraft:overworld",
                (context, args) -> {
                    Level level = context.level();
                    return level == null ? "" : level.dimension().location().toString();
                },
                (player, args) -> player.level().dimension().location().toString());
        StoryFunctions.registerClient(
                "player_biome",
                0,
                true,
                "",
                (context, args) -> biomeOf(context.player(), context.level()),
                (player, args) -> biomeOf(player, player.level()));
        StoryFunctions.registerClient(
                "player_y",
                0,
                true,
                0,
                (context, args) -> {
                    Player player = context.player();
                    return player == null ? 0 : player.getBlockY();
                },
                (player, args) -> player.getBlockY());
        StoryFunctions.registerClient(
                "world_day",
                0,
                true,
                0,
                (context, args) -> {
                    Level level = context.level();
                    return level == null ? 0 : (int) (level.getDayTime() / 24000L);
                },
                (player, args) -> (int) (player.level().getDayTime() / 24000L));
        StoryFunctions.registerClient(
                "world_time",
                0,
                true,
                0,
                (context, args) -> {
                    Level level = context.level();
                    return level == null ? 0 : (int) (level.getDayTime() % 24000L);
                },
                (player, args) -> (int) (player.level().getDayTime() % 24000L));
        StoryFunctions.registerClient(
                "is_day",
                0,
                true,
                true,
                (context, args) -> {
                    Level level = context.level();
                    return level != null && level.isDay();
                },
                (player, args) -> player.level().isDay());
        StoryFunctions.registerClient(
                "is_raining",
                0,
                true,
                false,
                (context, args) -> {
                    Level level = context.level();
                    return level != null && level.isRaining();
                },
                (player, args) -> player.level().isRaining());
        StoryFunctions.registerClient(
                "story_completed",
                1,
                true,
                false,
                (context, args) -> context.isCompleted(args.stringAt(0)),
                BuiltinStoryFunctions::storyCompleted);
        StoryFunctions.registerClient("random_int", 2, false, 0, (context, args) -> {
            int min = args.intAt(0);
            int max = args.intAt(1);
            if (max <= min) {
                return min;
            }
            long span = (long) max - (long) min + 1L;
            if (span > Integer.MAX_VALUE) {
                return min;
            }
            return min + context.random().nextInt((int) span);
        });

        // 服务端权威 + 客户端兜底
        StoryFunctions.registerHybrid(
                "item_count",
                1,
                true,
                0,
                (player, args) -> countItem(player, args.stringAt(0)),
                (context, args) -> countItem(context.player(), args.stringAt(0)));
        StoryFunctions.registerHybrid(
                "has_item",
                2,
                true,
                false,
                (player, args) -> countItem(player, args.stringAt(0)) >= Math.max(1, args.intAt(1)),
                (context, args) -> countItem(context.player(), args.stringAt(0)) >= Math.max(1, args.intAt(1)));
        StoryFunctions.registerHybrid(
                "tag_item_count",
                1,
                true,
                0,
                (player, args) -> countTag(player, args.stringAt(0)),
                (context, args) -> countTag(context.player(), args.stringAt(0)));

        // 纯服务端权威状态
        StoryFunctions.registerServer("has_advancement", 1, true, false, BuiltinStoryFunctions::hasAdvancement);
        StoryFunctions.registerServer("stat_mined", 1, true, 0, BuiltinStoryFunctions::statMined);
        StoryFunctions.registerServer("stat_killed", 1, true, 0, BuiltinStoryFunctions::statKilled);
        StoryFunctions.registerServer("stat_custom", 1, true, 0, BuiltinStoryFunctions::statCustom);
        StoryFunctions.registerServer("play_time_minutes", 0, true, 0, BuiltinStoryFunctions::playTimeMinutes);
        StoryFunctions.registerServer(
                "server_difficulty",
                0,
                true,
                "normal",
                (player, args) -> player.serverLevel().getDifficulty().getKey());
    }

    private static String biomeOf(Player player, Level level) {
        if (player == null || level == null) {
            return "";
        }
        return level.getBiome(player.blockPosition())
                .unwrapKey()
                .map(key -> key.location().toString())
                .orElse("");
    }

    private static boolean storyCompleted(ServerPlayer player, StoryArgs args) {
        Progress progress = ProgressStore.get(player.server).get(player.getUUID());
        Progress.NodeProgress node = progress.nodes.get(args.stringAt(0));
        return node != null && node.finished;
    }

    private static int countItem(Player player, String itemId) {
        if (player == null) {
            return 0;
        }
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return 0;
        }
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item == null) {
            return 0;
        }
        int total = 0;
        total += sumMatching(player.getInventory().items, stack -> stack.is(item));
        total += sumMatching(player.getInventory().armor, stack -> stack.is(item));
        total += sumMatching(player.getInventory().offhand, stack -> stack.is(item));
        return total;
    }

    private static int countTag(Player player, String tagId) {
        if (player == null) {
            return 0;
        }
        ResourceLocation id = ResourceLocation.tryParse(tagId);
        if (id == null) {
            return 0;
        }
        TagKey<Item> tag = TagKey.create(Registries.ITEM, id);
        int total = 0;
        total += sumMatching(player.getInventory().items, stack -> stack.is(tag));
        total += sumMatching(player.getInventory().armor, stack -> stack.is(tag));
        total += sumMatching(player.getInventory().offhand, stack -> stack.is(tag));
        return total;
    }

    private static int sumMatching(Iterable<ItemStack> stacks, Predicate<ItemStack> predicate) {
        int total = 0;
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && predicate.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static boolean hasAdvancement(ServerPlayer player, StoryArgs args) {
        ResourceLocation id = ResourceLocation.tryParse(args.stringAt(0));
        if (id == null) {
            return false;
        }
        Advancement advancement = player.server.getAdvancements().getAdvancement(id);
        return advancement != null
                && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static int statMined(ServerPlayer player, StoryArgs args) {
        ResourceLocation id = ResourceLocation.tryParse(args.stringAt(0));
        if (id == null) {
            return 0;
        }
        Block block = ForgeRegistries.BLOCKS.getValue(id);
        return block == null ? 0 : player.getStats().getValue(Stats.BLOCK_MINED.get(block));
    }

    private static int statKilled(ServerPlayer player, StoryArgs args) {
        ResourceLocation id = ResourceLocation.tryParse(args.stringAt(0));
        if (id == null) {
            return 0;
        }
        EntityType<?> entity = ForgeRegistries.ENTITY_TYPES.getValue(id);
        return entity == null ? 0 : player.getStats().getValue(Stats.ENTITY_KILLED.get(entity));
    }

    private static int statCustom(ServerPlayer player, StoryArgs args) {
        ResourceLocation id = ResourceLocation.tryParse(args.stringAt(0));
        if (id == null || !BuiltInRegistries.CUSTOM_STAT.containsKey(id)) {
            return 0;
        }
        ResourceLocation stat = BuiltInRegistries.CUSTOM_STAT.get(id);
        return stat == null ? 0 : player.getStats().getValue(Stats.CUSTOM.get(stat));
    }

    private static int playTimeMinutes(ServerPlayer player, StoryArgs args) {
        int ticks = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        return ticks / (20 * 60);
    }
}
