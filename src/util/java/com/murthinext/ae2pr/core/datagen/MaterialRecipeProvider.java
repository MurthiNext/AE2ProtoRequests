package com.murthinext.ae2pr.core.datagen;

import appeng.recipes.handlers.InscriberProcessType;
import appeng.recipes.handlers.InscriberRecipeBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.material.Form;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.material.MaterialForm;
import com.murthinext.ae2pr.core.registry.ModItems;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import com.murthinext.ae2pr.machine.matter_phase_transformer.MatterPhaseTransformer;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.NotCondition;
import net.minecraftforge.common.crafting.conditions.TagEmptyCondition;

/**
 * 材料配方：
 * - 有锭或宝石 + 粉的材料：锭/宝石可在压印器中直接压成粉，锭粉可熔炼/高炉烧成锭；
 * - 有锭 + 板的材料：锭配合单层板压印模板压成板；
 * - 有存储方块的材料：按块内物品数生成 2×2 / 3×3 与分解配方。
 */
public class MaterialRecipeProvider extends RecipeProvider {

    private static final int MB_PER_UNIT = 144;
    private static final int ENERGY_PER_UNIT = 50_000;

    public MaterialRecipeProvider(PackOutput output) {
        super(output);
    }

    @Override
    protected void buildRecipes(Consumer<FinishedRecipe> writer) {
        for (Material material : ModMaterials.ALL) {
            var ingot = material.item(Form.INGOT);
            Form baseForm;
            if (ingot.isPresent()) {
                baseForm = Form.INGOT;
            } else if (material.has(Form.GEM)) {
                baseForm = Form.GEM;
            } else {
                continue;
            }
            MaterialForm base = material.form(baseForm).orElseThrow();
            Ingredient baseIngredient = ingredient(base);

            // 锆英石：砖与宝石均可压粉，但粉不可反烧回砖或宝石
            boolean specialDustForms = material == ModMaterials.ZIRCON;

            material.item(Form.DUST).ifPresent(dust -> {
                TagKey<Item> dustTag = Form.DUST.tag(material.id());

                if (!specialDustForms) {
                    ingot.ifPresent(ingotItem -> {
                        SimpleCookingRecipeBuilder.smelting(
                                        Ingredient.of(dustTag), RecipeCategory.MISC, ingotItem.get(), 0.7F, 200)
                                .unlockedBy("has_dust", has(dustTag))
                                .save(writer, Ids.of("smelting/" + material.id() + "_dust"));
                        SimpleCookingRecipeBuilder.blasting(
                                        Ingredient.of(dustTag), RecipeCategory.MISC, ingotItem.get(), 0.7F, 100)
                                .unlockedBy("has_dust", has(dustTag))
                                .save(writer, Ids.of("blasting/" + material.id() + "_dust"));
                    });
                }

                InscriberRecipeBuilder.inscribe(baseIngredient, dust.get(), 1)
                        .setMode(InscriberProcessType.INSCRIBE)
                        .save(writer, Ids.of("inscriber/" + material.id() + "_dust"));

                if (specialDustForms) {
                    material.form(Form.GEM)
                            .ifPresent(gem -> InscriberRecipeBuilder.inscribe(ingredient(gem), dust.get(), 1)
                                    .setMode(InscriberProcessType.INSCRIBE)
                                    .save(writer, Ids.of("inscriber/" + material.id() + "_dust_from_gem")));
                }
            });

            if (ingot.isPresent()) {
                material.item(Form.PLATE)
                        .ifPresent(plate -> InscriberRecipeBuilder.inscribe(baseIngredient, plate.get(), 1)
                                .setTop(Ingredient.of(ModItems.SINGLE_PLATE_PRESS.get()))
                                .setMode(InscriberProcessType.INSCRIBE)
                                .save(writer, Ids.of("inscriber/" + material.id() + "_plate")));
            }
        }

        for (Material material : ModMaterials.ALL) {
            storageBlockRecipes(writer, material);
            if (!material.hasFluid()) {
                continue;
            }
            for (MaterialForm form : material.forms()) {
                writer.accept(new MeltingRecipe(material, form));
            }
        }
    }

    private static void storageBlockRecipes(Consumer<FinishedRecipe> writer, Material material) {
        MaterialForm blockForm = material.form(Form.BLOCK).orElse(null);
        if (blockForm == null || !blockForm.ownsItem()) {
            return;
        }
        MaterialForm unitForm = material.form(Form.GEM)
                .filter(MaterialForm::ownsItem)
                .or(() -> material.form(Form.INGOT).filter(MaterialForm::ownsItem))
                .orElse(null);
        if (unitForm == null || blockForm.amountMb() % unitForm.amountMb() != 0) {
            return;
        }
        int itemsPerBlock = blockForm.amountMb() / unitForm.amountMb();
        if (itemsPerBlock != 4 && itemsPerBlock != 9) {
            return;
        }

        Item blockItem = blockForm.ownItem().orElseThrow().get();
        Item unitItem = unitForm.ownItem().orElseThrow().get();
        TagKey<Item> unitTag = unitForm.ownTag().orElseThrow();

        ShapedRecipeBuilder packer = ShapedRecipeBuilder.shaped(RecipeCategory.MISC, blockItem)
                .define('A', unitTag)
                .unlockedBy("has_" + unitForm.form().suffix(), has(unitTag));
        if (itemsPerBlock == 4) {
            packer.pattern("AA").pattern("AA");
        } else {
            packer.pattern("AAA").pattern("AAA").pattern("AAA");
        }
        packer.save(writer, Ids.of("crafting_shaped/" + material.id() + "_block"));

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, unitItem, itemsPerBlock)
                .requires(blockItem)
                .unlockedBy("has_block", has(blockItem))
                .save(writer, Ids.of("crafting_shapeless/" + itemPath(unitItem) + "_from_block"));
    }

    private static Ingredient ingredient(MaterialForm form) {
        return form.usesTag()
                ? Ingredient.of(TagKey.create(Registries.ITEM, form.ingredientId()))
                : Ingredient.of(BuiltInRegistries.ITEM.get(form.ingredientId()));
    }

    private static String itemPath(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    // 材料形态 → 流体，由 material.fluid() 推导
    private record MeltingRecipe(Material material, MaterialForm form) implements FinishedRecipe {

        @Override
        public void serializeRecipeData(JsonObject recipe) {
            recipe.addProperty("energy", (long) form.amountMb() * ENERGY_PER_UNIT / MB_PER_UNIT);
            if (form.optional()) {
                var condition = new NotCondition(new TagEmptyCondition(form.ingredientId()));
                recipe.add("conditions", array(CraftingHelper.serialize(condition)));
            }

            JsonObject input = new JsonObject();
            input.addProperty(
                    form.usesTag() ? "tag" : "item", form.ingredientId().toString());
            input.addProperty("count", 1);
            recipe.add("item_inputs", array(input));

            JsonObject output = new JsonObject();
            output.addProperty(
                    "fluid", Ids.of(material.fluid().orElseThrow().id()).toString());
            output.addProperty("amount", form.amountMb());
            recipe.add("fluid_outputs", array(output));
        }

        @Override
        public ResourceLocation getId() {
            String fluid = material.fluid().orElseThrow().id();
            return MatterPhaseTransformer.MELTING.recipeId(
                    fluid + "_from_" + form.form().suffix());
        }

        @Override
        public RecipeSerializer<?> getType() {
            return ModMachines.matterPhaseTransformer().recipeSerializer(MatterPhaseTransformer.MELTING);
        }

        @Override
        public JsonObject serializeAdvancement() {
            return null;
        }

        @Override
        public ResourceLocation getAdvancementId() {
            return null;
        }

        private static JsonArray array(JsonObject entry) {
            JsonArray array = new JsonArray();
            array.add(entry);
            return array;
        }
    }
}
