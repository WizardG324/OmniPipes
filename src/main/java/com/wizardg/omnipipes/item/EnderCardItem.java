package com.wizardg.omnipipes.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.compat.ftbteams.FtbTeamsCompat;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

// Goes in an Ender Linker. Linkers holding cards with the same frequency join the pipe networks touching them.
public class EnderCardItem extends Item {
    public record CardLink(UUID frequency, UUID owner, String ownerName) {
        public static final Codec<CardLink> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("frequency").forGetter(CardLink::frequency),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(CardLink::owner),
                Codec.STRING.fieldOf("owner_name").forGetter(CardLink::ownerName)).apply(i, CardLink::new));
        public static final StreamCodec<ByteBuf, CardLink> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, CardLink::frequency, UUIDUtil.STREAM_CODEC, CardLink::owner,
                ByteBufCodecs.STRING_UTF8, CardLink::ownerName, CardLink::new);
    }

    public EnderCardItem(Properties properties) {
        super(properties);
    }

    public static @Nullable CardLink link(ItemStack stack) {
        return stack.get(ModDataComponents.CARD_LINK);
    }

    // The card's owner, and with FTB Teams installed, players on the owner's team.
    public static boolean canUse(CardLink link, Player player) {
        return link.owner().equals(player.getUUID()) || OmniPipes.FTB_TEAMS_LOADED && FtbTeamsCompat.sameTeam(link.owner(), player.getUUID());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        CardLink link = link(stack);
        if (link == null) {
            builder.accept(Component.translatable("tooltip.omni_pipes.ender_card.blank").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.translatable("tooltip.omni_pipes.ender_card.copy_hint").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        builder.accept(Component.translatable("tooltip.omni_pipes.ender_card.frequency", link.frequency().toString().substring(0, 8)).withStyle(ChatFormatting.AQUA));
        builder.accept(Component.translatable("tooltip.omni_pipes.ender_card.owner", link.ownerName()).withStyle(ChatFormatting.GRAY));
    }
}
