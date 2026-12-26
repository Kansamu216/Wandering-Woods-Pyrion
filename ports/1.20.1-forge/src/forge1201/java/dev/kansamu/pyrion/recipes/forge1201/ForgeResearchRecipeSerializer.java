package dev.kansamu.pyrion.recipes.forge1201;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.kansamu.pyrion.recipes.domain.ResearchBeatSpec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Forge 1.20.1 Gson and FriendlyByteBuf serializer for the research probe. */
public final class ForgeResearchRecipeSerializer implements RecipeSerializer<ForgeResearchRecipe> {
    @Override
    public ForgeResearchRecipe fromJson(ResourceLocation id, JsonObject json) {
        try {
            JsonArray cellArray = GsonHelper.getAsJsonArray(json, "cells");
            List<Integer> forwards = new ArrayList<>(cellArray.size());
            List<Integer> rights = new ArrayList<>(cellArray.size());
            List<Ingredient> ingredients = new ArrayList<>(cellArray.size());
            List<Boolean> consumes = new ArrayList<>(cellArray.size());
            List<Integer> pyrionCosts = new ArrayList<>(cellArray.size());
            for (JsonElement element : cellArray) {
                JsonObject cell = GsonHelper.convertToJsonObject(element, "cells[]");
                forwards.add(GsonHelper.getAsInt(cell, "forward"));
                rights.add(GsonHelper.getAsInt(cell, "right", 0));
                ingredients.add(Ingredient.fromJson(cell.get("ingredient")));
                consumes.add(GsonHelper.getAsBoolean(cell, "consume", false));
                pyrionCosts.add(GsonHelper.getAsInt(cell, "pyrion", 0));
            }

            JsonArray beatArray = GsonHelper.getAsJsonArray(json, "beats");
            List<Integer> beatTicks = new ArrayList<>(beatArray.size());
            List<Integer> beatCells = new ArrayList<>(beatArray.size());
            List<String> beatMotions = new ArrayList<>(beatArray.size());
            List<Integer> beatDurations = new ArrayList<>(beatArray.size());
            for (JsonElement element : beatArray) {
                JsonObject beat = GsonHelper.convertToJsonObject(element, "beats[]");
                beatTicks.add(GsonHelper.getAsInt(beat, "tick"));
                beatCells.add(GsonHelper.getAsInt(beat, "cell"));
                beatMotions.add(GsonHelper.getAsString(beat, "motion"));
                beatDurations.add(GsonHelper.getAsInt(beat, "duration"));
            }

            Optional<ItemStack> result = json.has("result")
                    ? Optional.of(ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result")))
                    : Optional.empty();
            return new ForgeResearchRecipe(
                    id,
                    GsonHelper.getAsString(json, "study"),
                    GsonHelper.getAsString(json, "finding"),
                    forwards,
                    rights,
                    ingredients,
                    consumes,
                    pyrionCosts,
                    beatTicks,
                    beatCells,
                    beatMotions,
                    beatDurations,
                    result);
        } catch (RuntimeException exception) {
            if (exception instanceof JsonParseException) {
                throw exception;
            }
            throw new JsonParseException("Invalid Pyrion research recipe " + id + ": " + exception.getMessage(), exception);
        }
    }

    @Override
    public ForgeResearchRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
        int cellCount = buffer.readVarInt();
        List<Integer> forwards = new ArrayList<>(cellCount);
        List<Integer> rights = new ArrayList<>(cellCount);
        List<Ingredient> ingredients = new ArrayList<>(cellCount);
        List<Boolean> consumes = new ArrayList<>(cellCount);
        List<Integer> pyrionCosts = new ArrayList<>(cellCount);
        for (int index = 0; index < cellCount; index++) {
            forwards.add(buffer.readInt());
            rights.add(buffer.readInt());
            ingredients.add(Ingredient.fromNetwork(buffer));
            consumes.add(buffer.readBoolean());
            pyrionCosts.add(buffer.readVarInt());
        }

        int beatCount = buffer.readVarInt();
        List<Integer> beatTicks = new ArrayList<>(beatCount);
        List<Integer> beatCells = new ArrayList<>(beatCount);
        List<String> beatMotions = new ArrayList<>(beatCount);
        List<Integer> beatDurations = new ArrayList<>(beatCount);
        for (int index = 0; index < beatCount; index++) {
            beatTicks.add(buffer.readInt());
            beatCells.add(buffer.readInt());
            beatMotions.add(buffer.readUtf(ResearchBeatSpec.MAX_MOTION_LENGTH));
            beatDurations.add(buffer.readInt());
        }

        String study = buffer.readUtf(ResearchRecipeSerializerLimits.MAX_TEXT_LENGTH);
        String finding = buffer.readUtf(ResearchRecipeSerializerLimits.MAX_TEXT_LENGTH);
        Optional<ItemStack> result = buffer.readBoolean()
                ? Optional.of(buffer.readItem())
                : Optional.empty();
        return new ForgeResearchRecipe(
                id,
                study,
                finding,
                forwards,
                rights,
                ingredients,
                consumes,
                pyrionCosts,
                beatTicks,
                beatCells,
                beatMotions,
                beatDurations,
                result);
    }

    @Override
    public void toNetwork(FriendlyByteBuf buffer, ForgeResearchRecipe recipe) {
        List<dev.kansamu.pyrion.recipes.domain.ResearchCellSpec> cells = recipe.spec().cells();
        buffer.writeVarInt(cells.size());
        for (int index = 0; index < cells.size(); index++) {
            dev.kansamu.pyrion.recipes.domain.ResearchCellSpec cell = cells.get(index);
            buffer.writeInt(cell.forward());
            buffer.writeInt(cell.right());
            recipe.getIngredients().get(index).toNetwork(buffer);
            buffer.writeBoolean(cell.consume());
            buffer.writeVarInt(cell.pyrion());
        }

        List<ResearchBeatSpec> beats = recipe.spec().beats();
        buffer.writeVarInt(beats.size());
        for (ResearchBeatSpec beat : beats) {
            buffer.writeInt(beat.tick());
            buffer.writeInt(beat.cell());
            buffer.writeUtf(beat.motion(), ResearchBeatSpec.MAX_MOTION_LENGTH);
            buffer.writeInt(beat.duration());
        }

        buffer.writeUtf(recipe.spec().study(), ResearchRecipeSerializerLimits.MAX_TEXT_LENGTH);
        buffer.writeUtf(recipe.spec().finding(), ResearchRecipeSerializerLimits.MAX_TEXT_LENGTH);
        boolean hasResult = !recipe.getResultItem(null).isEmpty();
        buffer.writeBoolean(hasResult);
        if (hasResult) {
            buffer.writeItem(recipe.getResultItem(null));
        }
    }
}
