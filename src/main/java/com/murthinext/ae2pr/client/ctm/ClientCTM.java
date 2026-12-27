package com.murthinext.ae2pr.client.ctm;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.client.ctm.CTMBakedModel;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.client.render.scene.SceneMeshController;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientCTM {

    private static boolean texturesRegistered;

    private ClientCTM() {}

    @SubscribeEvent
    public static void onAtlasStitched(TextureStitchEvent.Post event) {
        if (!InventoryMenu.BLOCK_ATLAS.equals(event.getAtlas().location())) {
            return;
        }
        // 在首次图集拼接前确保纹理已登记，避免与 FMLClientSetupEvent 并行时漏注册
        if (!texturesRegistered) {
            MachineCTM.registerTextures();
            texturesRegistered = true;
        }
        CTMTextures.stitch(event.getAtlas());
        SceneMeshController.invalidateAll();
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        for (var entry : event.getModels().entrySet()) {
            if (entry.getKey() instanceof ModelResourceLocation id
                    && ae2pr.MODID.equals(id.getNamespace())
                    && !(entry.getValue() instanceof CTMBakedModel)) {
                entry.setValue(new CTMBakedModel(entry.getValue(), MachineCTM.INSTANCE));
            }
        }
    }
}
