package com.murthinext.ae2pr.item.upgrade;

import appeng.util.InteractionUtil;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.text.Voltage;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeCard;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeDefinition;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeHost;
import com.murthinext.ae2pr.api.util.StackUtils;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

public class BaseUpgradeCardItem extends Item implements BaseUpgradeCard {
    private final BaseUpgradeDefinition definition;

    public BaseUpgradeCardItem(Properties properties, BaseUpgradeDefinition definition) {
        super(properties);
        this.definition = definition;
    }

    @Override
    public BaseUpgradeDefinition baseDefinition() {
        return definition;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Voltage.name(getDescriptionId(stack));
    }

    @Override
    public Component getDescription() {
        return Voltage.name(getDescriptionId());
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !InteractionUtil.isInAlternateUseMode(player)) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockEntity entity = level.getBlockEntity(context.getClickedPos());
        if (!(entity instanceof BaseUpgradeHost host)) {
            return InteractionResult.PASS;
        }
        IItemHandler handler = host.getBaseUpgrade();
        if (handler.getSlots() <= 0 || !handler.getStackInSlot(0).isEmpty()) {
            return InteractionResult.PASS;
        }
        ItemStack single = StackUtils.singleCopy(stack);
        if (!handler.insertItem(0, single, true).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            handler.insertItem(0, single, false);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.ae2pr.base_upgrade.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(
                        "tooltip.ae2pr.base_upgrade.parallel", AmountText.exact(definition.parallelBase()))
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(
                        "tooltip.ae2pr.base_upgrade.speed", AmountText.stat(definition.speedBase()) + "×")
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(
                        "tooltip.ae2pr.base_upgrade.energy", AmountText.stat(definition.energyBase()) + "×")
                .withStyle(ChatFormatting.GREEN));
        super.appendHoverText(stack, level, lines, flag);
    }
}
