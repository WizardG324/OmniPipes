package com.wizardg.omnipipes.screen;

import com.wizardg.omnipipes.client.gui.FlatButton;
import com.wizardg.omnipipes.client.gui.GuiSettingsScreen;
import com.wizardg.omnipipes.client.gui.Icons;
import com.wizardg.omnipipes.client.gui.Theme;
import com.wizardg.omnipipes.item.TagFilterItem;
import com.wizardg.omnipipes.networking.SetTagFilterPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

// Edits the tag list of the Tag Filter in hand: type a tag (matching tags are suggested), or click one of the tags of
// whatever is in the other hand. Every change is sent to the server right away.
public class TagFilterScreen extends Screen {
    private static final int ROW = 14;
    private static final int ROWS = TagFilterItem.MAX_TAGS; // the right column shows as many rows as the list can hold
    private static final int WIDTH = 316;
    private static final int HEIGHT = 258;
    private static final int LIST_Y = 74;

    private final InteractionHand hand;
    private final List<ResourceLocation> tags;
    private EditBox input;
    private String typed = "";
    private Component status = Component.empty();
    private final List<ResourceLocation> allTags; // every item and fluid tag, for suggestions
    private final List<FlatButton> offered = new ArrayList<>();
    private Theme theme;
    private int left, top;
    private List<ResourceLocation> offeredTags = List.of(); // all of them, the column shows ROWS starting at offerScroll
    private int offerScroll;

    private TagFilterScreen(InteractionHand hand, List<ResourceLocation> tags) {
        super(Component.translatable("item.omni_pipes.tag_filter"));
        this.hand = hand;
        this.tags = new ArrayList<>(tags);
        this.allTags = Stream.concat(BuiltInRegistries.ITEM.getTagNames().map(TagKey::location),
                BuiltInRegistries.FLUID.getTagNames().map(TagKey::location)).distinct().sorted().toList();
    }

    public static void open(InteractionHand hand) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new TagFilterScreen(hand, TagFilterItem.tags(minecraft.player.getItemInHand(hand))));
    }

    private Theme theme() {
        return theme;
    }

    @Override
    protected void init() {
        theme = Theme.current(null);
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        addRenderableWidget(new FlatButton(left + WIDTH - 26, top + 6, 20, 20, this::theme,
                b -> minecraft.setScreen(new GuiSettingsScreen(this)))
                .icon(() -> Icons.GEAR)).setTooltip(Tooltip.create(Component.translatable("screen.omni_pipes.settings")));
        input = addRenderableWidget(new EditBox(font, left + 10, top + 34, 248, 10, Component.translatable("screen.omni_pipes.tag_filter.input")));
        input.setBordered(false);
        input.setTextColor(theme.text());
        input.setMaxLength(128);
        input.setHint(Component.literal("c:ingots").withStyle(ChatFormatting.DARK_GRAY));
        input.setValue(typed);
        input.setResponder(value -> {
            typed = value;
            offerScroll = 0;
            status = check(parse(value));
            offerTags();
        });
        setInitialFocus(input);
        addRenderableWidget(new FlatButton(left + WIDTH - 50, top + 28, 44, 20, this::theme, b -> add(parse(input.getValue())))
                .label(() -> Component.translatable("screen.omni_pipes.tag_filter.add")));

        // Current tags on the left, click to remove.
        for (int i = 0; i < tags.size(); i++) {
            ResourceLocation tag = tags.get(i);
            Component name = Component.literal("#" + tag + "  ×");
            addRenderableWidget(new FlatButton(left + 10, top + LIST_Y + i * ROW, 142, ROW - 1, this::theme, b -> {
                tags.remove(tag);
                changed();
            }).style(FlatButton.Style.ROW).label(() -> name)).setTooltip(Tooltip.create(Component.translatable("screen.omni_pipes.tag_filter.remove")));
        }
        offerTags();
    }

    // Right column, click to add: tags matching the typed text, or with nothing typed the tags of the other hand's
    // item (and the fluid it holds). Only these buttons are swapped while typing, so the text box keeps its focus.
    private void offerTags() {
        offered.forEach(this::removeWidget);
        offered.clear();
        String text = typed.trim().replaceFirst("^#", "").toLowerCase(Locale.ROOT);
        Stream<ResourceLocation> source = text.isEmpty() ? otherHandTags() : allTags.stream().filter(id -> id.toString().contains(text))
                .sorted(Comparator.comparing((ResourceLocation id) -> !id.getPath().startsWith(text) && !id.toString().startsWith(text)));
        offeredTags = source.filter(id -> !tags.contains(id)).distinct().toList();
        offerScroll = Math.clamp(offerScroll, 0, Math.max(0, offeredTags.size() - ROWS));
        for (int i = 0; i < Math.min(ROWS, offeredTags.size() - offerScroll); i++) {
            ResourceLocation tag = offeredTags.get(offerScroll + i);
            Component name = Component.literal("+ #" + tag);
            FlatButton row = new FlatButton(left + 164, top + LIST_Y + i * ROW, 142, ROW - 1, this::theme, b -> add(tag))
                    .style(FlatButton.Style.ROW).label(() -> name);
            row.setTooltip(Tooltip.create(Component.translatable("screen.omni_pipes.tag_filter.pick")));
            offered.add(addRenderableWidget(row));
        }
    }

    // The mouse wheel over the right column scrolls it when there are more tags than rows.
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= left + WIDTH / 2.0 && offeredTags.size() > ROWS && scrollY != 0) {
            offerScroll -= (int) Math.signum(scrollY);
            offerTags();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private Stream<ResourceLocation> otherHandTags() {
        ItemStack other = minecraft.player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (other.isEmpty()) return Stream.empty();
        Stream<TagKey<?>> itemTags = other.getItem().builtInRegistryHolder().tags().map(t -> t);
        Stream<TagKey<?>> fluidTags = FluidUtil.getFluidContained(other).stream().flatMap(f -> f.getFluid().builtInRegistryHolder().tags());
        return Stream.concat(fluidTags, itemTags).map(TagKey::location).sorted();
    }

    // "#c:ingots", "c:ingots" or "ingots" (minecraft namespace), null if it isn't a valid id.
    private static ResourceLocation parse(String text) {
        String trimmed = text.trim();
        return ResourceLocation.tryParse(trimmed.startsWith("#") ? trimmed.substring(1) : trimmed);
    }

    private Component check(ResourceLocation tag) {
        if (typed.isBlank()) return Component.empty();
        if (tag == null) return Component.translatable("screen.omni_pipes.tag_filter.invalid").withStyle(ChatFormatting.RED);
        if (tags.contains(tag)) return Component.translatable("screen.omni_pipes.tag_filter.duplicate").withStyle(ChatFormatting.YELLOW);
        if (!TagFilterItem.tagExists(tag)) return Component.translatable("screen.omni_pipes.tag_filter.unknown").withStyle(ChatFormatting.RED);
        if (tags.size() >= TagFilterItem.MAX_TAGS) return Component.translatable("screen.omni_pipes.tag_filter.full").withStyle(ChatFormatting.RED);
        return Component.translatable("screen.omni_pipes.tag_filter.valid").withStyle(ChatFormatting.GREEN);
    }

    private void add(ResourceLocation tag) {
        if (tag == null || tags.contains(tag) || tags.size() >= TagFilterItem.MAX_TAGS || !TagFilterItem.tagExists(tag)) return;
        tags.add(tag);
        if (tag.equals(parse(typed))) typed = "";
        changed();
    }

    private void changed() {
        PacketDistributor.sendToServer(new SetTagFilterPayload(hand == InteractionHand.OFF_HAND, List.copyOf(tags)));
        status = Component.empty();
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (input.isFocused() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            add(parse(input.getValue()));
            return true;
        }
        if (input.isFocused() && key == GLFW.GLFW_KEY_TAB && !typed.isBlank() && !offeredTags.isEmpty()) {
            input.setValue(offeredTags.getFirst().toString());
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    // Dimmed instead of blurred, like the pipe screen.
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        theme = Theme.current(null);
        renderBackground(graphics, mouseX, mouseY, a);
        int x = left, y = top;
        theme.panel(graphics, x, y, WIDTH, HEIGHT);
        graphics.drawString(font, title, x + 7, y + 12, theme.text(), false);
        Component count = Component.translatable("screen.omni_pipes.tag_filter.count", tags.size(), TagFilterItem.MAX_TAGS);
        graphics.drawString(font, count, x + WIDTH - 30 - font.width(count), y + 12, theme.muted(), false);
        Theme.box(graphics, x + 6, y + 30, 256, 16, theme.slot(), input.isFocused() ? theme.accent() : theme.border());
        input.setTextColor(theme.text());
        graphics.drawString(font, status, x + 7, y + 50, theme.text(), false);
        for (int cx : new int[]{x + 6, x + 160}) Theme.box(graphics, cx, y + 60, 150, LIST_Y + ROWS * ROW + 3 - 60, theme.surface(), theme.border());
        graphics.drawString(font, Component.translatable("screen.omni_pipes.tag_filter.current"), x + 10, y + 63, theme.muted(), false);
        Component right = Component.translatable("screen.omni_pipes.tag_filter." + (!typed.isBlank() ? "matching" : hand == InteractionHand.MAIN_HAND ? "offhand" : "main_hand"));
        graphics.pose().pushPose();
        float scale = Math.min(1, 142f / font.width(right));
        graphics.pose().translate(x + 164, y + 63, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, right, 0, 0, theme.muted(), false);
        graphics.pose().popPose();
        if (offeredTags.size() > ROWS)
            graphics.drawString(font, Component.translatable("screen.omni_pipes.tag_filter.scroll", offerScroll + 1, offerScroll + ROWS, offeredTags.size()),
                    x + 164, y + HEIGHT - 10, theme.muted(), false);
        for (var renderable : renderables) renderable.render(graphics, mouseX, mouseY, a);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
