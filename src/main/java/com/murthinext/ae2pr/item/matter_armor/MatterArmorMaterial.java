package com.murthinext.ae2pr.item.matter_armor;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.material.Form;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import java.util.EnumMap;
import net.minecraft.Util;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

enum MatterArmorMaterial implements ArmorMaterial {
    INSTANCE;

    private static final int DURABILITY_MULTIPLIER = 37;
    private static final int ENCHANTMENT_VALUE = 15;
    private static final float TOUGHNESS = 2.5F;
    private static final float KNOCKBACK_RESISTANCE = 0.1F;
    private static final String NAME = Ids.of("matter_armor").toString();

    private static final EnumMap<ArmorItem.Type, Integer> BASE_DURABILITY =
            Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
                map.put(ArmorItem.Type.BOOTS, 13);
                map.put(ArmorItem.Type.LEGGINGS, 15);
                map.put(ArmorItem.Type.CHESTPLATE, 16);
                map.put(ArmorItem.Type.HELMET, 11);
            });

    private static final EnumMap<ArmorItem.Type, Integer> DEFENSE =
            Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
                map.put(ArmorItem.Type.BOOTS, 3);
                map.put(ArmorItem.Type.LEGGINGS, 6);
                map.put(ArmorItem.Type.CHESTPLATE, 8);
                map.put(ArmorItem.Type.HELMET, 3);
            });

    private Ingredient repairIngredient;

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return BASE_DURABILITY.get(type) * DURABILITY_MULTIPLIER;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return DEFENSE.get(type);
    }

    @Override
    public int getEnchantmentValue() {
        return ENCHANTMENT_VALUE;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_IRON;
    }

    @Override
    public Ingredient getRepairIngredient() {
        if (repairIngredient == null) {
            repairIngredient = ModMaterials.MATTER
                    .item(Form.INGOT)
                    .map(item -> Ingredient.of(item.get()))
                    .orElse(Ingredient.EMPTY);
        }
        return repairIngredient;
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public float getToughness() {
        return TOUGHNESS;
    }

    @Override
    public float getKnockbackResistance() {
        return KNOCKBACK_RESISTANCE;
    }
}
