package com.murthinext.ae2pr.item.matter_armor;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class MatterArmorModel extends HumanoidModel<LivingEntity> {

    private static final int TEXTURE_WIDTH = 64;
    private static final int TEXTURE_HEIGHT = 128;

    MatterArmorModel(ModelPart root) {
        super(root);
    }

    static LayerDefinition createOuterLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild(
                "head",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.55F))
                        .texOffs(32, 0)
                        .addBox(-4.0F, -8.1F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.74F))
                        .texOffs(32, 10)
                        .addBox(-1.0F, -9.4F, -3.0F, 2.0F, 1.0F, 6.0F, CubeDeformation.NONE),
                PartPose.ZERO);

        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

        root.addOrReplaceChild(
                "body",
                CubeListBuilder.create()
                        .texOffs(0, 16)
                        .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.55F))
                        .texOffs(24, 18)
                        .addBox(-4.0F, 8.5F, -2.5F, 8.0F, 2.0F, 5.0F, new CubeDeformation(0.22F)),
                PartPose.ZERO);

        root.addOrReplaceChild(
                "right_arm",
                CubeListBuilder.create()
                        .texOffs(0, 32)
                        .addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F))
                        .texOffs(32, 32)
                        .addBox(-3.2F, -2.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.68F))
                        .texOffs(32, 40)
                        .addBox(-3.16F, 5.5F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.64F)),
                PartPose.offset(-5.0F, 2.0F, 0.0F));

        root.addOrReplaceChild(
                "left_arm",
                CubeListBuilder.create()
                        .texOffs(16, 32)
                        .addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F))
                        .texOffs(48, 32)
                        .addBox(-0.8F, -2.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.68F))
                        .texOffs(48, 40)
                        .addBox(-0.84F, 5.5F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.64F)),
                PartPose.offset(5.0F, 2.0F, 0.0F));

        root.addOrReplaceChild(
                "right_leg",
                CubeListBuilder.create()
                        .texOffs(0, 72)
                        .addBox(-2.0F, 6.7F, -2.0F, 4.0F, 5.0F, 4.0F, new CubeDeformation(0.56F))
                        .texOffs(32, 72)
                        .addBox(-2.2F, 6.2F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.68F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));

        root.addOrReplaceChild(
                "left_leg",
                CubeListBuilder.create()
                        .texOffs(16, 72)
                        .addBox(-2.0F, 6.7F, -2.0F, 4.0F, 5.0F, 4.0F, new CubeDeformation(0.55F))
                        .texOffs(48, 72)
                        .addBox(-1.8F, 6.2F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.67F)),
                PartPose.offset(1.9F, 12.0F, 0.0F));

        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    static LayerDefinition createInnerLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

        root.addOrReplaceChild(
                "body",
                CubeListBuilder.create()
                        .texOffs(0, 48)
                        .addBox(-4.0F, 8.0F, -2.0F, 8.0F, 4.0F, 4.0F, new CubeDeformation(0.38F)),
                PartPose.ZERO);

        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));

        root.addOrReplaceChild(
                "right_leg",
                CubeListBuilder.create()
                        .texOffs(0, 56)
                        .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 9.0F, 4.0F, new CubeDeformation(0.36F))
                        .texOffs(32, 56)
                        .addBox(-1.0F, 4.0F, -3.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.15F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));

        root.addOrReplaceChild(
                "left_leg",
                CubeListBuilder.create()
                        .texOffs(16, 56)
                        .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 9.0F, 4.0F, new CubeDeformation(0.35F))
                        .texOffs(38, 56)
                        .addBox(-1.0F, 4.0F, -3.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.15F)),
                PartPose.offset(1.9F, 12.0F, 0.0F));

        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
