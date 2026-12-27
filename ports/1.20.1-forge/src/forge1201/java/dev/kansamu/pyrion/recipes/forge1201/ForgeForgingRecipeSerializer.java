package dev.kansamu.pyrion.recipes.forge1201;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;

/** Gson and network serializer for Pyrion forging plans on Forge 1.20.1. */
public final class ForgeForgingRecipeSerializer implements RecipeSerializer<ForgeForgingRecipe> {
    @Override
    public ForgeForgingRecipe fromJson(ResourceLocation id, JsonObject json) {
        try {
            JsonArray inputArray = GsonHelper.getAsJsonArray(json, "inputs");
            List<ForgeForgingRecipe.Material> inputs = new ArrayList<>(inputArray.size());
            for (JsonElement element : inputArray) {
                JsonObject input = GsonHelper.convertToJsonObject(element, "inputs[]");
                int count = GsonHelper.getAsInt(input, "count", 1);
                inputs.add(new ForgeForgingRecipe.Material(
                        Ingredient.fromJson(GsonHelper.getAsJsonObject(input, "ingredient")), count));
            }
            ItemStack result = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
            int cost = GsonHelper.getAsInt(json, "pyrion", 0);
            int ticks = GsonHelper.getAsInt(json, "ticks", 1);
            String operation = GsonHelper.getAsString(json, "operation", "generic");
            boolean upgrade = GsonHelper.getAsBoolean(json, "upgrade", false);
            return new ForgeForgingRecipe(id, inputs, cost, ticks, result, operation, upgrade);
        } catch (RuntimeException exception) {
            if (exception instanceof JsonParseException) throw exception;
            throw new JsonParseException("Invalid Pyrion forging recipe " + id + ": " + exception.getMessage(), exception);
        }
    }

    @Override
    public ForgeForgingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        List<ForgeForgingRecipe.Material> inputs = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            inputs.add(new ForgeForgingRecipe.Material(Ingredient.fromNetwork(buffer), buffer.readVarInt()));
        }
        int cost = buffer.readVarInt();
        int ticks = buffer.readVarInt();
        String operation = buffer.readUtf(32);
        boolean upgrade = buffer.readBoolean();
        ItemStack result = buffer.readItem();
        return new ForgeForgingRecipe(id, inputs, cost, ticks, result, operation, upgrade);
    }

    @Override
    public void toNetwork(FriendlyByteBuf buffer, ForgeForgingRecipe recipe) {
        buffer.writeVarInt(recipe.inputs().size());
        for (ForgeForgingRecipe.Material input : recipe.inputs()) {
            input.ingredient().toNetwork(buffer);
            buffer.writeVarInt(input.count());
        }
        buffer.writeVarInt(recipe.pyrionCost());
        buffer.writeVarInt(recipe.ticks());
        buffer.writeUtf(recipe.operation(), 32);
        buffer.writeBoolean(recipe.upgrade());
        buffer.writeItem(recipe.getResultItem(null));
    }
}
