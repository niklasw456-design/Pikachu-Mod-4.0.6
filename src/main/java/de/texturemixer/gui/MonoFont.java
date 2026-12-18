package de.texturemixer.gui;

import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Die Monospace-Schrift des Menüs (assets/texturemixer/font/mono.json + mono.ttf, DejaVu Sans Mono).
 * Das ist die einzige Stelle, die die Schrift-API von Minecraft anfasst: Alle Menü-Texte laufen über {@link #text(String)}.
 */
public final class MonoFont {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("texturemixer", "mono");
    public static final Style STYLE = Style.EMPTY.withFont(new FontDescription.Resource(ID));

    private MonoFont() {}

    public static Component text(String s) {
        return Component.literal(s).setStyle(STYLE);
    }
}
