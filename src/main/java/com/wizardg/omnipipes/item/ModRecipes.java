package com.wizardg.omnipipes.item;

import com.wizardg.omnipipes.OmniPipes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, OmniPipes.MODID);

    public static final Supplier<RecipeSerializer<CardCopyRecipe>> CARD_COPY =
            SERIALIZERS.register("ender_card_copy", () -> new SimpleCraftingRecipeSerializer<>(CardCopyRecipe::new));
}
