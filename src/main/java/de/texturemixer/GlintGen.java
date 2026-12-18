package de.texturemixer;

/**
 * Fertige Glint-Muster, die nahtlos kacheln und per Code erzeugt werden (kein Texturpack nötig).
 * Der Glint wird im Spiel auf Schwarz addiert und von Minecraft über das Item geschoben, deshalb sind die
 * Muster Farben auf schwarzem Grund. Alle Muster sind fließend und nicht im Standard-Look.
 */
public final class GlintGen {
    private GlintGen() {
    }

    /** Größe der Vorschau im Menü. */
    public static final int SIZE = 128;
    /** Größe der Textur im Ausgabe-Pack (schärfer als die Vorschau). */
    public static final int OUT = 256;
    public static final String[] NAMES = {"Galaxy", "Aqua", "Liquid Chrome", "Inferno", "Aurora", "Holo"};

    /** Pixel (ARGB) in Vorschau-Größe. */
    public static int[] pixels(int preset, float strength, int tint) {
        return pixels(preset, strength, tint, SIZE);
    }

    /** Berechnete Rohfarben je Muster und Größe; Stärke und Farbe werden danach nur noch darübergelegt (schnell beim Regeln). */
    private static final java.util.Map<Long, float[][]> CACHE = new java.util.HashMap<>();

    private static synchronized float[][] base(int preset, int n) {
        long key = ((long) preset << 32) | n;
        float[][] hit = CACHE.get(key);
        if (hit != null) return hit;
        float[] r = new float[n * n], g = new float[n * n], b = new float[n * n];
        float max = 0.001f;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float u = x / (float) n, v = y / (float) n;
                float[] c = switch (preset) {
                    case 0 -> galaxy(u, v);
                    case 1 -> aqua(u, v);
                    case 2 -> chrome(u, v);
                    case 3 -> inferno(u, v);
                    case 4 -> aurora(u, v);
                    default -> holo(u, v);
                };
                int i = y * n + x;
                r[i] = c[0];
                g[i] = c[1];
                b[i] = c[2];
                max = Math.max(max, 0.299f * c[0] + 0.587f * c[1] + 0.114f * c[2]);
            }
        }
        float[][] res = {r, g, b, {max}};
        CACHE.put(key, res);
        return res;
    }

    /** Pixel (ARGB) eines Musters; strength 0.2..2.0, tint = RGB oder -1 für die Originalfarben des Musters. */
    public static int[] pixels(int preset, float strength, int tint, int n) {
        float[][] bs = base(preset, n);
        float[] r = bs[0], g = bs[1], b = bs[2];
        float max = bs[3][0];
        int[] out = new int[n * n];
        float tr = tint >= 0 ? ((tint >> 16) & 255) / 255f : 0, tg = tint >= 0 ? ((tint >> 8) & 255) / 255f : 0,
                tb = tint >= 0 ? (tint & 255) / 255f : 0;
        for (int i = 0; i < n * n; i++) {
            float rr = r[i], gg = g[i], bb = b[i];
            if (tint >= 0) { // Form und Helligkeit bleiben, die Farbe wird die gewählte
                float l = Math.min(1f, (0.299f * rr + 0.587f * gg + 0.114f * bb) / max);
                rr = tr * l;
                gg = tg * l;
                bb = tb * l;
            }
            out[i] = 0xFF000000 | to8(rr * strength) << 16 | to8(gg * strength) << 8 | to8(bb * strength);
        }
        return out;
    }

    private static int to8(float v) {
        return Math.max(0, Math.min(255, Math.round(v * 255f)));
    }

    // ---------------------------------------------------------------- Muster

    /** Galaxie: Nebelwolken (Magenta, Blau, Türkis) mit Staubbändern und drei Schichten funkelnder Sterne wie beim End-Portal. */
    private static float[] galaxy(float u, float v) {
        float w1 = fbm(u, v, 3, 4, 101), w2 = fbm(u + 0.31f, v + 0.77f, 3, 4, 102);
        float uu = u + 0.20f * (w1 - 0.5f), vv = v + 0.20f * (w2 - 0.5f);
        float cloudA = fbm(uu, vv, 3, 5, 11);
        float cloudB = fbm(uu + 0.5f, vv + 0.2f, 4, 5, 23);
        float cloudC = fbm(uu + 0.1f, vv + 0.6f, 2, 4, 37);
        float a = smooth(0.36f, 0.80f, cloudA), bl = smooth(0.38f, 0.82f, cloudB);
        float dust = smooth(0.55f, 0.82f, cloudC);
        float core = smooth(0.62f, 0.92f, cloudA * 0.6f + cloudB * 0.5f);
        float r = 0.60f * a + 0.05f * bl + 0.35f * core;
        float g = 0.07f * a + 0.40f * bl + 0.25f * core;
        float b = 0.52f * a + 0.70f * bl + 0.45f * core;
        float k = 1f - 0.72f * dust;
        float[] c = {0.015f + r * k, 0.012f + g * k, 0.05f + b * k};
        float[] s1 = stars2(u, v, 72, 7, 0.82f, 90f, 0f);
        float[] s2 = stars2(u, v, 36, 19, 0.87f, 55f, 0f);
        float[] s3 = stars2(u, v, 18, 41, 0.90f, 26f, 1f);
        float[] s4 = stars2(u, v, 9, 59, 0.93f, 14f, 1.6f);
        for (int i = 0; i < 3; i++) {
            c[i] = c[i] * 0.85f + s1[i] * 0.8f + s2[i] + s3[i] * 1.3f + s4[i] * 1.6f;
        }
        return c;
    }

    /** Wasser: leuchtende Kaustik-Netze über tiefem Blau, dazu Lichtpunkte. */
    private static float[] aqua(float u, float v) {
        float w1 = fbm(u, v, 3, 4, 5), w2 = fbm(u + 0.4f, v + 0.2f, 3, 4, 6);
        float uu = u + 0.22f * (w1 - 0.5f), vv = v + 0.22f * (w2 - 0.5f);
        float n1 = noise(uu, vv, 6, 71), n2 = noise(vv + 0.3f, uu + 0.1f, 8, 73);
        float r1 = (float) Math.pow(1f - Math.abs(2f * n1 - 1f), 6);
        float r2 = (float) Math.pow(1f - Math.abs(2f * n2 - 1f), 7);
        float web = Math.min(1.2f, r1 + r2 * 0.9f);
        float deep = fbm(u, v, 2, 4, 9);
        float[] sp = stars2(u, v, 30, 3, 0.88f, 60f, 0.4f);
        return new float[] {0.02f + 0.12f * web + 0.05f * deep + sp[0] * 0.5f, 0.10f * deep + 0.78f * web + sp[1] * 0.8f,
                0.20f + 0.35f * deep + 0.95f * web + sp[2]};
    }

    /** Flüssiges Chrom: Höhenfeld aus verzerrten weichen Wellen, Spiegelung einer Studioumgebung, Farbsäume an den Rändern. */
    private static float[] chrome(float u, float v) {
        float eps = 0.0035f;
        float h0 = chromeHeight(u, v);
        float dx = (chromeHeight(u + eps, v) - h0) / eps;
        float dy = (chromeHeight(u, v + eps) - h0) / eps;
        float k = 0.55f;
        float nx = -dx * k, ny = -dy * k, nz = 1f;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= len;
        ny /= len;
        nz /= len;
        float[] out = new float[3];
        float[] disp = {0.045f, 0f, -0.045f}; // rot, grün, blau schauen leicht versetzt in die Umgebung
        for (int ch = 0; ch < 3; ch++) {
            float rx = 2 * nz * nx + disp[ch] * nx * 3f;
            float ry = 2 * nz * ny + disp[ch] * ny * 3f;
            float rz = 2 * nz * nz - 1f;
            out[ch] = env(rx, ry, rz);
        }
        // leicht kühle Tiefen und warme Lichter wie bei echtem Chrom
        float l = (out[0] + out[1] + out[2]) / 3f;
        out[0] = out[0] * (0.92f + 0.12f * l);
        out[2] = out[2] * (1.05f - 0.10f * l);
        return out;
    }

    private static float chromeHeight(float u, float v) {
        float w1 = fbm(u, v, 2, 4, 31), w2 = fbm(u + 0.43f, v + 0.19f, 2, 4, 32);
        float uu = u + 0.30f * (w1 - 0.5f), vv = v + 0.30f * (w2 - 0.5f);
        float h = fbm(uu, vv, 2, 5, 33) * 1.0f + 0.35f * fbm(uu + 0.2f, vv + 0.6f, 4, 3, 34);
        return h * 2.4f;
    }

    /** Studio-Umgebung: dunkles Zimmer mit hellen Softboxen und Lichtstreifen. */
    private static float env(float rx, float ry, float rz) {
        float e = 0.025f;
        float a = (float) Math.sin(rx * 3.1f + ry * 1.9f + 1.0f);
        float b = (float) Math.sin(ry * 3.6f - rx * 1.3f + 2.1f);
        float c = (float) Math.sin(rx * 1.4f - ry * 2.8f + 4.0f);
        e += 1.25f * (float) Math.pow(Math.max(0f, a), 26);
        e += 1.05f * (float) Math.pow(Math.max(0f, b), 34);
        e += 0.55f * (float) Math.pow(Math.max(0f, c), 12);
        e += 0.80f * smooth(0.55f, 0.97f, rz) * (0.4f + 0.6f * Math.max(0f, a));
        float horizon = 1f - Math.min(1f, Math.abs(ry) * 1.6f);
        e += 0.18f * horizon * horizon;
        return Math.min(1.25f, e);
    }

    /** Feuer: gewirbelte Flammenzungen mit Farbverlauf Schwarz, Rot, Orange, Gelb, Weiß und Funken. */
    private static float[] inferno(float u, float v) {
        float w1 = fbm(u, v, 3, 4, 41), w2 = fbm(u + 0.2f, v + 0.5f, 3, 4, 42);
        float uu = u + 0.16f * (w1 - 0.5f), vv = v + 0.30f * (w2 - 0.5f);
        float f = fbm(uu * 1f, vv * 1f, 3, 5, 43);
        float tongue = 0.5f + 0.5f * (float) Math.sin(Math.PI * 2 * (3 * uu + 1.5f * f));
        float heat = smooth(0.25f, 0.95f, f * 0.75f + 0.45f * tongue * f + 0.15f);
        float r = Math.min(1.1f, heat * 2.0f);
        float g = Math.min(1f, Math.max(0f, heat - 0.35f) * 1.9f);
        float b = Math.min(1f, Math.max(0f, heat - 0.80f) * 3.5f);
        float[] sp = stars2(u, v, 40, 77, 0.90f, 70f, 0f);
        return new float[] {r * 0.95f + sp[0] * 0.9f, g + sp[1] * 0.6f, b + sp[2] * 0.2f};
    }

    /** Polarlicht: senkrechte, wehende Vorhänge in Grün, Türkis und Violett. */
    private static float[] aurora(float u, float v) {
        float w1 = fbm(u, v, 3, 4, 53), w2 = fbm(u + 0.5f, v, 2, 4, 54);
        float uu = u + 0.12f * (w1 - 0.5f);
        float curtain = 0.5f + 0.5f * (float) Math.sin(Math.PI * 2 * (4 * uu + 1.3f * w2));
        float ca = (float) Math.pow(curtain, 2.6);
        float curtain2 = 0.5f + 0.5f * (float) Math.sin(Math.PI * 2 * (7 * uu + 2.2f * w1 + 0.3f));
        float cb = (float) Math.pow(curtain2, 4);
        float vert = smooth(0.0f, 0.5f, 0.5f + 0.5f * (float) Math.sin(Math.PI * 2 * (v + 0.6f * w2)));
        float hueMix = 0.5f + 0.5f * (float) Math.sin(Math.PI * 2 * (v + 0.3f * w1));
        float g = ca * vert * (0.95f - 0.25f * hueMix) + cb * 0.3f;
        float b = ca * vert * (0.35f + 0.6f * hueMix) + cb * 0.55f;
        float r = ca * vert * 0.1f + cb * hueMix * 0.65f * vert;
        float[] sp = stars2(u, v, 26, 61, 0.92f, 60f, 0f);
        return new float[] {r + sp[0] * 0.6f, g + sp[1] * 0.6f, b + sp[2] * 0.6f};
    }

    /** Hologramm-Folie: Regenbogenverlauf mit diagonalen Prismastreifen und feinem Glitzern. */
    private static float[] holo(float u, float v) {
        float w = fbm(u, v, 3, 4, 67);
        float hue = (2 * u + v + w * 1.1f) % 1f;
        if (hue < 0) hue += 1f;
        float stripe = 0.5f + 0.5f * (float) Math.sin(Math.PI * 2 * (3 * u - 2 * v + w * 1.8f));
        float l = 0.20f + 0.65f * (float) Math.pow(stripe, 1.6);
        float[] rgb = hsv(hue, 0.7f, l);
        float glit = hash((int) (u * 128), (int) (v * 128), 5);
        float sparkle = glit > 0.965f ? (glit - 0.965f) * 28f * (0.4f + 0.6f * stripe) : 0f;
        float[] sp = stars2(u, v, 20, 13, 0.93f, 24f, 1.2f);
        return new float[] {rgb[0] + sparkle + sp[0], rgb[1] + sparkle + sp[1], rgb[2] + sparkle + sp[2]};
    }

    // ---------------------------------------------------------------- Bausteine

    private static float smooth(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }

    private static float[] hsv(float h, float s, float v) {
        float h6 = h * 6f;
        int i = (int) Math.floor(h6) % 6;
        float f = h6 - (float) Math.floor(h6);
        float p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        return switch (i) {
            case 0 -> new float[] {v, t, p};
            case 1 -> new float[] {q, v, p};
            case 2 -> new float[] {p, v, t};
            case 3 -> new float[] {p, q, v};
            case 4 -> new float[] {t, p, v};
            default -> new float[] {v, p, q};
        };
    }

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Nahtloser Wertrauschen: cells Zellen pro Kachel. */
    private static float noise(float u, float v, int cells, int seed) {
        float x = u * cells, y = v * cells;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        int xa = Math.floorMod(x0, cells), xb = Math.floorMod(x0 + 1, cells);
        int ya = Math.floorMod(y0, cells), yb = Math.floorMod(y0 + 1, cells);
        float a = hash(xa, ya, seed), b = hash(xb, ya, seed), c = hash(xa, yb, seed), d = hash(xb, yb, seed);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
    }

    private static float fbm(float u, float v, int cells, int octaves, int seed) {
        float sum = 0, amp = 0.5f, norm = 0;
        int c = cells;
        for (int o = 0; o < octaves; o++) {
            sum += amp * noise(u, v, c, seed + o * 17);
            norm += amp;
            amp *= 0.5f;
            c *= 2;
        }
        return sum / norm;
    }

    /** Funkelnde Sterne auf einem Raster; selten, mit weichem Rand und wechselnden Farben. */
    private static float[] stars(float u, float v, int grid, int seed, float threshold) {
        float x = u * grid, y = v * grid;
        int cx = (int) Math.floor(x), cy = (int) Math.floor(y);
        float[] out = {0, 0, 0};
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int gx = Math.floorMod(cx + dx, grid), gy = Math.floorMod(cy + dy, grid);
                float h = hash(gx, gy, seed);
                if (h < threshold) continue;
                float px = cx + dx + 0.2f + 0.6f * hash(gx, gy, seed + 1);
                float py = cy + dy + 0.2f + 0.6f * hash(gx, gy, seed + 2);
                float d2 = (x - px) * (x - px) + (y - py) * (y - py);
                float strength = (float) Math.exp(-d2 * 14f) * (0.6f + 0.4f * hash(gx, gy, seed + 3));
                float cs = hash(gx, gy, seed + 4);
                float[] col = cs < 0.25f ? new float[] {1f, 1f, 1f} : cs < 0.5f ? new float[] {0.4f, 0.9f, 1f}
                        : cs < 0.75f ? new float[] {1f, 0.55f, 0.9f} : new float[] {1f, 0.9f, 0.5f};
                for (int k = 0; k < 3; k++) out[k] += col[k] * strength;
            }
        }
        return out;
    }

    /**
     * Sterne auf einem Raster mit einstellbarer Schärfe; flare > 0 fügt ein Strahlenkreuz hinzu. Farben wie beim End-Portal
     * (Türkis, Violett, Weiß, Rosa, Gold).
     */
    private static float[] stars2(float u, float v, int grid, int seed, float threshold, float sharp, float flare) {
        float x = u * grid, y = v * grid;
        int cx = (int) Math.floor(x), cy = (int) Math.floor(y);
        float[] out = {0, 0, 0};
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int gx = Math.floorMod(cx + dx, grid), gy = Math.floorMod(cy + dy, grid);
                float h = hash(gx, gy, seed);
                if (h < threshold) continue;
                float px = cx + dx + 0.15f + 0.7f * hash(gx, gy, seed + 1);
                float py = cy + dy + 0.15f + 0.7f * hash(gx, gy, seed + 2);
                float ddx = x - px, ddy = y - py;
                float d2 = ddx * ddx + ddy * ddy;
                float bright = 0.5f + 0.5f * hash(gx, gy, seed + 3);
                float s = (float) Math.exp(-d2 * sharp) * bright;
                if (flare > 0f) {
                    s += flare * 0.5f * bright * ((float) (Math.exp(-Math.abs(ddx) * 9) * Math.exp(-ddy * ddy * 260))
                            + (float) (Math.exp(-Math.abs(ddy) * 9) * Math.exp(-ddx * ddx * 260)));
                }
                float cs = hash(gx, gy, seed + 4);
                float[] col = cs < 0.30f ? new float[] {0.45f, 1f, 0.95f} : cs < 0.55f ? new float[] {0.75f, 0.50f, 1f}
                        : cs < 0.78f ? new float[] {1f, 1f, 1f} : cs < 0.9f ? new float[] {1f, 0.60f, 0.90f} : new float[] {1f, 0.90f, 0.55f};
                for (int k = 0; k < 3; k++) out[k] += col[k] * s;
            }
        }
        return out;
    }
}
