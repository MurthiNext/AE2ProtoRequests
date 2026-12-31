package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.material.Elements;
import com.murthinext.ae2pr.api.material.FluidSpec;
import com.murthinext.ae2pr.api.material.Form;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.material.MaterialRegistry;
import com.murthinext.ae2pr.block.fluid.EchoLiquidBlock;
import com.murthinext.ae2pr.block.fluid.MatterGlueBlock;
import java.util.List;
import net.minecraft.world.level.material.MapColor;

public final class ModMaterials {

    private static final MaterialRegistry MATERIALS = new MaterialRegistry(ModItems.ITEMS, ModFluids.FLUID_REGISTRY);

    public static Material METEOR_STEEL;
    public static Material ZIRCONIUM;
    public static Material ZIRCONIUM_IRON_ALLOY;
    public static Material AMETHYST_STEEL;
    public static Material CRYSTAL_STEEL;
    public static Material STRONTIUM;
    public static Material BARIUM;
    public static Material ZIRCONIUM_CARBIDE;
    public static Material SILICON_CARBIDE;
    public static Material AMETHYST;
    public static Material COAL;
    public static Material CARBON;
    public static Material CARBON_ZIRCONIUM_MIXTURE;
    public static Material ZIRCON;
    public static Material COPPER_OXIDE;
    public static Material IRON_OXIDE;
    public static Material GOLD_OXIDE;
    public static Material PSEUDO_STRONTIANITE;
    public static Material STRONTIUM_CARBONATE;
    public static Material BARIUM_SULFATE;
    public static Material CERTUS_QUARTZ;
    public static Material FLUIX_CRYSTAL;
    public static Material COARSE_METEORITE_SLURRY;
    public static Material COARSE_METEORITE_SOLUTION;
    public static Material SCULK_CRYSTAL;
    public static Material DEEP_DARK_SCULK_CRYSTAL;
    public static Material ECHO_CRYSTAL;
    public static Material RESONANT_ECHO_CRYSTAL;
    public static Material RESONANT_STONE;
    public static Material LIQUID_SCULK;
    public static Material LIQUID_ECHO;
    public static Material RESONANT_ECHO;
    public static Material QUANTUM_ENTANGLED_ECHO;
    public static Material CRYSTALINE;
    public static Material CRYSTAL_ADHESIVE;
    public static Material CERTUS_SOLUTION;
    public static Material MATTER_GLUE;
    public static Material REBIRTH_CATALYST;
    public static Material ME_SUPERCONDUCTING_SOLDER;
    public static Material MATTER_ENERGY;
    public static Material DENSE_ALLOY;
    public static Material ENTANGLED_ALLOY;
    public static Material MATTER;
    public static Material KNT_19_ANTIRESONANCE_ALLOY;
    public static Material KNT_1202_UNSTABLE_RESONANCE_ALLOY;

    // 声明顺序即标签页与配方生成顺序
    public static List<Material> ALL;

    private ModMaterials() {}

    // 静态字段不做初始化，由模组构造阶段显式调用，避免首次访问落在注册事件之后
    public static void register() {
        METEOR_STEEL = MATERIALS
                .define("meteor_steel")
                .ingot()
                .plate()
                .dust()
                .storageBlock(ModBlocks.METEOR_STEEL_BLOCK.itemHolder())
                .formula("?Fe")
                .color(0xE1EBF8)
                .extraLayer(Form.INGOT, "ae2pr:item/material_overlays/meteor_ingot")
                .extraLayer(Form.PLATE, "ae2pr:item/material_overlays/meteor_plate")
                .extraLayer(Form.DUST, "ae2pr:item/material_overlays/meteor_dust")
                .register();
        ZIRCONIUM = MATERIALS
                .define("zirconium")
                .ingot()
                .plate()
                .dust()
                .optionalStorageBlockTag("forge:storage_blocks/zirconium")
                .element(Elements.Zr)
                .color(0xDDEDF4)
                .fluid(FluidSpec.lava("liquid_zirconium", 8, 2600, 5000, 293))
                .register();
        ZIRCONIUM_IRON_ALLOY = MATERIALS
                .define("zirconium_iron_alloy")
                .ingot()
                .plate()
                .dust()
                .component(Elements.Zr, 1)
                .component(Elements.Fe, 1)
                .color(0x6B7BB5)
                .register();
        AMETHYST_STEEL = MATERIALS
                .define("amethyst_steel")
                .ingot()
                .plate()
                .dust()
                .component(Elements.Fe, 2)
                .component(Elements.C, 1)
                .component(Elements.Si, 4)
                .component(Elements.O, 8)
                .formula("Fe2C(SiO2)4")
                .color(0x9C93C8)
                .register();
        CRYSTAL_STEEL = MATERIALS
                .define("crystal_steel")
                .ingot()
                .plate()
                .dust()
                .component(Elements.Sr, 1)
                .component(Elements.MATTER, 1)
                .component(Elements.Si, 1)
                .component(Elements.O, 2)
                .component(Elements.SCULK, 1)
                .component(Elements.CRYSTALINE, 1)
                .formula("SrMx(SiO2)·SkCy♢")
                .color(0xADD4FF)
                .register();
        STRONTIUM = MATERIALS
                .define("strontium")
                .ingot()
                .plate()
                .dust()
                .element(Elements.Sr)
                .color(0xFDFAE0)
                .fluid(FluidSpec.lava("liquid_strontium", 8, 2600, 5000, 293))
                .register();
        BARIUM = MATERIALS
                .define("barium")
                .ingot()
                .plate()
                .dust()
                .element(Elements.Ba)
                .color(0xF5FCFF)
                .fluid(FluidSpec.lava("liquid_barium", 8, 2600, 5000, 293))
                .register();
        ZIRCONIUM_CARBIDE = MATERIALS
                .define("zirconium_carbide")
                .ingot()
                .plate()
                .dust()
                .component(Elements.Zr, 1)
                .component(Elements.C, 1)
                .color(0x555F68)
                .fluid(FluidSpec.lava("liquid_zirconium_carbide", 8, 2800, 5200, 293))
                .register();
        SILICON_CARBIDE = MATERIALS
                .define("silicon_carbide")
                .ingot()
                .plate()
                .dust()
                .component(Elements.Si, 1)
                .component(Elements.C, 1)
                .color(0x3A5854)
                .fluid(FluidSpec.lava("liquid_silicon_carbide", 8, 2800, 5200, 293))
                .register();
        AMETHYST = MATERIALS
                .define("amethyst")
                .dust()
                .tag(Form.GEM, "forge:gems/amethyst")
                .storageBlock("minecraft:amethyst_block")
                .component(Elements.Si, 4)
                .component(Elements.O, 8)
                .component(Elements.Fe, 1)
                .formula("(SiO2)4Fe")
                .color(0xC78DF3)
                .fluid(FluidSpec.water("liquid_amethyst", 8, 2000, 3000, 293))
                .register();
        COAL = MATERIALS
                .define("coal")
                .dust()
                .component(Elements.C, 1)
                .color(0x8D7867)
                .register();
        CARBON = MATERIALS
                .define("carbon")
                .dust()
                .element(Elements.C)
                .color(0x222528)
                .register();
        CARBON_ZIRCONIUM_MIXTURE = MATERIALS
                .define("carbon_zirconium_mixture")
                .dust()
                .component(Elements.Zr, 4)
                .component(Elements.C, 1)
                .color(0x6F818D)
                .register();
        ZIRCON = MATERIALS
                .define("zircon")
                .gem(ModItems.ZIRCON)
                .storageBlock(ModBlocks.ZIRCON_BLOCK.itemHolder())
                .dust()
                .component(Elements.Zr, 1)
                .component(Elements.Si, 1)
                .component(Elements.O, 4)
                .color(0xE8E8E8)
                .register();
        COPPER_OXIDE = MATERIALS
                .define("copper_oxide")
                .dust()
                .component(Elements.Cu, 1)
                .component(Elements.O, 1)
                .color(0x33363A)
                .register();
        IRON_OXIDE = MATERIALS
                .define("iron_oxide")
                .dust()
                .component(Elements.Fe, 2)
                .component(Elements.O, 3)
                .color(0xA55837)
                .register();
        GOLD_OXIDE = MATERIALS
                .define("gold_oxide")
                .dust()
                .component(Elements.Au, 2)
                .component(Elements.O, 3)
                .color(0xAF8D2E)
                .register();
        PSEUDO_STRONTIANITE = MATERIALS
                .define("pseudo_strontianite")
                .dust()
                .component(Elements.Sr, 4)
                .component(Elements.C, 4)
                .component(Elements.O, 16)
                .component(Elements.Ba, 1)
                .component(Elements.S, 1)
                .formula("(SrCO3)4·BaSO4")
                .color(0xB2BD9D)
                .register();
        STRONTIUM_CARBONATE = MATERIALS
                .define("strontium_carbonate")
                .dust()
                .component(Elements.Sr, 1)
                .component(Elements.C, 1)
                .component(Elements.O, 3)
                .color(0xD9D9D0)
                .register();
        BARIUM_SULFATE = MATERIALS
                .define("barium_sulfate")
                .dust()
                .component(Elements.Ba, 1)
                .component(Elements.S, 1)
                .component(Elements.O, 4)
                .color(0xDCE0E5)
                .register();

        CERTUS_QUARTZ = MATERIALS
                .define("certus_quartz")
                .tag(Form.GEM, "ae2:all_certus_quartz")
                .tag(Form.DUST, "forge:dusts/certus_quartz")
                .storageBlockTag("forge:storage_blocks/certus_quartz")
                .component(Elements.Si, 1)
                .component(Elements.O, 2)
                .color(0x94B7FF)
                .fluid(FluidSpec.water("liquid_certus_quartz", 8, 2000, 3000, 293))
                .register();
        FLUIX_CRYSTAL = MATERIALS
                .define("fluix_crystal")
                .tag(Form.GEM, "ae2:all_fluix")
                .tag(Form.DUST, "forge:dusts/fluix")
                .storageBlock("ae2:fluix_block")
                .component(Elements.Si, 1)
                .component(Elements.O, 2)
                .component(Elements.CRYSTALINE, 1)
                .formula("SiO2·Cy♢")
                .color(0xAD94FF)
                .fluid(FluidSpec.water("liquid_fluix_crystal", 8, 2000, 3000, 293))
                .register();
        COARSE_METEORITE_SLURRY = MATERIALS
                .define("coarse_meteorite_slurry")
                .formula("?·H2O")
                .color(0x141819)
                .fluid(FluidSpec.water("coarse_meteorite_slurry", 0, 3000, 8000, 350))
                .fluidTextures(
                        "block/fluid/coarse_meteorite_slurry_still", "block/fluid/coarse_meteorite_slurry_flow")
                .register();
        COARSE_METEORITE_SOLUTION = MATERIALS
                .define("coarse_meteorite_solution")
                .formula("?(aq)")
                .color(0x0D1213)
                .fluid(FluidSpec.water("coarse_meteorite_solution", 0, 1600, 2200, 310))
                .fluidTextures(
                        "block/fluid/coarse_meteorite_solution_still", "block/fluid/coarse_meteorite_solution_flow")
                .register();
        SCULK_CRYSTAL = MATERIALS
                .define("sculk_crystal")
                .gem(ModItems.SCULK_CRYSTAL)
                .storageBlock(ModBlocks.SCULK_CRYSTAL_BLOCK.itemHolder())
                .dust()
                .component(Elements.SCULK, 1)
                .component(Elements.CRYSTALINE, 1)
                .color(0x3FB39E)
                .fluid(FluidSpec.water("liquid_sculk_crystal", 8, 2000, 3000, 293))
                .register();
        DEEP_DARK_SCULK_CRYSTAL = MATERIALS
                .define("deep_dark_sculk_crystal")
                .gem(ModItems.DEEP_DARK_SCULK_CRYSTAL)
                .component(Elements.SCULK, 2)
                .component(Elements.CRYSTALINE, 1)
                .register();
        ECHO_CRYSTAL = MATERIALS
                .define("echo_crystal")
                .gem(ModItems.ECHO_CRYSTAL)
                .component(Elements.SCULK, 2)
                .component(Elements.ECHO, 1)
                .component(Elements.CRYSTALINE, 1)
                .register();
        RESONANT_ECHO_CRYSTAL = MATERIALS
                .define("resonant_echo_crystal")
                .gem(ModItems.RESONANT_ECHO_CRYSTAL)
                .component(Elements.SCULK, 2)
                .component(Elements.ECHO, 1)
                .component(Elements.CRYSTALINE, 1)
                .formula("(Sk2EcCy♢)*")
                .register();
        RESONANT_STONE = MATERIALS
                .define("resonant_stone")
                .gem(ModItems.RESONANT_STONE)
                .component(Elements.Zr, 1)
                .component(Elements.Si, 2)
                .component(Elements.O, 6)
                .component(Elements.SCULK, 2)
                .component(Elements.ECHO, 1)
                .component(Elements.CRYSTALINE, 1)
                .formula("ZrSiO4·SiO2·(Sk2EcCy♢)*")
                .register();
        LIQUID_SCULK = MATERIALS
                .define("liquid_sculk")
                .element(Elements.SCULK)
                .color(0x2A7A68)
                .fluid(FluidSpec.water("liquid_sculk", 2, 2000, 3000, 293).flow(15, 3, 2))
                .fluidTextures("block/fluid/liquid_sculk_still", "block/fluid/liquid_sculk_flow")
                .fluidBlock(MapColor.COLOR_CYAN, 2, EchoLiquidBlock::new)
                .register();
        LIQUID_ECHO = MATERIALS
                .define("liquid_echo")
                .element(Elements.ECHO)
                .color(0x24466E)
                .fluid(FluidSpec.water("liquid_echo", 4, 2200, 3500, 293).flow(15, 3, 2))
                .fluidTextures("block/fluid/liquid_echo_still", "block/fluid/liquid_echo_flow")
                .fluidBlock(MapColor.COLOR_BLUE, 4, EchoLiquidBlock::new)
                .register();
        RESONANT_ECHO = MATERIALS
                .define("resonant_echo")
                .component(Elements.ECHO, 1)
                .formula("Ec*")
                .color(0x3BD6B5)
                .fluid(FluidSpec.water("resonant_echo", 7, 2200, 3200, 293))
                .fluidTextures("block/fluid/resonant_echo_still", "block/fluid/resonant_echo_flow")
                .register();
        QUANTUM_ENTANGLED_ECHO = MATERIALS
                .define("quantum_entangled_echo")
                .component(Elements.ECHO, 2)
                .formula("Ec2*")
                .color(0x7D4CE0)
                .fluid(FluidSpec.water("quantum_entangled_echo", 9, 2400, 2800, 293))
                .fluidTextures("block/fluid/quantum_entangled_echo_still", "block/fluid/quantum_entangled_echo_flow")
                .register();
        CRYSTALINE = MATERIALS
                .define("crystaline")
                .gem(ModItems.CRYSTALINE)
                .element(Elements.CRYSTALINE)
                .color(0x94CDFF)
                .fluid(FluidSpec.water("liquid_crystaline", 8, 2000, 3000, 293))
                .register();
        CRYSTAL_ADHESIVE = MATERIALS
                .define("crystal_adhesive")
                .component(Elements.MATTER, 1)
                .component(Elements.Si, 2)
                .component(Elements.O, 5)
                .component(Elements.CRYSTALINE, 1)
                .formula("MxSi2O5·Cy♢")
                .color(0xFACD8E)
                .fluid(FluidSpec.water("crystal_adhesive", 6, 2400, 20000, 293))
                .register();
        CERTUS_SOLUTION = MATERIALS
                .define("certus_solution")
                .component(Elements.H, 2)
                .component(Elements.Si, 1)
                .component(Elements.O, 3)
                .color(0xA9C4FF)
                .modelSet("fluid")
                .fluid(FluidSpec.water("certus_solution", 0, 2000, 3000, 293).flow(1, 6, 1))
                .fluidBlock(MapColor.COLOR_LIGHT_BLUE, 0)
                .register();
        MATTER_GLUE = MATERIALS
                .define("matter_glue")
                .component(Elements.MATTER, 1)
                .component(Elements.Si, 1)
                .component(Elements.O, 4)
                .component(Elements.H, 2)
                .formula("MxSiO3·H2O")
                .color(0xFFFFFF)
                .fluid(FluidSpec.water("matter_glue", 0, 2400, 12000, 293).flow(60, 1, 3))
                .fluidBlock(MapColor.SNOW, 0, MatterGlueBlock::new)
                .register();
        REBIRTH_CATALYST = MATERIALS
                .define("rebirth_catalyst")
                .formula("SiO2·?·H2O")
                .color(0xD6F7FF)
                .fluid(FluidSpec.water("rebirth_catalyst", 6, 2000, 3000, 293))
                .fluidExtraLayer("ae2pr:block/material_overlays/rebirth_glint")
                .register();
        ME_SUPERCONDUCTING_SOLDER = MATERIALS
                .define("me_superconducting_solder")
                .component(Elements.Cu, 1)
                .component(Elements.Si, 1)
                .component(Elements.O, 2)
                .component(Elements.SCULK, 1)
                .component(Elements.CRYSTALINE, 2)
                .formula("Cu(SiO2)·Sk(Cy♢)2")
                .color(0x7EC8F8)
                .fluid(FluidSpec.lava("me_superconducting_solder", 10, 3200, 4200, 620))
                .fluidTextures(
                        "block/fluid/me_superconducting_solder_still", "block/fluid/me_superconducting_solder_flow")
                .register();
        MATTER_ENERGY = MATERIALS
                .define("matter_energy")
                .component(Elements.MATTER, 1)
                .formula("Mx*")
                .color(0xB894FF)
                .fluid(FluidSpec.water("matter_energy", 15, 0, 600, 300))
                .fluidTextures("block/fluid/matter_energy_still", "block/fluid/matter_energy_flow")
                .register();

        DENSE_ALLOY = MATERIALS
                .define("dense_alloy")
                .ingot()
                .plate()
                .dust()
                .formula("BaMxCy♢·?")
                .color(0x4A4F8C)
                .modelSet(Form.INGOT, "dark_metal")
                .register();
        ENTANGLED_ALLOY = MATERIALS
                .define("entangled_alloy")
                .ingot()
                .plate()
                .dust()
                .component(Elements.MATTER, 1)
                .component(Elements.CRYSTALINE, 1)
                .component(Elements.ECHO, 2)
                .formula("MxCy♢·Ec2*")
                .color(0x4A4F8C)
                .modelSet(Form.INGOT, "dark_metal")
                .extraLayer(Form.INGOT, "ae2pr:item/material_overlays/entangle_ingot")
                .extraLayer(Form.PLATE, "ae2pr:item/material_overlays/entangle_plate")
                .extraLayer(Form.DUST, "ae2pr:item/material_overlays/entangle_dust")
                .register();
        MATTER = MATERIALS
                .define("matter")
                .ingot()
                .element(Elements.MATTER)
                .color(0xEDEFF7)
                .modelSet("dark_metal")
                .register();
        KNT_19_ANTIRESONANCE_ALLOY = MATERIALS
                .define("knt_19_antiresonance_alloy")
                .ingot()
                .plate()
                .dust()
                .component(Elements.Ba, 1)
                .component(Elements.Sr, 1)
                .component(Elements.MATTER, 1)
                .component(Elements.CRYSTALINE, 1)
                .color(0x4CB0B5)
                .modelSet(Form.INGOT, "dark_metal")
                .extraLayer(Form.INGOT, "ae2pr:item/material_overlays/flash")
                .register();
        KNT_1202_UNSTABLE_RESONANCE_ALLOY = MATERIALS
                .define("knt_1202_unstable_resonance_alloy")
                .ingot()
                .plate()
                .dust()
                .component(Elements.Ba, 1)
                .component(Elements.Sr, 1)
                .component(Elements.MATTER, 1)
                .component(Elements.CRYSTALINE, 1)
                .component(Elements.ECHO, 1)
                .formula("BaSrMxCy♢·Ec*")
                .color(0x80C7C9)
                .modelSet(Form.INGOT, "dark_metal")
                .extraLayer(Form.INGOT, "ae2pr:item/material_overlays/flash")
                .register();

        ALL = MATERIALS.all();
    }
}
