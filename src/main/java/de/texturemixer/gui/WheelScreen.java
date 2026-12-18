package de.texturemixer.gui;

import de.texturemixer.Category;
import de.texturemixer.MixerConfig;
import de.texturemixer.NameIcon;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Style;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Startmenü: Auswahlrad mit großen Symbolen, die Mitte ist ausgewählt. */
public class WheelScreen extends Screen {
    private final Screen parent;
    private final List<Integer> tabs = orderedTabs();
    private final Map<Integer, ItemStack> icons = new HashMap<>();
    private int target;       // gewählter Platz (0 = Schwert, letzter = Custom Sky)
    private float pos;        // angezeigte Position, gleitet zum Ziel
    private float open;       // Einblend-Animation
    private long last;
    private double scrolled;
    private boolean first = true;

    // Kopfzeile: Suchleiste und Icon-Schalter (Pikachu-Icon am Namen: vor / hinter / aus)
    private EditBox search;
    private boolean[] match;
    private int sfx, sfy, sfw, ibx, ibw;
    private static final int HEAD_H = 18;
    private static final int PROF_W = 52;
    private static final int RESET_W = 46;
    private long resetArmedAt;

    /** Der Profil-Button sitzt rechts neben der Suchleiste (die Suchleiste rutscht dafür ein Stück nach links). */
    private int profX() {
        return sfx + sfw + 6;
    }

    private int resetX() {
        return profX() + PROF_W + 6;
    }

    private boolean resetArmed() {
        return System.currentTimeMillis() - resetArmedAt < 3500;
    }

    // Glas-Look und Animationen
    private float[] hov;               // Hover-Glanz pro Reiter
    private int shownSlot, prevSlot;   // für den Namenswechsel
    private long selAt;                // wann zuletzt ein anderer Reiter gewählt wurde
    private long openAt;
    private float dtS;                 // Sekunden seit dem letzten Bild
    private int mx, my;
    private long nowMs;

    public WheelScreen(Screen parent) {
        super(Component.literal("Pikachu Mod"));
        this.parent = parent;
        for (int i : tabs) icons.put(i, MixerScreen.makeIcon(Category.ALL.get(i)));
        match = new boolean[tabs.size()];
        java.util.Arrays.fill(match, true);
        hov = new float[tabs.size()];
    }

    /** Reihenfolge des Rads: beginnt bei Schwert und endet bei Custom Sky. */
    private static List<Integer> orderedTabs() {
        List<Integer> l = new java.util.ArrayList<>(MixerScreen.barTabs());
        int sw = -1;
        for (int i = 0; i < l.size(); i++) {
            if (Category.ALL.get(l.get(i)).id().equals("sword")) sw = i;
        }
        if (sw > 0) java.util.Collections.rotate(l, -sw);
        for (int i = 0; i < l.size(); i++) {
            if (Category.ALL.get(l.get(i)).id().equals("custom_sky")) {
                l.add(l.remove(i));
                break;
            }
        }
        // Der Dark-/Light-Mode-Umschalter ist nicht in der Menü-Leiste, steht im Rad aber ganz hinten
        for (int i = 0; i < Category.ALL.size(); i++) {
            if (Category.ALL.get(i).id().equals("theme_toggle")) l.add(i);
        }
        return l;
    }

    private int slotOf(int categoryIndex) {
        String id = Category.ALL.get(categoryIndex).id();
        for (int slot = 0; slot < tabs.size(); slot++) {
            String other = Category.ALL.get(tabs.get(slot)).id();
            if (other.equals(id) || other.equals(MixerScreen.parentOf(id))) return slot;
        }
        return 0;
    }

    private int clampSlot(int k) {
        return Math.max(0, Math.min(tabs.size() - 1, k));
    }

    /** Einstellungen, die in einem Reiter stecken, damit die Suche auch nach ihnen findet (alles klein geschrieben). */
    private static final Map<String, String> KEYWORDS = Map.of(
            "kill_fx", " lightning bolt thunder sparks branches reach ring totem pillar dashed vanilla custom volume strike ",
            "cosmetics", " pikachu shoulder head back wave sleep dance cheer color colors pet ",
            "music", " lyrics spotify song cover progress bar font glow sync sung word ",
            "style", " color accent menu theme random mix export import setup backup tools ",
            "pop_chams", " ghost chams outline opacity soul ride ",
            "hit_sounds", " sound volume fox hit ",
            "hud_menu", " hearts hotbar crosshair elytra ",
            "smooth_hud", " smooth hud hotbar health food hunger armor bar animation glide selector pickup fade ",
            "glint", " enchant enchantment color ");

    /** Sucht nach Reitern: passende bleiben hell, das Rad springt zum nächsten Treffer. */
    private void onSearch(String text) {
        String q = text.trim().toLowerCase(Locale.ROOT);
        int n = tabs.size();
        match = new boolean[n];
        boolean any = false;
        for (int slot = 0; slot < n; slot++) {
            Category c = Category.ALL.get(tabs.get(slot));
            boolean m = q.isEmpty()
                    || nameOf(c).toLowerCase(Locale.ROOT).contains(q)
                    || c.id().contains(q.replace(' ', '_'));
            if (!m) {
                String kw = KEYWORDS.get(c.id());
                m = kw != null && kw.contains(q);
            }
            if (!m) {
                for (String g : c.groups()) {
                    if (g.toLowerCase(Locale.ROOT).contains(q)) {
                        m = true;
                        break;
                    }
                }
            }
            // HUD-Unterpunkte (Herzen, Hotbar ...) gehören zum HUD-Reiter
            if (!m && MixerScreen.collectorList(c.id()) != null) {
                for (Category o : Category.ALL) {
                    if (MixerScreen.collectorList(c.id()).contains(o.id())
                            && (o.name().toLowerCase(Locale.ROOT).contains(q) || o.id().contains(q.replace(' ', '_')))) {
                        m = true;
                        break;
                    }
                }
            }
            match[slot] = m;
            any |= m;
        }
        if (q.isEmpty() || !any) return;
        int cur = clampSlot(target);
        if (match[cur]) return;
        for (int dist = 1; dist < n; dist++) {
            if (cur + dist < n && match[cur + dist]) {
                target = cur + dist;
                return;
            }
            if (cur - dist >= 0 && match[cur - dist]) {
                target = cur - dist;
                return;
            }
        }
    }

    @Override
    protected void init() {
        int slot = slotOf(MixerScreen.lastTab);
        if (first) {
            target = slot;
            pos = slot;
            first = false;
        } else if (clampSlot(target) != slot) {
            target = slot;
            pos = slot;
        }
        open = 0;
        last = System.nanoTime() / 1_000_000L;
        openAt = last;
        shownSlot = clampSlot(target);
        prevSlot = shownSlot;
        selAt = last - 1000L;

        // Suchleiste unter dem Namen
        ibw = 0;
        sfw = Math.max(60, Math.min(230, width - 40 - PROF_W - RESET_W - 12));
        sfx = (width - sfw - PROF_W - RESET_W - 12) / 2;
        ibx = sfx + sfw;
        sfy = height / 2 + base() / 2 + 16 + 26;
        if (search == null) {
            search = new EditBox(this.font, 0, 0, 10, 10, Component.literal("Search"));
            search.setBordered(false);
            search.setMaxLength(40);
            search.setTextColor(0xFFFFFFFF);
            search.setHint(Component.literal("Search...").setStyle(Style.EMPTY.withColor(0x9A9684)));
            search.setResponder(this::onSearch);
        }
        search.setX(sfx + 8);
        search.setY(sfy + 5);
        search.setWidth(sfw - 12);
        search.setHeight(10);
        this.addWidget(search);
    }

    private int base() {
        return Math.max(48, Math.min(110, Math.min(height / 3, width / 5)));
    }

    private float offsetX(float d) {
        return width / 2f + d * base() * 1.05f;
    }

    private static float scaleFor(float d) {
        return 1f - Math.min(2.5f, Math.abs(d)) * 0.28f;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime() / 1_000_000L;
        nowMs = now;
        float dt = Math.min(0.05f, (now - last) / 1000f);
        dtS = dt;
        last = now;
        mx = mouseX;
        my = mouseY;
        pos += (target - pos) * (1f - (float) Math.exp(-dt * 11f));
        open += (1f - open) * (1f - (float) Math.exp(-dt * 10f));

        int n = tabs.size();
        int slotNow = clampSlot(target);
        if (slotNow != shownSlot) {
            prevSlot = shownSlot;
            shownSlot = slotNow;
            selAt = now;
        }
        float since = (now - selAt) / 1000f;
        double t = (now - openAt) / 1000.0;

        // Hintergrund: sanfter Farbverlauf mit schwebenden Lichtpunkten
        ctx.fillGradient(0, 0, width, height, fade(0xB0000000, open), fade(0xD0000000, open));
        Modes.draw(ctx, 0, 0, width, height, open);
        drawParticles(ctx, t);

        int cy = height / 2;
        drawTitle(ctx, cy, t);
        drawHeader(ctx, mouseX, mouseY, delta);

        // von außen nach innen zeichnen, damit die Mitte oben liegt
        int center = Math.round(pos);
        for (int ring = 3; ring >= 0; ring--) {
            for (int side = -1; side <= 1; side += 2) {
                if (ring == 0 && side > 0) continue;
                int k = center + side * ring;
                card(ctx, k, k - pos, cy, since, t);
            }
        }

        // Name: gleitet beim Wechsel von unten ein, der alte Name steigt auf und blendet aus
        int nameY = cy + base() / 2 + 16;
        float ne = Fx.easeOut(since / 0.28f);
        drawName(ctx, nameOf(Category.ALL.get(tabs.get(prevSlot))), nameY - Math.round(ne * 8f), (1f - ne) * 0.8f);
        drawName(ctx, nameOf(Category.ALL.get(tabs.get(shownSlot))), nameY + Math.round((1f - ne) * 9f), ne);
    }

    private void drawName(GuiGraphicsExtractor ctx, String name, int y, float alpha) {
        if (alpha <= 0.02f) return;
        ctx.pose().pushMatrix();
        ctx.pose().translate(width / 2f, y);
        ctx.pose().scale(1.5f, 1.5f);
        ctx.centeredText(font, name, 0, 0, fade(0xFFFFFFFF, open * alpha));
        ctx.pose().popMatrix();
    }

    /** Titel mit Buchstabenabstand: jeder Buchstabe blendet nacheinander von oben ein. */
    private void drawTitle(GuiGraphicsExtractor ctx, int cy, double t) {
        String title = "PIKACHU MOD 2.0";
        int sp = 3;
        int total = -sp;
        for (int i = 0; i < title.length(); i++) total += font.width(String.valueOf(title.charAt(i))) + sp;
        int ty = Math.max(14, cy - base() - 2);
        int x = width / 2 - total / 2;
        for (int i = 0; i < title.length(); i++) {
            String ch = String.valueOf(title.charAt(i));
            float e = Fx.easeOut((float) (t * 1.4 - i * 0.06) / 0.45f);
            ctx.text(font, ch, x, ty - Math.round((1f - e) * 8f), fade(Theme.accentLight(), e * open), false);
            x += font.width(ch) + sp;
        }
        // dünne Linie unter dem Titel, wächst von der Mitte aus
        int lw = Math.round(total * Fx.easeOut((float) (t * 1.1 - 0.3)));
        ctx.fill(width / 2 - lw / 2, ty + 12, width / 2 + lw / 2, ty + 13, fade(Theme.accent(), open * 0.7f));
    }

    /** Langsam aufsteigende, weiche Lichtpunkte im Hintergrund. */
    private void drawParticles(GuiGraphicsExtractor ctx, double t) {
        for (int i = 0; i < 28; i++) {
            double r1 = Math.abs(Math.sin(i * 12.9898) * 43758.5453) % 1.0;
            double r2 = Math.abs(Math.sin(i * 78.233) * 12345.678) % 1.0;
            double speed = 5 + r2 * 14;
            double y = height + 10 - ((t * speed + r1 * (height + 20)) % (height + 20));
            double xx = r1 * width + Math.sin(t * 0.6 + i) * 8;
            int size = r2 > 0.7 ? 2 : 1;
            float fadeEdge = (float) Math.min(1.0, Math.min(y, height - y) / 40.0);
            float a = (0.08f + 0.18f * (float) r2) * Math.max(0f, fadeEdge) * open;
            ctx.fill((int) xx, (int) y, (int) xx + size, (int) y + size, fade(i % 3 == 0 ? Theme.accent() : 0xFFFFFFFF, a));
        }
    }

    private void drawHeader(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        float e = Fx.easeOut(open * 1.3f - 0.1f);
        int off = Math.round((1f - e) * 14f);
        if (search != null) search.setY(sfy + 5 + off);
        boolean focus = search != null && search.isFocused();
        Fx.panel(ctx, sfx, sfy + off, sfw, HEAD_H, fade(focus ? 0x40FFFFFF : 0x24FFFFFF, e),
                fade(focus ? Theme.accent() : 0x3AFFFFFF, e), 6);
        if (search != null) search.extractRenderState(ctx, mouseX, mouseY, delta);
        // Profil-Button direkt neben der Suchleiste
        boolean ph = mouseX >= profX() && mouseX < profX() + PROF_W && mouseY >= sfy && mouseY < sfy + HEAD_H;
        Fx.panel(ctx, profX(), sfy + off, PROF_W, HEAD_H, fade(ph ? 0x40FFFFFF : 0x24FFFFFF, e),
                fade(ph ? Theme.accent() : 0x3AFFFFFF, e), 6);
        String pl = "Profiles";
        ctx.text(this.font, MonoFont.text(pl), profX() + (PROF_W - this.font.width(MonoFont.text(pl))) / 2, sfy + 5 + off,
                fade(ph ? Theme.accent() : 0xFFFFFFFF, e), false);
        // Reset-Button: erster Klick fragt nach, zweiter setzt alles zurück
        boolean rh = mouseX >= resetX() && mouseX < resetX() + RESET_W && mouseY >= sfy && mouseY < sfy + HEAD_H;
        boolean armed = resetArmed();
        int dng = Theme.danger();
        Fx.panel(ctx, resetX(), sfy + off, RESET_W, HEAD_H, fade(armed ? (dng & 0xFFFFFF) | 0x55000000 : (rh ? 0x40FFFFFF : 0x24FFFFFF), e),
                fade(armed ? dng : (rh ? Theme.accent() : 0x3AFFFFFF), e), 6);
        String rl = armed ? "Sure?" : "Reset";
        ctx.text(this.font, MonoFont.text(rl), resetX() + (RESET_W - this.font.width(MonoFont.text(rl))) / 2, sfy + 5 + off,
                fade(armed ? dng : (rh ? Theme.accent() : 0xFFFFFFFF), e), false);
    }

    private void card(GuiGraphicsExtractor ctx, int k, float d, int cy, float since, double t) {
        int ring = Math.min(3, Math.abs(Math.round(d)));
        float e = Fx.easeOut(open * 1.25f - ring * 0.16f);
        float alpha = Math.max(0f, Math.min(1f, 2.6f - Math.abs(d))) * e;
        if (alpha <= 0.02f) return;
        if (k < 0 || k >= tabs.size()) return; // kein Umlauf: Schwert ist der Anfang, Custom Sky das Ende
        int slot = k;
        boolean middle = Math.abs(d) < 0.5f;

        // Hover-Glanz und leichtes Anheben unter der Maus
        float scale = scaleFor(d) * (0.85f + 0.15f * e);
        float x = offsetX(d);
        int size0 = Math.round(base() * scale);
        boolean hot = Math.abs(mx - x) <= size0 / 2f && Math.abs(my - cy) <= size0 / 2f;
        hov[slot] += ((hot ? 1f : 0f) - hov[slot]) * (1f - (float) Math.exp(-dtS * 14f));
        float hv = hov[slot];

        // Auswahl federt kurz nach, die mittlere Karte schwebt leise
        float bounce = middle ? (float) (Math.exp(-since * 6.0) * Math.sin(since * 20.0)) * 0.09f : 0f;
        float bob = middle ? (float) Math.sin(t * 1.9) * 2.5f : 0f;
        float rise = (1f - e) * 30f - hv * 4f + bob;
        int size = Math.round(base() * scale * (1f + bounce + hv * 0.04f));
        int index = tabs.get(slot);

        ctx.pose().pushMatrix();
        ctx.pose().translate(x, cy + rise);
        int h = size / 2;
        int r = Math.max(4, size / 6);
        int fill = middle ? 0x30000000 : 0x24000000;
        fill = Theme.mix(fill, 0x40000000, hv);
        int border = middle ? Theme.accent() : Theme.mix(0x26FFFFFF, 0x66FFFFFF, hv);
        if (middle) Fx.glow(ctx, -h, -h, size, size, r, Theme.accent(), alpha * (0.75f + 0.25f * (float) Math.sin(t * 2.4)));
        Fx.panel(ctx, -h, -h, size, size, fade(fill, alpha), fade(border, alpha), r);
        // Icon-Animation: beim Auswählen wackelt es kurz, die mittlere atmet leise, unter der Maus wächst es
        float tilt = middle ? (float) (Math.exp(-since * 5.0) * Math.sin(since * 18.0)) * 0.28f : 0f;
        float breathe = middle ? 1f + 0.04f * (float) Math.sin(t * 2.2) : 1f;
        float icon = size / 24f * breathe * (1f + hv * 0.12f);
        ctx.pose().pushMatrix();
        ctx.pose().rotate(tilt);
        ctx.pose().scale(icon, icon);
        String id = Category.ALL.get(index).id();
        if (!TabIcons.draw(ctx, id, -8, -8)) ctx.item(icons.get(index), -8, -8);
        ctx.pose().popMatrix();

        // Items lassen sich nicht durchsichtig zeichnen: seitliche Karten werden deshalb mit einem
        // runden Schleier überlagert, so wirken die Icons zart und durchscheinend
        boolean miss = !match[slot];
        if (!middle || alpha < 0.95f || miss) {
            float dark = Math.max(0f, Math.min(0.7f, 1f - alpha + Math.min(1f, Math.abs(d)) * 0.28f));
            if (miss) dark = Math.max(dark, 0.78f);
            dark *= 1f - hv * 0.35f;
            Fx.roundRect(ctx, -h + 1, -h + 1, size - 2, size - 2, r - 1, fade(0xFF0C0B08, dark));
        }
        ctx.pose().popMatrix();
    }

    private static int fade(int argb, float alpha) {
        int a = (int) ((argb >>> 24) * Math.max(0f, Math.min(1f, alpha)));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    /** Anzeigename: der Umschalter ganz hinten heißt immer so, wie er beim Klick wird. */
    private static String nameOf(Category c) {
        if (c.id().equals("theme_toggle")) return Theme.dark() ? "Light Mode" : "Dark Mode";
        return c.name();
    }

    private void openSelected() {
        if (Category.ALL.get(tabs.get(clampSlot(target))).id().equals("theme_toggle")) {
            Theme.toggle(); // kein Menü: nur das Design der Menüs wechseln
            return;
        }
        if (Category.ALL.get(tabs.get(clampSlot(target))).id().equals("kill_fx")) {
            this.minecraft.gui.setScreen(new KillFxHubScreen(this));
            return;
        }
        if (Category.ALL.get(tabs.get(clampSlot(target))).id().equals("cosmetics")) {
            this.minecraft.gui.setScreen(new CosmeticsScreen(this));
            return;
        }
        if (Category.ALL.get(tabs.get(clampSlot(target))).id().equals("glint")) {
            this.minecraft.gui.setScreen(new GlintScreen(this));
            return;
        }
        if (Category.ALL.get(tabs.get(clampSlot(target))).id().equals("music")) {
            this.minecraft.gui.setScreen(new MusicScreen(this));
            return;
        }
        if (Category.ALL.get(tabs.get(clampSlot(target))).id().equals("style")) {
            this.minecraft.gui.setScreen(new StyleScreen(this));
            return;
        }
        if (Category.ALL.get(tabs.get(clampSlot(target))).id().equals("smooth_hud")) {
            this.minecraft.gui.setScreen(SmoothHud.panel(this));
            return;
        }
        MixerScreen.lastTab = tabs.get(clampSlot(target));
        this.minecraft.gui.setScreen(new MixerScreen(this));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrolled += scrollY != 0 ? scrollY : -scrollX;
        while (scrolled >= 1) { target = clampSlot(target - 1); scrolled--; }
        while (scrolled <= -1) { target = clampSlot(target + 1); scrolled++; }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            if (event.y() >= sfy && event.y() < sfy + HEAD_H && event.x() >= profX() && event.x() < profX() + PROF_W) {
                this.minecraft.gui.setScreen(new ProfilesScreen(this));
                return true;
            }
            if (event.y() >= sfy && event.y() < sfy + HEAD_H && event.x() >= resetX() && event.x() < resetX() + RESET_W) {
                if (resetArmed()) {
                    resetArmedAt = 0;
                    de.texturemixer.MixerConfig.resetAll();
                    this.minecraft.gui.setScreen(new WheelScreen(parent)); // frisch aufbauen mit den Werkseinstellungen
                } else {
                    resetArmedAt = System.currentTimeMillis();
                }
                return true;
            }
            if (event.y() >= sfy && event.y() < sfy + HEAD_H) {
                if (event.x() >= sfx && event.x() < sfx + sfw) {
                    return super.mouseClicked(event, doubleClick); // Suchleiste bekommt den Fokus
                }
            }
            if (search != null && search.isFocused()) {
                search.setFocused(false);
                this.setFocused(null);
            }
            int cy = height / 2;
            int center = Math.round(pos);
            for (int ring = 0; ring <= 2; ring++) {
                for (int side = -1; side <= 1; side += 2) {
                    int k = center + side * ring;
                    float d = k - pos;
                    float half = base() * scaleFor(d) / 2f;
                    if (Math.abs(event.x() - offsetX(d)) <= half && Math.abs(event.y() - cy) <= half) {
                        if (k < 0 || k >= tabs.size()) continue;
                        if (k == target) openSelected();
                        else target = k;
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (search != null && search.isFocused()) {
            // beim Tippen gehören Buchstaben der Suche; Enter öffnet den gewählten Reiter
            if (key == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || key == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
                openSelected();
                return true;
            }
            return super.keyPressed(event);
        }
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT || key == com.mojang.blaze3d.platform.InputConstants.KEY_A) {
            target = clampSlot(target - 1);
            return true;
        }
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT || key == com.mojang.blaze3d.platform.InputConstants.KEY_D) {
            target = clampSlot(target + 1);
            return true;
        }
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || key == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE) {
            openSelected();
            return true;
        }
        return super.keyPressed(event); // Esc schließt
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    }

    /** Esc: ist die Suche aktiv, verlässt/leert es zuerst die Suche. */
    @Override
    public boolean shouldCloseOnEsc() {
        if (search != null && search.isFocused()) {
            search.setFocused(false);
            this.setFocused(null);
            if (!search.getValue().isEmpty()) search.setValue("");
            return false;
        }
        return true;
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
        de.texturemixer.PackApplier.flush(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
