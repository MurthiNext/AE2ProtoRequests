package com.murthinext.ae2pr.client;

import com.mojang.datafixers.util.Either;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.text.Voltage;
import com.murthinext.ae2pr.api.tooltip.ColorfulTooltips;
import com.murthinext.ae2pr.api.tooltip.FormulaComponent;
import com.murthinext.ae2pr.api.util.ModLoadedCache;
import com.murthinext.ae2pr.client.render.EnergyGeometryRenderer;
import com.murthinext.ae2pr.client.render.scene.SceneMeshController;
import com.murthinext.ae2pr.core.config.ClientConfig;
import com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon.BetterMatterCannonClient;
import com.murthinext.ae2pr.integration.ae2.repeat_order.client.ClientRepeatOrderFailures;
import com.murthinext.ae2pr.integration.ae2.repeat_order.client.ClientRepeatOrderRounds;
import com.murthinext.ae2pr.integration.ae2.repeat_order.client.ClientRepeatOrderState;
import com.murthinext.ae2pr.item.dense_matter_cannon.DenseMatterCannonClient;
import com.murthinext.ae2pr.item.laser_pointer.LaserPointerClient;
import com.murthinext.ae2pr.item.proto_terminal.ProtoTerminalClient;
import com.murthinext.ae2pr.item.upgrade.FormulaUpgradeCardItem;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientEvents {

    private static final ModLoadedCache GUIDEME = new ModLoadedCache("guideme");

    private ClientEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGatherTooltip(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        List<Either<FormattedText, TooltipComponent>> elements = event.getTooltipElements();
        // 本模组物品沿用折行处理，其余仅在有特效时接管
        ResourceLocation item = ForgeRegistries.ITEMS.getKey(stack.getItem());
        boolean ours = false;
        if (item != null) {
            ours = ae2pr.MODID.equals(item.getNamespace());
        }
        if (!ours && !ColorfulTooltips.containsEffect(elements)) {
            return;
        }
        if (ours && !stack.hasCustomHoverName() && ClientConfig.ENABLE_COLORFUL_TOOLTIP.get()) {
            String descriptionId = stack.getDescriptionId();
            Voltage voltage = Voltage.of(descriptionId);
            if (voltage != null) {
                ColorfulTooltips.replaceTitle(
                        elements,
                        Component.translatable(descriptionId, voltage.label()).getContents(),
                        Component.translatable(descriptionId, voltage.effectLabel())
                                .getContents());
            }
        }
        // 特效行由自定义组件渲染，需在此处自行折行
        int maxWidth = event.getMaxWidth() > 0 ? event.getMaxWidth() : event.getScreenWidth() - 32;
        if (stack.getItem() instanceof FormulaUpgradeCardItem card) {
            elements.replaceAll(element -> element.left()
                            .filter(text -> text instanceof Component component
                                    && component.getContents() instanceof TranslatableContents contents
                                    && contents.getKey().equals("tooltip.ae2pr.machine_upgrade.formula"))
                            .isPresent()
                    ? Either.right(new FormulaComponent(card.definition().formula(), maxWidth))
                    : element);
        }
        List<Either<FormattedText, TooltipComponent>> prepared =
                ColorfulTooltips.prepareElements(elements, Minecraft.getInstance().font, maxWidth);
        elements.clear();
        elements.addAll(prepared);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        EnergyGeometryRenderer.onRenderLevelStage(event);
        LaserPointerClient.onRenderLevelStage(event);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            EnergyGeometryRenderer.clearDeferredGlow();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        EnergyGeometryRenderer.clearDeferredGlow();
        ClientRepeatOrderState.clear();
        ClientRepeatOrderFailures.clear();
        ClientRepeatOrderRounds.clear();
        ProtoTerminalClient.onLogout();
        DenseMatterCannonClient.reset();
        BetterMatterCannonClient.reset();
        LaserPointerClient.reset();
        SceneMeshController.invalidateAll();
        if (GUIDEME.isLoaded()) {
            com.murthinext.ae2pr.integration.guideme.GuideOpener.clearScenes();
        }
    }
}
