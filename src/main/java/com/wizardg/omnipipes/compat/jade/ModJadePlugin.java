package com.wizardg.omnipipes.compat.jade;

import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.block.custom.EnderLinkerBlock;
import com.wizardg.omnipipes.block.custom.PipeBlock;
import com.wizardg.omnipipes.block.entity.EnderLinkerBlockEntity;
import com.wizardg.omnipipes.block.entity.PipeBlockEntity;
import com.wizardg.omnipipes.item.EnderCardItem;
import com.wizardg.omnipipes.item.ModItems;
import com.wizardg.omnipipes.util.ModTags;
import com.wizardg.omnipipes.util.ModFormat;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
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
    public static final Identifier PIPE = Identifier.fromNamespaceAndPath(OmniPipes.MODID, "pipe");
    public static final Identifier ENDER_LINKER = Identifier.fromNamespaceAndPath(OmniPipes.MODID, "ender_linker");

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

    // Jade 26.1 needs the server and client halves as separate providers, they share the same uid.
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
            data.putInt("items", be.movesItems(dir) ? rates.items() : -1);
            data.putInt("fluid", be.movesType(dir, ModTags.Items.FLUID_UPGRADE_COMPAT) ? rates.fluid() : -1);
            data.putInt("energy", be.movesType(dir, ModTags.Items.ENERGY_UPGRADE_COMPAT) ? rates.energy() : -1);
            data.putInt("rift", OmniPipes.RIFTS_LOADED && be.movesType(dir, ModTags.Items.RIFT_UPGRADE_COMPAT) ? rates.rift() : -1);
            data.putInt("insert_channel", be.getInsertChannel(dir));
            data.putInt("extract_channel", be.getExtractChannel(dir));
        }

        @Override
        public Identifier getUid() {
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
        public Identifier getUid() {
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
            tooltip.add(Component.translatable("jade.omni_pipes.linker.owner", data.getStringOr("owner", "")));
            tooltip.add(Component.translatable("jade.omni_pipes.linker.linked", data.getIntOr("linked", 0)));
        }

        @Override
        public Identifier getUid() {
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
            boolean ready = data.getIntOr("side", -1) == dir.ordinal();
            MutableComponent insert = channelColored("jade.omni_pipes.mode.insert", ready ? data.getIntOr("insert_channel", 0) : -1);
            MutableComponent extract = channelColored("jade.omni_pipes.mode.extract", ready ? data.getIntOr("extract_channel", 0) : -1);
            Component modeName = switch (mode) {
                case INSERT -> insert;
                case EXTRACT -> extract;
                default -> Component.translatable("jade.omni_pipes.mode.both", insert, extract);
            };
            tooltip.add(Component.translatable("jade.omni_pipes.mode", modeName));
            if (!mode.extracts() || !ready) return;

            int speed = data.getIntOr("speed", 0);
            if (data.getBooleanOr("creative", false)) {
                tooltip.add(Component.translatable("jade.omni_pipes.transferring", Component.translatable("jade.omni_pipes.everything")));
                tooltip.add(Component.translatable("jade.omni_pipes.stats", speed, Component.translatable("jade.omni_pipes.unlimited")));
                return;
            }
            List<Component> types = new ArrayList<>();
            List<Component> amounts = new ArrayList<>();
            int items = data.getIntOr("items", -1);
            int fluid = data.getIntOr("fluid", -1);
            int energy = data.getIntOr("energy", -1);
            int rift = data.getIntOr("rift", -1);
            if (items >= 0) {
                types.add(Component.translatable("jade.omni_pipes.type.items"));
                amounts.add(Component.literal(String.valueOf(items)));
            }
            if (fluid >= 0) {
                types.add(Component.translatable("jade.omni_pipes.type.fluids"));
                amounts.add(Component.translatable("jade.omni_pipes.fluid", ModFormat.decimal(fluid / 1000.0)));
            }
            if (energy >= 0) {
                types.add(Component.translatable("jade.omni_pipes.type.energy"));
                amounts.add(Component.translatable("jade.omni_pipes.energy", ModFormat.compact(energy)));
            }
            if (rift >= 0) {
                types.add(Component.translatable("jade.omni_pipes.type.rift"));
                amounts.add(Component.translatable("jade.omni_pipes.rift", ModFormat.compact(rift)));
            }
            if (types.isEmpty()) return; // requireItemUpgrade on and no type upgrades
            tooltip.add(Component.translatable("jade.omni_pipes.transferring", join(types)));
            tooltip.add(Component.translatable("jade.omni_pipes.stats", speed, join(amounts)));
        }

        // Lightened toward white so dark dyes like black and blue stay readable on Jade's dark box. -1 = no color yet.
        private static MutableComponent channelColored(String key, int channel) {
            MutableComponent text = Component.translatable(key);
            if (channel < 0) return text;
            return text.withColor(ARGB.srgbLerp(0.35f, ARGB.opaque(DyeColor.byId(channel).getTextColor()), 0xFFFFFFFF));
        }

        private static Component join(List<Component> parts) {
            MutableComponent joined = Component.empty();
            for (int i = 0; i < parts.size(); i++) joined.append(i == 0 ? Component.empty() : Component.literal(", ")).append(parts.get(i));
            return joined;
        }

        @Override
        public Identifier getUid() {
            return PIPE;
        }
    }
}
