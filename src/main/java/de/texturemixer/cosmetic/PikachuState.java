package de.texturemixer.cosmetic;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
final class PikachuState extends EntityRenderState {
    float bodyYaw;
    boolean left;
    int anim;
    float cheer;
    /** Lauftempo 0..1 und Laufphase (läuft weiter, solange der Spieler läuft). */
    float walk, walkPhase;
    /** Erschrecken 1..0 nach einem Treffer. */
    float scare;
    /** 0 keine, 1 Weihnachtsmütze, 2 Sonnenbrille, 3 Krone, 4 Partyhut. */
    int hat;
}
