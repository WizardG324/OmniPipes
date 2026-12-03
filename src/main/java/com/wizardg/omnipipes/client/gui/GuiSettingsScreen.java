package com.wizardg.omnipipes.client.gui;

import com.wizardg.omnipipes.config.ClientConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.util.List;
import java.util.function.IntSupplier;

// The gear button's settings, drawn over the screen it was opened from so changes show live. Saved to the client config.
public class GuiSettingsScreen extends Screen {
    private static final List<String> MAIN_PRESETS = List.of(ClientConfig.DEFAULT_MAIN, "#2b2235", "#1d2a26", "#3a3f4a", "#f3f4f6");
    private static final List<String> ACCENT_PRESETS = List.of(ClientConfig.DEFAULT_ACCENT, "#2f9e5a", "#e07a1f", "#8c5ad8", "#1f9aa0");
    private static final int WIDTH = 150;
    private static final int SV_W = 112, SV_H = 72, HUE_W = 22;

    private final Screen parent;
    private @Nullable ModConfigSpec.ConfigValue<String> picking; // the color the picker edits, null for the main view
    private float hue, sat, val;
    private int dragging; // 0 none, 1 color square, 2 hue bar
    private @Nullable EditBox hexBox;
    private int left, top, panelHeight;

    public GuiSettingsScreen(Screen parent) {
        super(Component.translatable("screen.omni_pipes.settings"));
        this.parent = parent;
    }

    private Theme theme() {
        return Theme.current(null);
    }

    @Override
    protected void init() {
        hexBox = null;
        panelHeight = picking == null ? 184 : 144;
        left = (width - WIDTH) / 2;
        top = Math.max(4, (height - panelHeight) / 2);
        if (picking != null) {
            initPicker();
            return;
        }
        swatches(ClientConfig.mainColor, MAIN_PRESETS, 30, false);
        swatches(ClientConfig.accentColor, ACCENT_PRESETS, 56, true);
        segments(82, List.of(2, 3, 4), ClientConfig.filterRows, n -> Component.literal(String.valueOf(n)));
        segments(110, List.of(ClientConfig.SideControls.LEFT, ClientConfig.SideControls.ROW), ClientConfig.sideControls,
                v -> Component.translatable("screen.omni_pipes.settings.side_controls." + v.name().toLowerCase()));
        segments(138, List.of(false, true), ClientConfig.buttonLabels,
                v -> Component.translatable("screen.omni_pipes.settings.labels." + (v ? "on" : "off")));
        addRenderableWidget(new FlatButton(left + 6, top + 158, WIDTH - 12, 20, this::theme, b -> onClose())
                .label(() -> Component.translatable("gui.done")));
    }

    private void swatches(ModConfigSpec.ConfigValue<String> value, List<String> presets, int y, boolean channel) {
        int x = left + 6;
        for (String preset : presets) {
            addRenderableWidget(new Swatch(x, top + y, () -> ClientConfig.rgb(preset), () -> value.get().equals(preset), () -> set(value, preset)));
            x += 15;
        }
        if (channel) {
            Component name = Component.translatable("screen.omni_pipes.settings.channel");
            int w = font.width(name) + 8;
            addRenderableWidget(new FlatButton(x, top + y - 1, w, 14, this::theme, b -> set(value, ClientConfig.CHANNEL))
                    .label(() -> name).selected(() -> value.get().equals(ClientConfig.CHANNEL)));
            x += w + 3;
        }
        Swatch custom = new Swatch(x, top + y, () -> -1, () -> !presets.contains(value.get()) && !value.get().equals(ClientConfig.CHANNEL), () -> {
            picking = value;
            float[] hsv = Color.RGBtoHSB(0, 0, 0, null);
            if (ClientConfig.isHex(value.get())) {
                int rgb = ClientConfig.rgb(value.get());
                hsv = Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, null);
            }
            hue = hsv[0];
            sat = hsv[1];
            val = hsv[2];
            rebuildWidgets();
        });
        custom.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.omni_pipes.settings.custom")));
        addRenderableWidget(custom);
    }

    private <T> void segments(int y, List<T> options, ModConfigSpec.ConfigValue<T> value, java.util.function.Function<T, Component> name) {
        int w = (WIDTH - 14) / options.size();
        for (int i = 0; i < options.size(); i++) {
            T option = options.get(i);
            addRenderableWidget(new FlatButton(left + 7 + i * w, top + y + 1, i == options.size() - 1 ? WIDTH - 14 - i * w : w, 12, this::theme, b -> {
                value.set(option);
                ClientConfig.SPEC.save();
                refreshParent();
            }).style(FlatButton.Style.SEGMENT).selected(() -> value.get().equals(option)).label(() -> name.apply(option)));
        }
    }

    private void initPicker() {
        hexBox = addRenderableWidget(new EditBox(font, left + 10, top + 101, 76, 10, Component.translatable("screen.omni_pipes.settings.hex")));
        hexBox.setBordered(false);
        hexBox.setMaxLength(7);
        hexBox.setValue(currentHex());
        hexBox.setResponder(text -> {
            String hex = text.startsWith("#") ? text : "#" + text;
            if (!ClientConfig.isHex(hex) || hex.equalsIgnoreCase(picking.get())) return;
            int rgb = ClientConfig.rgb(hex);
            float[] hsv = Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, null);
            hue = hsv[0];
            sat = hsv[1];
            val = hsv[2];
            set(picking, hex.toLowerCase());
        });
        addRenderableWidget(new FlatButton(left + 6, top + 118, WIDTH - 12, 20, this::theme, b -> {
            picking = null;
            rebuildWidgets();
        }).label(() -> Component.translatable("gui.back")));
    }

    private String currentHex() {
        return ClientConfig.hex(Color.HSBtoRGB(hue, sat, val));
    }

    private void set(ModConfigSpec.ConfigValue<String> value, String color) {
        value.set(color);
        ClientConfig.SPEC.save();
    }

    private void refreshParent() {
        parent.init(minecraft, width, height);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // The parent draws the dimmed background.
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        parent.render(graphics, -1, -1, partialTick);

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 500); // above the parent's items
        Theme t = theme();
        t.panel(graphics, left, top, WIDTH, panelHeight);
        if (picking == null) {
            graphics.drawString(font, title, left + 6, top + 7, t.text(), false);
            label(graphics, "main_color", 20);
            label(graphics, "accent_color", 46);
            label(graphics, "filter_rows", 72);
            label(graphics, "side_controls", 100);
            label(graphics, "labels", 128);
            for (int y : new int[]{82, 110, 138}) Theme.box(graphics, left + 6, top + y, WIDTH - 12, 14, t.slot(), t.slot());
        } else renderPicker(graphics, t);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popPose();
    }

    private void label(GuiGraphics graphics, String key, int y) {
        graphics.drawString(font, Component.translatable("screen.omni_pipes.settings." + key), left + 6, top + y, theme().muted(), false);
    }

    private void renderPicker(GuiGraphics graphics, Theme t) {
        graphics.drawString(font, Component.translatable("screen.omni_pipes.settings." + (picking == ClientConfig.mainColor ? "main_color" : "accent_color")),
                left + 6, top + 7, t.text(), false);
        int x = left + 6, y = top + 20;
        // Saturation left to right, brightness top to bottom.
        for (int i = 0; i < SV_W; i++)
            graphics.fillGradient(x + i, y, x + i + 1, y + SV_H, 0xFF000000 | Color.HSBtoRGB(hue, i / (SV_W - 1f), 1), 0xFF000000);
        int mx = x + Math.round(sat * (SV_W - 1)), my = y + Math.round((1 - val) * (SV_H - 1));
        graphics.renderOutline(mx - 2, my - 2, 5, 5, 0xFFFFFFFF);
        int hx = x + SV_W + 4;
        for (int i = 0; i < 6; i++) {
            int y1 = y + i * SV_H / 6, y2 = y + (i + 1) * SV_H / 6;
            graphics.fillGradient(hx, y1, hx + HUE_W, y2, 0xFF000000 | Color.HSBtoRGB(i / 6f, 1, 1), 0xFF000000 | Color.HSBtoRGB((i + 1) / 6f, 1, 1));
        }
        int hy = y + Math.round(hue * (SV_H - 1));
        graphics.fill(hx - 1, hy - 1, hx + HUE_W + 1, hy + 1, 0xFFFFFFFF);
        Theme.box(graphics, left + 6, top + 98, 84, 14, t.slot(), t.accent());
        Theme.box(graphics, left + 94, top + 98, 14, 14, 0xFF000000 | Color.HSBtoRGB(hue, sat, val), t.border());
        if (hexBox != null) hexBox.setTextColor(t.text());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (picking != null && button == 0) {
            int x = left + 6, y = top + 20;
            if (mouseY >= y && mouseY < y + SV_H) {
                if (mouseX >= x && mouseX < x + SV_W) dragging = 1;
                else if (mouseX >= x + SV_W + 4 && mouseX < x + SV_W + 4 + HUE_W) dragging = 2;
            }
            if (dragging != 0) {
                pick(mouseX, mouseY);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging != 0) {
            pick(mouseX, mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging != 0) {
            dragging = 0;
            ClientConfig.SPEC.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void pick(double mouseX, double mouseY) {
        int x = left + 6, y = top + 20;
        float fy = Mth.clamp((float) (mouseY - y) / (SV_H - 1), 0, 1);
        if (dragging == 1) {
            sat = Mth.clamp((float) (mouseX - x) / (SV_W - 1), 0, 1);
            val = 1 - fy;
        } else hue = fy;
        picking.set(currentHex()); // saved when the mouse is released
        if (hexBox != null) hexBox.setValue(currentHex());
    }

    // Round-cornered color square, the custom one shows a rainbow.
    private class Swatch extends Button {
        private final IntSupplier color;
        private final java.util.function.BooleanSupplier selected;

        Swatch(int x, int y, IntSupplier color, java.util.function.BooleanSupplier selected, Runnable action) {
            super(x, y, 12, 12, Component.empty(), b -> action.run(), DEFAULT_NARRATION);
            this.color = color;
            this.selected = selected;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            Theme t = theme();
            int x = getX(), y = getY();
            int border = selected.getAsBoolean() ? t.text() : isHovered() ? t.muted() : t.border();
            if (color.getAsInt() >= 0) Theme.box(graphics, x, y, 12, 12, 0xFF000000 | color.getAsInt(), border);
            else {
                Theme.box(graphics, x, y, 12, 12, t.panel(), border);
                for (int i = 1; i < 11; i++) graphics.fill(x + i, y + 1, x + i + 1, y + 11, 0xFF000000 | Color.HSBtoRGB(i / 11f, 0.8f, 1));
                Theme.box(graphics, x, y, 12, 12, 0, border); // border back over the corners
            }
        }
    }
}
