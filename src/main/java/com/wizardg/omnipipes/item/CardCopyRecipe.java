package com.wizardg.omnipipes.item;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

// A set Ender Card plus blank ones: every card comes out on the set card's frequency, like cloning a map.
public class CardCopyRecipe extends CustomRecipe {
    public CardCopyRecipe(CraftingBookCategory category) {
        super(category);
    }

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
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return copy(input);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.CARD_COPY.get();
    }
}
