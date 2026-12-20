package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.client.guide.MultiblockStructureElementCompiler;
import guideme.Guide;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import guideme.scene.element.SceneElementTagCompiler;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

public final class ModGuide {

    public static final ResourceLocation GUIDE_ID = Ids.of("guide");
    public static final ResourceLocation INDEX_PAGE = Ids.of("index.md");
    public static final ResourceLocation EMITTER_PAGE = Ids.of("devices/multi_level_emitter.md");
    public static final ResourceLocation CRYSTAL_ASSEMBLY_LINE_PAGE = Ids.of("multiblocks/crystal_assembly_line.md");
    public static final ResourceLocation HIGH_REACTIVITY_LAVA_SMELTER_PAGE =
            Ids.of("multiblocks/high_reactivity_lava_smelter.md");
    public static final ResourceLocation MATTER_PHASE_TRANSFORMER_PAGE =
            Ids.of("multiblocks/matter_phase_transformer.md");
    public static final ResourceLocation CRYSTAL_REACTION_CHAMBER_PAGE =
            Ids.of("multiblocks/crystal_reaction_chamber.md");
    public static final ResourceLocation CRYSTAL_REACTOR_PAGE = Ids.of("multiblocks/crystal_reactor.md");
    public static final ResourceLocation CRYSTAL_WORKSTATION_PAGE = Ids.of("multiblocks/crystal_workstation.md");
    public static final ResourceLocation JIG_PAGE = Ids.of("multiblocks/jig.md");
    public static final ResourceLocation FILTER_PRESS_PAGE = Ids.of("multiblocks/filter_press.md");
    public static final ResourceLocation MULTI_FACTORY_PAGE = Ids.of("multiblocks/multi_factory.md");
    public static final ResourceLocation INTEGRATED_MASS_FABRICATOR_PAGE =
            Ids.of("multiblocks/integrated_mass_fabricator.md");
    public static final ResourceLocation MATTER_REFINING_POOL_PAGE = Ids.of("multiblocks/matter_refining_pool.md");
    public static final ResourceLocation APPLIED_ENERGY_BATTERY_STATION_PAGE =
            Ids.of("multiblocks/applied_energy_battery_station.md");
    public static final ResourceLocation NAMING_FACTORY_PAGE = Ids.of("machines/naming_factory.md");
    public static final ResourceLocation CHAMBERS_PAGE = Ids.of("multiblocks/chambers.md");

    private static Guide guide;

    private ModGuide() {}

    public static void init() {
        if (guide == null) {
            guide = Guide.builder(GUIDE_ID)
                    .folder("ae2guide")
                    .defaultLanguage("zh_cn")
                    .extension(SceneElementTagCompiler.EXTENSION_POINT, new MultiblockStructureElementCompiler())
                    .build();
        }
    }

    public static void open(PageAnchor anchor) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            GuidesCommon.openGuide(player, GUIDE_ID, anchor);
        }
    }

    public static void openAt(ResourceLocation pageId) {
        open(PageAnchor.page(pageId));
    }
}
