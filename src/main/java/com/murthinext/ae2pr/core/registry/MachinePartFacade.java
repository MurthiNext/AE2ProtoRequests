package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.multiblock.StructureFacadeStyle;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public enum MachinePartFacade implements StructureFacadeStyle {
    CRYSTAL(1, "block/casing/crystal_reinforced_composite_machine_casing", 1),
    ZIRCONIA(2, "block/casing/zirconia_corundum_bricks", 4),
    CRYSTAL_ENERGY(3, "block/casing/crystal_energy_aggregation_casing", 10),
    ZIRCONIUM_IRON(4, "block/casing/zirconium_iron_alloy_machine_casing", 11),
    MASS_AGGREGATION(5, "block/casing/mass_aggregation_casing", 15),
    POTENTIAL_STORAGE(6, "block/casing/potential_storage_block", 23);

    public static final int MAX_STYLE =
            Arrays.stream(values()).mapToInt(MachinePartFacade::style).max().orElse(1);

    private static final MachinePartFacade[] BY_STYLE = buildStyleTable();

    private final int style;
    private final ResourceLocation texture;
    private final int ctmFamily;

    MachinePartFacade(int style, String texturePath, int ctmFamily) {
        this.style = style;
        this.texture = Ids.of(texturePath);
        this.ctmFamily = ctmFamily;
    }

    private static MachinePartFacade[] buildStyleTable() {
        MachinePartFacade[] table = new MachinePartFacade[MAX_STYLE + 1];
        for (MachinePartFacade facade : values()) {
            if (facade.style < 1 || facade.style > MAX_STYLE) {
                throw new IllegalStateException("Invalid style id: " + facade.style);
            }
            if (table[facade.style] != null) {
                throw new IllegalStateException("Duplicate style id: " + facade.style);
            }
            table[facade.style] = facade;
        }
        return table;
    }

    @Nullable
    public static MachinePartFacade byStyle(int style) {
        return style >= 1 && style < BY_STYLE.length ? BY_STYLE[style] : null;
    }

    public static Collection<MachinePartFacade> all() {
        return List.of(values());
    }

    @Override
    public int style() {
        return style;
    }

    public ResourceLocation texture() {
        return texture;
    }

    public int ctmFamily() {
        return ctmFamily;
    }

    public boolean hasCtm() {
        return ctmFamily != 0;
    }
}
