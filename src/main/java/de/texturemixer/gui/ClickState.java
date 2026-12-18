package de.texturemixer.gui;

import net.minecraft.client.Minecraft;

/**
 * Merkt sich, ob Maustasten gerade gedrückt sind. Die Werte kommen aus den Klick-Ereignissen des Bildschirms
 * (mouseClicked/mouseReleased); das ist zuverlässiger als die Maus abzufragen.
 */
final class ClickState {
    private ClickState() {}

    private static volatile boolean left, right;
    /** Ein Klick, der zwischen zwei Bildern gedrückt und wieder losgelassen wurde, geht so nicht verloren. */
    private static volatile boolean latchL, latchR;

    static void reset() {
        left = false;
        right = false;
        latchL = false;
        latchR = false;
    }

    static void set(int button, boolean down) {
        if (button == 0) {
            left = down;
            if (down) latchL = true;
        } else if (button == 1) {
            right = down;
            if (down) latchR = true;
        }
    }

    static boolean left(Minecraft mc) {
        boolean v = left || latchL;
        latchL = false;
        return v || (mc != null && mc.mouseHandler.isLeftPressed());
    }

    static boolean right(Minecraft mc) {
        boolean v = right || latchR;
        latchR = false;
        return v || (mc != null && mc.mouseHandler.isRightPressed());
    }
}
