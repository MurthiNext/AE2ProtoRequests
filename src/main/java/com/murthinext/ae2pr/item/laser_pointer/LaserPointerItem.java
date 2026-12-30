package com.murthinext.ae2pr.item.laser_pointer;

import appeng.api.config.Actionable;
import appeng.items.tools.powered.powersink.AEBasePoweredItem;
import com.murthinext.ae2pr.api.util.NbtUtils;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.IEventBus;
import org.jetbrains.annotations.Nullable;

public class LaserPointerItem extends AEBasePoweredItem {

    private static final String ACTIVE_TAG = "Active";

    private final LaserPointerSpec spec;

    private LaserPointerItem(Item.Properties props, LaserPointerSpec spec) {
        super(spec::maxPower, props);
        this.spec = spec;
    }

    public static LaserPointerItem normal(Item.Properties props) {
        return new LaserPointerItem(props, LaserPointerSpec.NORMAL);
    }

    public static LaserPointerItem highEnergy(Item.Properties props) {
        return new LaserPointerItem(props, LaserPointerSpec.HIGH_ENERGY);
    }

    public static void registerEvents(IEventBus forgeBus) {
        forgeBus.addListener(LaserBeamLogic::onPlayerLoggedOut);
        forgeBus.addListener(LaserBeamLogic::onServerStopped);
    }

    public static boolean isActive(ItemStack stack) {
        return stack.getItem() instanceof LaserPointerItem && NbtUtils.getBoolean(stack, ACTIVE_TAG, false);
    }

    static void setActive(ItemStack stack, boolean active) {
        NbtUtils.setBooleanOrRemoveDefault(stack, ACTIVE_TAG, active, false);
    }

    LaserPointerSpec spec() {
        return spec;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(LaserPointerClient.createItemExtensions());
    }

    @Override
    public double getChargeRate(ItemStack stack) {
        return spec.chargeRate();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean currentlyActive = isActive(stack);
        if (!currentlyActive && !hasEnoughPower(stack)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide()) {
            boolean nextActive = !currentlyActive;
            setActive(stack, nextActive);
            if (nextActive) {
                extractAEPower(stack, spec.drainPerTick(), Actionable.MODULATE);
                if (!hasEnoughPower(stack)) {
                    setActive(stack, false);
                    nextActive = false;
                }
            } else {
                LaserBeamLogic.clearExposure(player, hand);
            }
            playToggleSound(level, player, nextActive);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!isActive(stack) || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(entity instanceof Player player)) {
            setActive(stack, false);
            return;
        }

        if (!consumeEnergy(stack)) {
            setActive(stack, false);
            clearInactiveHands(player);
            playToggleSound(serverLevel, player, false);
            return;
        }

        boolean inMainHand = isSelected && player.getMainHandItem() == stack;
        boolean inOffHand = player.getOffhandItem() == stack;
        if (!player.isAlive() || player.isSpectator() || (!inMainHand && !inOffHand)) {
            clearInactiveHands(player);
        } else {
            InteractionHand hand = inMainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            LaserBeamLogic.tickServerBeam(serverLevel, player, hand, spec);
        }

        if (!hasEnoughPower(stack)) {
            setActive(stack, false);
            clearInactiveHands(player);
            playToggleSound(serverLevel, player, false);
        }
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack item, Player player) {
        if (isActive(item)) {
            setActive(item, false);
            clearInactiveHands(player);
        }
        return super.onDroppedByPlayer(item, player);
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag advancedTooltips) {
        super.appendHoverText(stack, level, lines, advancedTooltips);
        boolean active = isActive(stack);
        lines.add(Component.translatable(
                        active ? "tooltip.ae2pr.laser_pointer.active" : "tooltip.ae2pr.laser_pointer.inactive")
                .withStyle(active ? ChatFormatting.AQUA : ChatFormatting.GRAY));
    }

    private boolean hasEnoughPower(ItemStack stack) {
        return getAECurrentPower(stack) >= spec.drainPerTick();
    }

    private boolean consumeEnergy(ItemStack stack) {
        if (!hasEnoughPower(stack)) {
            return false;
        }
        return extractAEPower(stack, spec.drainPerTick(), Actionable.MODULATE) >= spec.drainPerTick();
    }

    private static void clearInactiveHands(Player player) {
        if (!isActive(player.getMainHandItem())) {
            LaserBeamLogic.clearExposure(player, InteractionHand.MAIN_HAND);
        }
        if (!isActive(player.getOffhandItem())) {
            LaserBeamLogic.clearExposure(player, InteractionHand.OFF_HAND);
        }
    }

    private static void playToggleSound(Level level, Player player, boolean active) {
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(),
                SoundSource.PLAYERS,
                0.45F,
                active ? 1.45F : 0.85F);
    }
}
