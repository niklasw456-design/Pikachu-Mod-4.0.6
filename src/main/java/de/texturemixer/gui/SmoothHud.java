package de.texturemixer.gui;

import de.texturemixer.gui.PanelScreen.Row;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Smooth HUD: ersetzt Hotbar, Lebens-, Hunger- und Rüstungsleiste durch weiche Glas-Kapseln mit fließenden Animationen:
 * Die Auswahl gleitet von Slot zu Slot, der gewählte Gegenstand hebt sich und wird größer, aufgenommene Gegenstände
 * "poppen", die Leisten füllen sich weich und zeigen Verluste als nachlaufenden Schweif. Jede Funktion ist einzeln
 * abschaltbar, bei "Off" zeichnet wieder das normale Minecraft-HUD. Alles bewusst mit wenigen Zeichenaufrufen.
 */
public final class SmoothHud {
    private SmoothHud() {}

    // ---- Einstellungen ----
    public static boolean enabled = true;
    public static boolean hotbar = true;
    public static float hotbarSpeed = 12f;
    public static int hotbarCurve = 1; // 0 weich, 1 federnd
    public static boolean lift = true;
    public static boolean pickup = true;
    public static boolean bars = true;
    public static float barSpeed = 7f;
    public static boolean numbers = true;
    public static boolean hideFull = false;
    public static float bgOpacity = 0.6f;
    public static int selColor = 0xFFC400;
    public static int hpColor = 0xFF4D5E;
    public static int foodColor = 0xFFA53A;
    public static int armorColor = 0x7FB4FF;

    public static final String[] CURVES = {"Smooth", "Springy"};

    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("pikachu_smoothhud.txt");

    // ---- Zustand der Animationen ----
    private static float selPos = -1f, selVel;
    private static long selNs;
    private static final float[] LIFT = new float[9];
    private static final float[] POP_START = new float[9];
    private static final long[] POP_AT = new long[9];
    private static final Object[] PREV_ITEM = new Object[9];
    private static final int[] PREV_COUNT = new int[9];
    private static boolean slotsInit;

    private static final class Bar {
        float shown = -1f, trail = 0f, alpha = 1f;
        long holdUntil, changed, ns;
        float lastTarget = -1f;
    }

    private static final Bar HP = new Bar(), FOOD = new Bar(), ARMOR = new Bar();

    public static void register() {
        load();
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, original -> (ctx, delta) -> {
            if (!hotbarActive()) {
                original.extractRenderState(ctx, delta);
                return;
            }
            drawHotbar(ctx);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, original -> (ctx, delta) -> {
            if (!barsActive()) {
                original.extractRenderState(ctx, delta);
                return;
            }
            drawHealth(ctx);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, original -> (ctx, delta) -> {
            if (!barsActive() || Minecraft.getInstance().player.getVehicle() instanceof LivingEntity) { // beim Reiten zeigt Vanilla die Reittier-Leiste
                original.extractRenderState(ctx, delta);
                return;
            }
            drawFood(ctx);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.ARMOR_BAR, original -> (ctx, delta) -> {
            if (!barsActive()) {
                original.extractRenderState(ctx, delta);
                return;
            }
            drawArmor(ctx);
        });
    }

    private static boolean survival() {
        Player p = Minecraft.getInstance().player;
        return p != null && !p.isSpectator() && !p.isCreative();
    }

    private static boolean hotbarActive() {
        Player p = Minecraft.getInstance().player;
        return enabled && hotbar && p != null && !p.isSpectator();
    }

    private static boolean barsActive() {
        return enabled && bars && survival();
    }

    // ---------- Hilfen ----------

    private static int fade(int rgb, float a) {
        return (Math.max(0, Math.min(255, Math.round(a * 255))) << 24) | (rgb & 0xFFFFFF);
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(1f, v);
    }

    private static float dtOf(long[] holder) {
        long now = System.nanoTime();
        float dt = holder[0] == 0 ? 0.016f : Math.min(0.1f, (now - holder[0]) / 1e9f);
        holder[0] = now;
        return dt;
    }

    private static final long[] HOTBAR_NS = new long[1];

    private static void text(GuiGraphicsExtractor ctx, String s, float x, float y, float scale, int color, boolean shadow) {
        Minecraft mc = Minecraft.getInstance();
        ctx.pose().pushMatrix();
        ctx.pose().translate(x, y);
        ctx.pose().scale(scale, scale);
        ctx.text(mc.font, MonoFont.text(s), 0, 0, color, shadow);
        ctx.pose().popMatrix();
    }

    private static int textW(String s) {
        return Minecraft.getInstance().font.width(MonoFont.text(s));
    }

    // ---------- Hotbar ----------

    private static void drawHotbar(GuiGraphicsExtractor ctx) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        Inventory inv = p.getInventory();
        int sel = Math.max(0, Math.min(8, inv.getSelectedSlot()));
        long now = System.currentTimeMillis();
        float dt = dtOf(HOTBAR_NS);

        if (selPos < 0f) selPos = sel;
        if (Math.abs(selPos - sel) > 8.5f) selPos = sel;
        float spd = Math.max(2f, hotbarSpeed);
        if (hotbarCurve == 1) { // Feder mit leichtem Überschwingen
            float w0 = spd * 0.85f;
            int steps = 2;
            float h = dt / steps;
            for (int i = 0; i < steps; i++) {
                float acc = w0 * w0 * (sel - selPos) - 2f * 0.62f * w0 * selVel;
                selVel += acc * h;
                selPos += selVel * h;
            }
            selPos = Math.max(-0.35f, Math.min(8.35f, selPos));
        } else {
            selPos += (sel - selPos) * (1f - (float) Math.exp(-dt * spd));
            selVel = 0f;
        }

        int W = ctx.guiWidth(), H = ctx.guiHeight();
        int bx = W / 2 - 91, by = H - 22;
        float bg = Math.max(0.15f, Math.min(1f, bgOpacity));

        // Glaskörper: feiner heller Rand, dunkle Fläche, zarter Schimmer oben
        Fx.soft(ctx, bx - 1, by - 1, 184, 24, 10, 0x22FFFFFF);
        Fx.soft(ctx, bx, by, 182, 22, 9, fade(0x0A0E16, bg));
        ctx.fill(bx + 10, by + 1, bx + 172, by + 2, 0x14FFFFFF);

        // gleitende Auswahl
        float sx = bx + 1 + selPos * 20f;
        int col = selColor & 0xFFFFFF;
        Fx.soft(ctx, Math.round(sx) - 3, by - 2, 26, 26, 10, fade(col, 0.07f));
        Fx.soft(ctx, Math.round(sx) - 1, by, 22, 22, 8, fade(col, 0.12f));
        Fx.soft(ctx, Math.round(sx), by + 1, 20, 20, 7, fade(col, 0.34f));
        ctx.fill(Math.round(sx) + 5, by + 1, Math.round(sx) + 15, by + 2, fade(0xFFFFFF, 0.55f));

        // Gegenstände
        if (!slotsInit) {
            for (int i = 0; i < 9; i++) {
                ItemStack s = inv.getItem(i);
                PREV_ITEM[i] = s.isEmpty() ? null : s.getItem();
                PREV_COUNT[i] = s.isEmpty() ? 0 : s.getCount();
            }
            slotsInit = true;
        }
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getItem(i);
            Object item = s.isEmpty() ? null : s.getItem();
            int cnt = s.isEmpty() ? 0 : s.getCount();
            if (pickup && item != null && (item != PREV_ITEM[i] || cnt > PREV_COUNT[i])) POP_AT[i] = now;
            PREV_ITEM[i] = item;
            PREV_COUNT[i] = cnt;

            float target = lift && i == sel ? 1f : 0f;
            LIFT[i] += (target - LIFT[i]) * (1f - (float) Math.exp(-dt * 14f));
            if (s.isEmpty()) continue;

            float pop = 0f;
            if (POP_AT[i] > 0) {
                float t = (now - POP_AT[i]) / 380f;
                if (t < 1f) pop = 0.32f * (float) Math.sin(Math.PI * t) * (1f - t * 0.4f);
            }
            float sc = 1f + 0.2f * LIFT[i] + pop;
            float cx = bx + 3 + i * 20 + 8, cy = by + 3 + 8 - 3.2f * LIFT[i];
            ctx.pose().pushMatrix();
            ctx.pose().translate(cx, cy);
            ctx.pose().scale(sc, sc);
            ctx.item(s, -8, -8);
            ctx.pose().popMatrix();

            int ix = bx + 3 + i * 20, iy = by + 3;
            if (s.isDamaged() && s.getMaxDamage() > 0) {
                float f = clamp01(1f - (float) s.getDamageValue() / s.getMaxDamage());
                int bc = Theme.mix(0xFFFF4D4D, 0xFF4DFF7A, f) & 0xFFFFFF;
                ctx.fill(ix + 2, iy + 14, ix + 14, iy + 16, 0xB0000000);
                ctx.fill(ix + 2, iy + 14, ix + 2 + Math.max(1, Math.round(12 * f)), iy + 15, 0xFF000000 | bc);
            }
            if (cnt > 1) {
                String str = Integer.toString(cnt);
                text(ctx, str, ix + 17 - textW(str) * 0.8f, iy + 9.5f, 0.8f, 0xFFFFFFFF, true);
            }
        }

        // Zweithand
        ItemStack off = p.getOffhandItem();
        if (!off.isEmpty()) {
            boolean left = p.getMainArm() != net.minecraft.world.entity.HumanoidArm.LEFT;
            int ox = left ? bx - 28 : bx + 182 + 6;
            Fx.soft(ctx, ox - 1, by - 1, 24, 24, 11, 0x22FFFFFF);
            Fx.soft(ctx, ox, by, 22, 22, 10, fade(0x0A0E16, bg));
            ctx.item(off, ox + 3, by + 3);
            if (off.getCount() > 1) {
                String str = Integer.toString(off.getCount());
                text(ctx, str, ox + 20 - textW(str) * 0.8f, by + 12.5f, 0.8f, 0xFFFFFFFF, true);
            }
        }
    }

    // ---------- Leisten ----------

    private static void drawHealth(GuiGraphicsExtractor ctx) {
        Player p = Minecraft.getInstance().player;
        float max = Math.max(1f, p.getMaxHealth());
        float cur = Math.max(0f, p.getHealth());
        float abs = p.getAbsorptionAmount();
        int W = ctx.guiWidth(), H = ctx.guiHeight();
        bar(ctx, HP, W / 2 - 91, H - 38, 81, 8, cur / max, abs > 0 ? Math.min(1f, abs / max) : 0f, false,
                hpColor, (int) Math.ceil(cur) + (abs > 0 ? "+" + (int) Math.ceil(abs) : ""), cur / max < 0.3f && cur > 0);
    }

    private static void drawFood(GuiGraphicsExtractor ctx) {
        Player p = Minecraft.getInstance().player;
        int food = p.getFoodData().getFoodLevel();
        float sat = Math.min(food, p.getFoodData().getSaturationLevel());
        int W = ctx.guiWidth(), H = ctx.guiHeight();
        bar(ctx, FOOD, W / 2 + 10, H - 38, 81, 8, food / 20f, sat / 20f, true, foodColor, Integer.toString(food), food <= 6);
    }

    private static void drawArmor(GuiGraphicsExtractor ctx) {
        Player p = Minecraft.getInstance().player;
        int armor = p.getArmorValue();
        int W = ctx.guiWidth(), H = ctx.guiHeight();
        bar(ctx, ARMOR, W / 2 - 91, H - 48, 81, 7, armor / 20f, 0f, false, armorColor, Integer.toString(armor), false);
    }

    /** Eine weiche Kapsel-Leiste. extra = Zusatzwert (Absorption bzw. Sättigung), rechts = von rechts nach links füllen. */
    private static void bar(GuiGraphicsExtractor ctx, Bar b, int x, int y, int w, int h, float frac, float extra,
                            boolean right, int color, String label, boolean pulse) {
        long now = System.currentTimeMillis();
        long ns = System.nanoTime();
        float dt = b.ns == 0 ? 0.016f : Math.min(0.1f, (ns - b.ns) / 1e9f);
        b.ns = ns;
        frac = clamp01(frac);
        if (b.shown < 0f) {
            b.shown = frac;
            b.trail = frac;
            b.lastTarget = frac;
            b.changed = now;
        }
        if (Math.abs(frac - b.lastTarget) > 0.001f) {
            if (frac < b.lastTarget) b.holdUntil = now + 380;
            b.lastTarget = frac;
            b.changed = now;
        }
        float spd = Math.max(1.5f, barSpeed);
        b.shown += (frac - b.shown) * (1f - (float) Math.exp(-dt * spd));
        if (b.shown > b.trail) b.trail = b.shown;
        else if (now > b.holdUntil) b.trail += (b.shown - b.trail) * (1f - (float) Math.exp(-dt * spd * 0.45f));

        // Ausblenden: leere Rüstung immer, volle Leisten optional nach einer Weile
        boolean hide = (b == ARMOR && frac <= 0.001f && b.shown < 0.01f)
                || (hideFull && frac >= 0.999f && extra <= 0f && now - b.changed > 3000);
        b.alpha += ((hide ? 0f : 1f) - b.alpha) * (1f - (float) Math.exp(-dt * 5f));
        if (b.alpha < 0.02f) return;
        float al = b.alpha;
        float bg = Math.max(0.15f, Math.min(1f, bgOpacity));
        int col = color & 0xFFFFFF;

        Fx.soft(ctx, x - 1, y - 1, w + 2, h + 2, (h + 2) / 2, fade(0xFFFFFF, 0.13f * al));
        Fx.soft(ctx, x, y, w, h, h / 2, fade(0x0A0E16, bg * al));

        int inner = w - 2;
        int ix = x + 1, iy = y + 1, ih = h - 2;
        // Schweif (der verlorene Teil), heller und durchsichtig
        int tw = Math.round(inner * b.trail);
        int fw = Math.round(inner * b.shown);
        if (tw > fw + 1) {
            int tx = right ? ix + inner - tw : ix;
            Fx.soft(ctx, tx, iy, tw, ih, ih / 2, fade(0xFFFFFF, 0.42f * al));
        }
        if (fw >= 2) {
            float pl = pulse ? 0.78f + 0.22f * (float) Math.sin(now / 1000.0 * 7.0) : 1f;
            int fx = right ? ix + inner - fw : ix;
            Fx.soft(ctx, fx, iy, fw, ih, ih / 2, fade(Theme.mix(0xFF000000 | col, 0xFF000000, 0.35f), al * pl));
            Fx.soft(ctx, fx, iy, fw, Math.max(1, ih - 2), Math.max(1, (ih - 2) / 2), fade(col, al * pl));
            if (fw > 8) ctx.fill(fx + 3, iy, fx + fw - 3, iy + 1, fade(0xFFFFFF, 0.38f * al * pl));
        }
        // Zusatz: Absorption (Gold, von der Mitte aus gesehen über der Leiste) oder Sättigung (feine Linie)
        if (extra > 0.001f) {
            int ew = Math.max(2, Math.round(inner * clamp01(extra)));
            int ex = right ? ix + inner - ew : ix;
            if (b == HP) Fx.soft(ctx, ex, iy, ew, ih, ih / 2, fade(0xFFD84A, 0.55f * al));
            else ctx.fill(ex, y + h - 2, ex + ew, y + h - 1, fade(0xFFF0B0, 0.85f * al));
        }
        if (numbers && h >= 8) {
            float sc = 0.7f;
            float tx = x + (w - textW(label) * sc) / 2f;
            text(ctx, label, tx, y + 1.6f, sc, fade(0xFFFFFF, al), true);
        }
    }

    // ---------- Einstellungen ----------

    public static void allOff() {
        enabled = false;
        save();
    }

    public static Screen panel(Screen parent) {
        PanelScreen p = new PanelScreen(parent, "Smooth HUD").onSave(SmoothHud::save);
        p.add(Row.toggle("Smooth HUD", () -> enabled, v -> enabled = v));
        p.add(Row.header("Hotbar"));
        p.add(Row.toggle("Custom hotbar", () -> hotbar, v -> hotbar = v));
        p.add(Row.cycle("Selector motion", CURVES, () -> hotbarCurve, v -> hotbarCurve = v));
        p.add(Row.slider("Selector speed", 3, 25, 0, "", () -> hotbarSpeed, v -> hotbarSpeed = (float) v));
        p.add(Row.toggle("Raise selected item", () -> lift, v -> lift = v));
        p.add(Row.toggle("Pickup pop", () -> pickup, v -> pickup = v));
        p.add(Row.color("Selector color", () -> selColor, v -> selColor = v));
        p.add(Row.header("Bars"));
        p.add(Row.toggle("Custom health, food, armor", () -> bars, v -> bars = v));
        p.add(Row.slider("Fill speed", 2, 20, 0, "", () -> barSpeed, v -> barSpeed = (float) v));
        p.add(Row.toggle("Show numbers", () -> numbers, v -> numbers = v));
        p.add(Row.toggle("Hide when full", () -> hideFull, v -> hideFull = v));
        p.add(Row.color("Health color", () -> hpColor, v -> hpColor = v));
        p.add(Row.color("Food color", () -> foodColor, v -> foodColor = v));
        p.add(Row.color("Armor color", () -> armorColor, v -> armorColor = v));
        p.add(Row.header("Look"));
        p.add(Row.slider("Background opacity", 0.15, 1, 2, "", () -> bgOpacity, v -> bgOpacity = (float) v));
        p.add(Row.action("All off (vanilla HUD)", () -> { allOff(); }));
        return p;
    }

    public static void save() {
        try {
            Files.writeString(CONFIG, "enabled=" + enabled + "\nhotbar=" + hotbar + "\nhotbarSpeed=" + hotbarSpeed
                    + "\nhotbarCurve=" + hotbarCurve + "\nlift=" + lift + "\npickup=" + pickup + "\nbars=" + bars
                    + "\nbarSpeed=" + barSpeed + "\nnumbers=" + numbers + "\nhideFull=" + hideFull
                    + "\nbgOpacity=" + bgOpacity + "\nselColor=" + selColor + "\nhpColor=" + hpColor
                    + "\nfoodColor=" + foodColor + "\narmorColor=" + armorColor + "\n");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void load() {
        try {
            if (!Files.exists(CONFIG)) return;
            for (String line : Files.readString(CONFIG).split("\\R")) {
                int i = line.indexOf('=');
                if (i < 0) continue;
                String k = line.substring(0, i).trim(), v = line.substring(i + 1).trim();
                try {
                    switch (k) {
                        case "enabled" -> enabled = Boolean.parseBoolean(v);
                        case "hotbar" -> hotbar = Boolean.parseBoolean(v);
                        case "hotbarSpeed" -> hotbarSpeed = Float.parseFloat(v);
                        case "hotbarCurve" -> hotbarCurve = Math.max(0, Math.min(1, Integer.parseInt(v)));
                        case "lift" -> lift = Boolean.parseBoolean(v);
                        case "pickup" -> pickup = Boolean.parseBoolean(v);
                        case "bars" -> bars = Boolean.parseBoolean(v);
                        case "barSpeed" -> barSpeed = Float.parseFloat(v);
                        case "numbers" -> numbers = Boolean.parseBoolean(v);
                        case "hideFull" -> hideFull = Boolean.parseBoolean(v);
                        case "bgOpacity" -> bgOpacity = Float.parseFloat(v);
                        case "selColor" -> selColor = Integer.parseInt(v);
                        case "hpColor" -> hpColor = Integer.parseInt(v);
                        case "foodColor" -> foodColor = Integer.parseInt(v);
                        case "armorColor" -> armorColor = Integer.parseInt(v);
                        default -> { }
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
