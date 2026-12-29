package com.murthinext.ae2pr.api.client.ctm;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

@OnlyIn(Dist.CLIENT)
final class CTMModelProperties {

    static final ModelProperty<CTMContext> CONTEXT = new ModelProperty<>();
    static final ModelProperty<ModelData> PARENT = new ModelProperty<>();

    private CTMModelProperties() {}
}
