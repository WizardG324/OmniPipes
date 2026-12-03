package com.wizardg.omnipipes.config;

import net.neoforged.neoforge.common.ModConfigSpec;

// Per player look of the pipe and Tag Filter screens, also changed from the gear button in those screens.
public class ClientConfig {
    public static final String DEFAULT_MAIN = "#1f2228";
    public static final String DEFAULT_ACCENT = "#3d7ff0";
    public static final String CHANNEL = "channel";

    public enum SideControls { LEFT, ROW }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.ConfigValue<String> mainColor = BUILDER
            .comment("Panel color as #rrggbb. Buttons, slots and borders are shaded from it, and text turns dark on light colors.")
            .define("mainColor", DEFAULT_MAIN, o -> o instanceof String s && isHex(s));
    public static final ModConfigSpec.ConfigValue<String> accentColor = BUILDER
            .comment("Accent color as #rrggbb, or \"channel\" to use the side's channel color.")
            .define("accentColor", DEFAULT_ACCENT, o -> o instanceof String s && (isHex(s) || s.equals(CHANNEL)));
    public static final ModConfigSpec.IntValue filterRows = BUILDER
            .comment("Rows of filter slots shown at once.")
            .defineInRange("filterRows", 2, 2, 4);
    public static final ModConfigSpec.EnumValue<SideControls> sideControls = BUILDER
            .comment("Where the redstone, distribution and speed buttons go: LEFT of the panel, or a ROW inside it.")
            .defineEnum("sideControls", SideControls.LEFT);
    public static final ModConfigSpec.BooleanValue buttonLabels = BUILDER
            .comment("Show text next to the redstone, distribution and speed icons.")
            .define("buttonLabels", false);
    public static final ModConfigSpec SPEC = BUILDER.build();

    public static boolean isHex(String s) {
        return s.matches("#[0-9a-fA-F]{6}");
    }

    public static int rgb(String hex) {
        return Integer.parseInt(hex.substring(1), 16);
    }

    public static String hex(int rgb) {
        return String.format("#%06x", rgb & 0xFFFFFF);
    }
}
