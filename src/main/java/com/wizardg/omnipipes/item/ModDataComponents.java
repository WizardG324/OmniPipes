package com.wizardg.omnipipes.item;

import com.wizardg.omnipipes.OmniPipes;
import com.mojang.serialization.Codec;
import com.wizardg.omnipipes.item.EnderCardItem.CardLink;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, OmniPipes.MODID);

    // Tag ids on a Tag Filter, each one matches the item tag and the fluid tag with that id.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<ResourceLocation>>> TAGS = COMPONENTS.registerComponentType("tags",
            builder -> builder.persistent(ResourceLocation.CODEC.listOf()).networkSynchronized(ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list())));

    // On a pipe filter entry: filters the fluid or chemical the item holds instead of the item itself.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> FILTER_CONTENTS = COMPONENTS.registerComponentType("filter_contents",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    // Pipe Configurator: true while in copy/paste mode (configuration is the default), and the settings it copied.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> COPY_MODE = COMPONENTS.registerComponentType("copy_mode",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    // Ender Card: its frequency and who set it, missing on a blank card.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CardLink>> CARD_LINK = COMPONENTS.registerComponentType("card_link",
            builder -> builder.persistent(CardLink.CODEC).networkSynchronized(CardLink.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> COPIED_SETTINGS = COMPONENTS.registerComponentType("copied_settings",
            builder -> builder.persistent(CompoundTag.CODEC).networkSynchronized(ByteBufCodecs.COMPOUND_TAG));
}
