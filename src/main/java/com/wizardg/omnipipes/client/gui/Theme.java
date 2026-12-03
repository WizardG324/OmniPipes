package com.wizardg.omnipipes.client.gui;

import com.wizardg.omnipipes.config.ClientConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

// Screen colors (ARGB), all shaded from the main color in the client config.
public record Theme(int panel, int surface, int slot, int border, int text, int muted, int accent, int accentText) {
    private static final int WHITE = 0xFFFFFF;
    private static final int BLACK = 0x000000;

    // channel: the shown side's channel, used when the accent is set to follow it.
    public static Theme current(@Nullable DyeColor channel) {
        int base = ClientConfig.rgb(ClientConfig.mainColor.get());
        String accentSetting = ClientConfig.accentColor.get();
        int accent = accentSetting.equals(ClientConfig.CHANNEL)
                ? (channel != null ? channel.getTextureDiffuseColor() : ClientConfig.rgb(ClientConfig.DEFAULT_ACCENT))
                : ClientConfig.rgb(accentSetting);
        return of(base, accent);
    }

    public static Theme of(int base, int accent) {
        int accentText = opaque(lum(accent) < 0.6 ? WHITE : 0x15171C);
        if (lum(base) < 0.5)
            return new Theme(opaque(base), opaque(mix(base, WHITE, 0.06f)), opaque(mix(base, BLACK, 0.35f)), opaque(mix(base, WHITE, 0.14f)),
                    opaque(0xE7E9EE), opaque(mix(base, WHITE, 0.5f)), opaque(accent), accentText);
        return new Theme(opaque(base), opaque(mix(base, WHITE, 0.6f)), opaque(mix(base, BLACK, 0.08f)), opaque(mix(base, BLACK, 0.15f)),
                opaque(0x1D2026), opaque(mix(base, BLACK, 0.5f)), opaque(accent), accentText);
    }

    public int hovered() {
        return opaque(mix(surface, text, 0.12f));
    }

    public static float lum(int rgb) {
        return (0.299f * (rgb >> 16 & 0xFF) + 0.587f * (rgb >> 8 & 0xFF) + 0.114f * (rgb & 0xFF)) / 255f;
    }

    public static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 0xFF) * (1 - t) + (b >> 16 & 0xFF) * t);
        int g = Math.round((a >> 8 & 0xFF) * (1 - t) + (b >> 8 & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return r << 16 | g << 8 | bl;
    }

    private static int opaque(int rgb) {
        return 0xFF000000 | rgb;
    }

    // Box with a 1px border and cut corners, the flat look every part of the screens uses.
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 2, y, x + w - 2, y + 1, border);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, border);
        g.fill(x, y + 2, x + 1, y + h - 2, border);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, border);
        g.fill(x + 1, y + 1, x + 2, y + 2, border);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, border);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, border);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, border);
    }

    public void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        box(g, x, y, w, h, panel, border);
    }

    // Slot background, the 16x16 area an item draws in, with cut corners.
    public void slot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y + 1, x + 16, y + 15, slot);
        g.fill(x + 1, y, x + 15, y + 1, slot);
        g.fill(x + 1, y + 15, x + 15, y + 16, slot);
    }
}
