package de.texturemixer.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Die Pakete, mit denen Spieler mit Pikachu Mod einander erkennen und ihre Nametag-Farben austauschen. */
public final class Net {
    private Net() {
    }

    /** Client -> Server: "ich habe die Mod". */
    public record HelloC2S() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<HelloC2S> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("texturemixer", "hello"));
        public static final HelloC2S INSTANCE = new HelloC2S();
        public static final StreamCodec<FriendlyByteBuf, HelloC2S> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    /** Server -> Client: alle Spieler (UUIDs), die gerade die Mod haben. */
    public record UsersS2C(List<UUID> users) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<UsersS2C> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("texturemixer", "users"));
        public static final StreamCodec<FriendlyByteBuf, UsersS2C> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeVarInt(value.users().size());
                    for (UUID u : value.users()) buf.writeUUID(u);
                },
                buf -> {
                    int n = Math.min(buf.readVarInt(), 4096);
                    List<UUID> l = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) l.add(buf.readUUID());
                    return new UsersS2C(l);
                });

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    /** Farben, Modus ("none", "alternate", "gradient") und Ingame-Name, von dem nur dieser Teil des Nametags gefärbt wird. */
    public record NameStyle(int color, int color2, String mode, String ign) {
    }

    /** Client -> Server: "das ist die Farbe meines Nametags" (RGB, -1 = Standard) und mein Ingame-Name (leer = echter Name). */
    public record NameColorC2S(int color, int color2, String mode, String ign) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<NameColorC2S> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("texturemixer", "name_color"));
        public static final StreamCodec<FriendlyByteBuf, NameColorC2S> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeInt(value.color());
                    buf.writeInt(value.color2());
                    buf.writeUtf(value.mode() == null ? "none" : value.mode(), 16);
                    buf.writeUtf(value.ign() == null ? "" : value.ign(), 32);
                },
                buf -> new NameColorC2S(buf.readInt(), buf.readInt(), buf.readUtf(16), buf.readUtf(32)));

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    /** Server -> Client: die Nametag-Farben aller Mod-Spieler, die eine Farbe gewählt haben. */
    public record NameColorsS2C(Map<UUID, NameStyle> colors) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<NameColorsS2C> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("texturemixer", "name_colors"));
        public static final StreamCodec<FriendlyByteBuf, NameColorsS2C> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeVarInt(value.colors().size());
                    for (Map.Entry<UUID, NameStyle> e : value.colors().entrySet()) {
                        buf.writeUUID(e.getKey());
                        buf.writeInt(e.getValue().color());
                        buf.writeInt(e.getValue().color2());
                        buf.writeUtf(e.getValue().mode(), 16);
                        buf.writeUtf(e.getValue().ign(), 32);
                    }
                },
                buf -> {
                    int n = Math.min(buf.readVarInt(), 4096);
                    Map<UUID, NameStyle> m = new LinkedHashMap<>();
                    for (int i = 0; i < n; i++) {
                        UUID id = buf.readUUID();
                        int color = buf.readInt();
                        int color2 = buf.readInt();
                        String mode = buf.readUtf(16);
                        m.put(id, new NameStyle(color, color2, mode, buf.readUtf(32)));
                    }
                    return new NameColorsS2C(m);
                });

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }
}
