package de.texturemixer.gui;

import de.texturemixer.MixerConfig;
import de.texturemixer.PackApplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.List;
import java.util.Locale;

/**
 * Profile: anlegen, laden, umbenennen, speichern, löschen. Ein Profil merkt sich die Texturpack-Auswahl
 * und alle Einstellungen der Mod (Kill-Effekte, Style, Glint, Cosmetics, Music und so weiter).
 */
public class ProfilesScreen extends Screen {
    private static final int ROW = 24;

    private final Screen parent;
    private EditBox nameField, serverField;
    private boolean syncing;
    private String deleteArmed;
    private String msg = "";
    private int pxL, pxR, pyT, pyB, rx, rw;

    public ProfilesScreen(Screen parent) {
        super(Component.literal("Profiles"));
        this.parent = parent;
    }

    private MixerConfig cfg() {
        return MixerConfig.get();
    }

    @Override
    protected void init() {
        int w = Math.min(this.width - 16, 360);
        int h = Math.min(this.height - 16, 410);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        rx = pxL + 14;
        rw = w - 28;
        if (nameField == null) {
            nameField = new EditBox(this.font, 0, 0, 10, 10, Component.literal("Profile name"));
            nameField.setBordered(false);
            nameField.setMaxLength(MixerConfig.MAX_NAME);
            nameField.setTextColor(Theme.text());
            nameField.setHint(Component.literal("Profile name ...").setStyle(Style.EMPTY.withColor(0x9A9684)));
        }
        nameField.setX(rx + 8);
        nameField.setY(fieldY() + 5);
        nameField.setWidth(rw - 16);
        nameField.setHeight(10);
        this.addWidget(nameField);
        if (serverField == null) {
            serverField = new EditBox(this.font, 0, 0, 10, 10, Component.literal("Server address"));
            serverField.setBordered(false);
            serverField.setMaxLength(160);
            serverField.setTextColor(Theme.text());
            serverField.setHint(Component.literal("e.g. play.example.net, other.server.org").setStyle(Style.EMPTY.withColor(0x9A9684)));
            serverField.setResponder(v -> {
                if (!syncing) cfg().setServers(cfg().activeProfile, v);
            });
        }
        serverField.setX(rx + 8);
        serverField.setY(serverY() + 5);
        serverField.setWidth(rw - 16);
        serverField.setHeight(10);
        this.addWidget(serverField);
        syncServer();
    }

    private int serverY() {
        return pyB - 62;
    }

    /** Zeigt die Server-Adressen des aktiven Profils im Eingabefeld. */
    private void syncServer() {
        syncing = true;
        serverField.setValue(cfg().serversOf(cfg().activeProfile));
        syncing = false;
    }

    private int listY() {
        return pyT + 54;
    }

    private int fieldY() {
        int n = cfg().profileNames().size();
        return Math.min(listY() + n * ROW + 6, pyB - 142);
    }

    private int btnY() {
        return fieldY() + 26;
    }

    private int tw(String s) {
        return this.font.width(MonoFont.text(s));
    }

    private void txt(GuiGraphicsExtractor ctx, String s, int x, int y, int color) {
        ctx.text(this.font, MonoFont.text(s), x, y, color, false);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int bw() {
        return (rw - 3 * 6) / 4;
    }

    private void loaded() {
        PackApplier.pending = true; // Texturpacks werden angewendet, sobald das Mod-Menü zu ist
        deleteArmed = null;
        syncServer();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
        double mx = event.x(), my = event.y();
        MixerConfig c = cfg();
        if (in(mx, my, rx, pyB - 30, rw, 22)) {
            onClose();
            return true;
        }
        if (in(mx, my, rx, fieldY(), rw, 18)) {
            return super.mouseClicked(event, doubleClick); // Namensfeld bekommt den Fokus
        }
        if (in(mx, my, rx, serverY(), rw, 18)) {
            return super.mouseClicked(event, doubleClick); // Server-Feld bekommt den Fokus
        }
        if (nameField.isFocused() || serverField.isFocused()) {
            nameField.setFocused(false);
            serverField.setFocused(false);
            this.setFocused(null);
        }
        // Knopfreihe: New, Copy, Rename, Save
        for (int i = 0; i < 4; i++) {
            int x = rx + i * (bw() + 6);
            if (!in(mx, my, x, btnY(), bw(), 20)) continue;
            switch (i) {
                case 0, 1 -> {
                    if (!c.canAddProfile()) {
                        msg = "Maximum of " + MixerConfig.MAX_PROFILES + " profiles";
                    } else {
                        String name = c.createProfile(nameField.getValue(), i == 1);
                        nameField.setValue("");
                        msg = (i == 1 ? "Copied to " : "Created ") + name;
                        loaded();
                    }
                }
                case 2 -> {
                    if (nameField.getValue().isBlank()) {
                        msg = "Type a new name first";
                    } else {
                        c.renameActive(nameField.getValue());
                        nameField.setValue("");
                        syncServer();
                        msg = "Renamed to " + c.activeProfile;
                    }
                }
                default -> {
                    c.saveActiveProfile();
                    msg = "Saved " + c.activeProfile;
                }
            }
            return true;
        }
        // Profilliste
        List<String> names = c.profileNames();
        boolean canDel = names.size() > 1;
        for (int i = 0; i < names.size(); i++) {
            int y = listY() + i * ROW;
            String nm = names.get(i);
            int delW = 52;
            if (canDel && in(mx, my, rx + rw - delW - 4, y + 2, delW, 20)) {
                if (nm.equals(deleteArmed)) {
                    boolean wasActive = nm.equals(c.activeProfile);
                    c.deleteProfile(nm);
                    deleteArmed = null;
                    msg = "Deleted " + nm;
                    if (wasActive) loaded();
                } else {
                    deleteArmed = nm;
                }
                return true;
            }
            if (in(mx, my, rx, y + 2, rw - (canDel ? delW + 8 : 0), 20)) {
                if (!nm.equals(c.activeProfile)) {
                    c.switchProfile(nm);
                    msg = "Loaded " + nm;
                    loaded();
                }
                return true;
            }
        }
        deleteArmed = null;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        cfg().save();
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        Theme.update();
        MixerConfig c = cfg();
        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, "PROFILES", pxL + 14, pyT + 10, Theme.text());
        txt(ctx, "Click a profile to load it. It stores all mod settings.", rx, pyT + 36, Theme.muted());

        List<String> names = c.profileNames();
        boolean canDel = names.size() > 1;
        for (int i = 0; i < names.size(); i++) {
            String nm = names.get(i);
            int y = listY() + i * ROW;
            boolean act = nm.equals(c.activeProfile);
            int delW = 52;
            int mainW = rw - (canDel ? delW + 8 : 0);
            boolean hov = in(mx, my, rx, y + 2, mainW, 20);
            if (act) Fx.glow(ctx, rx, y + 2, mainW, 20, 5, Theme.accent(), 0.45f);
            Fx.panel(ctx, rx, y + 2, mainW, 20, act ? Theme.accentFill() : (hov ? Theme.cardHover() : Theme.card()),
                    act ? Theme.accent() : (hov ? Theme.hoverBorder() : Theme.border()), 6);
            txt(ctx, nm, rx + 8, y + 8, act ? Theme.accentText() : Theme.text());
            String info = act ? "Active" : c.profileSize(nm) + " changes";
            txt(ctx, info, rx + mainW - 8 - tw(info), y + 8, act ? Theme.accentText() : Theme.muted());
            if (canDel) {
                boolean armed = nm.equals(deleteArmed);
                boolean hd = in(mx, my, rx + rw - delW - 4, y + 2, delW, 20);
                Fx.panel(ctx, rx + rw - delW - 4, y + 2, delW, 20, armed ? Theme.dangerFill() : (hd ? Theme.field() : Theme.button()),
                        armed ? Theme.danger() : (hd ? Theme.hoverBorder() : Theme.border()), 6);
                String l = armed ? "Sure?" : "Delete";
                txt(ctx, l, rx + rw - delW - 4 + (delW - tw(l)) / 2, y + 8, armed ? Theme.danger() : Theme.text());
            }
        }

        boolean focus = nameField.isFocused();
        nameField.setY(fieldY() + 5);
        Fx.panel(ctx, rx, fieldY(), rw, 18, focus ? Theme.fieldFocus() : Theme.field(), focus ? Theme.accent() : Theme.border(), 5);
        nameField.extractRenderState(ctx, mx, my, delta);

        String[] labels = {"New", "Copy", "Rename", "Save"};
        for (int i = 0; i < 4; i++) {
            int x = rx + i * (bw() + 6);
            boolean hv = in(mx, my, x, btnY(), bw(), 20);
            boolean primary = i == 3;
            Fx.panel(ctx, x, btnY(), bw(), 20, primary ? (hv ? Theme.accent() : Theme.accentFill()) : (hv ? Theme.field() : Theme.button()),
                    primary ? Theme.accent() : (hv ? Theme.hoverBorder() : Theme.border()), 5);
            txt(ctx, labels[i], x + (bw() - tw(labels[i])) / 2, btnY() + 6,
                    primary ? (hv ? Theme.onAccent() : Theme.accentText()) : Theme.text());
        }
        String shown = msg;
        while (shown.length() > 6 && tw(shown) > rw) shown = shown.substring(0, shown.length() - 2);
        txt(ctx, shown.toUpperCase(Locale.ROOT).equals(shown) ? shown : shown, rx, btnY() + 28, Theme.muted());

        txt(ctx, "SERVER ADDRESS (profile loads when you join)", rx, serverY() - 12, Theme.muted());
        boolean sf = serverField.isFocused();
        serverField.setY(serverY() + 5);
        Fx.panel(ctx, rx, serverY(), rw, 18, sf ? Theme.fieldFocus() : Theme.field(), sf ? Theme.accent() : Theme.border(), 5);
        serverField.extractRenderState(ctx, mx, my, delta);

        boolean hb = in(mx, my, rx, pyB - 30, rw, 22);
        Fx.panel(ctx, rx, pyB - 30, rw, 22, hb ? Theme.field() : Theme.button(), hb ? Theme.hoverBorder() : Theme.border(), 5);
        txt(ctx, "Back", rx + (rw - tw("Back")) / 2, pyB - 23, Theme.text());
    }
}
