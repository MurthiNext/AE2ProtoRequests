package com.murthinext.ae2pr.core.datagen;

import com.murthinext.ae2pr.api.def.FluidSet;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.material.MaterialForm;
import com.murthinext.ae2pr.api.material.MaterialItem;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import java.util.function.BiConsumer;

final class DatagenMaterials {

    private DatagenMaterials() {}

    static void forEachOwnForm(BiConsumer<Material, MaterialForm> consumer) {
        for (Material material : ModMaterials.ALL) {
            for (MaterialForm form : material.forms()) {
                if (form.origin() instanceof MaterialForm.Origin.Own) {
                    consumer.accept(material, form);
                }
            }
        }
    }

    static void forEachItemForm(BiConsumer<Material, MaterialForm> consumer) {
        forEachOwnForm((material, form) -> {
            if (form.origin() instanceof MaterialForm.Origin.Own own
                    && own.item().get() instanceof MaterialItem) {
                consumer.accept(material, form);
            }
        });
    }

    static void forEachFluid(BiConsumer<Material, FluidSet> consumer) {
        for (Material material : ModMaterials.ALL) {
            material.fluid().ifPresent(fluid -> consumer.accept(material, fluid));
        }
    }
}
