package com.murthinext.ae2pr.item.matter_armor;

import com.murthinext.ae2pr.api.Ids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public final class MatterArmorClient {

    private static final ModelLayerLocation OUTER_LAYER = new ModelLayerLocation(Ids.of("matter_armor"), "outer");
    private static final ModelLayerLocation INNER_LAYER = new ModelLayerLocation(Ids.of("matter_armor"), "inner");

    private static MatterArmorModel outerModel;
    private static MatterArmorModel innerModel;

    private MatterArmorClient() {}

    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(OUTER_LAYER, MatterArmorModel::createOuterLayer);
        event.registerLayerDefinition(INNER_LAYER, MatterArmorModel::createInnerLayer);
    }

    public static void bakeModels(EntityRenderersEvent.AddLayers event) {
        EntityModelSet models = event.getEntityModels();
        outerModel = new MatterArmorModel(models.bakeLayer(OUTER_LAYER));
        innerModel = new MatterArmorModel(models.bakeLayer(INNER_LAYER));
    }

    static IClientItemExtensions createItemExtensions() {
        return new IClientItemExtensions() {
            @Override
            public @NotNull HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity livingEntity,
                    ItemStack itemStack,
                    EquipmentSlot equipmentSlot,
                    HumanoidModel<?> original) {
                return resolveModel(equipmentSlot);
            }
        };
    }

    private static MatterArmorModel resolveModel(EquipmentSlot slot) {
        if (slot == EquipmentSlot.LEGS) {
            if (innerModel == null) {
                innerModel = new MatterArmorModel(
                        Minecraft.getInstance().getEntityModels().bakeLayer(INNER_LAYER));
            }
            return innerModel;
        }
        if (outerModel == null) {
            outerModel = new MatterArmorModel(
                    Minecraft.getInstance().getEntityModels().bakeLayer(OUTER_LAYER));
        }
        return outerModel;
    }
}
