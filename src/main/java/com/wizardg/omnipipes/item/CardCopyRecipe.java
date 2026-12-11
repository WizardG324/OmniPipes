package com.wizardg.omnipipes.item;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

// A set Ender Card plus blank ones: every card comes out on the set card's frequency, like cloning a map.
public class CardCopyRecipe extends CustomRecipe {
    public static final CardCopyRecipe INSTANCE = new CardCopyRecipe();
    public static final RecipeSerializer<CardCopyRecipe> SERIALIZER = new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    private static ItemStack copy(CraftingInput input) {
        ItemStack set = ItemStack.EMPTY;
        int blanks = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (!stack.is(ModItems.ENDER_CARD.get())) return ItemStack.EMPTY;
            if (EnderCardItem.link(stack) == null) blanks++;
            else if (set.isEmpty()) set = stack;
            else return ItemStack.EMPTY;
        }
        return set.isEmpty() || blanks == 0 ? ItemStack.EMPTY : set.copyWithCount(blanks + 1);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !copy(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return copy(input);
    }

    @Override
    public RecipeSerializer<CardCopyRecipe> getSerializer() {
        return SERIALIZER;
    }
}
