package com.murthinext.ae2pr.device.energy_cell;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.block.AEBaseBlockItem;
import appeng.core.localization.Tooltips;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

public class StableAppliedEnergyCellBlockItem extends AEBaseBlockItem implements IAEItemPowerStorage {

    private static final double EPS = 0.001;

    public StableAppliedEnergyCellBlockItem(Block block, Item.Properties props) {
        super(block, props);
    }

    public static boolean isOverloaded(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null
                && tag.getDouble(StableAppliedEnergyCellBlockEntity.TAG_POWER)
                        > StableAppliedEnergyCellBlock.STANDARD_CAPACITY + EPS;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void addCheckedInformation(
            ItemStack stack, Level level, List<Component> lines, TooltipFlag advancedTooltips) {
        double current = getAECurrentPower(stack);
        double max = StableAppliedEnergyCellBlock.STANDARD_CAPACITY;
        lines.add(Tooltips.energyStorageComponent(current, max));
        if (current > max + EPS) {
            lines.add(Component.translatable("tooltip.ae2pr.stable_applied_energy_cell.overloaded")
                    .withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public double injectAEPower(ItemStack stack, double amount, Actionable mode) {
        double current = getAECurrentPower(stack);
        double max = getAEMaxPower(stack);
        double required = Math.max(0.0, max - current);
        double overflow = Math.max(0.0, Math.min(amount - required, amount));
        if (mode == Actionable.MODULATE && required > 0.0) {
            double toAdd = Math.min(required, amount);
            setInternalPower(stack, current + toAdd);
        }
        return overflow;
    }

    @Override
    public double extractAEPower(ItemStack stack, double amount, Actionable mode) {
        double current = getAECurrentPower(stack);
        double fulfillable = Math.min(amount, current);
        if (mode == Actionable.MODULATE && fulfillable > 0.0) {
            setInternalPower(stack, current - fulfillable);
        }
        return fulfillable;
    }

    @Override
    public double getAEMaxPower(ItemStack stack) {
        return StableAppliedEnergyCellBlock.STANDARD_CAPACITY;
    }

    @Override
    public double getAECurrentPower(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0.0 : tag.getDouble(StableAppliedEnergyCellBlockEntity.TAG_POWER);
    }

    @Override
    public AccessRestriction getPowerFlow(ItemStack stack) {
        return isOverloaded(stack) ? AccessRestriction.NO_ACCESS : AccessRestriction.WRITE;
    }

    @Override
    public double getChargeRate(ItemStack stack) {
        return StableAppliedEnergyCellBlock.CHARGE_RATE;
    }

    private static void setInternalPower(ItemStack stack, double amt) {
        if (amt <= EPS) {
            CompoundTag tag = stack.getTag();
            if (tag != null) {
                tag.remove(StableAppliedEnergyCellBlockEntity.TAG_POWER);
                tag.remove(StableAppliedEnergyCellBlockEntity.TAG_MAX_POWER);
            }
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        tag.putDouble(StableAppliedEnergyCellBlockEntity.TAG_POWER, amt);
        tag.putDouble(StableAppliedEnergyCellBlockEntity.TAG_MAX_POWER, StableAppliedEnergyCellBlock.STANDARD_CAPACITY);
    }
}
