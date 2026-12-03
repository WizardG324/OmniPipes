package com.wizardg.omnipipes.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Map;

// gui icons are 16x16, drawn with fills so they follow the theme: w = text, s = muted, a = accent, the rest are fixed colors.
public final class Icons {
    private Icons() {}

    public static final String GEAR = "gear", HIGH = "high", LOW = "low", IGNORE = "ignore", OFF = "off",
            CLOSEST = "closest", FURTHEST = "furthest", EVEN = "even", ROBIN = "robin", RANDOM = "random",
            SPEED = "speed", ALLOW = "allow", DENY = "deny", MATCH = "match", IGNORE_COMPONENTS = "ignorecomp";

    private static final Map<Character, Integer> FIXED = Map.of(
            'r', 0xE0352B, 'R', 0xFF9A8A, 'k', 0x7A2019, 'b', 0xA07A4A, 'B', 0x6B4E2E,
            'y', 0xFFC933, 'Y', 0xFFF3B0, 'g', 0x3FBF6A, 'x', 0xE5484D);

    private static final Map<String, String[]> GRIDS = Map.ofEntries(
            Map.entry(GEAR, new String[]{"......wwww......", "..w...wwww...w..", ".www.wwwwww.www.", "..wwwwwwwwwwww..", "...wwwwwwwwww...", "..wwwww..wwwww..", "wwwwww....wwwwww", "wwwww......wwwww", "wwwww......wwwww", "wwwwww....wwwwww", "..wwwww..wwwww..", "...wwwwwwwwww...", "..wwwwwwwwwwww..", ".www.wwwwww.www.", "..w...wwww...w..", "......wwww......"}),
            Map.entry(HIGH, new String[]{"................", "................", "......rrrr......", "......rRRr......", "......rRrr......", "......rrrr......", ".......bb.......", ".......bb.......", ".......bB.......", ".......bB.......", ".......bB.......", ".......bB.......", ".......BB.......", "................", "................", "................"}),
            Map.entry(LOW, new String[]{"................", "................", "......kkkk......", "......krrk......", "......krrk......", "......kkkk......", ".......bb.......", ".......bb.......", ".......bB.......", ".......bB.......", ".......bB.......", ".......bB.......", ".......BB.......", "................", "................", "................"}),
            Map.entry(IGNORE, new String[]{"................", ".......gg.......", "....g..gg..g....", "...gg..gg..gg...", "..gg...gg...gg..", "..g....gg....g..", ".gg....gg....gg.", ".gg....gg....gg.", ".gg....gg....gg.", ".gg..........gg.", "..g..........g..", "..gg........gg..", "...gg......gg...", "....gggggggg....", "......gggg......", "................"}),
            Map.entry(OFF, new String[]{".......xx.......", "....xxxxxxxx....", "...xxx....xxx...", "..xx.......xxx..", ".xx.......xxxxx.", ".xx......xxx.xx.", ".x......xxx...x.", "xx.....xxx....xx", "xx....xxx.....xx", ".x...xxx......x.", ".xx.xxx......xx.", ".xxxxx.......xx.", "..xxx.......xx..", "...xxx....xxx...", "....xxxxxxxx....", ".......xx......."}),
            Map.entry(CLOSEST, new String[]{"................", "................", "................", "................", "................", "................", "aaaa..ssss..ssss", "aaaa..ssss..ssss", "aaaa..ssss..ssss", "aaaa..ssss..ssss", "................", "................", "................", "................", "................", "................"}),
            Map.entry(FURTHEST, new String[]{"................", "................", "................", "................", "................", "................", "ssss..ssss..aaaa", "ssss..ssss..aaaa", "ssss..ssss..aaaa", "ssss..ssss..aaaa", "................", "................", "................", "................", "................", "................"}),
            Map.entry(EVEN, new String[]{"................", ".......ww.......", ".......ww.......", ".......ww.......", ".wwwwwwwwwwwwww.", ".ww....ww....ww.", ".ww....ww....ww.", "................", "aaaa..aaaa..aaaa", "aaaa..aaaa..aaaa", "aaaa..aaaa..aaaa", "aaaa..aaaa..aaaa", "................", "................", "................", "................"}),
            Map.entry(ROBIN, new String[]{"................", "................", ".....wwwwww.....", "...wwwwwwwwww...", "..www......www..", "..ww........ww..", "..........wwwwww", "..ww.......wwww.", ".wwww.......ww..", "wwwwww..........", "..ww........ww..", "..www......www..", "...wwwwwwwwww...", ".....wwwwww.....", "................", "................"}),
            Map.entry(RANDOM, new String[]{"................", "..wwwwwwwwwwww..", ".w............w.", ".w.ww......ww.w.", ".w.ww......ww.w.", ".w............w.", ".w............w.", ".w.....ww.....w.", ".w.....ww.....w.", ".w............w.", ".w............w.", ".w.ww......ww.w.", ".w.ww......ww.w.", ".w............w.", "..wwwwwwwwwwww..", "................"}),
            Map.entry(SPEED, new String[]{"................", "................", "................", "...ww....ww.....", "....ww....ww....", ".....ww....ww...", "......ww....ww..", ".......ww....ww.", ".......ww....ww.", "......ww....ww..", ".....ww....ww...", "....ww....ww....", "...ww....ww.....", "................", "................", "................"}),
            Map.entry(ALLOW, new String[]{"................", "................", "................", ".............gg.", "............ggg.", "...........ggg..", "..........ggg...", ".gg......ggg....", ".ggg....ggg.....", "..ggg..ggg......", "...gggggg.......", "....gggg........", ".....gg.........", "................", "................", "................"}),
            Map.entry(DENY, new String[]{"................", "................", "................", "..xx........xx..", "..xxx......xxx..", "...xxx....xxx...", "....xxx..xxx....", ".....xxxxxx.....", "......xxxx......", ".....xxxxxx.....", "....xxx..xxx....", "...xxx....xxx...", "..xxx......xxx..", "..xx........xx..", "................", "................"}),
            Map.entry(MATCH, new String[]{"................", "................", "..wwwwww........", "..waaaaaw.......", "..wa..aaaw......", "..wa..aaaaw.....", "..waaaaaaaaw....", "..waaaaaaaaaw...", "...waaaaaaaaaw..", "....waaaaaaaw...", ".....waaaaaw....", "......waaaw.....", ".......waw......", "........w.......", "................", "................"}),
            Map.entry(IGNORE_COMPONENTS, new String[]{"................", "..............x.", "..ssssss.....x..", "..s.....s...x...", "..s.ss...s.x....", "..s.ss....x.....", "..s......x.s....", "..s.....x...s...", "...s...x.....s..", "....s.x.....s...", ".....x.....s....", "....x.s...s.....", "...x...s.s......", "..x.....s.......", ".x..............", "................"}));

    public static void draw(GuiGraphicsExtractor g, String icon, int x, int y, Theme theme) {
        String[] grid = GRIDS.get(icon);
        for (int row = 0; row < 16; row++) {
            String line = grid[row];
            // One fill per run of the same color.
            for (int col = 0; col < 16; ) {
                char c = line.charAt(col);
                int end = col + 1;
                while (end < 16 && line.charAt(end) == c) end++;
                if (c != '.') g.fill(x + col, y + row, x + end, y + row + 1, color(c, theme));
                col = end;
            }
        }
    }

    private static int color(char c, Theme theme) {
        return switch (c) {
            case 'w' -> theme.text();
            case 's' -> theme.muted();
            case 'a' -> theme.accent();
            default -> 0xFF000000 | FIXED.get(c);
        };
    }
}
