package com.murthinext.ae2pr.machine.crystal_assembly_line;

import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.api.multiblock.module.ModuleProvider;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.wrench.Wrenchable;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.registry.ModModules;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

class UnitBlock extends Block implements Wrenchable {

    static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    UnitBlock() {
        super(Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops());
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        if (this instanceof ModuleProvider provider) {
            tooltip.add(moduleTooltip(provider.moduleDefinition()));
        }
    }

    // 增益模块同时显示等级与实际效果，其余模块显示提供的等级
    private static Component moduleTooltip(ModuleDefinition definition) {
        ModuleType type = definition.type();
        int level = definition.level();
        if (type == ModModules.PARALLEL) {
            return Component.translatable(
                    "tooltip.ae2pr.crystal_assembly_line_module.parallel",
                    Component.translatable(type.translationKey()),
                    AmountText.exact(level),
                    AmountText.exact(ExtraConfig.crystalAssemblyLineParallelModuleBonus(level)));
        }
        if (type == ModModules.SPEED) {
            return Component.translatable(
                    "tooltip.ae2pr.crystal_assembly_line_module.speed",
                    Component.translatable(type.translationKey()),
                    AmountText.exact(level),
                    AmountText.percent(ExtraConfig.crystalAssemblyLineSpeedModuleBonus(level), 3));
        }
        return Component.translatable(
                "tooltip.ae2pr.crystal_assembly_line_module",
                Component.translatable(type.translationKey()),
                AmountText.exact(level));
    }
}
