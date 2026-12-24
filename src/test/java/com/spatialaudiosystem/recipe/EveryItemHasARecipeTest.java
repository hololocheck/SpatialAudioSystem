package com.spatialaudiosystem.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.spatialaudiosystem.SpatialAudioSystem;
import com.spatialaudiosystem.item.ModItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SAS-RECIPE-001: every item of the mod can be crafted. The sound handy shipped in 1.1.0 without a recipe and nobody
 * noticed until 2026-12-24, because a missing data file is an error nowhere: the item is simply creative-only.
 *
 * <p>The items are the registry's, not a list kept here, and each file goes through vanilla's own recipe codec.
 */
class EveryItemHasARecipeTest {

    private static final RegistryAccess REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    /** {@code data/spatialaudiosystem/recipe/<name>.json} as the game reads it; null when there is no such file. */
    private static Recipe<?> recipe(String name) throws IOException {
        String path = "/data/" + SpatialAudioSystem.MOD_ID + "/recipe/" + name + ".json";
        try (InputStream in = SpatialAudioSystem.class.getResourceAsStream(path)) {
            if (in == null) return null;
            JsonElement json = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            return Recipe.CODEC.parse(REGISTRIES.createSerializationContext(JsonOps.INSTANCE), json).getOrThrow();
        }
    }

    @Test
    @DisplayName("SAS-RECIPE-001: every item the mod registers has a recipe that makes it")
    void everyItemHasARecipe() throws IOException {
        List<String> items = new ArrayList<>();
        List<String> withoutRecipe = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(SpatialAudioSystem.MOD_ID)) continue;
            items.add(id.getPath());
            Recipe<?> recipe = recipe(id.getPath());
            if (recipe == null || !recipe.getResultItem(REGISTRIES).is(item)) withoutRecipe.add(id.getPath());
        }
        assertThat(items).as("the registry holds the mod's items").contains("sound_handy", "playback_device");
        assertThat(withoutRecipe).as("items no recipe makes").isEmpty();
    }

    @Test
    @DisplayName("SAS-RECIPE-001: the sound handy is an ender pearl over redstone over a note block, iron on both sides")
    void theSoundHandysRecipe() throws IOException {
        // The user's decision, 2026-12-25.
        CraftingInput grid = CraftingInput.of(3, 3, Stream.of(
                Items.AIR, Items.ENDER_PEARL, Items.AIR,
                Items.IRON_INGOT, Items.REDSTONE, Items.IRON_INGOT,
                Items.IRON_INGOT, Items.NOTE_BLOCK, Items.IRON_INGOT).map(ItemStack::new).toList());

        CraftingRecipe recipe = (CraftingRecipe) recipe("sound_handy");

        assertThat(recipe).isNotNull();
        assertThat(recipe.matches(grid, null)).isTrue();
        ItemStack made = recipe.assemble(grid, REGISTRIES);
        assertThat(made.is(ModItems.SOUND_HANDY.get())).isTrue();
        assertThat(made.getCount()).isEqualTo(1);
    }
}
