package de.texturemixer;

import java.util.ArrayList;
import java.util.List;

/**
 * Ein Reiter im Menü. Hat er zwei Varianten (z. B. Platziert / In der Hand oder Normal / Splash),
 * erscheint oben rechts der Umschalter.
 *
 * Rule:       kopiert alle Dateien, deren Pfad (relativ zu assets/minecraft/textures/) mit "src" beginnt,
 *             nach "dst" + Rest des Pfads. Ein Prefix wie "item/mace.png" greift auch für die .mcmeta.
 *             Regeln weiter hinten überschreiben frühere (neues Format gewinnt vor altem).
 * HandSpec:   für Blöcke/Netze: In der Hand wird ein eigenes Item-Modell erzeugt, das die gewählte Textur nutzt.
 * PotionSpec: Tränke: der Look steht in items/potion.json bzw. items/splash_potion.json des Packs.
 * render:     "crystal" = die Vorschau wird als drehendes 3D-Modell berechnet,
 *             "shield" = Schild als langsam drehendes 3D-Modell,
 *             "item3d:<id>" = 3D-Item-Modell des Packs (wie im Inventar), sonst flaches Icon,
 *             "armor_items:<material>" = 2x2-Bild aus den vier Rüstungs-Items,
 *             "body:<material>" = Spieler-Skin mit der getragenen Rüstung,
 *             "fire" = Netherrack mit animierter Flamme,
 *             "sound" = Totem-Pop-Sound (Vorschau = Abspielen per Klick, siehe SoundSupport / SoundPreview).
 */
public record Category(String id, String name, String icon, String potionIcon, List<Variant> variants) {

    /** asset = true: Pfad relativ zu assets/minecraft/ (z. B. optifine/sky/), sonst relativ zu assets/minecraft/textures/. */
    public record Rule(String src, String dst, boolean asset) {
        public Rule(String src, String dst) {
            this(src, dst, false);
        }
    }

    public record HandSpec(String itemId, boolean cube, List<String> sources) {}

    public record PotionSpec(String itemDef, List<String> ids, int color) {}

    /**
     * group: optionale obere Ebene (z. B. das Material bei der Rüstung); label ist dann die untere Ebene (Item / Body).
     * Ohne group sind die Varianten eine einzige Reihe (z. B. Material bei Schwertern oder Platziert / In der Hand).
     */
    public record Variant(String key, String label, List<Rule> rules, List<String> previews,
                          HandSpec hand, String render, PotionSpec potion, String group) {
        public Variant(String key, String label, List<Rule> rules, List<String> previews,
                       HandSpec hand, String render, PotionSpec potion) {
            this(key, label, rules, previews, hand, render, potion, null);
        }

        public boolean matches(String rel) {
            return matches(rel, false);
        }

        /** asset = true: rel ist relativ zu assets/minecraft/ (Sky), sonst relativ zu textures/. */
        public boolean matches(String rel, boolean asset) {
            for (Rule r : rules) {
                if (r.asset() == asset && rel.startsWith(r.src())) return true;
            }
            return false;
        }

        public boolean hasAssetRules() {
            for (Rule r : rules) {
                if (r.asset()) return true;
            }
            return false;
        }

        /** HUD/GUI-Reiter: Vorschau = übereinandergelegte Bilder, render = "layers:<Vanilla-Breite>:<Zuschnitt-Breite>:<pfad;pfad>". */
        public boolean isLayers() {
            return render != null && render.startsWith("layers:");
        }

        /** Custom Sky (OptiFine-Format): Vorschau = die Würfel-Textur (3x2) verkleinert. */
        public boolean isSky() {
            return "sky".equals(render);
        }

        /** Rüstung, Reiter "Item": Vorschau = Helm, Brustplatte, Hose, Stiefel als 2x2-Bild. */
        public boolean isArmorItems() {
            return render != null && render.startsWith("armor_items:");
        }

        /** 3D-Item-Modell des Packs (items/ + models/), render = "item3d:<item-id>"; ohne eigenes Modell das flache Icon. */
        public boolean isItem3d() {
            return render != null && render.startsWith("item3d:");
        }

        /** Schild: Vorschau = langsam drehendes 3D-Modell aus der Entity-Textur. */
        public boolean isShield() {
            return "shield".equals(render);
        }

        /** Feuer: Vorschau = Netherrack mit animierter Flamme (berechnet). */
        public boolean isFire() {
            return "fire".equals(render);
        }

        /** Nametag-Reiter: statt Karten gibt es die Farbauswahl (kein Texturpack beteiligt). */
        public boolean isNametag() {
            return "nametag".equals(render);
        }

        /** Totem-Sound: Karte zeigt ein Totem mit Klangbalken, ein Klick wählt aus und spielt den Sound ab. */
        public boolean isSound() {
            return "sound".equals(render) || (render != null && render.startsWith("sound:"));
        }

        /** Rüstung, Reiter "Body": Vorschau = Spieler-Skin mit angezogener Rüstung. */
        public boolean isBody() {
            return render != null && render.startsWith("body:");
        }

        /** Material hinter dem Doppelpunkt im render-Feld (z. B. "diamond"), sonst null. */
        public String material() {
            int i = render == null ? -1 : render.indexOf(':');
            return i < 0 ? null : render.substring(i + 1);
        }
    }

    /** Material-Leiste: {Schlüssel, Anzeigename, Item-Präfix}. */
    private static final String[][] TOOL_MATERIALS = {
            {"netherite", "Netherite", "netherite"}, {"diamond", "Diamond", "diamond"},
            {"iron", "Iron", "iron"}, {"copper", "Copper", "copper"},
            {"golden", "Gold", "golden"}, {"stone", "Stone", "stone"}, {"wooden", "Wood", "wooden"}};

    /** Material-Leiste: {Schlüssel, Anzeigename, Item-Präfix, Name der getragenen Rüstung}. */
    private static final String[][] ARMOR_MATERIALS = {
            {"netherite", "Netherite", "netherite", "netherite"}, {"diamond", "Diamond", "diamond", "diamond"},
            {"iron", "Iron", "iron", "iron"}, {"copper", "Copper", "copper", "copper"},
            {"golden", "Gold", "golden", "gold"}, {"chainmail", "Chainmail", "chainmail", "chainmail"}};

    /** Tränke: {Schlüssel (Trank-ID im Spiel), Anzeigename, Farbe für die Vorschau}. */
    private static final Object[][] POTIONS = {
            {"strength", "Strength", 0x932423},
            {"fire_resistance", "Fire Resistance", 0xE49A3A},
            {"swiftness", "Swiftness", 0x33EBFF},
            {"turtle_master", "Turtle Master", 0x8F8F9C}};

    public static final List<Category> ALL = build();

    public boolean dual() {
        return variants.size() > 1;
    }

    /** Obere Ebene (z. B. Materialien der Rüstung) in Reihenfolge, leer wenn es keine gibt. */
    public List<String> groups() {
        List<String> g = new ArrayList<>();
        for (Variant v : variants) {
            if (v.group() != null && !g.contains(v.group())) g.add(v.group());
        }
        return g;
    }

    /** Ohne Listen zu bauen (wird pro Bild vom Menü gefragt). */
    public boolean hasGroups() {
        for (Variant v : variants) {
            if (v.group() != null) return true;
        }
        return false;
    }

    /** Eindeutiger Schlüssel für Auswahl und Config. */
    public String fullId(Variant v) {
        if (id.equals("blocks")) return "block:" + v.key();
        return dual() ? id + "#" + v.key() : id;
    }

    /** Dynamische Variante für einen einzelnen Block (Textur block/<name>.png). */
    public static Variant blockVariant(String name) {
        String path = "block/" + name + ".png";
        return new Variant(name, "", List.of(same(path)), List.of(path), null, null, null);
    }

    // ---------- Aufbau ----------

    private static Rule same(String path) {
        return new Rule(path, path);
    }

    private static Variant plain(List<Rule> rules, String... previews) {
        return new Variant("main", "", List.copyOf(rules), List.of(previews), null, null, null);
    }

    /** Sound-Variante: render = "sound:ereignis:ordner:dateiname-anfang:vanilla-datei" (siehe SoundSupport.specFor). */
    private static Variant soundVariant(String key, String label, String event, String dir, String prefix) {
        return new Variant(key, label, List.of(), List.of(), null,
                "sound:" + event + ":" + dir + ":" + prefix + ":" + dir + "/" + prefix + "1", null);
    }

    private static Category single(String id, String name, String icon, Variant v) {
        return new Category(id, name, icon, null, List.of(v));
    }

    private static Category tool(String id, String name, String item) {
        return single(id, name, item, plain(List.of(same("item/" + item + ".png")), "item/" + item + ".png"));
    }

    /** Werkzeug (Schwert, Axt, ...) mit Materialleiste oben: ein Reiter, die Materialien sind die Varianten. */
    private static Category tools(String id, String name, String type) {
        List<Variant> vs = new ArrayList<>();
        for (String[] m : TOOL_MATERIALS) {
            String path = "item/" + m[2] + "_" + type + ".png";
            vs.add(new Variant(m[0], m[1], List.of(same(path)), List.of(path), null, null, null));
        }
        return new Category(id, name, "diamond_" + type, null, List.copyOf(vs));
    }

    /**
     * Rüstung: oben das Material, darunter der Umschalter "Item" = die Item-Icons (Helm, Brustplatte, Hose, Stiefel),
     * "Body" = die getragene Rüstung (Entity-Texturen), Vorschau am Spieler-Skin.
     */
    private static Category armor(String id, String name) {
        List<Variant> vs = new ArrayList<>();
        for (String[] m : ARMOR_MATERIALS) {
            String material = m[2];
            String equip = m[3];
            List<Rule> items = new ArrayList<>();
            for (String part : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
                items.add(same("item/" + material + "_" + part));
            }
            vs.add(new Variant(m[0] + "_item", "Item", List.copyOf(items), List.of(), null,
                    "armor_items:" + material, null, m[1]));

            List<Rule> body = new ArrayList<>();
            // Altes Format (vor 1.21.2) wird automatisch ins neue Format umgeleitet
            body.add(new Rule("models/armor/" + equip + "_layer_1", "entity/equipment/humanoid/" + equip));
            body.add(new Rule("models/armor/" + equip + "_layer_2", "entity/equipment/humanoid_leggings/" + equip));
            body.add(same("entity/equipment/humanoid/" + equip));
            body.add(same("entity/equipment/humanoid_leggings/" + equip));
            vs.add(new Variant(m[0] + "_body", "Body", List.copyOf(body), List.of(), null,
                    "body:" + equip, null, m[1]));
        }
        return new Category(id, name, "diamond_chestplate", null, List.copyOf(vs));
    }

    /** HUD/GUI-Reiter mit zusammengesetzter Vorschau (siehe Variant.isLayers). */
    private static Category hud(String id, String name, String icon, String render, List<Rule> rules) {
        Variant v = new Variant("main", "", List.copyOf(rules), List.of(), null, render, null);
        return single(id, name, icon, v);
    }

    /** Block bzw. Netz: platziert = Blocktextur, in der Hand = eigenes Item-Modell mit frei wählbarer Textur. */
    private static Category blockLike(String id, String name, String item, boolean cube) {
        String block = "block/" + item + ".png";
        Variant placed = new Variant("placed", "Placed", List.of(same(block)), List.of(block), null, null, null);
        List<String> sources = List.of("item/" + item + ".png", block);
        Variant hand = new Variant("hand", "Held", List.of(), sources,
                new HandSpec(item, cube, sources), null, null);
        return new Category(id, name, item, null, List.of(placed, hand));
    }

    /**
     * Ein Reiter "Potions": oben wählt man den Trank (Stärke, Feuerresistenz, ...), darunter Normal / Splash.
     * Jeder Trank gilt auch für seine Stufen "lang" und "stark" (gleicher Look).
     */
    private static Category potions() {
        List<Variant> vs = new ArrayList<>();
        for (Object[] p : POTIONS) {
            String potion = (String) p[0];
            String label = (String) p[1];
            int color = (Integer) p[2];
            List<String> ids = List.of("minecraft:" + potion, "minecraft:long_" + potion, "minecraft:strong_" + potion);
            vs.add(new Variant(potion + "_normal", "Normal", List.of(), List.of(), null, null,
                    new PotionSpec("potion", ids, color), label));
            vs.add(new Variant(potion + "_splash", "Splash", List.of(), List.of(), null, null,
                    new PotionSpec("splash_potion", ids, color), label));
        }
        return new Category("potions", "Potions", "potion", "strength", List.copyOf(vs));
    }

    /** Speer: Material oben, Präfix-Regel (greift auch für Modelle/Varianten in der Hand). */
    private static Category spears() {
        List<Variant> vs = new ArrayList<>();
        for (String[] m : TOOL_MATERIALS) {
            String path = "item/" + m[2] + "_spear";
            vs.add(new Variant(m[0], m[1], List.of(same(path)), List.of(path + ".png"), null, null, null));
        }
        return new Category("spear", "Spear", "diamond_spear", null, List.copyOf(vs));
    }

    /** Eine Variante mit einem Item-Icon (Vorschau) und Präfix-Regeln. */
    private static Variant item(String key, String label, String preview, String... prefixes) {
        List<Rule> rules = new ArrayList<>();
        for (String p : prefixes) rules.add(same(p));
        return new Variant(key, label, List.copyOf(rules), List.of(preview), null, null, null);
    }

    private static List<Category> build() {
        List<Category> l = new ArrayList<>();

        l.add(tools("sword", "Sword", "sword"));
        l.add(tools("axe", "Axe", "axe"));
        l.add(tools("pickaxe", "Pickaxe", "pickaxe"));
        l.add(tools("shovel", "Shovel", "shovel"));
        l.add(armor("armor", "Armor"));

        l.add(blockLike("obsidian", "Obsidian", "obsidian", true));
        l.add(blockLike("crying_obsidian", "Crying Obsidian", "crying_obsidian", true));

        // Anchor-PvP: Glowstone und Respawn Anchor (alle Seiten, aufgeladen und leer)
        l.add(blockLike("glowstone", "Glowstone", "glowstone", true));
        l.add(single("respawn_anchor", "Respawn Anchor", "respawn_anchor", plain(
                List.of(same("block/respawn_anchor")),
                "block/respawn_anchor_side0.png", "block/respawn_anchor_top.png", "block/respawn_anchor_top_off.png")));

        // End Crystal: platziert = Entity-Textur (als drehendes 3D-Modell), in der Hand = Item-Icon
        Variant crystalPlaced = new Variant("placed", "Placed",
                List.of(same("entity/end_crystal/")), List.of("entity/end_crystal/end_crystal.png"),
                null, "crystal", null);
        Variant crystalHand = new Variant("hand", "Held",
                List.of(same("item/end_crystal.png")), List.of("item/end_crystal.png"), null, "item3d:end_crystal", null);
        l.add(new Category("end_crystal", "End Crystal", "end_crystal", null, List.of(crystalPlaced, crystalHand)));

        // Feuer: Netherrack mit Flamme, animiert (fire_0 / fire_1)
        l.add(single("fire", "Fire", "flint_and_steel", new Variant("main", "",
                List.of(same("block/fire_0.png"), same("block/fire_1.png")),
                List.of("block/fire_0.png", "block/fire_1.png"), null, "fire", null)));

        l.add(single("shield", "Shield", "shield", new Variant("main", "",
                List.of(same("entity/shield"), same("item/shield")),
                List.of("entity/shield_base_nopattern.png", "entity/shield/shield_base_nopattern.png",
                        "entity/shield_base.png", "entity/shield/shield_base.png"),
                null, "shield", null)));

        l.add(blockLike("cobweb", "Cobweb", "cobweb", false));

        l.add(tool("mace", "Mace", "mace"));

        l.add(spears());

        // Nur über die Sammel-Reiter "Cart PvP" / "Cave PvP" erreichbar (nicht in der Leiste)
        l.add(single("tnt", "TNT", "tnt", plain(List.of(same("block/tnt_"), same("item/tnt.png")), "block/tnt_side.png")));
        l.add(new Category("minecart", "Minecarts", "minecart", null, List.of(
                item("minecart", "Minecart", "item/minecart.png", "item/minecart.png", "entity/minecart"),
                item("tnt_minecart", "TNT Minecart", "item/tnt_minecart.png", "item/tnt_minecart.png"),
                item("chest_minecart", "Chest Minecart", "item/chest_minecart.png", "item/chest_minecart.png"),
                item("furnace_minecart", "Furnace Minecart", "item/furnace_minecart.png", "item/furnace_minecart.png"),
                item("hopper_minecart", "Hopper Minecart", "item/hopper_minecart.png", "item/hopper_minecart.png"))));
        l.add(new Category("rails", "Rails", "rail", null, List.of(
                item("rail", "Rail", "block/rail.png", "block/rail", "item/rail"),
                item("powered", "Powered Rail", "block/powered_rail.png", "block/powered_rail", "item/powered_rail"),
                item("detector", "Detector Rail", "block/detector_rail.png", "block/detector_rail", "item/detector_rail"),
                item("activator", "Activator Rail", "block/activator_rail.png", "block/activator_rail", "item/activator_rail"))));
        l.add(tool("flint_and_steel", "Flint and Steel", "flint_and_steel"));
        l.add(tool("lava_bucket", "Lava Bucket", "lava_bucket"));
        l.add(tool("water_bucket", "Water Bucket", "water_bucket"));
        l.add(single("lever", "Lever", "lever", plain(List.of(same("block/lever.png"), same("item/lever.png")), "block/lever.png")));
        // Hinweis: getippte Pfeile teilen sich ihre Textur (die Farbe kommt vom Trank)
        l.add(single("harming_arrow", "Arrow of Harming II", "tipped_arrow", plain(List.of(
                same("item/tipped_arrow"), same("entity/projectiles/tipped_arrow")), "item/tipped_arrow_base.png", "item/tipped_arrow_head.png")));

        l.add(single("trident", "Trident", "trident", plain(
                List.of(same("item/trident"), same("entity/trident")), "item/trident.png")));

        l.add(single("elytra", "Elytra", "elytra", plain(List.of(
                new Rule("entity/elytra", "entity/equipment/wings/elytra"),
                same("entity/equipment/wings/elytra"),
                same("item/elytra.png"), same("item/broken_elytra.png")), "item/elytra.png")));

        // Pfeil: die Auswahl gilt für das Item und den fliegenden Pfeil zugleich (auch getippt und Spectral)
        l.add(single("arrow", "Arrow", "arrow", plain(List.of(
                same("item/arrow.png"), same("item/tipped_arrow"), same("item/spectral_arrow"),
                same("entity/projectiles/arrow"), same("entity/projectiles/tipped_arrow"),
                same("entity/projectiles/spectral_arrow")), "item/arrow.png")));

        l.add(single("bow", "Bow", "bow", plain(
                List.of(same("item/bow.png"), same("item/bow_pulling_")), "item/bow.png")));
        l.add(single("crossbow", "Crossbow", "crossbow", plain(
                List.of(same("item/crossbow")), "item/crossbow_standby.png")));

        // Totem: ein Reiter, oben rechts Umschalter Textur / Sound.
        // Sound: Regeln stehen in SoundSupport (sounds.json oder sounds/item/totem/*.ogg)
        Variant totemTexture = new Variant("texture", "Texture",
                List.of(same("item/totem_of_undying.png")), List.of("item/totem_of_undying.png"), null, null, null);
        Variant totemSound = new Variant("sound", "Sound", List.of(), List.of(), null, "sound", null);
        l.add(new Category("totem", "Totem", "totem_of_undying", null, List.of(totemTexture, totemSound)));
        l.add(tool("ender_pearl", "Ender Pearl", "ender_pearl"));

        l.add(single("golden_apple", "Golden Apple", "golden_apple", plain(
                List.of(same("item/golden_apple.png"), same("item/enchanted_golden_apple.png")),
                "item/golden_apple.png")));

        l.add(single("wind_charge", "Wind Charge", "wind_charge", plain(
                List.of(same("item/wind_charge.png"), same("entity/projectiles/wind_charge")),
                "item/wind_charge.png")));

        l.add(tool("xp_bottle", "XP Bottle", "experience_bottle"));
        l.add(tool("firework_rocket", "Rocket", "firework_rocket"));

        l.add(potions());

        // Enchantment-Glint: fertige Glints aus eigenem Code (eigener Bildschirm, siehe GlintScreen)
        l.add(single("glint", "Glint", "enchanted_golden_apple", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));

        // Partikel: ersetzt die Partikel-Texturen (Totem-Pop teilt sich die generic_-Bilder mit anderen Partikeln)

        // Hit-Sounds: Auswahl wie beim Totem-Sound (Klick = auswählen und anhören)
        String atk = "entity/player/attack";
        l.add(new Category("hit_sounds", "Hit Sounds", "note_block", null, List.of(
                soundVariant("strong", "Hit", "entity.player.attack.strong", atk, "strong"),
                soundVariant("crit", "Critical", "entity.player.attack.crit", atk, "crit"),
                soundVariant("knockback", "Knockback", "entity.player.attack.knockback", atk, "knockback"),
                soundVariant("sweep", "Sweep", "entity.player.attack.sweep", atk, "sweep"),
                soundVariant("weak", "Weak", "entity.player.attack.weak", atk, "weak"),
                new Variant("explosion", "Explosion", List.of(), List.of(), null,
                        "sound:entity.generic.explode:random:explode:random/explode1", null))));

        // Style: Menüfarbe (eigener Bildschirm, siehe StyleScreen)
        l.add(single("style", "Style", "painting", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));

        // Cosmetics: Pikachu auf der Schulter (eigener Bildschirm, siehe CosmeticsScreen)
        l.add(single("cosmetics", "Cosmetics", "yellow_dye", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));

        // Music: Lyrics-Modul (eigener Bildschirm, siehe MusicScreen)
        l.add(single("music", "Music", "note_block", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));

        // Smooth HUD: weiche Hotbar und Leisten (eigener Bildschirm, siehe SmoothHud)
        l.add(single("smooth_hud", "Smooth HUD", "clock", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));

        // Alle übrigen Blöcke (dynamische, alphabetische Liste je nach Packs)
        l.add(single("blocks", "Blocks", "grass_block", blockVariant("")));

        // ---------- Oberfläche (GUI / HUD) ----------
        // Alle Sprites liegen ab 1.20.2 unter textures/gui/sprites/hud/. Alte Packs mit gui/icons.png werden nicht erkannt.
        // Sammelreiter: listet Inventar, Herzen, ... auf (die selbst nicht mehr in der Leiste stehen)
        l.add(single("hud_menu", "HUD", "chest", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));
        l.add(single("cart_pvp", "Cart PvP", "tnt_minecart", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));
        l.add(single("cave_pvp", "Cave PvP", "cobweb", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));

        l.add(single("inventory", "Inventory", "chest", plain(
                List.of(same("gui/container/inventory.png")), "gui/container/inventory.png")));

        l.add(hud("hearts", "Hearts", "heart_pottery_sherd",
                "layers:9:9:gui/sprites/hud/heart/container.png;gui/sprites/hud/heart/full.png",
                List.of(same("gui/sprites/hud/heart/"))));

        l.add(hud("hunger", "Hunger", "cooked_beef",
                "layers:9:9:gui/sprites/hud/food_empty.png;gui/sprites/hud/food_full.png",
                List.of(same("gui/sprites/hud/food_"))));

        l.add(hud("hotbar", "Hotbar", "item_frame",
                "layers:182:44:gui/sprites/hud/hotbar.png",
                List.of(same("gui/sprites/hud/hotbar.png"), same("gui/sprites/hud/hotbar_offhand_"))));

        l.add(hud("hotbar_selection", "Hotbar Selection", "spectral_arrow",
                "layers:24:24:gui/sprites/hud/hotbar_selection.png",
                List.of(same("gui/sprites/hud/hotbar_selection.png"))));

        l.add(hud("xp_bar", "XP Bar", "enchanted_book",
                "layers:182:18:gui/sprites/hud/experience_bar_background.png;gui/sprites/hud/experience_bar_progress.png",
                List.of(same("gui/sprites/hud/experience_bar_"))));

        l.add(hud("crosshair", "Crosshair", "spyglass",
                "layers:15:15:gui/sprites/hud/crosshair.png",
                List.of(same("gui/sprites/hud/crosshair"), same("gui/sprites/hud/hotbar_attack_indicator_"))));


        // Kill Effect: eigener Bildschirm (KillFxHubScreen) mit Pop Ring, Pop Chams, Lightning, Hologramm, Portal und Grabstein.
        l.add(single("kill_fx", "Kill Effect", "totem_of_undying", new Variant("main", "", List.of(), List.of(), null, "hudmenu", null)));

        // Custom Sky im OptiFine-Format (assets/minecraft/optifine/sky/... mit .properties und Würfel-PNG wie cloud1.png).
        // Wird nur kopiert, funktioniert also nur mit OptiFine bzw. einer Mod, die OptiFine-Skies liest.
        Variant sky = new Variant("main", "", List.of(
                new Rule("optifine/sky/", "optifine/sky/", true),
                new Rule("mcpatcher/sky/", "mcpatcher/sky/", true)),
                List.of(), null, "sky", null);
        l.add(single("custom_sky", "Custom Sky", "clock", sky));

        // Ganz hinten im Rad: öffnet kein Menü, sondern schaltet zwischen Dark Mode und Light Mode um
        l.add(single("theme_toggle", "Dark Mode", "daylight_detector",
                new Variant("main", "", List.of(), List.of(), null, null, null)));

        return List.copyOf(l);
    }
}
