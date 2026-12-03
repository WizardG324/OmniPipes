package com.wizardg.omnipipes.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

// Themed button for the pipe, Tag Filter and settings screens. Left and right click both reach the handler (0 or 1).
public class FlatButton extends Button {
    public enum Style { BOX, SEGMENT, TAB, ROW }

    private final Supplier<Theme> theme;
    private final IntConsumer handler;
    public Style style = Style.BOX;
    public @Nullable Supplier<String> icon;
    public @Nullable Supplier<Component> label;
    public @Nullable IntSupplier dot; // small color square before the label
    public BooleanSupplier selected = () -> false;
    public boolean rightClick;
    public @Nullable Component tip;

    public FlatButton(int x, int y, int width, int height, Supplier<Theme> theme, IntConsumer handler) {
        super(x, y, width, height, Component.empty(), b -> {}, DEFAULT_NARRATION);
        this.theme = theme;
        this.handler = handler;
    }

    public FlatButton icon(Supplier<String> icon) {
        this.icon = icon;
        return this;
    }

    public FlatButton label(Supplier<Component> label) {
        this.label = label;
        return this;
    }

    public FlatButton style(Style style) {
        this.style = style;
        return this;
    }

    public FlatButton selected(BooleanSupplier selected) {
        this.selected = selected;
        return this;
    }

    public FlatButton rightClick() {
        rightClick = true;
        return this;
    }

    @Override
    protected boolean isValidClickButton(MouseButtonInfo buttonInfo) {
        return buttonInfo.button() == 0 || rightClick && buttonInfo.button() == 1;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        handler.accept(event.button());
    }

    @Override
    public void onPress(InputWithModifiers input) {
        handler.accept(0); // keyboard
    }

    @Override
    public Component getMessage() {
        return label != null ? label.get() : tip != null ? tip : super.getMessage(); // for narration
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Theme t = theme.get();
        boolean on = selected.getAsBoolean();
        boolean hover = isHoveredOrFocused() && active;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        int text = active ? t.text() : t.muted();
        switch (style) {
            case BOX -> Theme.box(g, x, y, w, h, hover ? t.hovered() : t.surface(), on ? t.accent() : t.border());
            case SEGMENT -> {
                if (on) Theme.box(g, x, y, w, h, t.accent(), t.accent());
                else if (hover) Theme.box(g, x, y, w, h, t.hovered(), t.hovered());
                text = on ? t.accentText() : hover ? t.text() : t.muted();
            }
            case TAB -> {
                if (on) {
                    Theme.box(g, x, y, w, h, t.slot(), t.slot());
                    g.fill(x + 1, y + h - 1, x + w - 1, y + h, t.accent());
                }
                text = on || hover ? t.text() : t.muted();
            }
            case ROW -> Theme.box(g, x, y, w, h, hover ? t.hovered() : t.slot(), hover ? t.hovered() : t.slot());
        }

        int left = x + 4;
        if (icon != null) {
            Icons.draw(g, icon.get(), label == null ? x + (w - 16) / 2 : x + 2, y + (h - 16) / 2, t);
            left = x + 21;
        }
        if (dot != null) {
            int dy = y + (h - 8) / 2;
            g.fill(left, dy, left + 8, dy + 8, 0xFF000000 | dot.getAsInt());
            left += 11;
        }
        Font font = Minecraft.getInstance().font;
        if (tip != null && isHovered()) g.setTooltipForNextFrame(font.split(tip, 170), mouseX, mouseY);
        if (label == null) return;
        Component message = label.get();
        int room = x + w - 4 - left;
        int width = font.width(message);
        float scale = width > room ? (float) room / width : 1;
        boolean center = icon == null && dot == null && style != Style.ROW;
        g.pose().pushMatrix();
        g.pose().translate(center ? x + (w - width * scale) / 2 : left, y + (h - 8 * scale) / 2 + 0.5f);
        g.pose().scale(scale, scale);
        g.text(font, message, 0, 0, text, false);
        g.pose().popMatrix();
    }
}
