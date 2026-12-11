package com.wizardg.omnipipes.block.custom;

import com.mojang.serialization.MapCodec;
import com.wizardg.omnipipes.block.entity.EnderLinkerBlockEntity;
import com.wizardg.omnipipes.item.EnderCardItem;
import com.wizardg.omnipipes.item.ModDataComponents;
import com.wizardg.omnipipes.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.UUID;

// Right-click with an Ender Card to put it in, sneak + right-click with an empty hand to take it out. Both need the card's owner or team.
public class EnderLinkerBlock extends BaseEntityBlock {
    public static final MapCodec<EnderLinkerBlock> CODEC = simpleCodec(EnderLinkerBlock::new);
    public static final BooleanProperty LINKED = BooleanProperty.create("linked"); // holds a card

    public EnderLinkerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LINKED, false));
    }

    @Override
    protected MapCodec<EnderLinkerBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LINKED);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.ENDER_CARD.get()) || !(level.getBlockEntity(pos) instanceof EnderLinkerBlockEntity linker))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level.isClientSide()) return InteractionResult.SUCCESS; // the client has no card or team data to check
        if (!linker.card().isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.omni_pipes.ender_linker.full"));
            return InteractionResult.FAIL;
        }
        EnderCardItem.CardLink link = EnderCardItem.link(stack);
        if (link != null && !EnderCardItem.canUse(link, player)) {
            player.sendOverlayMessage(Component.translatable("message.omni_pipes.ender_linker.not_owner", link.ownerName()));
            return InteractionResult.FAIL;
        }
        ItemStack card = stack.copyWithCount(1);
        // A blank card gets its frequency here, owned by whoever put it in.
        if (link == null) card.set(ModDataComponents.CARD_LINK, new EnderCardItem.CardLink(UUID.randomUUID(), player.getUUID(), player.getGameProfile().name()));
        stack.consume(1, player);
        linker.setCard(card);
        return InteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof EnderLinkerBlockEntity linker) || linker.card().isEmpty())
            return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        EnderCardItem.CardLink link = EnderCardItem.link(linker.card());
        if (link != null && !EnderCardItem.canUse(link, player)) {
            player.sendOverlayMessage(Component.translatable("message.omni_pipes.ender_linker.not_owner", link.ownerName()));
            return InteractionResult.FAIL;
        }
        ItemStack card = linker.card();
        linker.setCard(ItemStack.EMPTY);
        if (!player.addItem(card)) player.drop(card, false);
        return InteractionResult.CONSUME;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnderLinkerBlockEntity(pos, state);
    }
}
