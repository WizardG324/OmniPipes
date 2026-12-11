package com.wizardg.omnipipes.screen;

import com.wizardg.omnipipes.block.custom.PipeBlock;
import com.wizardg.omnipipes.block.entity.PipeBlockEntity;
import com.wizardg.omnipipes.block.entity.PipeBlockEntity.RedstoneMode;
import com.wizardg.omnipipes.block.entity.PipeFilter;
import com.wizardg.omnipipes.util.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

// Settings for one side of a pipe. Buttons go through vanilla's clickMenuButton, filter slots through vanilla's
// slot clicks, and values sync through ContainerData, so no custom packets are needed.
public class PipeMenu extends AbstractContainerMenu {
    // Settings, each has two button ids: setting * 2 steps forward, setting * 2 + 1 steps back.
    public static final int MODE = 0;
    public static final int REDSTONE = 1;
    public static final int INSERT_CHANNEL = 2;
    public static final int EXTRACT_CHANNEL = 3;
    public static final int TAB = 4;
    public static final int WHITELIST = 5;
    public static final int COMPONENTS = 6;
    public static final int SCROLL = 7; // forward scrolls down
    public static final int DISTRIBUTION = 8;
    public static final int SPEED = 9; // forward = faster (fewer ticks)
    public static final int SPEED_BY_TEN = 10;
    // How many filter rows the screen shows (client setting): ROWS_BASE + rows.
    public static final int ROWS_BASE = 90;
    // Amount buttons carry the filter slot too: AMOUNT_BASE + slot * 4 + (down ? 1 : 0) + (by ten ? 2 : 0).
    public static final int AMOUNT_BASE = 100;

    // Slot positions are set by PipeScreen, which lays the screen out from the client settings.
    public static final int GRID_COLS = 9;
    public static final int MAX_ROWS = 4;
    public static final int MIN_ROWS = 2;
    private static final int GRID_SLOTS = GRID_COLS * MAX_ROWS;

    private static final int UPGRADE_SLOTS = PipeBlockEntity.UPGRADES_PER_SIDE;
    private static final int PLAYER_END = UPGRADE_SLOTS + 36;
    private static final int GHOST_START = PLAYER_END;

    public final BlockPos pos;
    public final Direction side;
    private final @Nullable PipeBlockEntity be; // server only
    private final ContainerData sideData;
    private final ContainerData viewData;

    // Server side view state, synced to the client through viewData.
    private boolean insertTab;
    private int scroll;
    private int rows = MIN_ROWS; // both sides

    public PipeMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, inventory, extraData.readBlockPos(), extraData.readEnum(Direction.class), null,
                readSideData(extraData), new SimpleContainerData(5 + 2 * GRID_SLOTS), new SimpleContainer(6 * UPGRADE_SLOTS),
                new SimpleContainer(GRID_SLOTS));
    }

    // Written when the menu opens so the screen starts with the real mode and settings instead of zeros for a tick.
    public static void writeOpenData(RegistryFriendlyByteBuf buf, PipeBlockEntity be, Direction side) {
        buf.writeBlockPos(be.getBlockPos());
        buf.writeEnum(side);
        ContainerData data = be.sideData(side);
        for (int i = 0; i < data.getCount(); i++) buf.writeVarInt(data.get(i));
    }

    private static SimpleContainerData readSideData(RegistryFriendlyByteBuf buf) {
        SimpleContainerData data = new SimpleContainerData(7);
        for (int i = 0; i < data.getCount(); i++) data.set(i, buf.readVarInt());
        return data;
    }

    public PipeMenu(int containerId, Inventory inventory, PipeBlockEntity be, Direction side) {
        this(containerId, inventory, be.getBlockPos(), side, be, be.sideData(side), null, be.upgrades, null);
    }

    private PipeMenu(int containerId, Inventory inventory, BlockPos pos, Direction side, @Nullable PipeBlockEntity be,
                     ContainerData sideData, @Nullable ContainerData viewData, Container upgrades, @Nullable Container ghosts) {
        super(ModMenuTypes.PIPE_MENU.get(), containerId);
        this.pos = pos;
        this.side = side;
        this.be = be;
        this.sideData = sideData;
        this.viewData = viewData != null ? viewData : new ViewData();
        addDataSlots(sideData);
        addDataSlots(this.viewData);

        int first = side.ordinal() * UPGRADE_SLOTS;
        addSlot(new UpgradeSlot(upgrades, first, 0, 0, ModTags.Items.TIER_UPGRADES));
        for (int i = 1; i < UPGRADE_SLOTS; i++)
            addSlot(new UpgradeSlot(upgrades, first + i, 0, 0, ModTags.Items.TYPE_UPGRADES));

        for (int i = 0; i < 36; i++)
            addSlot(new Slot(inventory, i < 27 ? 9 + i : i - 27, 0, 0)); // main inventory, then hotbar

        Container ghostContainer = ghosts != null ? ghosts : new FilterView();
        for (int i = 0; i < GRID_SLOTS; i++)
            addSlot(new GhostSlot(ghostContainer, i));
    }

    // Which upgrades a slot of the upgrade strip takes, null for any other slot.
    public static @Nullable TagKey<Item> upgradeSlotAccepts(Slot slot) {
        return slot instanceof UpgradeSlot upgrade ? upgrade.accepts : null;
    }

    public static boolean isFilterSlot(Slot slot) {
        return slot instanceof GhostSlot;
    }

    public static int buttonId(int setting, boolean forward) {
        return setting * 2 + (forward ? 0 : 1);
    }

    public static int amountButtonId(int filterSlot, boolean up, boolean byTen) {
        return AMOUNT_BASE + filterSlot * 4 + (up ? 0 : 1) + (byTen ? 2 : 0);
    }

    // Amount set on a visible filter slot (0-35), 0 if none. Menu data syncs as shorts, so each amount comes in two halves.
    public int amount(int filterSlot) {
        return (viewData.get(6 + filterSlot * 2) & 0xFFFF) << 16 | viewData.get(5 + filterSlot * 2) & 0xFFFF;
    }

    // Typed into a visible filter slot (middle click), see SetFilterAmountPayload.
    public void setAmount(int filterSlot, int amount) {
        int index = scroll * GRID_COLS + filterSlot;
        if (be != null && filterSlot >= 0 && filterSlot < GRID_COLS * rows && index < filter().entries().size())
            filter().setAmount(index, amount);
    }

    public PipeBlock.Side mode() {
        return PipeBlock.Side.values()[sideData.get(MODE)];
    }

    public RedstoneMode redstone() {
        return RedstoneMode.values()[sideData.get(REDSTONE)];
    }

    public PipeBlockEntity.Distribution distribution() {
        return PipeBlockEntity.Distribution.values()[sideData.get(4)];
    }

    // Ticks between transfers, and the fastest the installed tier allows.
    public int speed() {
        return sideData.get(5);
    }

    public int fastestSpeed() {
        return sideData.get(6);
    }

    public DyeColor insertChannel() {
        return DyeColor.byId(sideData.get(INSERT_CHANNEL));
    }

    public DyeColor extractChannel() {
        return DyeColor.byId(sideData.get(EXTRACT_CHANNEL));
    }

    // Which filter the grid shows. Single direction modes only have one, "both" follows the tab.
    public boolean showingInsert() {
        PipeBlock.Side mode = mode();
        return mode == PipeBlock.Side.INSERT || (mode == PipeBlock.Side.BOTH && viewData.get(0) == 1);
    }

    public int scroll() {
        return viewData.get(1);
    }

    public int maxScroll() {
        return Math.max(0, viewData.get(2) / GRID_COLS + 1 - rows); // always leaves room for one more entry
    }

    public int rows() {
        return rows;
    }

    // The client calls this directly and through ROWS_BASE, so both sides agree on what's visible.
    public void setRows(int rows) {
        this.rows = Mth.clamp(rows, MIN_ROWS, MAX_ROWS);
        if (be != null) scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    public boolean whitelist() {
        return viewData.get(3) == 1;
    }

    public boolean matchComponents() {
        return viewData.get(4) == 1;
    }

    private PipeFilter filter() {
        return be.getFilter(side, showingInsert());
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (be == null) return false;
        if (buttonId >= ROWS_BASE + MIN_ROWS && buttonId <= ROWS_BASE + MAX_ROWS) {
            setRows(buttonId - ROWS_BASE);
            return true;
        }
        if (buttonId >= AMOUNT_BASE) {
            int id = buttonId - AMOUNT_BASE;
            int index = scroll * GRID_COLS + id / 4;
            if (index >= filter().entries().size()) return false;
            PipeFilter.Entry entry = filter().entries().get(index);
            int change = (id % 2 == 0 ? 1 : -1) * ((id & 2) != 0 ? 10 : 1) * PipeFilter.amountStep(entry.stack());
            filter().setAmount(index, (long) entry.amount() + change);
            return true;
        }
        int step = buttonId % 2 == 0 ? 1 : -1;
        switch (buttonId / 2) {
            case MODE -> PipeBlock.cycleMode(player.level(), pos, side, step);
            case REDSTONE -> be.cycleRedstone(side, step);
            case INSERT_CHANNEL -> be.setInsertChannel(side, Math.floorMod(be.getInsertChannel(side) + step, 16));
            case EXTRACT_CHANNEL -> be.setExtractChannel(side, Math.floorMod(be.getExtractChannel(side) + step, 16));
            case TAB -> {
                insertTab = !insertTab;
                scroll = 0;
            }
            case WHITELIST -> filter().toggleWhitelist();
            case COMPONENTS -> filter().toggleMatchComponents();
            case SCROLL -> scroll = Mth.clamp(scroll + step, 0, maxScroll());
            case DISTRIBUTION -> be.cycleDistribution(side, step);
            case SPEED -> be.changeSpeed(side, -step);
            case SPEED_BY_TEN -> be.changeSpeed(side, -step * 10);
            default -> {
                return false;
            }
        }
        return true;
    }

    // Filter slots: clicking with an item sets a copy of it, right click with a bucket, tank, source jar or battery sets what's inside,
    // any other right click clears. Nothing is ever taken or placed.
    @Override
    public void clicked(int slotIndex, int buttonNum, ClickType input, Player player) {
        if (slotIndex < GHOST_START || slotIndex >= slots.size()) {
            super.clicked(slotIndex, buttonNum, input, player);
            return;
        }
        if (be == null || input != ClickType.PICKUP) return;
        int slot = slotIndex - GHOST_START;
        if (slot >= GRID_COLS * rows) return;
        ItemStack contents = buttonNum == 1 ? PipeFilter.contentsOf(getCarried()) : ItemStack.EMPTY;
        if (!showingInsert() && "pressure".equals(PipeFilter.contentsKind(contents))) return; // pressure filters on insert only
        if (!contents.isEmpty()) setFilterSlot(slot, contents);
        else if (buttonNum == 1) {
            filter().remove(scroll * GRID_COLS + slot);
            scroll = Mth.clamp(scroll, 0, maxScroll());
        } else setFilterSlot(slot, getCarried());
    }

    // Puts a ghost copy of stack into a visible filter slot (0-35), from a click or a recipe viewer drag.
    public void setFilterSlot(int slot, ItemStack stack) {
        if (be == null || stack.isEmpty() || slot < 0 || slot >= GRID_COLS * rows) return;
        filter().set(scroll * GRID_COLS + slot, stack);
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    // Shift click moves upgrades between the player inventory and the side's upgrade slots.
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (slotIndex >= PLAYER_END || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = slotIndex < UPGRADE_SLOTS
                ? moveItemStackTo(stack, UPGRADE_SLOTS, PLAYER_END, true)
                : moveItemStackTo(stack, 0, UPGRADE_SLOTS, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    // Close if the pipe is gone or this side no longer connects to a block.
    @Override
    public boolean stillValid(Player player) {
        BlockState state = player.level().getBlockState(pos);
        return player.canInteractWithBlock(pos, 4.0)
                && state.getBlock() instanceof PipeBlock
                && PipeBlock.isPort(state.getValue(PipeBlock.SIDES.get(side)));
    }

    // Server side values for the filter view: 0 = insert tab, 1 = scroll, 2 = entry count, 3 = whitelist,
    // 4 = match components, 5 on = amounts of the shown entries, low and high 16 bits.
    private class ViewData implements ContainerData {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> insertTab ? 1 : 0;
                case 1 -> scroll;
                case 2 -> filter().entries().size();
                case 3 -> filter().isWhitelist() ? 1 : 0;
                case 4 -> filter().matchesComponents() ? 1 : 0;
                default -> {
                    int entry = scroll * GRID_COLS + (index - 5) / 2;
                    var entries = filter().entries();
                    int amount = entry < entries.size() ? entries.get(entry).amount() : 0;
                    yield (index - 5) % 2 == 0 ? amount & 0xFFFF : amount >>> 16;
                }
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return 5 + 2 * GRID_SLOTS;
        }
    }

    // Server side window into the shown filter's entries, the grid slots read through it so vanilla syncs them.
    private class FilterView extends SimpleContainer {
        FilterView() {
            super(GRID_SLOTS);
        }

        @Override
        public ItemStack getItem(int slot) {
            int index = scroll * GRID_COLS + slot;
            var entries = filter().entries();
            return index < entries.size() ? entries.get(index).stack() : ItemStack.EMPTY;
        }
    }

    // Holds one upgrade from the given tag.
    private static class UpgradeSlot extends Slot {
        private final TagKey<Item> accepts;

        UpgradeSlot(Container container, int index, int x, int y, TagKey<Item> accepts) {
            super(container, index, x, y);
            this.accepts = accepts;
        }

        // Type slots also refuse an upgrade the side already has in another type slot.
        @Override
        public boolean mayPlace(ItemStack stack) {
            if (!stack.is(accepts)) return false;
            int first = getContainerSlot() - getContainerSlot() % UPGRADE_SLOTS;
            return getContainerSlot() == first || !PipeBlockEntity.hasTypeUpgrade(container, first, stack, getContainerSlot());
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    // Shows a filter entry, clicks are handled in clicked() so items never really go in or out. Rows past the shown ones are hidden.
    private class GhostSlot extends Slot {
        GhostSlot(Container container, int index) {
            super(container, index, 0, 0);
        }

        @Override
        public boolean isActive() {
            return getContainerSlot() < GRID_COLS * rows;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
