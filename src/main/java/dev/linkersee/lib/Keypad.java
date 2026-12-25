package dev.linkersee.lib;

import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** A four digit code pad: click the keys or type on the keyboard; the fourth digit sends the code. */
public final class Keypad extends Screen {
    private static final int LENGTH = 4;
    private static final int KEY = 30;

    private final IntConsumer entered;
    private String typed = "";

    public Keypad(Component title, IntConsumer entered) {
        super(Minecraft.getInstance(), Minecraft.getInstance().font, title);
        this.entered = entered;
    }

    public static void open(Component title, IntConsumer entered) {
        Minecraft.getInstance().gui.setScreen(new Keypad(title, entered));
    }

    @Override
    protected void init() {
        int left = width / 2 - KEY * 3 / 2 - 2;
        int top = height / 2 - KEY;
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "X"};
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i];
            addRenderableWidget(Button.builder(Component.literal(key), b -> press(key))
                    .bounds(left + i % 3 * (KEY + 2), top + i / 3 * (KEY + 2), KEY, KEY).build());
        }
    }

    /** A digit, C to start again or X to leave. */
    public void press(String key) {
        if (key.equals("X")) {
            onClose();
        } else if (key.equals("C")) {
            typed = "";
        } else if (typed.length() < LENGTH) {
            typed += key;
            if (typed.length() == LENGTH) {
                onClose();
                entered.accept(Integer.parseInt(typed));
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        // Top row and number pad.
        if (key >= 48 && key <= 57) {
            press(String.valueOf(key - 48));
            return true;
        }
        if (key >= 320 && key <= 329) {
            press(String.valueOf(key - 320));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        int top = height / 2 - KEY - 44;
        graphics.fill(width / 2 - 60, top - 16, width / 2 + 60, height / 2 + KEY * 3 + 10, 0xF0202428);
        graphics.fill(width / 2 - 46, top + 4, width / 2 + 46, top + 28, 0xFF061206);
        graphics.centeredText(font, title, width / 2, top - 10, 0xFFE0E0E0);
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) shown.append(i < typed.length() ? typed.charAt(i) : '-').append(' ');
        graphics.centeredText(font, shown.toString().trim(), width / 2, top + 12, 0xFF60FF70);
        super.extractRenderState(graphics, mouseX, mouseY, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
