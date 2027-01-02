package com.murthinext.ae2pr.integration.jei.category;

import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.block.cauldron.RebirthCauldronBlockEntity;
import com.murthinext.ae2pr.block.sculk.SculkInfection;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import com.murthinext.ae2pr.integration.jei.category.PlanarInteractionDiagram.GridPoint;
import java.util.List;
import java.util.Objects;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class SpecialWorldInteractionCategory implements IRecipeCategory<SpecialWorldInteractionCategory.Guide> {

    public static final RecipeType<Guide> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "special_world_interaction", Guide.class);

    private static final String LANG = "jei.ae2pr.special_world_interaction.";
    private static final float CAULDRON_PITCH = 24.0F;

    public static final int WIDTH = 238;
    public static final int HEIGHT = 114;

    private static final int DIAGRAM_X = 5;
    private static final int DIAGRAM_Y = 5;
    private static final int DIAGRAM_WIDTH = 90;
    private static final int DIAGRAM_HEIGHT = HEIGHT - DIAGRAM_Y * 2;

    private static final int TEXT_X = DIAGRAM_X + DIAGRAM_WIDTH + 7;
    private static final int TEXT_Y = 6;
    private static final int TEXT_WIDTH = WIDTH - TEXT_X - 5;

    private static final int TITLE_COLOR = 0xFF2F3A44;
    private static final int TEXT_COLOR = 0xFF404040;
    private static final int SEPARATOR_COLOR = 0xFF3C5F80;

    private final IDrawable icon;

    public SpecialWorldInteractionCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(ModMaterials.REBIRTH_CATALYST
                .fluid()
                .orElseThrow()
                .bucket()
                .get()
                .getDefaultInstance());
    }

    public record Guide(
            String id,
            Component title,
            Component description,
            List<ItemStack> catalysts,
            List<ItemStack> inputs,
            List<ItemStack> outputs,
            PlanarInteractionDiagram diagram) {}

    public static List<Guide> guides() {
        Block flawlessSculk = ModBlocks.FLAWLESS_BUDDING_SCULK_CRYSTAL.get();
        Block flawedSculk = ModBlocks.FLAWED_BUDDING_SCULK_CRYSTAL.get();
        Block chippedSculk = ModBlocks.CHIPPED_BUDDING_SCULK_CRYSTAL.get();
        Block damagedSculk = ModBlocks.DAMAGED_BUDDING_SCULK_CRYSTAL.get();

        return List.of(
                rebirthCauldronGuide(),
                sculkSpreadGuide(
                        "sculk_infection",
                        List.of(
                                AEBlocks.FLAWLESS_BUDDING_QUARTZ.block(),
                                AEBlocks.FLAWED_BUDDING_QUARTZ.block(),
                                AEBlocks.CHIPPED_BUDDING_QUARTZ.block(),
                                AEBlocks.DAMAGED_BUDDING_QUARTZ.block())),
                sculkSpreadGuide("sculk_repair", List.of(damagedSculk, chippedSculk)),
                sculkShriekGuide(flawedSculk, flawlessSculk));
    }

    private static Guide rebirthCauldronGuide() {
        ItemStack crystal = AEItems.CERTUS_QUARTZ_CRYSTAL.stack();
        ItemStack bucket = ModMaterials.REBIRTH_CATALYST
                .fluid()
                .orElseThrow()
                .bucket()
                .get()
                .getDefaultInstance();
        PlanarInteractionDiagram diagram = PlanarInteractionDiagram.builder(2, 2)
                .pitch(CAULDRON_PITCH)
                .item(1, 0, crystal)
                .block(0, 1, ModBlocks.REBIRTH_CAULDRON.get().defaultBlockState())
                .arrow(new GridPoint(1.08F, 0.50F), new GridPoint(0.50F, 0.50F), new GridPoint(0.50F, 0.90F))
                .build();
        return new Guide(
                "rebirth_cauldron",
                Component.translatable(LANG + "rebirth_cauldron.title"),
                Component.translatable(
                        LANG + "rebirth_cauldron.description",
                        RebirthCauldronBlockEntity.CYCLE_TICKS / 20,
                        RebirthCauldronBlockEntity.MAX_OUTPUT_PER_CYCLE,
                        RebirthCauldronBlockEntity.DUPLICATION_LIMIT),
                List.of(bucket, new ItemStack(Items.CAULDRON)),
                List.of(crystal.copy()),
                List.of(crystal.copy()),
                diagram);
    }

    private static Guide sculkSpreadGuide(String id, List<Block> inputs) {
        List<BlockState> inputStates =
                inputs.stream().map(Block::defaultBlockState).toList();
        List<ItemStack> outputs = inputStates.stream()
                .map(SculkInfection::conversionResult)
                .map(Objects::requireNonNull)
                .map(BlockState::getBlock)
                .map(ItemStack::new)
                .toList();
        BlockState sculk = Blocks.SCULK.defaultBlockState();
        PlanarInteractionDiagram diagram = PlanarInteractionDiagram.builder(3, 2)
                .block(0, 0, Blocks.SCULK_CATALYST.defaultBlockState())
                .cyclingBlocks(2, 0, inputStates)
                .block(0, 1, sculk)
                .block(1, 1, sculk)
                .block(2, 1, sculk)
                .arrow(new GridPoint(1.17F, 0.50F), new GridPoint(1.83F, 0.50F))
                .build();
        return new Guide(
                id,
                Component.translatable(LANG + id + ".title"),
                Component.translatable(LANG + id + ".description"),
                List.of(new ItemStack(Blocks.SCULK_CATALYST)),
                inputs.stream().map(ItemStack::new).toList(),
                outputs,
                diagram);
    }

    private static Guide sculkShriekGuide(Block flawedSculk, Block flawlessSculk) {
        BlockState shrieker = Blocks.SCULK_SHRIEKER.defaultBlockState().setValue(SculkShriekerBlock.CAN_SUMMON, true);
        PlanarInteractionDiagram diagram = PlanarInteractionDiagram.builder(3, 2)
                .block(2, 0, flawedSculk.defaultBlockState())
                .block(0, 1, Blocks.SCULK_SENSOR.defaultBlockState())
                .block(2, 1, shrieker)
                .arrow(new GridPoint(1.17F, 1.56F), new GridPoint(1.83F, 1.56F))
                .build();
        return new Guide(
                "sculk_shriek",
                Component.translatable(LANG + "sculk_shriek.title"),
                Component.translatable(LANG + "sculk_shriek.description", SculkInfection.SHRIEKER_UPGRADE_CHANCE),
                List.of(new ItemStack(Blocks.SCULK_SHRIEKER), new ItemStack(Blocks.SCULK_SENSOR)),
                List.of(new ItemStack(flawedSculk)),
                List.of(new ItemStack(flawlessSculk)),
                diagram);
    }

    @Override
    public RecipeType<Guide> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(LANG + "title");
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public ResourceLocation getRegistryName(Guide guide) {
        return Ids.of("special_world_interaction/" + guide.id());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Guide guide, IFocusGroup focuses) {
        if (!guide.catalysts().isEmpty()) {
            builder.addInvisibleIngredients(RecipeIngredientRole.CATALYST).addItemStacks(guide.catalysts());
        }
        builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(guide.inputs());
        builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStacks(guide.outputs());
    }

    @Override
    public void draw(Guide guide, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        guide.diagram().render(graphics, DIAGRAM_X, DIAGRAM_Y, DIAGRAM_WIDTH, DIAGRAM_HEIGHT, mouseX, mouseY);
        drawText(graphics, guide);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, Guide guide, IRecipeSlotsView slots, double mouseX, double mouseY) {
        guide.diagram().addTooltip(tooltip, DIAGRAM_X, DIAGRAM_Y, DIAGRAM_WIDTH, DIAGRAM_HEIGHT, mouseX, mouseY);
    }

    private static void drawText(GuiGraphics graphics, Guide guide) {
        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, guide.title(), TEXT_X, TEXT_Y, TITLE_COLOR, false);
        graphics.fill(TEXT_X, TEXT_Y + 11, TEXT_X + TEXT_WIDTH, TEXT_Y + 12, SEPARATOR_COLOR);
        graphics.drawWordWrap(font, guide.description(), TEXT_X, TEXT_Y + 15, TEXT_WIDTH, TEXT_COLOR);
    }
}
