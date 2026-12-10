package com.murthinext.ae2pr.item;

import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.api.text.ColorfulText;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

public class CrystalineItem extends Item {

    public CrystalineItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        ClientHooks.run(() -> () -> Tooltip.append(tooltip));
    }

    @OnlyIn(Dist.CLIENT)
    private static final class Tooltip {

        // 青蓝色色表，逐字符顺序取色并随时间流动
        private static final int[] GROWTH_COLORS = {0x0055FF, 0x0077FF, 0x0099FF, 0x00BBFF, 0x00DDFF, 0x00FFFF};

        private Tooltip() {}

        static void append(List<Component> tooltip) {
            tooltip.add(ColorfulText.component(
                    Component.translatable("tooltip.ae2pr.crystaline.desc").getString(),
                    ColorfulText.Mode.FLOW,
                    ColorfulText.DEFAULT_SPEED,
                    GROWTH_COLORS));
        }
    }
}
