package com.murthinext.ae2pr.api.recipe;

import com.murthinext.ae2pr.api.util.StackUtils;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;

public final class RecipeNetwork {

    private RecipeNetwork() {}

    public static void writeItemInputs(FriendlyByteBuf buffer, List<ItemInput> inputs) {
        buffer.writeCollection(inputs, (buf, input) -> {
            input.ingredient().toNetwork(buf);
            buf.writeVarInt(input.count());
            buf.writeBoolean(input.catalyst());
        });
    }

    public static List<ItemInput> readItemInputs(FriendlyByteBuf buffer) {
        return buffer.readList(buf -> {
            Ingredient ingredient = Ingredient.fromNetwork(buf);
            int count = buf.readVarInt();
            return new ItemInput(ingredient, count, buf.readBoolean());
        });
    }

    public static void writeFluidInputs(FriendlyByteBuf buffer, List<FluidInput> inputs) {
        buffer.writeCollection(inputs, (buf, input) -> {
            buf.writeFluidStack(input.stack());
            buf.writeBoolean(input.catalyst());
        });
    }

    public static List<FluidInput> readFluidInputs(FriendlyByteBuf buffer) {
        return buffer.readList(buf -> new FluidInput(buf.readFluidStack(), buf.readBoolean()));
    }

    public static void writeItemOutputs(FriendlyByteBuf buffer, List<ItemOutput> outputs) {
        buffer.writeCollection(outputs, (buf, output) -> {
            ItemStack stack = output.stack();
            buf.writeItem(StackUtils.singleCopy(stack));
            buf.writeVarInt(stack.getCount());
            buf.writeFloat(output.chance());
        });
    }

    public static List<ItemOutput> readItemOutputs(FriendlyByteBuf buffer) {
        return buffer.readList(buf -> {
            ItemStack stack = buf.readItem();
            stack.setCount(buf.readVarInt());
            return new ItemOutput(stack, buf.readFloat());
        });
    }

    public static void writeFluidOutputs(FriendlyByteBuf buffer, List<FluidOutput> outputs) {
        buffer.writeCollection(outputs, (buf, output) -> {
            buf.writeFluidStack(output.stack());
            buf.writeFloat(output.chance());
        });
    }

    public static List<FluidOutput> readFluidOutputs(FriendlyByteBuf buffer) {
        return buffer.readList(buf -> {
            FluidStack stack = buf.readFluidStack();
            return new FluidOutput(stack, buf.readFloat());
        });
    }
}
