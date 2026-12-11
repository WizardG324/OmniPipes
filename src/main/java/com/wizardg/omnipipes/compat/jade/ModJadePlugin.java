package com.wizardg.omnipipes.compat.jade;

import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.block.custom.EnderLinkerBlock;
import com.wizardg.omnipipes.block.custom.PipeBlock;
import com.wizardg.omnipipes.block.entity.EnderLinkerBlockEntity;
import com.wizardg.omnipipes.item.EnderCardItem;
import com.wizardg.omnipipes.block.entity.PipeBlockEntity;
import com.wizardg.omnipipes.compat.pneumaticcraft.PneumaticCompat;
import com.wizardg.omnipipes.util.ModFormat;
import com.wizardg.omnipipes.util.ModTags;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.DyeColor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;

// Shows the looked at pipe connection's mode, and for extracting sides what it moves plus its speed and amounts.
@WailaPlugin
public class ModJadePlugin implements IWailaPlugin {
    public static final ResourceLocation PIPE = ResourceLocation.fromNamespaceAndPath(OmniPipes.MODID, "pipe");
    public static final ResourceLocation ENDER_LINKER = ResourceLocation.fromNamespaceAndPath(OmniPipes.MODID, "ender_linker");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(PipeDataProvider.INSTANCE, PipeBlockEntity.class);
        registration.registerBlockDataProvider(LinkerDataProvider.INSTANCE, EnderLinkerBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(PipeTooltipProvider.INSTANCE, PipeBlock.class);
        registration.registerBlockComponent(LinkerTooltipProvider.INSTANCE, EnderLinkerBlock.class);
    }

    // The server and client halves are separate providers that share the same uid.
    public enum PipeDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        // Everything that only lives in the block entity, for the connection the player looks at.
        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof PipeBlockEntity be)) return;
            Direction dir = PipeBlock.clickedSide(accessor.getPosition(), accessor.getHitResult());
            PipeBlockEntity.Rates rates = be.rates(dir);
            data.putInt("side", dir.ordinal());
            data.putInt("speed", be.getSpeed(dir));
            data.putBoolean("creative", be.isCreative(dir));
            data.putInt("items", rates.items());
            data.putInt("fluid", be.movesType(dir, ModTags.Items.FLUID_UPGRADE_COMPAT) ? rates.fluid() : -1);
            data.putInt("energy", be.movesType(dir, ModTags.Items.ENERGY_UPGRADE_COMPAT) ? rates.energy() : -1);
            data.putInt("chemical", OmniPipes.MEKANISM_LOADED && be.movesType(dir, ModTags.Items.CHEMICAL_UPGRADE_COMPAT) ? rates.chemical() : -1);
            data.putBoolean("heat", OmniPipes.MEKANISM_LOADED && be.movesType(dir, ModTags.Items.HEAT_UPGRADE_COMPAT));
            data.putDouble("pressure", OmniPipes.PNEUMATICCRAFT_LOADED ? PneumaticCompat.bar(be, dir) : 0);
            data.putInt("source", OmniPipes.ARS_NOUVEAU_LOADED && be.movesType(dir, ModTags.Items.SOURCE_UPGRADE_COMPAT) ? rates.source() : -1);
            data.putInt("insert_channel", be.getInsertChannel(dir));
            data.putInt("extract_channel", be.getExtractChannel(dir));
        }

        @Override
        public ResourceLocation getUid() {
            return PIPE;
        }
    }

    // The card's owner and how many other linkers it reaches.
    public enum LinkerDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof EnderLinkerBlockEntity linker)) return;
            EnderCardItem.CardLink link = EnderCardItem.link(linker.card());
            if (link == null) return;
            data.putString("owner", link.ownerName());
            data.putInt("linked", linker.linked().size() - 1);
        }

        @Override
        public ResourceLocation getUid() {
            return ENDER_LINKER;
        }
    }

    public enum LinkerTooltipProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("owner")) {
                tooltip.add(Component.translatable("jade.omni_pipes.linker.empty"));
                return;
            }

            tooltip.add(Component.translatable("jade.omni_pipes.linker.owner", data.getString("owner")));
            tooltip.add(Component.translatable("jade.omni_pipes.linker.linked", data.getInt("linked")));
        }

        @Override
        public ResourceLocation getUid() {
            return ENDER_LINKER;
        }
    }

    public enum PipeTooltipProvider implements IBlockComponentProvider {
        INSTANCE;

        // Only for block connections, the plain pipe and pipe-to-pipe arms show nothing extra.
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            Direction dir = PipeBlock.clickedSide(accessor.getPosition(), accessor.getHitResult());
            PipeBlock.Side mode = accessor.getBlockState().getValue(PipeBlock.SIDES.get(dir));
            if (!PipeBlock.isPort(mode)) return;
            // Mode line, "Insert" and "Extract" take their channel's color once the server data for this side is in.
            CompoundTag data = accessor.getServerData();
            boolean ready = (data.contains("side") ? data.getInt("side") : -1) == dir.ordinal();
            MutableComponent insert = channelColored("jade.omni_pipes.mode.insert", ready ? data.getInt("insert_channel") : -1);
            MutableComponent extract = channelColored("jade.omni_pipes.mode.extract", ready ? data.getInt("extract_channel") : -1);
            Component modeName = switch (mode) {
                case INSERT -> insert;
                case EXTRACT -> extract;
                default -> Component.translatable("jade.omni_pipes.mode.both", insert, extract);
            };
            tooltip.add(Component.translatable("jade.omni_pipes.mode", modeName));
            if (!mode.extracts() || !ready) return;

            int speed = data.getInt("speed");
            if (data.getBoolean("creative")) {
                tooltip.add(Component.translatable("jade.omni_pipes.transferring", Component.translatable("jade.omni_pipes.everything")));
                tooltip.add(Component.translatable("jade.omni_pipes.stats", speed, Component.translatable("jade.omni_pipes.unlimited")));
                return;
            }
            List<Component> types = new ArrayList<>(List.of(Component.translatable("jade.omni_pipes.type.items")));
            List<Component> amounts = new ArrayList<>(List.of(Component.literal(String.valueOf(data.getInt("items")))));
            int fluid = (data.contains("fluid") ? data.getInt("fluid") : -1);
            int energy = (data.contains("energy") ? data.getInt("energy") : -1);
            int chemical = (data.contains("chemical") ? data.getInt("chemical") : -1);
            int source = (data.contains("source") ? data.getInt("source") : -1);
            if (fluid >= 0) {
                types.add(Component.translatable("jade.omni_pipes.type.fluids"));
                amounts.add(Component.translatable("jade.omni_pipes.fluid", ModFormat.decimal(fluid / 1000.0)));
            }
            if (energy >= 0) {
                types.add(Component.translatable("jade.omni_pipes.type.energy"));
                amounts.add(Component.translatable("jade.omni_pipes.energy", ModFormat.compact(energy)));
            }
            if (chemical >= 0) {
                types.add(Component.translatable("jade.omni_pipes.type.chemicals"));
                amounts.add(Component.translatable("jade.omni_pipes.fluid", ModFormat.decimal(chemical / 1000.0)));
            }
            if (data.getBoolean("heat")) {
                types.add(Component.translatable("jade.omni_pipes.type.heat"));
                amounts.add(Component.translatable("jade.omni_pipes.instant"));
            }
            if (source >= 0) {
                types.add(Component.translatable("jade.omni_pipes.type.source"));
                amounts.add(Component.literal(ModFormat.compact(source)));
            }
            double pressure = data.getDouble("pressure");
            if (pressure > 0) {
                types.add(Component.translatable("jade.omni_pipes.type.pressure"));
                amounts.add(pressure == Double.MAX_VALUE ? Component.translatable("jade.omni_pipes.instant") // creative
                        : Component.translatable("jade.omni_pipes.pressure", ModFormat.decimal(pressure)));
            }
            tooltip.add(Component.translatable("jade.omni_pipes.transferring", join(types)));
            tooltip.add(Component.translatable("jade.omni_pipes.stats", speed, join(amounts)));
        }

        // Lightened toward white so dark dyes like black and blue stay readable on Jade's dark box. -1 = no color yet.
        private static MutableComponent channelColored(String key, int channel) {
            MutableComponent text = Component.translatable(key);
            if (channel < 0) return text;
            return text.withColor(FastColor.ARGB32.lerp(0.35f, FastColor.ARGB32.opaque(DyeColor.byId(channel).getTextColor()), 0xFFFFFFFF));
        }

        private static Component join(List<Component> parts) {
            MutableComponent joined = Component.empty();
            for (int i = 0; i < parts.size(); i++) joined.append(i == 0 ? Component.empty() : Component.literal(", ")).append(parts.get(i));
            return joined;
        }

        @Override
        public ResourceLocation getUid() {
            return PIPE;
        }
    }
}
