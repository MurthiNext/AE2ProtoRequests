package com.murthinext.ae2pr.item.matter_armor;

import com.murthinext.ae2pr.api.Ids;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

public final class MatterArmorItem extends ArmorItem {

    private static final String ARMOR_TEXTURE =
            Ids.of("textures/models/armor/matter_armor.png").toString();

    public MatterArmorItem(ArmorItem.Type type, Item.Properties properties) {
        super(MatterArmorMaterial.INSTANCE, type, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(MatterArmorClient.createItemExtensions());
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return ARMOR_TEXTURE;
    }
}
