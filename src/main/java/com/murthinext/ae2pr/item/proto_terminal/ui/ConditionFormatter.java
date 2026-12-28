package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Condition;
import com.murthinext.ae2pr.item.proto_terminal.story.model.InventoryRequirement;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.registries.ForgeRegistries;

// 将剧情节点解锁条件格式化为未解锁提示文案
@OnlyIn(Dist.CLIENT)
final class ConditionFormatter {

    private ConditionFormatter() {}

    static List<String> unlockTip(StoryTree story, StoryTree.Node node) {
        if (node.tip() != null) {
            String text = node.tip().getString();
            if (!text.isBlank()) {
                return List.of(text);
            }
        }
        return List.of(label("locked.requires").getString(), describe(story, node.availableWhen()));
    }

    private static String describe(StoryTree story, Condition condition) {
        if (condition instanceof Condition.Group group) {
            String separator = label(group.all() ? "locked.and" : "locked.or").getString();
            return String.join(
                    separator,
                    group.conditions().stream()
                            .map(child -> "(" + describe(story, child) + ")")
                            .toList());
        }
        if (condition instanceof Condition.Not not) {
            return Component.translatable("gui.ae2pr.proto_terminal.locked.not", describe(story, not.condition()))
                    .getString();
        }
        if (condition instanceof Condition.Completed completed) {
            String name = story.nodes().stream()
                    .filter(candidate -> candidate.id().equals(completed.id()))
                    .map(candidate -> candidate.title().getString())
                    .findFirst()
                    .orElse(completed.id());
            return Component.translatable("gui.ae2pr.proto_terminal.locked.completed", name)
                    .getString();
        }
        if (condition instanceof Condition.Variable variable) {
            return variable.name() + " " + operatorSymbol(variable.operator()) + " " + variable.expected();
        }
        if (condition instanceof Condition.Function function) {
            return function.call().name() + " " + operatorSymbol(function.operator()) + " " + function.expected();
        }
        if (condition instanceof Condition.Inventory inventory) {
            InventoryRequirement requirement = InventoryRequirement.parse(inventory.key());
            return Component.translatable(
                            "gui.ae2pr.proto_terminal.locked.condition",
                            itemOrTagName(requirement),
                            AmountText.exact(requirement.count()))
                    .getString();
        }
        return label("locked.requires").getString();
    }

    private static String operatorSymbol(String operator) {
        return switch (operator) {
            case "at_least" -> "≥";
            case "at_most" -> "≤";
            default -> "=";
        };
    }

    private static Component itemOrTagName(InventoryRequirement requirement) {
        if (requirement.tag()) {
            return Component.translatable(
                    "gui.ae2pr.proto_terminal.locked.tag", requirement.id().toString());
        }
        Item item = ForgeRegistries.ITEMS.getValue(requirement.id());
        return item == null ? Component.literal(requirement.id().toString()) : new ItemStack(item).getHoverName();
    }

    private static Component label(String suffix) {
        return Component.translatable("gui.ae2pr.proto_terminal." + suffix);
    }
}
