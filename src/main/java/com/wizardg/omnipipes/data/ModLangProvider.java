package com.wizardg.omnipipes.data;

import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.block.ModBlocks;
import com.wizardg.omnipipes.item.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ModLangProvider extends LanguageProvider {

    public ModLangProvider(PackOutput output) {
        super(output, OmniPipes.MODID, "en_us");
    }

    @Override
    protected void addTranslations() {
        //Creative Tab
        add("itemGroup.omni_pipes", "Omni Pipes");

        //Blocks
        add(ModBlocks.PIPE.get(), "Pipe");
        ModBlocks.COLORED_PIPES.forEach((color, pipe) -> add(pipe.get(), titleCase(color.getName()) + " Pipe"));
        add(ModBlocks.ENDER_LINKER.get(), "Ender Linker");

        //Ender Linker
        add(ModItems.ENDER_CARD.get(), "Ender Card");
        add("tooltip.omni_pipes.ender_card.blank", "Blank, gets a frequency when first put in an Ender Linker");
        add("tooltip.omni_pipes.ender_card.copy_hint", "Craft with a set card to copy its frequency");
        add("tooltip.omni_pipes.ender_card.frequency", "Frequency: %s");
        add("tooltip.omni_pipes.ender_card.owner", "Owner: %s");
        add("message.omni_pipes.ender_linker.full", "This linker already has a card, sneak + right-click with an empty hand to take it out");
        add("message.omni_pipes.ender_linker.not_owner", "This card belongs to %s");
        add("config.jade.plugin_omni_pipes.ender_linker", "Ender Linker");
        add("jade.omni_pipes.linker.empty", "No card");
        add("jade.omni_pipes.linker.owner", "Owner: %s");
        add("jade.omni_pipes.linker.linked", "Linked to %s other linkers");

        //Upgrades
        for (int t = 0; t < ModItems.TIER_UPGRADES.size(); t++) add(ModItems.TIER_UPGRADES.get(t).get(), "Tier " + (t + 1) + " Upgrade");
        add(ModItems.CREATIVE_UPGRADE.get(), "Creative Upgrade");
        add(ModItems.FLUID_UPGRADE.get(), "Fluid Upgrade");
        add(ModItems.ENERGY_UPGRADE.get(), "Energy Upgrade");
        add(ModItems.CHEMICAL_UPGRADE.get(), "Chemical Upgrade");
        add(ModItems.HEAT_UPGRADE.get(), "Heat Upgrade");
        add(ModItems.SOURCE_UPGRADE.get(), "Source Upgrade");
        add(ModItems.BASIC_PRESSURE_UPGRADE.get(), "Basic Pressure Upgrade");
        add(ModItems.ADVANCED_PRESSURE_UPGRADE.get(), "Advanced Pressure Upgrade");
        add(ModItems.REINFORCED_PRESSURE_UPGRADE.get(), "Reinforced Pressure Upgrade");

        //Jade
        add("config.jade.plugin_omni_pipes.pipe", "Pipe Connection");
        add("jade.omni_pipes.mode", "Mode: %s");
        add("jade.omni_pipes.mode.insert", "Insert");
        add("jade.omni_pipes.mode.extract", "Extract");
        add("jade.omni_pipes.mode.both", "%s & %s");
        add("jade.omni_pipes.transferring", "Transferring: %s");
        add("jade.omni_pipes.type.items", "Items");
        add("jade.omni_pipes.type.fluids", "Fluids");
        add("jade.omni_pipes.type.energy", "Energy");
        add("jade.omni_pipes.type.chemicals", "Chemicals");
        add("jade.omni_pipes.type.heat", "Heat");
        add("jade.omni_pipes.type.pressure", "Pressure");
        add("jade.omni_pipes.pressure", "%s bar/s");
        add("jade.omni_pipes.everything", "Everything");
        add("jade.omni_pipes.stats", "Stats: %st / %s");
        add("jade.omni_pipes.fluid", "%sB");
        add("jade.omni_pipes.energy", "%s FE");
        add("jade.omni_pipes.unlimited", "Unlimited");
        add("jade.omni_pipes.instant", "Instant");
        add("jade.omni_pipes.type.source", "Source");

        //Commands
        add("command.omni_pipes.stats", "%s pipes loaded in %s networks, %s extracting sides (%s sleeping)");
        add("command.omni_pipes.stats.activity", "Last %ss: %s ms/tick in pipes, %s transfers/s (%s moved something), %s network rebuilds/s");
        add("command.omni_pipes.stats.collecting", "Activity numbers are still being collected, try again in a few seconds");
        add("command.omni_pipes.networks.none", "No pipe networks loaded");
        add("command.omni_pipes.network", "%s pipes, %s targets, %s extracting sides (%s sleeping, %s blocked by full targets) at %s");
        add("command.omni_pipes.network.not_pipe", "No pipe found");
        add("command.omni_pipes.network.teleport", "Click to teleport (%s)");

        //Messages
        add("message.omni_pipes.upgrade.same_tier", "A tier upgrade of this type already exists");
        add("message.omni_pipes.upgrade.same_type", "An upgrade of this type already exists");
        add("message.omni_pipes.upgrade.type_full", "All type upgrade slots on this side are full");

        //Pipe Screen
        add("screen.omni_pipes.pipe", "Pipe - %s");
        for (Direction dir : Direction.values()) add("screen.omni_pipes.side." + dir.getName(), titleCase(dir.getName()));
        add("screen.omni_pipes.mode", "Mode: %s");
        add("screen.omni_pipes.side_title", "%s Side");
        add("screen.omni_pipes.filter_tab.extract", "Extract Filter");
        add("screen.omni_pipes.filter_tab.insert", "Insert Filter");
        add("screen.omni_pipes.scroll_more", "Scroll for more");
        add("screen.omni_pipes.strip.tier", "Tier");
        add("screen.omni_pipes.strip.types", "Types");
        add("screen.omni_pipes.short.redstone.disabled", "Ignore");
        add("screen.omni_pipes.short.redstone.low_signal", "Low");
        add("screen.omni_pipes.short.redstone.high_signal", "High");
        add("screen.omni_pipes.short.redstone.off", "Off");
        add("screen.omni_pipes.short.distribution.closest", "Closest");
        add("screen.omni_pipes.short.distribution.furthest", "Furthest");
        add("screen.omni_pipes.short.distribution.round_robin", "Robin");
        add("screen.omni_pipes.short.distribution.random", "Random");
        add("screen.omni_pipes.short.distribution.even", "Even");
        add("screen.omni_pipes.short.speed", "%s ticks");
        add("screen.omni_pipes.settings", "GUI Settings");
        add("screen.omni_pipes.settings.main_color", "Main color");
        add("screen.omni_pipes.settings.accent_color", "Accent color");
        add("screen.omni_pipes.settings.channel", "Channel");
        add("screen.omni_pipes.settings.custom", "Custom color");
        add("screen.omni_pipes.settings.hex", "Hex color");
        add("screen.omni_pipes.settings.filter_rows", "Filter rows");
        add("screen.omni_pipes.settings.side_controls", "Side controls");
        add("screen.omni_pipes.settings.side_controls.left", "Left of panel");
        add("screen.omni_pipes.settings.side_controls.row", "Row in panel");
        add("screen.omni_pipes.settings.labels", "Button labels");
        add("screen.omni_pipes.settings.labels.off", "Icons only");
        add("screen.omni_pipes.settings.labels.on", "Icons and text");
        add("screen.omni_pipes.mode.insert", "Insert");
        add("screen.omni_pipes.mode.insert.tooltip", "Receives resources from the network into this block");
        add("screen.omni_pipes.mode.extract", "Extract");
        add("screen.omni_pipes.mode.extract.tooltip", "Pulls resources out of this block into the network");
        add("screen.omni_pipes.mode.both", "Both");
        add("screen.omni_pipes.mode.both.tooltip", "Receives and extracts, use different channels to control where things go");
        add("screen.omni_pipes.redstone", "Redstone: %s");
        add("screen.omni_pipes.redstone.disabled", "Disabled");
        add("screen.omni_pipes.redstone.disabled.tooltip", "Redstone is ignored, this side always runs");
        add("screen.omni_pipes.redstone.low_signal", "Run on Low Signal");
        add("screen.omni_pipes.redstone.low_signal.tooltip", "Runs while the pipe gets a signal strength of 0-7, including no signal");
        add("screen.omni_pipes.redstone.high_signal", "Run on High Signal");
        add("screen.omni_pipes.redstone.high_signal.tooltip", "Runs while the pipe gets a signal strength of 8-15");
        add("screen.omni_pipes.redstone.off", "Off");
        add("screen.omni_pipes.redstone.off.tooltip", "This side is switched off and never runs");
        add("screen.omni_pipes.insert_channel", "Insert Channel: %s");
        add("screen.omni_pipes.insert_channel.tooltip", "Only receives from extract sides on the same channel");
        add("screen.omni_pipes.extract_channel", "Extract Channel: %s");
        add("screen.omni_pipes.extract_channel.tooltip", "Only sends to insert sides on the same channel");
        add("screen.omni_pipes.cycle_hint", "Left click: next, right click: back");
        add("screen.omni_pipes.channel", "Channel: %s");
        add("screen.omni_pipes.filter", "Filter: %s");
        add("screen.omni_pipes.speed", "Speed: every %s ticks (%ss)");
        add("screen.omni_pipes.speed.fastest", "Range: %s (fastest for this tier) to %s ticks");
        add("screen.omni_pipes.speed.hint", "Left click: slower, right click: faster, shift: by 10");
        add("screen.omni_pipes.distribution", "Distribution: %s");
        add("screen.omni_pipes.distribution.closest", "Closest");
        add("screen.omni_pipes.distribution.closest.tooltip", "Fills the nearest insert sides first");
        add("screen.omni_pipes.distribution.furthest", "Furthest");
        add("screen.omni_pipes.distribution.furthest.tooltip", "Fills the furthest insert sides first");
        add("screen.omni_pipes.distribution.round_robin", "Round Robin");
        add("screen.omni_pipes.distribution.round_robin.tooltip", "Each transfer starts at the next insert side, spreading items evenly");
        add("screen.omni_pipes.distribution.random", "Random");
        add("screen.omni_pipes.distribution.random.tooltip", "Sends to insert sides in a random order each transfer");
        add("screen.omni_pipes.distribution.even", "Split Evenly");
        add("screen.omni_pipes.distribution.even.tooltip", "Splits each transfer evenly across all insert sides");
        add("screen.omni_pipes.tab.extract", "Extract");
        add("screen.omni_pipes.tab.insert", "Insert");
        add("screen.omni_pipes.tab.extract.tooltip", "Extract Filter: controls what this side pulls out of the block");
        add("screen.omni_pipes.tab.insert.tooltip", "Insert Filter: controls what this side lets into the block");
        add("screen.omni_pipes.whitelist", "Whitelist");
        add("screen.omni_pipes.whitelist.tooltip", "Only what is in the list passes");
        add("screen.omni_pipes.blacklist", "Blacklist");
        add("screen.omni_pipes.blacklist.tooltip", "What is in the list is blocked, everything else passes");
        add("screen.omni_pipes.components.match", "Match Components");
        add("screen.omni_pipes.components.match.tooltip", "Items must match exactly, including enchantments, names and other data");
        add("screen.omni_pipes.components.ignore", "Ignore Components");
        add("screen.omni_pipes.components.ignore.tooltip", "Only the item type has to match");
        add("screen.omni_pipes.click.left", "Left Click: Filter for %s");
        add("screen.omni_pipes.click.right", "Right Click: Filter for %s");
        add("screen.omni_pipes.click.remove", "Right Click: Remove");
        add("screen.omni_pipes.pressure", "Pressure");
        add("screen.omni_pipes.filter_slot.tooltip", "Click with an item to filter it, right click to filter contents like fluids, chemicals, etc.");
        add("screen.omni_pipes.amount.none", "No amount set, moves any number");
        add("screen.omni_pipes.amount.extract", "Moves up to %s at a time");
        add("screen.omni_pipes.amount.insert", "Fills the target up to %s");
        add("screen.omni_pipes.amount.blacklist", "Amounts are ignored in blacklist mode");
        add(ModItems.TAG_FILTER.get(), "Tag Filter");
        add(ModItems.PIPE_CONFIGURATOR.get(), "Pipe Configurator");
        add("tooltip.omni_pipes.configurator.mode", "Mode: %s");
        add("tooltip.omni_pipes.configurator.mode.configure", "Configuration");
        add("tooltip.omni_pipes.configurator.mode.copy", "Copy/Paste Settings");
        add("tooltip.omni_pipes.configurator.empty", "Nothing copied yet");
        add("tooltip.omni_pipes.configurator.saved", "Settings Saved");
        add("tooltip.omni_pipes.configurator.copy_hint", "Shift + right-click a connection to copy, right-click one to paste");
        add("tooltip.omni_pipes.configurator.configure_hint", "Right-click a side to switch it off or back on, aim at the pipe's center for a side without an arm");
        add("tooltip.omni_pipes.configurator.dismantle_hint", "Shift + right-click a pipe to pick it up, upgrades included");
        add("tooltip.omni_pipes.configurator.switch_hint", "Shift + right-click the air to switch modes");
        add("message.omni_pipes.configurator.disabled", "%s side disconnected");
        add("message.omni_pipes.configurator.enabled", "%s side can connect again");
        add("message.omni_pipes.configurator.not_connection", "That side isn't connected to a block");
        add("message.omni_pipes.configurator.copied", "Copied the %s connection");
        add("message.omni_pipes.configurator.pasted", "Pasted onto the %s connection");
        add("message.omni_pipes.configurator.nothing_copied", "Nothing copied yet, shift + right-click a connection first");
        add("tooltip.omni_pipes.tag_filter.empty", "Right-click to add item or fluid tags");
        add("tooltip.omni_pipes.tag_filter.hint", "Put in a pipe filter slot to match everything in these tags");
        add("screen.omni_pipes.slot.tier", "Tier Upgrade Slot");
        add("screen.omni_pipes.slot.tier.tooltip", "Tier 1-4 or Creative Upgrade, sets how fast and how much this side extracts");
        add("screen.omni_pipes.slot.type", "Type Upgrade Slot");
        add("screen.omni_pipes.slot.type.tooltip", "Lets this side extract another type, like fluids or energy");
        add("screen.omni_pipes.tag_filter.matching", "Matching tags (Tab fills in the first)");
        add("screen.omni_pipes.tag_filter.scroll", "%s-%s of %s, scroll for more");
        add("screen.omni_pipes.tag_filter.input", "Tag");
        add("screen.omni_pipes.tag_filter.add", "Add");
        add("screen.omni_pipes.tag_filter.remove", "Click to remove");
        add("screen.omni_pipes.tag_filter.pick", "Click to add");
        add("screen.omni_pipes.tag_filter.count", "%s/%s");
        add("screen.omni_pipes.tag_filter.current", "In this filter");
        add("screen.omni_pipes.tag_filter.offhand", "Tags of the item in your offhand");
        add("screen.omni_pipes.tag_filter.main_hand", "Tags of the item in your main hand");
        add("screen.omni_pipes.tag_filter.invalid", "Not a valid tag id");
        add("screen.omni_pipes.tag_filter.unknown", "No item or fluid tag with that name");
        add("screen.omni_pipes.tag_filter.duplicate", "Already in the list");
        add("screen.omni_pipes.tag_filter.full", "The list is full");
        add("screen.omni_pipes.tag_filter.valid", "Press Enter to add");
        add("tooltip.omni_pipes.speed", "Speed: every %st");
        add("tooltip.omni_pipes.amounts", "Per transfer: %s items, %sB, %s FE");
        add("tooltip.omni_pipes.upgrade.creative_upgrade", "Every tick, unlimited amounts, moves every available type");
        add("tooltip.omni_pipes.upgrade.fluid_upgrade", "Lets a pipe connection extract fluids");
        add("tooltip.omni_pipes.upgrade.energy_upgrade", "Lets a pipe connection extract energy");
        add("tooltip.omni_pipes.upgrade.chemical_upgrade", "Lets a pipe connection extract Mekanism chemicals");
        add("tooltip.omni_pipes.upgrade.pressure_upgrade", "Lets a pipe connection move PneumaticCraft pressure, raising each target up to %s bar per second");
        add("tooltip.omni_pipes.upgrade.heat_upgrade", "Lets a pipe connection move Mekanism heat, transfers instantly");
        add("tooltip.omni_pipes.chemical_amount", "Chemicals per transfer: %sB");
        add("tooltip.omni_pipes.upgrade.source_upgrade", "Lets a pipe connection extract Ars Nouveau source");
        add("tooltip.omni_pipes.source_amount", "Source per transfer: %s");
        add("tooltip.omni_pipes.install", "Shift right-click a pipe connection to install");
        add("screen.omni_pipes.amount.fluid", "Filters this fluid");
        add("screen.omni_pipes.amount.chemical", "Filters this chemical");
        add("screen.omni_pipes.amount.source", "Filters source");
        add("screen.omni_pipes.source", "Source");
        add("screen.omni_pipes.amount.energy", "Filters energy");
        add("screen.omni_pipes.energy", "Energy");
        add("screen.omni_pipes.unit.fluid", "%s mB");
        add("screen.omni_pipes.unit.chemical", "%s mB");
        add("screen.omni_pipes.unit.source", "%s Source");
        add("screen.omni_pipes.unit.energy", "%s FE");
        add("screen.omni_pipes.unit.pressure", "%s bar");
        add("screen.omni_pipes.amount.pressure", "Filters pressure, right-click an insert filter slot with a Pressure Upgrade, Pressure Gauge or pressure tube to add it");
        add("screen.omni_pipes.amount.pressure.extract", "Ignored, pressure only filters on insert");
        add("screen.omni_pipes.amount.box", "Amount");
        add("screen.omni_pipes.amount.hint", "Scroll to change the amount (shift: by 10), middle click to type it, right click to remove");
    }

    // light_blue -> Light Blue
    private static String titleCase(String name) {
        StringBuilder out = new StringBuilder();
        for (String word : name.split("_")) out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return out.toString();
    }
}
