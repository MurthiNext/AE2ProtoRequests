package com.murthinext.ae2pr.recipe.world_interaction;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.registries.ForgeRegistries;

public sealed interface WorldInteractionCircumstance
        permits WorldInteractionCircumstance.Explosion, WorldInteractionCircumstance.Fluid {

    boolean matches(FluidState state);

    List<net.minecraft.world.level.material.Fluid> getFluids();

    void toNetwork(FriendlyByteBuf buffer);

    static WorldInteractionCircumstance fromJson(JsonObject json) {
        return switch (GsonHelper.getAsString(json, "type")) {
            case "fluid" ->
                new Fluid(
                        TagKey.create(Registries.FLUID, ResourceLocation.parse(GsonHelper.getAsString(json, "tag"))),
                        GsonHelper.getAsBoolean(json, "source_only", true));
            case "explosion" -> new Explosion();
            default -> throw new JsonSyntaxException("Unknown world interaction circumstance type");
        };
    }

    static WorldInteractionCircumstance fromNetwork(FriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) {
            return new Explosion();
        }
        return new Fluid(
                TagKey.create(Registries.FLUID, buffer.readResourceLocation()), buffer.readBoolean());
    }

    record Explosion() implements WorldInteractionCircumstance {

        @Override
        public boolean matches(FluidState state) {
            return false;
        }

        @Override
        public List<net.minecraft.world.level.material.Fluid> getFluids() {
            return List.of();
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer) {
            buffer.writeBoolean(false);
        }
    }

    record Fluid(TagKey<net.minecraft.world.level.material.Fluid> fluidTag, boolean sourceOnly)
            implements WorldInteractionCircumstance {

        public Fluid {
            Objects.requireNonNull(fluidTag, "fluidTag");
        }

        @Override
        public boolean matches(FluidState state) {
            return !state.isEmpty() && state.is(fluidTag) && (!sourceOnly || state.isSource());
        }

        @Override
        public List<net.minecraft.world.level.material.Fluid> getFluids() {
            return ForgeRegistries.FLUIDS.tags().getTag(fluidTag).stream()
                    .filter(fluid -> fluid != Fluids.EMPTY
                            && (!sourceOnly || fluid.defaultFluidState().isSource()))
                    .toList();
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer) {
            buffer.writeBoolean(true);
            buffer.writeResourceLocation(fluidTag.location());
            buffer.writeBoolean(sourceOnly);
        }
    }
}
