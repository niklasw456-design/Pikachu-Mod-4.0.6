package de.texturemixer;

import de.texturemixer.gui.MixerScreen;
import net.fabricmc.api.ClientModInitializer;
import de.texturemixer.net.Net;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TextureMixerClient implements ClientModInitializer {
    public static final String MOD_ID = "texturemixer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Taste zum Öffnen: steht in den Minecraft-Einstellungen unter Steuerung, Standard ist Ü (deutsche Tastatur). */
    private static KeyMapping openKey;

    private static KeyMapping boltKey, ringKey, musicKey, profileKey;
    private static KeyMapping.Category category;

    @Override
    public void onInitializeClient() {
        Startup.begin();
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> {
            MixerConfig.flush();
            Startup.done();
        });
        ClientTickEvents.END_CLIENT_TICK.register(c -> Startup.tick());
        Startup.time("config load", MixerConfig::load);
        if (Startup.safeMode()) {
            // Der letzte Start ist nicht fertig geworden: die Mod bleibt in diesem Stand aus, damit das Spiel startet.
            ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
                if (client.player != null) {
                    client.player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "[Pikachu Mod] Switched off: the last start did not finish. Install a newer version "
                                    + "or delete config/texturemixer-safemode.flag."));
                }
            }));
            return;
        }
        // eingebaute Packs im Hintergrund entpacken, damit das Menü sie beim ersten Öffnen schon findet
        new Thread(() -> {
            Startup.time("bundled packs (thread)", BundledPacks::ensure);
            // Packs schon jetzt einlesen (Zwischenspeicher), damit sich das Menü beim ersten Öffnen ohne Ruckeln öffnet
            try {
                Startup.time("pack scan (thread)", PackScanner::scan);
            } catch (RuntimeException e) {
                LOGGER.warn("Vorab-Scan der Packs fehlgeschlagen", e);
            }
        }, "pikachu-bundled-packs").start();
        Startup.time("crosshair hud", CrosshairHud::register);
        Startup.time("kill effects", de.texturemixer.killfx.KillFx::register);
        Startup.time("kill message", de.texturemixer.gui.KillMessage::register);
        Startup.time("smooth hud", de.texturemixer.gui.SmoothHud::register);
        Startup.time("elytra hud", ElytraHud::register);
        Startup.time("music hud", de.texturemixer.music.MusicHud::register);
        Startup.time("cosmetics", de.texturemixer.cosmetic.PikachuCosmetic::register);
        category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        // Tasten ohne Belegung: der Nutzer legt sie unter Steuerung selbst fest
        boltKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.texturemixer.toggle_lightning", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), category));
        ringKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.texturemixer.toggle_ring", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), category));
        musicKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.texturemixer.toggle_lyrics", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), category));
        profileKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.texturemixer.next_profile", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), category));
        // Tasten sind physische Positionen (US-Layout): Ü liegt auf der Position der Taste "[" (LEFT_BRACKET)
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.texturemixer.open",
                com.mojang.blaze3d.platform.InputConstants.KEY_LBRACKET,
                category));
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);

        // Mod-Erkennung: beim Beitritt dem Server melden, Liste der Mod-Spieler empfangen
        ClientPlayNetworking.registerGlobalReceiver(Net.UsersS2C.ID,
                (payload, context) -> NameIcon.setUsers(payload.users()));
        ClientPlayNetworking.registerGlobalReceiver(Net.NameColorsS2C.ID,
                (payload, context) -> NameIcon.setColors(payload.colors()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (ClientPlayNetworking.canSend(Net.HelloC2S.ID)) ClientPlayNetworking.send(Net.HelloC2S.INSTANCE);
            NameIcon.sendColor(); // eigene Nametag-Farbe mitteilen (bei Standard ändert sich auf dem Server nichts)
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NameIcon.clear());
        // Profil mit passender Server-Adresse laden, sobald man dem Server beitritt
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> loadServerProfile(client)));
    }

    private static void loadServerProfile(Minecraft client) {
        net.minecraft.client.multiplayer.ServerData sd = client.getCurrentServer();
        if (sd == null) return;
        MixerConfig c = MixerConfig.get();
        String name = c.profileForServer(sd.ip);
        if (name == null || name.equals(c.activeProfile)) return;
        c.switchProfile(name);
        PackApplier.pending = true;
        PackApplier.flush(client.gui.screen());
        say(client, "Profile loaded for this server: " + name);
    }

    private static void say(Minecraft client, String text) {
        if (client.player != null) client.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("[Pikachu Mod] " + text));
    }

    private void onTick(Minecraft client) {
        while (boltKey.consumeClick()) {
            de.texturemixer.killfx.KillFx.boltEnabled = !de.texturemixer.killfx.KillFx.boltEnabled;
            de.texturemixer.killfx.KillFx.save();
            say(client, "Lightning " + (de.texturemixer.killfx.KillFx.boltEnabled ? "on" : "off"));
        }
        while (ringKey.consumeClick()) {
            de.texturemixer.killfx.KillFx.ringEnabled = !de.texturemixer.killfx.KillFx.ringEnabled;
            de.texturemixer.killfx.KillFx.save();
            say(client, "Totem ring " + (de.texturemixer.killfx.KillFx.ringEnabled ? "on" : "off"));
        }
        while (musicKey.consumeClick()) {
            MixerConfig c = MixerConfig.get();
            c.musicOn = !c.musicOn;
            c.save();
            say(client, "Lyrics " + (c.musicOn ? "on" : "off"));
        }
        while (profileKey.consumeClick()) {
            MixerConfig c = MixerConfig.get();
            java.util.List<String> names = c.profileNames();
            if (names.size() > 1) {
                String next = names.get((names.indexOf(c.activeProfile) + 1) % names.size());
                c.switchProfile(next);
                PackApplier.pending = true;
                PackApplier.flush(client.gui.screen());
                say(client, "Profile: " + next);
            }
        }
        while (openKey.consumeClick()) {
            if (client.gui.screen() == null && client.player != null) {
                client.gui.setScreen(de.texturemixer.gui.WelcomeScreen.entry(null));
            }
        }
    }
}
