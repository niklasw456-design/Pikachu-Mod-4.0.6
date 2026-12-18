package de.texturemixer.gui;

import de.texturemixer.Category;
import de.texturemixer.MixerConfig;
import de.texturemixer.SoundVolumes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/**
 * Reiter "Sound": listet jeden Sound des Spiels (und der Packs) auf. Pro Sound gibt es einen Stumm-Schalter und einen
 * Regler (0 bis 200 %). Ein Klick auf den Namen spielt den Sound ab. Die Werte gelten sofort überall im Spiel.
 */
public class SoundMixerScreen extends Screen {
    private static final int ROW_H = 20;

    private final Screen parent;
    private final List<String> all = new ArrayList<>();
    private final List<String> groups = new ArrayList<>();
    private final List<String> shown = new ArrayList<>();
    private int group = 0;
    private boolean changedOnly = false;
    private String query = "";
    private EditBox search;

    private int pxL, pxR, pyT, pyB;
    private int listX, listY, listW, listH;
    private int sliderX, sliderW, muteX, pctX;
    private float scroll, scrollTarget;
    private int dragRow = -1;
    private boolean dragBar;
    private boolean wasLeft, mouseInit;
    private int hoverRow = -1;
    private final int[] btnX = new int[4];
    private int btnY, btnW;
    private long last = System.nanoTime();

    public SoundMixerScreen(Screen parent) {
        super(Component.literal("Fox Sounds"));
        this.parent = parent;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        boolean r = super.mouseClicked(event, doubleClick);
        ClickState.set(event.button(), true);
        return r;
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        ClickState.set(event.button(), false);
        return super.mouseReleased(event);
    }

    @Override
    protected void init() {
        ClickState.reset();
        if (all.isEmpty()) {
            TreeSet<String> ids = new TreeSet<>();
            TreeSet<String> segs = new TreeSet<>();
            for (Identifier id : this.minecraft.getSoundManager().getAvailableSounds()) {
                if (!id.getPath().startsWith("entity.fox.")) continue; // nur Fuchs-Sounds
                String s = id.toString();
                ids.add(s);
                String p = id.getPath();
                int i = p.indexOf('.');
                segs.add(i > 0 ? p.substring(0, i) : p);
            }
            all.addAll(ids);
            groups.add("All");
            groups.addAll(segs);
        }
        int w = Math.min(this.width - 16, 380);
        int h = Math.min(this.height - 16, 320);
        pxL = (this.width - w) / 2;
        pxR = pxL + w;
        pyT = (this.height - h) / 2;
        pyB = pyT + h;
        listX = pxL + 12;
        listW = w - 24;
        listY = pyT + 88;
        listH = pyB - 26 - listY;
        pctX = listX + listW - 10 - 34;
        sliderW = Math.min(110, listW / 3);
        sliderX = pctX - 6 - sliderW;
        muteX = sliderX - 8 - 40;
        btnY = pyT + 62;
        btnW = (listW - 12) / 4;
        for (int i = 0; i < 4; i++) btnX[i] = listX + i * (btnW + 4);
        if (search == null) {
            search = new EditBox(this.font, 0, 0, 10, 10, Component.literal("Search"));
            search.setBordered(false);
            search.setMaxLength(40);
            search.setHint(Component.literal("Search fox sounds...").setStyle(Style.EMPTY.withColor(0x9A9684)));
            search.setResponder(v -> {
                query = v.toLowerCase(Locale.ROOT).trim();
                refilter();
            });
        }
        search.setTextColor(Theme.text() | 0xFF000000);
        search.setX(listX + 10);
        search.setY(pyT + 41);
        search.setWidth(listW - 16);
        search.setHeight(10);
        this.addWidget(search);
        refilter();
    }

    private void refilter() {
        shown.clear();
        String g = group == 0 ? null : groups.get(group);
        for (String id : all) {
            if (!query.isEmpty() && !id.toLowerCase(Locale.ROOT).contains(query)) continue;
            if (g != null) {
                String p = id.substring(id.indexOf(':') + 1);
                if (!p.equals(g) && !p.startsWith(g + ".")) continue;
            }
            if (changedOnly && Math.abs(SoundVolumes.get(id) - 1f) < 0.005f) continue;
            shown.add(id);
        }
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll()));
    }

    private float maxScroll() {
        return Math.max(0, shown.size() * ROW_H - listH);
    }

    private static String pretty(String id) {
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }

    private void txt(GuiGraphicsExtractor ctx, String s, int x, int y, int color) {
        ctx.text(this.font, MonoFont.text(s), x, y, color, false);
    }

    private String fit(String s, int maxW) {
        if (this.font.width(MonoFont.text(s)) <= maxW) return s;
        while (s.length() > 1 && this.font.width(MonoFont.text(s + "...")) > maxW) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void play(String id) {
        try {
            Identifier loc = Identifier.parse(id);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(loc), 1.0f));
        } catch (RuntimeException ignored) {
        }
    }

    private void setSlider(String id, int mx) {
        float t = Math.max(0f, Math.min(1f, (mx - sliderX) / (float) (sliderW - 1)));
        float v = Math.round(t * 2f * 20f) / 20f; // Schritte von 5 %
        if (Math.abs(v - 1f) < 0.04f) v = 1f;
        SoundVolumes.set(id, v);
    }

    private void click(int mx, int my) {
        // Knöpfe
        if (my >= btnY && my < btnY + 18) {
            if (in(mx, my, btnX[0], btnY, btnW, 18)) {
                group = (group + 1) % groups.size();
                refilter();
                return;
            }
            if (in(mx, my, btnX[1], btnY, btnW, 18)) {
                changedOnly = !changedOnly;
                refilter();
                return;
            }
            if (in(mx, my, btnX[2], btnY, btnW, 18)) {
                onClose();
                return;
            }
            if (in(mx, my, btnX[3], btnY, btnW, 18)) {
                MixerConfig.get().soundVolumes.clear();
                MixerConfig.get().save();
                refilter();
                return;
            }
        }
        if (!in(mx, my, listX, listY, listW, listH)) return;
        if (mx >= listX + listW - 6) {
            dragBar = true;
            return;
        }
        int row = (int) ((my - listY + scroll) / ROW_H);
        if (row < 0 || row >= shown.size()) return;
        String id = shown.get(row);
        if (in(mx, my, muteX, listY + row * ROW_H - Math.round(scroll) + 2, 40, ROW_H - 4)) {
            SoundVolumes.set(id, SoundVolumes.get(id) < 0.005f ? 1f : 0f);
            if (changedOnly) refilter();
        } else if (mx >= sliderX - 4 && mx <= sliderX + sliderW + 4) {
            dragRow = row;
            setSlider(id, mx);
        } else if (mx < muteX) {
            play(id);
        }
    }

    private static int indexOf(String catId) {
        for (int i = 0; i < Category.ALL.size(); i++) if (Category.ALL.get(i).id().equals(catId)) return i;
        return 0;
    }

    private void handleMouse(int mx, int my) {
        if (this.minecraft == null) return;
        boolean left = ClickState.left(this.minecraft);
        if (!mouseInit) {
            mouseInit = true;
            wasLeft = left;
            return;
        }
        boolean press = left && !wasLeft;
        wasLeft = left;
        if (press) click(mx, my);
        if (!left) {
            if (dragRow >= 0 || dragBar) MixerConfig.get().save();
            dragRow = -1;
            dragBar = false;
        }
        if (left && dragRow >= 0 && dragRow < shown.size()) setSlider(shown.get(dragRow), mx);
        if (left && dragBar && maxScroll() > 0) {
            float t = Math.max(0f, Math.min(1f, (my - listY) / (float) listH));
            scrollTarget = t * maxScroll();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget - (float) scrollY * ROW_H * 2));
        return true;
    }

    @Override
    public void onClose() {
        MixerConfig.get().save();
        this.minecraft.gui.setScreen(parent);
        de.texturemixer.PackApplier.flush(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        handleMouse(mx, my);
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 14f);
        if (Math.abs(scrollTarget - scroll) < 0.2f) scroll = scrollTarget;
        Theme.update();

        ctx.fill(0, 0, this.width, this.height, Theme.scrim());
        Fx.window(ctx, pxL, pyT, pxR - pxL, pyB - pyT, 10, 1f);
        Fx.roundRect(ctx, pxL + 1, pyT + 1, pxR - pxL - 2, 27, 9, Theme.header(), true, false);
        Fx.rectF(ctx, pxL + 8, pyT + 28f, pxR - pxL - 16, 0.6f, Theme.border());
        Fx.rectF(ctx, pxL + 8, pyT + 27.7f, 60, 1f, Theme.accent());
        txt(ctx, "FOX SOUNDS  -  " + shown.size() + " of " + all.size(), pxL + 14, pyT + 10, Theme.text());

        // Suchfeld
        Fx.panel(ctx, listX, pyT + 36, listW, 20, search.isFocused() ? Theme.fieldFocus() : Theme.field(), Theme.border(), 4);
        search.extractRenderState(ctx, mx, my, delta);

        // Knöpfe
        String[] labels = {
                "Type: " + groups.get(group),
                changedOnly ? "Changed only: on" : "Changed only: off",
                "Back",
                "Reset all"};
        for (int i = 0; i < 4; i++) {
            boolean hov = in(mx, my, btnX[i], btnY, btnW, 18);
            boolean on = i == 1 && changedOnly;
            Fx.panel(ctx, btnX[i], btnY, btnW, 18, on ? Theme.accentFill() : (hov ? Theme.field() : Theme.button()),
                    hov ? Theme.hoverBorder() : Theme.border(), 4);
            String l = fit(labels[i], btnW - 8);
            txt(ctx, l, btnX[i] + (btnW - this.font.width(MonoFont.text(l))) / 2, btnY + 5, on ? Theme.accentText() : Theme.text());
        }

        // Liste (mit Ausschnitt)
        ctx.enableScissor(listX - 2, listY, listX + listW + 2, listY + listH);
        hoverRow = -1;
        int first = Math.max(0, (int) (scroll / ROW_H));
        int last2 = Math.min(shown.size() - 1, (int) ((scroll + listH) / ROW_H));
        int nameW = muteX - listX - 12;
        for (int r = first; r <= last2; r++) {
            String id = shown.get(r);
            int ry = listY + r * ROW_H - Math.round(scroll);
            boolean hov = in(mx, my, listX, ry, listW, ROW_H) && in(mx, my, listX, listY, listW, listH);
            float v = SoundVolumes.get(id);
            boolean muted = v < 0.005f;
            boolean changed = Math.abs(v - 1f) >= 0.005f;
            Fx.panel(ctx, listX, ry + 1, listW - 8, ROW_H - 2,
                    hov ? Theme.field() : Theme.button(), changed ? Theme.accent() : Theme.border(), 4);
            txt(ctx, fit(pretty(id), nameW), listX + 8, ry + 6, muted ? Theme.muted() : Theme.text());
            // Stumm-Schalter
            Fx.panel(ctx, muteX, ry + 3, 40, ROW_H - 6, muted ? Theme.accentFill() : Theme.field(), Theme.border(), 4);
            String ml = muted ? "Muted" : "Mute";
            txt(ctx, ml, muteX + (40 - this.font.width(MonoFont.text(ml))) / 2, ry + 6, muted ? Theme.accentText() : Theme.muted());
            // Regler
            int ty = ry + ROW_H / 2;
            Fx.roundRect(ctx, sliderX, ty - 1, sliderW, 3, 1, Theme.border());
            int fillW = Math.round((sliderW - 1) * Math.min(1f, v / 2f));
            Fx.roundRect(ctx, sliderX, ty - 1, Math.max(2, fillW), 3, 1, changed ? Theme.accent() : Theme.muted());
            int kx = sliderX + fillW;
            Fx.roundRect(ctx, kx - 3, ty - 5, 7, 11, 3, Theme.text());
            Fx.rectF(ctx, sliderX + (sliderW - 1) / 2f, ty - 4f, 0.6f, 9f, Theme.muted()); // Markierung bei 100 %
            String p = Math.round(v * 100) + "%";
            txt(ctx, p, pctX + 34 - this.font.width(MonoFont.text(p)), ry + 6, changed ? Theme.accentText() : Theme.muted());
        }
        ctx.disableScissor();

        // Scrollleiste
        if (maxScroll() > 0) {
            Fx.roundRect(ctx, listX + listW - 4, listY, 3, listH, 1, Theme.border());
            float frac = listH / (float) (shown.size() * ROW_H);
            int th = Math.max(16, Math.round(listH * frac));
            int ty = listY + Math.round((listH - th) * (scroll / maxScroll()));
            Fx.roundRect(ctx, listX + listW - 4, ty, 3, th, 1, Theme.accent());
        }
        if (shown.isEmpty()) txt(ctx, "No sounds found.", listX + 8, listY + 8, Theme.muted());
        txt(ctx, "Click a name to listen  -  louder than 100% only helps quiet sounds",
                listX, pyB - 18, Theme.muted());
    }
}
