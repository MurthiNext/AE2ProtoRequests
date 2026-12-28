package com.murthinext.ae2pr.third_party.merequester.client.abstraction;

import com.murthinext.ae2pr.third_party.merequester.Requests.Request;
import com.murthinext.ae2pr.third_party.merequester.client.RequestSlot;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public interface RequestDisplay {
    void addSubWidget(String id, AbstractWidget widget, Map<String, AbstractWidget> subWidgets);

    @Nullable
    Request getTargetRequest(int listIndex);

    @Nullable
    List<Component> getEmptyingTooltip(RequestSlot slot, ItemStack carried);
}
