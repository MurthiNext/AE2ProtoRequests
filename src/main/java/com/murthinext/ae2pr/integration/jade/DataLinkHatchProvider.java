package com.murthinext.ae2pr.integration.jade;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.util.EnumUtils;
import com.murthinext.ae2pr.block.machine_part.MEDataLinkHatchBlockEntity;
import com.murthinext.ae2pr.block.machine_part.MEDataLinkHatchBlockEntity.JadeInfo;
import com.murthinext.ae2pr.block.machine_part.MEDataLinkHatchBlockEntity.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

final class DataLinkHatchProvider implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {

    static final ResourceLocation UID = Ids.of("me_data_link_hatch");

    private static final String KEY_ROLE = "role";
    private static final String KEY_LINKED_COUNT = "linkedCount";
    private static final String KEY_TERMINAL_POS = "terminalPos";
    private static final String KEY_TERMINAL_DIM = "terminalDim";

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof MEDataLinkHatchBlockEntity hatch)) {
            return;
        }
        JadeInfo info = hatch.jadeInfo();
        data.putString(KEY_ROLE, info.role().name());
        if (info.role() == Role.TERMINAL) {
            data.putInt(KEY_LINKED_COUNT, info.linkedCount());
        } else if (info.role() == Role.MACHINE && info.terminalPos() != null) {
            GlobalPos terminalPos = info.terminalPos();
            data.putLong(KEY_TERMINAL_POS, terminalPos.pos().asLong());
            data.putString(KEY_TERMINAL_DIM, terminalPos.dimension().location().toString());
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains(KEY_ROLE)) {
            return;
        }
        Role role = EnumUtils.byName(Role.class, data.getString(KEY_ROLE), Role.UNFORMED);
        if (role == Role.TERMINAL) {
            tooltip.add(Component.translatable(
                    "gui.ae2pr.me_data_link_hatch.linked_count", AmountText.exact(data.getInt(KEY_LINKED_COUNT))));
            return;
        }
        if (role == Role.MACHINE && data.contains(KEY_TERMINAL_POS)) {
            BlockPos pos = BlockPos.of(data.getLong(KEY_TERMINAL_POS));
            String dim = data.getString(KEY_TERMINAL_DIM);
            String currentDim = accessor.getLevel().dimension().location().toString();
            Component target = dim.isEmpty() || dim.equals(currentDim)
                    ? Component.translatable(
                            "gui.ae2pr.me_data_link_hatch.terminal_pos", pos.getX(), pos.getY(), pos.getZ())
                    : Component.translatable(
                            "gui.ae2pr.me_data_link_hatch.terminal_pos_dim", pos.getX(), pos.getY(), pos.getZ(), dim);
            tooltip.add(target);
        }
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
