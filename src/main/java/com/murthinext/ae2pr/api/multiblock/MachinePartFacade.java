package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.Ids;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class MachinePartFacade {

    private static final Map<Integer, MachinePartFacade> BY_STYLE = new HashMap<>();

    public static final MachinePartFacade CRYSTAL = register(1, "block/crystal_reinforced_composite_machine_casing", 1);

    public static final MachinePartFacade ZIRCONIA = register(2, "block/zirconia_corundum_bricks", 4);

    public static final MachinePartFacade CRYSTAL_ENERGY = register(3, "block/crystal_energy_casing", 10);

    public static final MachinePartFacade ZIRCONIUM_IRON = register(4, "block/zirconium_iron_alloy_machine_casing", 11);

    public static final MachinePartFacade STABILITY = register(5, "block/stability_casing", 15);

    public static final MachinePartFacade BATTERY_STATION = register(6, "block/battery_station_structure_block", 23);

    public static final int MAX_STYLE =
            BY_STYLE.keySet().stream().mapToInt(Integer::intValue).max().orElse(1);

    private final int style;
    private final ResourceLocation texture;
    private final int ctmFamily;

    private MachinePartFacade(int style, ResourceLocation texture, int ctmFamily) {
        this.style = style;
        this.texture = texture;
        this.ctmFamily = ctmFamily;
    }

    private static MachinePartFacade register(int style, String texturePath, int ctmFamily) {
        MachinePartFacade facade = new MachinePartFacade(style, Ids.of(texturePath), ctmFamily);
        BY_STYLE.put(style, facade);
        return facade;
    }

    @Nullable
    public static MachinePartFacade byStyle(int style) {
        return BY_STYLE.get(style);
    }

    public static Collection<MachinePartFacade> all() {
        return BY_STYLE.values();
    }

    public int style() {
        return style;
    }

    public ResourceLocation texture() {
        return texture;
    }

    public int ctmFamily() {
        return ctmFamily;
    }
}
