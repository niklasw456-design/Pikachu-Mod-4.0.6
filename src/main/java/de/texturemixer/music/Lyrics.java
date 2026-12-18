package de.texturemixer.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Holt zeitlich passende Lyrics von LRCLIB (lrclib.net, kostenlos, ohne Anmeldung).
 * Die Zeiten gibt es pro Zeile; die Wörter innerhalb einer Zeile werden nach Länge auf die Singzeit verteilt.
 */
public final class Lyrics {
    private Lyrics() {
    }

    public enum State {LOADING, READY, NONE}

    public static final class Result {
        public volatile State state = State.LOADING;
        public volatile List<Line> lines = List.of();
    }

    /** Eine Zeile: Startzeit, Singdauer und die Wörter mit ihren Zeiten (relativ zum Zeilenanfang). */
    public static final class Line {
        public final long start;
        public final long sing;
        public final long nextStart; // Long.MAX_VALUE = letzte Zeile
        public final String[] words;
        public final long[] ws;
        public final long[] we;

        public Line(long start, String text, long nextStart) {
            this.start = start;
            this.nextStart = nextStart;
            this.words = text.trim().split("\\s+");
            int chars = 0;
            for (String w : words) chars += w.length();
            long avail = nextStart == Long.MAX_VALUE ? 6000 : Math.max(300, nextStart - start - 100);
            this.sing = Math.min(avail, 500L + chars * 75L);
            this.ws = new long[words.length];
            this.we = new long[words.length];
            double total = 0;
            for (String w : words) total += w.length() + 1;
            double at = 0;
            for (int i = 0; i < words.length; i++) {
                double part = (words[i].length() + 1) / total;
                ws[i] = Math.round(at * sing);
                at += part;
                we[i] = Math.round(at * sing);
            }
        }

        public long end() {
            return start + sing;
        }
    }

    private static final Map<String, Result> CACHE = new ConcurrentHashMap<>();
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "pikachu-lyrics");
        t.setDaemon(true);
        return t;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NORMAL).build();

    /** Lyrics zum Titel (Suche läuft im Hintergrund, bis dahin state = LOADING). */
    public static Result get(Media.Track t) {
        String key = t.key() + "|" + (t.durMs() / 1000);
        Result r = CACHE.get(key);
        if (r != null) return r;
        if (CACHE.size() > 60) CACHE.clear();
        final Result created = new Result();
        CACHE.put(key, created);
        EXEC.submit(() -> fetch(t, created));
        return created;
    }

    private static void fetch(Media.Track t, Result r) {
        String synced = null;
        try {
            String title = t.title();
            String clean = clean(title);
            String artist = t.artist();
            String first = artist.split("\\s*(,|;|&| feat\\.? | x )\\s*")[0];
            long sec = t.durMs() / 1000;
            synced = viaGet(artist, title, sec);
            if (synced == null && !clean.equals(title)) synced = viaGet(artist, clean, sec);
            if (synced == null && !first.equals(artist)) synced = viaGet(first, clean, sec);
            if (synced == null) synced = viaSearch("track_name=" + enc(clean) + "&artist_name=" + enc(first), sec);
            if (synced == null) synced = viaSearch("q=" + enc(clean + " " + first), sec);
        } catch (Exception ignored) {
            // kein Netz o. ä.: dann gibt es eben keine Lyrics
        }
        if (synced == null) {
            r.state = State.NONE;
            return;
        }
        List<Line> lines = parse(synced);
        r.lines = lines;
        r.state = lines.isEmpty() ? State.NONE : State.READY;
    }

    private static String clean(String title) {
        String s = title.replaceAll("\\s*[(\\[][^)\\]]*[)\\]]", "");
        s = s.replaceAll("\\s+-\\s+.*(Remaster|Version|Edit|Mix|Live|Mono|Stereo).*$", "");
        s = s.trim();
        return s.isEmpty() ? title : s;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String body(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                .header("User-Agent", "PikachuMod/2 (private Minecraft mod)").GET().build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return res.statusCode() == 200 ? res.body() : null;
    }

    private static String synced(JsonObject o) {
        JsonElement e = o.get("syncedLyrics");
        if (e == null || e.isJsonNull()) return null;
        String s = e.getAsString();
        return s.isBlank() ? null : s;
    }

    private static String viaGet(String artist, String title, long sec) throws Exception {
        String url = "https://lrclib.net/api/get?artist_name=" + enc(artist) + "&track_name=" + enc(title)
                + (sec > 0 ? "&duration=" + sec : "");
        String b = body(url);
        if (b == null && sec > 0) b = body("https://lrclib.net/api/get?artist_name=" + enc(artist) + "&track_name=" + enc(title));
        if (b == null) return null;
        return synced(JsonParser.parseString(b).getAsJsonObject());
    }

    private static String viaSearch(String query, long sec) throws Exception {
        String b = body("https://lrclib.net/api/search?" + query);
        if (b == null) return null;
        JsonArray arr = JsonParser.parseString(b).getAsJsonArray();
        List<JsonObject> ok = new ArrayList<>();
        for (JsonElement e : arr) {
            JsonObject o = e.getAsJsonObject();
            if (synced(o) != null) ok.add(o);
        }
        if (ok.isEmpty()) return null;
        if (sec > 0) {
            ok.sort(Comparator.comparingDouble(o -> {
                JsonElement d = o.get("duration");
                return d == null || d.isJsonNull() ? 1e9 : Math.abs(d.getAsDouble() - sec);
            }));
            JsonElement d = ok.get(0).get("duration");
            if (d != null && !d.isJsonNull() && Math.abs(d.getAsDouble() - sec) > 8) return null; // falsches Lied
        }
        return synced(ok.get(0));
    }

    private static final Pattern TAG = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");

    /** Liest das LRC-Format: "[mm:ss.xx] Text". */
    static List<Line> parse(String lrc) {
        List<long[]> idx = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        for (String raw : lrc.split("\\r?\\n")) {
            Matcher m = TAG.matcher(raw);
            List<Long> times = new ArrayList<>();
            int last = 0;
            while (m.find()) {
                long min = Long.parseLong(m.group(1));
                long sec = Long.parseLong(m.group(2));
                long ms = 0;
                String f = m.group(3);
                if (f != null) {
                    ms = Long.parseLong(f);
                    ms = f.length() == 3 ? ms : f.length() == 2 ? ms * 10 : ms * 100;
                }
                times.add(min * 60000 + sec * 1000 + ms);
                last = m.end();
            }
            if (times.isEmpty()) continue;
            String text = raw.substring(last).replaceAll("<\\d+:\\d+(?:[.:]\\d+)?>", "").trim();
            for (long tm : times) {
                idx.add(new long[]{tm, texts.size()});
                texts.add(text);
            }
        }
        idx.sort(Comparator.comparingLong(a -> a[0]));
        List<Line> out = new ArrayList<>();
        for (int i = 0; i < idx.size(); i++) {
            String text = texts.get((int) idx.get(i)[1]);
            if (text.isEmpty()) continue;
            long next = i + 1 < idx.size() ? idx.get(i + 1)[0] : Long.MAX_VALUE;
            out.add(new Line(idx.get(i)[0], text, next));
        }
        return out;
    }

    public static String statusOf(Result r) {
        if (r == null) return "";
        return switch (r.state) {
            case LOADING -> "Searching lyrics ...";
            case READY -> "Lyrics found";
            case NONE -> "No synced lyrics found for this song";
        };
    }

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
