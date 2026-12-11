package com.wizardg.omnipipes.screen;

import com.wizardg.omnipipes.OmniPipes;
import com.wizardg.omnipipes.block.custom.PipeBlock;
import com.wizardg.omnipipes.block.entity.PipeBlockEntity;
import com.wizardg.omnipipes.block.entity.PipeFilter;
import com.wizardg.omnipipes.client.gui.FlatButton;
import com.wizardg.omnipipes.client.gui.GuiSettingsScreen;
import com.wizardg.omnipipes.client.gui.Icons;
import com.wizardg.omnipipes.client.gui.Theme;
import com.wizardg.omnipipes.compat.ars.ArsCompat;
import com.wizardg.omnipipes.compat.mekanism.MekanismCompat;
import com.wizardg.omnipipes.config.ClientConfig;
import com.wizardg.omnipipes.networking.SetFilterAmountPayload;
import com.wizardg.omnipipes.networking.SetFilterPayload;
import com.wizardg.omnipipes.util.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PipeScreen extends AbstractContainerScreen<PipeMenu> {
    private static final PipeBlock.Side[] MODES = {PipeBlock.Side.INSERT, PipeBlock.Side.EXTRACT, PipeBlock.Side.BOTH};
    private static final int WIDTH = 176;
    private static final int INNER = 162; // 9 slots, the width everything inside the panel lines up to
    private static final int STRIP_X = WIDTH + 2;
    private static final int STRIP_WIDTH = 30;
    private static final int STRIP_HEIGHT = 98;
    private static final int CONTROLS_Y = 4; // top of the side boxes

    private final List<FlatButton> buttons = new ArrayList<>();
    private Theme theme;
    private PipeBlock.Side shownMode;
    private boolean shownInsert;
    private @Nullable EditBox amountBox; // open while typing an amount, middle-click on a filled filter slot
    private int amountSlot;
    private boolean amountPressure; // the box takes bar with one decimal

    // Layout, worked out in init from the client settings.
    private int rows;
    private int cardY;
    private int gridY;
    private int inventoryY;
    private @Nullable Rect2i rail; // the box left of the panel, null when the controls sit in a row

    public PipeScreen(PipeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        theme = Theme.current(channel());
        super.render(graphics, mouseX, mouseY, partialTick);
        // Tooltips are raised above REI's drag highlight (z 500), the amount box above the slot items and amounts it covers (z 300).
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        if (amountBox != null) amountBox.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().translate(0, 0, -200);
        renderTooltip(graphics, mouseX, mouseY);
        for (FlatButton button : buttons)
            if (button.isHovered() && button.tip != null) graphics.renderTooltip(font, font.split(button.tip, 170), mouseX, mouseY);
        graphics.pose().popPose();
    }

    // The mode decides which buttons exist, so a mode or tab change rebuilds the widgets.
    @Override
    protected void init() {
        theme = Theme.current(channel());
        shownMode = menu.mode();
        shownInsert = menu.showingInsert();
        boolean inRow = ClientConfig.sideControls.get() == ClientConfig.SideControls.ROW;
        boolean labels = ClientConfig.buttonLabels.get();
        // Top to bottom: header, mode switch, controls row (optional), filter card, inventory.
        cardY = inRow ? 68 : 45;
        gridY = cardY + 42;
        // Fewer filter rows than set when the screen is too short for them.
        rows = ClientConfig.filterRows.get();
        while (rows > PipeMenu.MIN_ROWS && gridY + rows * 18 + 106 > height) rows--;
        menu.setRows(rows);
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PipeMenu.ROWS_BASE + rows);

        int cardBottom = gridY + rows * 18 + 9;
        inventoryY = cardBottom + 15;
        imageWidth = WIDTH;
        imageHeight = inventoryY + 3 * 18 + 4 + 18 + 6;
        super.init();
        placeSlots();
        buttons.clear();
        amountBox = null;

        add(new FlatButton(leftPos + 149, topPos + 5, 20, 20, this::theme, b -> minecraft.setScreen(new GuiSettingsScreen(this)))
                .icon(() -> Icons.GEAR)).tip = Component.translatable("screen.omni_pipes.settings");

        int[] segX = {8, 61, 114};
        for (int i = 0; i < 3; i++) {
            PipeBlock.Side mode = MODES[i];
            FlatButton segment = add(new FlatButton(leftPos + segX[i], topPos + 29, i == 2 ? 54 : 53, 12, this::theme, b -> setMode(mode))
                    .style(FlatButton.Style.SEGMENT).selected(() -> menu.mode() == mode)
                    .label(() -> Component.translatable("screen.omni_pipes.mode." + mode.getSerializedName())));
            segment.tip = Component.translatable("screen.omni_pipes.mode." + mode.getSerializedName() + ".tooltip");
        }

        // Side controls, in the box left of the panel or in a row under the mode switch.
        List<FlatButton> controls = new ArrayList<>();
        controls.add(new FlatButton(0, 0, 20, 20, this::theme, b -> click(PipeMenu.REDSTONE, b == 0)).rightClick()
                .icon(() -> switch (menu.redstone()) {
                    case DISABLED -> Icons.IGNORE;
                    case LOW_SIGNAL -> Icons.LOW;
                    case HIGH_SIGNAL -> Icons.HIGH;
                    case OFF -> Icons.OFF;
                }));
        // Distribution and speed only matter when extracting.
        if (shownMode.extracts()) {
            controls.add(new FlatButton(0, 0, 20, 20, this::theme, b -> click(PipeMenu.DISTRIBUTION, b == 0)).rightClick()
                    .icon(() -> switch (menu.distribution()) {
                        case CLOSEST -> Icons.CLOSEST;
                        case FURTHEST -> Icons.FURTHEST;
                        case ROUND_ROBIN -> Icons.ROBIN;
                        case RANDOM -> Icons.RANDOM;
                        case EVEN -> Icons.EVEN;
                    }));
            controls.add(new SpeedButton(labels));
        }
        if (labels) {
            controls.get(0).label(() -> Component.translatable("screen.omni_pipes.short.redstone." + menu.redstone().name().toLowerCase(Locale.ROOT)));
            if (controls.size() > 1) {
                controls.get(1).label(() -> Component.translatable("screen.omni_pipes.short.distribution." + menu.distribution().name().toLowerCase(Locale.ROOT)));
                controls.get(2).label(() -> Component.translatable("screen.omni_pipes.short.speed", menu.speed()));
            }
        }
        if (inRow) {
            rail = null;
            int width = (INNER - 3 * (controls.size() - 1)) / controls.size();
            for (int i = 0; i < controls.size(); i++) {
                FlatButton button = controls.get(i);
                button.setRectangle(width, 20, leftPos + 7 + i * (width + 3), topPos + 45);
                add(button);
            }
        } else {
            int width = 20;
            if (labels) width = 21 + 4 + maxLabelWidth();
            int boxWidth = width + 8;
            rail = new Rect2i(leftPos - 2 - boxWidth, topPos + CONTROLS_Y, boxWidth, controls.size() * 22 - 2 + 8);
            for (int i = 0; i < controls.size(); i++) {
                FlatButton button = controls.get(i);
                button.setRectangle(width, 20, rail.getX() + 4, rail.getY() + 4 + i * 22);
                add(button);
            }
        }

        // Filter tabs, a single fixed tab when the side only has one filter.
        int tabX = leftPos + 7;
        for (boolean insert : shownMode == PipeBlock.Side.BOTH ? new boolean[]{false, true} : new boolean[]{shownInsert}) {
            Component name = Component.translatable("screen.omni_pipes.filter_tab." + (insert ? "insert" : "extract"));
            int width = font.width(name) + 10;
            FlatButton tab = add(new FlatButton(tabX, topPos + cardY + 3, width, 13, this::theme, b -> {
                if (insert != shownInsert) click(PipeMenu.TAB, true);
            }).style(FlatButton.Style.TAB).selected(() -> insert == shownInsert).label(() -> name));
            tab.tip = Component.translatable("screen.omni_pipes.tab." + (insert ? "insert" : "extract") + ".tooltip");
            tabX += width + 2;
        }

        int channel = shownInsert ? PipeMenu.INSERT_CHANNEL : PipeMenu.EXTRACT_CHANNEL;
        FlatButton channelButton = add(new FlatButton(leftPos + 7, topPos + cardY + 19, 90, 20, this::theme, b -> click(channel, b == 0)).rightClick()
                .label(() -> Component.translatable("color.minecraft." + channel().getName())));
        channelButton.dot = () -> channel().getTextureDiffuseColor();
        add(new FlatButton(leftPos + 127, topPos + cardY + 19, 20, 20, this::theme, b -> click(PipeMenu.WHITELIST, true))
                .icon(() -> menu.whitelist() ? Icons.ALLOW : Icons.DENY));
        add(new FlatButton(leftPos + 149, topPos + cardY + 19, 20, 20, this::theme, b -> click(PipeMenu.COMPONENTS, true))
                .icon(() -> menu.matchComponents() ? Icons.MATCH : Icons.IGNORE_COMPONENTS));
        updateTips();
    }

    private int maxLabelWidth() {
        int widest = 0;
        for (PipeBlockEntity.RedstoneMode mode : PipeBlockEntity.RedstoneMode.values())
            widest = Math.max(widest, font.width(Component.translatable("screen.omni_pipes.short.redstone." + mode.name().toLowerCase(Locale.ROOT))));
        if (shownMode.extracts()) {
            for (PipeBlockEntity.Distribution mode : PipeBlockEntity.Distribution.values())
                widest = Math.max(widest, font.width(Component.translatable("screen.omni_pipes.short.distribution." + mode.name().toLowerCase(Locale.ROOT))));
            widest = Math.max(widest, font.width(Component.translatable("screen.omni_pipes.short.speed", PipeBlockEntity.SLOWEST_SPEED)));
        }
        return widest;
    }

    // Slots are laid out here instead of in the menu, since rows and the controls row are client settings.
    private void placeSlots() {
        for (int index = 0; index < menu.slots.size(); index++) {
            Slot slot = menu.slots.get(index);
            if (PipeMenu.isFilterSlot(slot)) {
                int i = slot.getContainerSlot();
                place(slot, 8 + i % 9 * 18, gridY + 1 + i / 9 * 18);
            } else if (PipeMenu.upgradeSlotAccepts(slot) != null) {
                int i = slot.getContainerSlot() % PipeBlockEntity.UPGRADES_PER_SIDE;
                place(slot, STRIP_X + 7, i == 0 ? CONTROLS_Y + 13 : CONTROLS_Y + 23 + i * 18);
            } else {
                int i = index - PipeBlockEntity.UPGRADES_PER_SIDE; // 0-26 main inventory, 27-35 hotbar
                place(slot, 8 + i % 9 * 18, i < 27 ? inventoryY + 1 + i / 9 * 18 : inventoryY + 59);
            }
        }
    }

    private static void place(Slot slot, int x, int y) {
        slot.x = x;
        slot.y = y;
    }

    private <T extends FlatButton> T add(T button) {
        buttons.add(button);
        return addRenderableWidget(button);
    }

    private Theme theme() {
        return theme;
    }

    private DyeColor channel() {
        return shownInsert ? menu.insertChannel() : menu.extractChannel();
    }

    // The mode buttons pick a mode directly, one step either way reaches any of the three.
    private void setMode(PipeBlock.Side mode) {
        int diff = Math.floorMod(List.of(MODES).indexOf(mode) - List.of(MODES).indexOf(menu.mode()), 3);
        if (diff != 0) click(PipeMenu.MODE, diff == 1);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.mode() != shownMode || menu.showingInsert() != shownInsert) rebuildWidgets();
        else updateTips();
    }

    // Tooltips of the buttons whose meaning changes with their setting.
    private void updateTips() {
        String redstone = "screen.omni_pipes.redstone." + menu.redstone().name().toLowerCase(Locale.ROOT);
        String distribution = "screen.omni_pipes.distribution." + menu.distribution().name().toLowerCase(Locale.ROOT);
        String list = menu.whitelist() ? "screen.omni_pipes.whitelist" : "screen.omni_pipes.blacklist";
        String components = menu.matchComponents() ? "screen.omni_pipes.components.match" : "screen.omni_pipes.components.ignore";
        String channel = "screen.omni_pipes." + (shownInsert ? "insert" : "extract") + "_channel";
        Component cycle = Component.translatable("screen.omni_pipes.cycle_hint").withStyle(ChatFormatting.GRAY);
        for (FlatButton button : buttons) {
            if (button.icon == null && button.dot == null) continue; // fixed tooltips
            String icon = button.icon != null ? button.icon.get() : "";
            MutableComponent tip;
            if (button.dot != null)
                tip = Component.translatable("screen.omni_pipes.channel", Component.translatable("color.minecraft." + channel().getName()))
                        .append("\n").append(Component.translatable(channel + ".tooltip")).append("\n").append(cycle);
            else if (button instanceof SpeedButton)
                tip = Component.translatable("screen.omni_pipes.speed", menu.speed(), String.format(Locale.ROOT, "%.2f", menu.speed() / 20.0))
                        .append("\n").append(Component.translatable("screen.omni_pipes.speed.fastest", menu.fastestSpeed(), PipeBlockEntity.SLOWEST_SPEED))
                        .append("\n").append(Component.translatable("screen.omni_pipes.speed.hint").withStyle(ChatFormatting.GRAY));
            else tip = switch (icon) {
                case Icons.IGNORE, Icons.LOW, Icons.HIGH, Icons.OFF -> Component.translatable("screen.omni_pipes.redstone", Component.translatable(redstone))
                        .append("\n").append(Component.translatable(redstone + ".tooltip")).append("\n").append(cycle);
                case Icons.CLOSEST, Icons.FURTHEST, Icons.ROBIN, Icons.RANDOM, Icons.EVEN -> Component.translatable("screen.omni_pipes.distribution", Component.translatable(distribution))
                        .append("\n").append(Component.translatable(distribution + ".tooltip")).append("\n").append(cycle);
                case Icons.ALLOW, Icons.DENY -> Component.translatable(list).append("\n").append(Component.translatable(list + ".tooltip"));
                case Icons.MATCH, Icons.IGNORE_COMPONENTS -> Component.translatable(components).append("\n").append(Component.translatable(components + ".tooltip"));
                default -> null;
            };
            if (tip != null) button.tip = tip;
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        theme.panel(graphics, x, y, imageWidth, imageHeight);
        if (rail != null) theme.panel(graphics, rail.getX(), rail.getY(), rail.getWidth(), rail.getHeight());
        theme.panel(graphics, x + STRIP_X, y + CONTROLS_Y, STRIP_WIDTH, STRIP_HEIGHT);

        graphics.drawString(font, Component.translatable("screen.omni_pipes.side_title", Component.translatable("screen.omni_pipes.side." + menu.side.getName())),
                x + 7, y + 11, theme.text(), false);
        Theme.box(graphics, x + 7, y + 28, INNER, 14, theme.slot(), theme.slot());

        int cardBottom = gridY + rows * 18 + 9;
        Theme.box(graphics, x + 3, y + cardY, WIDTH - 6, cardBottom - cardY, theme.surface(), theme.border());
        if (menu.scroll() < menu.maxScroll()) {
            Component more = Component.translatable("screen.omni_pipes.scroll_more");
            small(graphics, more, x + WIDTH / 2 - font.width(more) * 3 / 8, y + gridY + rows * 18 + 1, theme.muted());
        }
        graphics.drawString(font, playerInventoryTitle, x + 7, y + inventoryY - 11, theme.muted(), false);
        for (String key : new String[]{"tier", "types"}) {
            Component label = Component.translatable("screen.omni_pipes.strip." + key);
            small(graphics, label, x + STRIP_X + (STRIP_WIDTH - font.width(label) * 0.75f) / 2, y + CONTROLS_Y + (key.equals("tier") ? 5 : 33), theme.muted());
        }

        for (Slot slot : menu.slots)
            if (slot.isActive()) theme.slot(graphics, x + slot.x, y + slot.y);
    }

    private void small(GuiGraphics graphics, Component text, float x, float y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(0.75f, 0.75f, 1);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    // Everything is drawn in renderBg.
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    // Empty filter slots explain themselves, filled ones show the item's own tooltip.
    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (hoveredSlot != null && PipeMenu.isFilterSlot(hoveredSlot) && !menu.getCarried().isEmpty()) {
            graphics.renderComponentTooltip(font, clickHints(menu.getCarried()), mouseX, mouseY);
            return;
        }
        if (!menu.getCarried().isEmpty() || hoveredSlot == null || hoveredSlot.hasItem()) return;
        if (PipeMenu.isFilterSlot(hoveredSlot))
            graphics.renderTooltip(font, Component.translatable("screen.omni_pipes.filter_slot.tooltip"), mouseX, mouseY);
        TagKey<Item> accepts = PipeMenu.upgradeSlotAccepts(hoveredSlot);
        if (accepts != null) {
            String key = accepts == ModTags.Items.TIER_UPGRADES ? "screen.omni_pipes.slot.tier" : "screen.omni_pipes.slot.type";
            graphics.renderComponentTooltip(font, List.of(Component.translatable(key),
                    Component.translatable(key + ".tooltip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
    }

    // Filled filter slots show their stock amount like a stack count.
    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        super.renderSlot(graphics, slot);
        // Drawn above the item, which sits at z 250.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        // Empty upgrade slots show a faded icon of what fits, cycling through every upgrade in the slot's tag.
        TagKey<Item> accepts = PipeMenu.upgradeSlotAccepts(slot);
        if (accepts != null && !slot.hasItem()) {
            List<Item> fits = BuiltInRegistries.ITEM.getTag(accepts).map(set -> set.stream().map(Holder::value).toList()).orElse(List.of());
            if (!fits.isEmpty()) {
                graphics.pose().translate(0, 0, -200);
                graphics.renderItem(new ItemStack(fits.get((int) (Util.getMillis() / 1000 % fits.size()))), slot.x, slot.y);
                graphics.pose().translate(0, 0, 200);
                graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xB0000000 | theme.slot() & 0xFFFFFF);
            }
        }
        // Fluid, chemical, source and energy entries show what's inside instead of the item.
        Contents contents = PipeMenu.isFilterSlot(slot) && slot.hasItem() ? contents(slot.getItem()) : null;
        if (contents != null) {
            theme.slot(graphics, slot.x, slot.y);
            int tint = contents.tint();
            graphics.blit(slot.x, slot.y, 0, 16, 16, minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(contents.sprite()),
                    (tint >> 16 & 0xFF) / 255f, (tint >> 8 & 0xFF) / 255f, (tint & 0xFF) / 255f, 1);
        }
        int amount = PipeMenu.isFilterSlot(slot) && slot.hasItem() ? menu.amount(slot.getContainerSlot()) : 0;
        if (amount > 0) {
            // Drawn like a stack count, shrunk when it's wider than the slot (like 999k).
            String text = isPressure(slot.getItem()) ? bar(amount) : shortAmount(amount);
            float scale = Math.min(1, 17f / font.width(text));
            graphics.pose().translate(slot.x + 17, slot.y + 17, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, text, -font.width(text), -8, 0xFFFFFFFF, true);
        }
        graphics.pose().popPose();
    }

    private static boolean isPressure(ItemStack stack) {
        return "pressure".equals(PipeFilter.contentsKind(stack));
    }

    // Pressure amounts are tenths of a bar.
    private static String bar(int tenths) {
        return tenths / 10 + "." + tenths % 10;
    }

    private static String shortAmount(int amount) {
        if (amount < 1000) return String.valueOf(amount);
        if (amount < 10_000) return tenths(amount / 100) + "k";
        if (amount < 1_000_000) return amount / 1000 + "k";
        if (amount < 10_000_000) return tenths(amount / 100_000) + "M";
        return amount / 1_000_000 + "M";
    }

    private static String tenths(int tenths) {
        return tenths % 10 == 0 ? String.valueOf(tenths / 10) : tenths / 10 + "." + tenths % 10;
    }

    // Filter slot tooltips add the amount and what it does, on top of the item's own tooltip.
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (hoveredSlot == null || !PipeMenu.isFilterSlot(hoveredSlot)) return lines;
        Contents contents = contents(stack);
        if (contents != null) {
            lines.clear();
            lines.add(contents.name());
        }
        int amount = menu.amount(hoveredSlot.getContainerSlot());
        String meaning = !menu.whitelist() ? "screen.omni_pipes.amount.blacklist"
                : amount == 0 ? "screen.omni_pipes.amount.none"
                : menu.showingInsert() ? "screen.omni_pipes.amount.insert" : "screen.omni_pipes.amount.extract";
        String full = String.format(Locale.ROOT, "%,d", amount);
        Component value = contents != null ? Component.translatable("screen.omni_pipes.unit." + contents.kind(), full) : Component.literal(full);
        if (isPressure(stack)) {
            value = Component.translatable("screen.omni_pipes.unit.pressure", bar(amount));
            if (!menu.showingInsert()) meaning = "screen.omni_pipes.amount.pressure.extract";
        }
        lines.add(Component.translatable(meaning, value).withStyle(ChatFormatting.AQUA));
        if (contents != null) lines.add(Component.translatable("screen.omni_pipes.amount." + contents.kind()).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("screen.omni_pipes.amount.hint").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    // What each click does with the held item on a filter slot, matching PipeMenu.clicked.
    private List<Component> clickHints(ItemStack carried) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("screen.omni_pipes.click.left", carried.getHoverName()));
        ItemStack held = PipeFilter.contentsOf(carried);
        if (isPressure(held) && !menu.showingInsert()) return lines; // right-click does nothing here
        if (!held.isEmpty()) lines.add(Component.translatable("screen.omni_pipes.click.right", contents(held).name()));
        else if (hoveredSlot.hasItem()) lines.add(Component.translatable("screen.omni_pipes.click.remove"));
        return lines;
    }

    private record Contents(Component name, ResourceLocation sprite, int tint, String kind) {}
    private static final ResourceLocation ENERGY_TEXTURE = ResourceLocation.fromNamespaceAndPath(OmniPipes.MODID, "block/energy");
    private static final ResourceLocation PRESSURE_TEXTURE = ResourceLocation.fromNamespaceAndPath(OmniPipes.MODID, "block/pressure");

    // The fluid, chemical, source, energy or pressure a FILTER_CONTENTS entry filters, null for item entries.
    private static @Nullable Contents contents(ItemStack stack) {
        return switch (PipeFilter.contentsKind(stack)) {
            case "fluid" -> {
                FluidStack fluid = FluidUtil.getFluidContained(stack).orElseThrow();
                IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(fluid.getFluid());
                yield new Contents(fluid.getHoverName(), look.getStillTexture(fluid), look.getTintColor(fluid), "fluid");
            }
            case "source" -> new Contents(Component.translatable("screen.omni_pipes.source"), ArsCompat.TEXTURE, 0xFFFFFF, "source");
            case "chemical" -> MekanismCompat.heldLook(stack, (name, sprite, tint) -> new Contents(name, sprite, tint, "chemical"));
            case "energy" -> new Contents(Component.translatable("screen.omni_pipes.energy"), ENERGY_TEXTURE, 0xFFFFFF, "energy");
            case "pressure" -> new Contents(Component.translatable("screen.omni_pipes.pressure"), PRESSURE_TEXTURE, 0xFFFFFF, "pressure");
            case null, default -> null;
        };
    }

    // Recipe viewer drag and drop (compat/jei, compat/rei, compat/emi): the visible filter slots, where they are, and dropping into one.
    public List<Slot> filterSlots() {
        return menu.slots.stream().filter(slot -> PipeMenu.isFilterSlot(slot) && slot.isActive()).toList();
    }

    // Parts drawn outside the main panel (upgrade strip, controls box on the left), so recipe viewers keep clear of them.
    public List<Rect2i> extraAreas() {
        List<Rect2i> areas = new ArrayList<>(List.of(new Rect2i(leftPos + STRIP_X, topPos + CONTROLS_Y, STRIP_WIDTH, STRIP_HEIGHT + 2)));
        if (rail != null) areas.add(new Rect2i(rail.getX(), rail.getY(), rail.getWidth(), rail.getHeight() + 2));
        return areas;
    }

    public Rect2i slotArea(Slot slot) {
        return new Rect2i(leftPos + slot.x, topPos + slot.y, 16, 16);
    }

    public void dropIntoFilter(Slot slot, ItemStack stack) {
        if (!stack.isEmpty()) PacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, slot.getContainerSlot(), stack.copyWithCount(1)));
    }

    // Fluids become their bucket, marked to filter the fluid inside.
    public static ItemStack bucketOf(Fluid fluid) {
        return PipeFilter.contentsOf(new ItemStack(fluid.getBucket()));
    }

    public static ItemStack chemicalOf(Object value) {
        return OmniPipes.MEKANISM_LOADED ? MekanismCompat.chemicalEntry(value) : ItemStack.EMPTY;
    }

    // Mouse wheel over a filled filter slot changes its amount (shift: by 10), anywhere else on the grid scrolls it.
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (amountBox != null) closeAmountBox(false); // scrolling could move another entry under its slot
        if (scrollY != 0 && hoveredSlot != null && PipeMenu.isFilterSlot(hoveredSlot) && hoveredSlot.hasItem()) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                    PipeMenu.amountButtonId(hoveredSlot.getContainerSlot(), scrollY > 0, Screen.hasShiftDown()));
            return true;
        }
        double x = mouseX - leftPos;
        double y = mouseY - topPos;
        if (scrollY != 0 && x >= 7 && x < 7 + INNER && y >= gridY && y < gridY + rows * 18) {
            click(PipeMenu.SCROLL, scrollY < 0);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // Middle-click on a filled filter slot opens a box to type its amount, clicking anywhere else closes it.
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (amountBox != null && !amountBox.isMouseOver(mouseX, mouseY)) closeAmountBox(false);
        if (minecraft.options.keyPickItem.matchesMouse(button) && hoveredSlot != null && PipeMenu.isFilterSlot(hoveredSlot) && hoveredSlot.hasItem()) {
            amountSlot = hoveredSlot.getContainerSlot();
            amountBox = addWidget(new EditBox(font, leftPos + hoveredSlot.x - 21, topPos + hoveredSlot.y + 18, 58, 14,
                    Component.translatable("screen.omni_pipes.amount.box")));
            amountBox.setMaxLength(9);
            amountPressure = isPressure(hoveredSlot.getItem());
            amountBox.setFilter(amountPressure ? text -> text.matches("\\d*(\\.\\d?)?") : text -> text.chars().allMatch(Character::isDigit));
            amountBox.setValue(amountPressure ? bar(menu.amount(amountSlot)) : String.valueOf(menu.amount(amountSlot)));
            setFocused(amountBox);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (amountBox == null) return super.keyPressed(key, scanCode, modifiers);
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) closeAmountBox(true);
        else if (key == GLFW.GLFW_KEY_ESCAPE) closeAmountBox(false);
        else amountBox.keyPressed(key, scanCode, modifiers);
        return true;
    }

    private void closeAmountBox(boolean save) {
        String typed = amountBox.getValue();
        if (save && !typed.isEmpty() && !typed.equals(".")) {
            int amount = amountPressure ? (int) Math.min(Math.round(Double.parseDouble(typed) * 10), PipeFilter.MAX_AMOUNT) : Integer.parseInt(typed);
            PacketDistributor.sendToServer(new SetFilterAmountPayload(menu.containerId, amountSlot, amount));
        }
        removeWidget(amountBox);
        amountBox = null;
    }

    // Clicks on the boxes beside the panel count as inside, otherwise vanilla would drop the carried item.
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int mouseButton) {
        boolean onSide = extraAreas().stream().anyMatch(area -> area.contains((int) mouseX, (int) mouseY));
        return !onSide && super.hasClickedOutside(mouseX, mouseY, left, top, mouseButton);
    }

    private void click(int setting, boolean forward) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PipeMenu.buttonId(setting, forward));
    }

    // Speed: left click slower, right click faster, shift by 10. Without labels the ticks show on the icon.
    private class SpeedButton extends FlatButton {
        private final boolean labels;

        SpeedButton(boolean labels) {
            super(0, 0, 20, 20, PipeScreen.this::theme, b -> click(Screen.hasShiftDown() ? PipeMenu.SPEED_BY_TEN : PipeMenu.SPEED, b == 1));
            this.labels = labels;
            rightClick();
            icon(() -> Icons.SPEED);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(graphics, mouseX, mouseY, partialTick);
            if (labels) return;
            String ticks = String.valueOf(menu.speed());
            graphics.pose().pushPose();
            graphics.pose().translate(getX() + 19, getY() + 12, 0);
            graphics.pose().scale(0.75f, 0.75f, 1);
            graphics.drawString(font, ticks, -font.width(ticks), 0, 0xFFFFFFFF, true);
            graphics.pose().popPose();
        }
    }
}
