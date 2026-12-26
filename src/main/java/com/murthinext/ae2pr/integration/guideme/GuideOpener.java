package com.murthinext.ae2pr.integration.guideme;

import com.murthinext.ae2pr.core.registry.ModGuide;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class GuideOpener {

    private GuideOpener() {}

    public static void open(PageAnchor anchor) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            GuidesCommon.openGuide(player, ModGuide.GUIDE_ID, anchor);
        }
    }

    public static void openAt(ResourceLocation pageId) {
        open(PageAnchor.page(pageId));
    }

    public static void clearScenes() {
        GuidebookSceneBridge.clear();
    }
}
