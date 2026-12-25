package dev.linkersee.lib;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** A small labelled bar for the HUD, cut into ten cells like the vanilla bars. */
public final class Meter {
    public static final int WIDTH = 82;

    private Meter() {
    }

    /** {@code value} is 0..1; the label sits above the bar. */
    public static void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, float value, int colour, Component label) {
        graphics.text(font, label, x, y, 0xFFFFFFFF);
        int top = y + 11;
        graphics.fill(x, top, x + WIDTH, top + 7, 0xFF000000);
        graphics.fill(x + 1, top + 1, x + WIDTH - 1, top + 6, 0xFF3A3A3A);
        int filled = Math.round((WIDTH - 2) * Math.clamp(value, 0, 1));
        if (filled > 0) {
            graphics.fill(x + 1, top + 1, x + 1 + filled, top + 6, colour);
            graphics.fill(x + 1, top + 1, x + 1 + filled, top + 2, 0x60FFFFFF);
        }
        for (int cell = 1; cell < 10; cell++) {
            int at = x + 1 + cell * (WIDTH - 2) / 10;
            graphics.fill(at, top + 1, at + 1, top + 6, 0x90000000);
        }
    }
}
