package com.wizardg.omnipipes.item;

import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.block.custom.PipeBlock;
import com.wizardg.omnipipes.config.ServerConfig;
import com.wizardg.omnipipes.util.ModFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.LevelReader;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public class UpgradeItem extends Item {
    public UpgradeItem(Properties properties) {
        super(properties);
    }

    // Vanilla skips the block when sneaking with an item in hand, this lets shift right click reach pipes to install upgrades.
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return level.getBlockState(pos).getBlock() instanceof PipeBlock;
    }

    // What the upgrade does, tiers show their rates from the server config (defaults when no world is loaded).
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String key = "tooltip.omni_pipes.";
        int tier = ModItems.TIER_UPGRADES.stream().map(t -> t.get()).toList().indexOf(this);
        if (tier >= 0) {
            ServerConfig.Rates rates = ServerConfig.upgradeTiers.get(tier);
            tooltip.add(Component.translatable(key + "speed", value(rates.transferRate())).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable(key + "amounts", value(rates.itemTransferRate()),
                    ModFormat.decimal(value(rates.fluidTransferRate()) / 1000.0), ModFormat.compact(value(rates.energyTransferRate()))).withStyle(ChatFormatting.GRAY));
            if (OmniPipes.MEKANISM_LOADED)
                tooltip.add(Component.translatable(key + "chemical_amount", ModFormat.decimal(value(ServerConfig.chemicalTiers.get(tier)) / 1000.0)).withStyle(ChatFormatting.GRAY));
            if (OmniPipes.ARS_NOUVEAU_LOADED)
                tooltip.add(Component.translatable(key + "source_amount", ModFormat.compact(value(ServerConfig.sourceTiers.get(tier)))).withStyle(ChatFormatting.GRAY));
        } else if (ModItems.PRESSURE_UPGRADES.stream().anyMatch(upgrade -> stack.is(upgrade.get()))) {
            ModConfigSpec.ConfigValue<Double> bar = stack.is(ModItems.REINFORCED_PRESSURE_UPGRADE.get()) ? ServerConfig.reinforcedPressure
                    : stack.is(ModItems.ADVANCED_PRESSURE_UPGRADE.get()) ? ServerConfig.advancedPressure : ServerConfig.basicPressure;
            double value = ServerConfig.SPEC.isLoaded() ? bar.get() : bar.getDefault();
            tooltip.add(Component.translatable(key + "upgrade.pressure_upgrade", ModFormat.decimal(value)).withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable(key + "upgrade." + stack.getItem().builtInRegistryHolder().key().location().getPath()).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable(key + "install").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static int value(ModConfigSpec.ConfigValue<Integer> config) {
        return ServerConfig.SPEC.isLoaded() ? config.get() : config.getDefault();
    }
}
