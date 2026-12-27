package com.murthinext.ae2pr.machine.crystal_workstation;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.multiblock.client.MultiblockModeButton;
import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.core.registry.ModGuide;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CrystalWorkstationClient {

    private CrystalWorkstationClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                CrystalWorkstation.registered(),
                Style.crystal(ModGuide.CRYSTAL_WORKSTATION_PAGE, 0x8EE6E0)
                        .withModeIcons(Map.of(
                                OperatingMode.ETCHING,
                                        new MultiblockModeButton.TextureIcon(Ids.of("textures/gui/etching.png")),
                                OperatingMode.CUTTING,
                                        new MultiblockModeButton.TextureIcon(Ids.of("textures/gui/cutting.png")))),
                controller -> {
                    controller.tickTide();
                    Shell.update(controller);
                    MachineProcessingSounds.tick(
                            controller,
                            switch (controller.getMode()) {
                                case ETCHING -> MachineProcessingSounds.Type.CRYSTAL_WORKSTATION_ETCHING;
                                case CUTTING -> MachineProcessingSounds.Type.CRYSTAL_WORKSTATION_CUTTING;
                            });
                });
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CrystalWorkstation.registered().blockEntityType(), Renderer::new);
    }

    @Nullable
    public static List<BakedQuad> appearance(
            List<BakedQuad> quads, @Nullable Direction side, BlockAndTintGetter level, BlockPos pos) {
        return ShellCTM.appearance(quads, side, level, pos);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Shell.onClientTick(event);
    }
}
