package de.texturemixer.music;

import de.texturemixer.MixerConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Liest unter Windows 10/11 aus, welcher Titel gerade spielt (Spotify, Browser, Apple Music ...).
 * Dazu läuft im Hintergrund ein kleines PowerShell-Skript, das die Windows-Mediensteuerung abfragt
 * (dieselbe Quelle wie das Lautstärke-Fenster von Windows). Kein Login und keine Spotify-ID nötig.
 */
public final class Media {
    private Media() {
    }

    /** Ein spielender (oder pausierter) Titel; posMs ist die Position zum Zeitpunkt stampMs. */
    public record Track(String app, boolean playing, String title, String artist, long posMs, long durMs, long stampMs) {
        public String key() {
            return (artist + "|" + title).toLowerCase(Locale.ROOT);
        }
    }

    public static final String[] SOURCES = {"Any player", "Spotify", "Browser", "Apple Music"};

    private static final String SCRIPT = String.join("\r\n",
            "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8",
            "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
            "$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
            "function Await($op, $type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $t.Wait(-1) | Out-Null; $t.Result }",
            "$mgrType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]",
            "$propType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]",
            "$streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime]",
            "$coverPath = '%COVER%'",
            "$script:lastCover = ''",
            "$mgr = Await ($mgrType::RequestAsync()) $mgrType",
            "while ($true) {",
            "  $anyPlaying = $false",
            "  try {",
            "    foreach ($s in $mgr.GetSessions()) {",
            "      $p = Await ($s.TryGetMediaPropertiesAsync()) $propType",
            "      $i = $s.GetPlaybackInfo()",
            "      $tl = $s.GetTimelineProperties()",
            "      $now = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()",
            "      $pos = [long]$tl.Position.TotalMilliseconds",
            "      $st = [string]$i.PlaybackStatus",
            "      $lu = $tl.LastUpdatedTime",
            "      if ($st -eq 'Playing' -and $lu.Year -gt 2000) { $pos = $pos + ($now - $lu.ToUnixTimeMilliseconds()) }",
            "      if ($st -eq 'Playing') { $anyPlaying = $true }",
            "      $end = [long]$tl.EndTime.TotalMilliseconds",
            "      $ck = $s.SourceAppUserModelId + '|' + $p.Title + '|' + $p.Artist",
            "      if ($st -eq 'Playing' -and $ck -ne $script:lastCover) {",
            "        $script:lastCover = $ck",
            "        try {",
            "          $ref = $p.Thumbnail",
            "          if ($ref -ne $null) {",
            "            $str = Await ($ref.OpenReadAsync()) $streamType",
            "            $net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($str)",
            "            $ms = New-Object System.IO.MemoryStream",
            "            $net.CopyTo($ms)",
            "            [System.IO.File]::WriteAllBytes($coverPath, $ms.ToArray())",
            "            Write-Output \"C`tnew\"",
            "          } else { Write-Output \"C`tnone\" }",
            "        } catch { Write-Output \"C`tnone\" }",
            "      }",
            "      $title = ([string]$p.Title) -replace \"[`t`r`n]\", ' '",
            "      $artist = ([string]$p.Artist) -replace \"[`t`r`n]\", ' '",
            "      Write-Output (\"S`t\" + $s.SourceAppUserModelId + \"`t\" + $st + \"`t\" + $title + \"`t\" + $artist + \"`t\" + $pos + \"`t\" + $end)",
            "    }",
            "  } catch { }",
            "  Write-Output 'E'",
            "  [Console]::Out.Flush()",
            "  if ($anyPlaying) { Start-Sleep -Milliseconds 500 } else { Start-Sleep -Milliseconds 1500 }",
            "}",
            "");

    private static volatile Track current;
    private static volatile String status = "Not started";
    private static volatile long lastWanted;
    private static Process process;
    private static volatile Thread reader;

    public static boolean supported() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    /** Wird jedes Mal aufgerufen, wenn das Modul oder sein Menü die Daten braucht; startet das Auslesen bei Bedarf. */
    public static void want() {
        lastWanted = System.currentTimeMillis();
        Thread r = reader;
        if (r != null && r.isAlive()) return; // läuft schon: kein Sperren pro Frame
        start();
    }

    private static synchronized void start() {
        if (!supported()) {
            status = "Only available on Windows";
            return;
        }
        if (reader != null && reader.isAlive()) return;
        reader = new Thread(Media::run, "pikachu-media");
        reader.setDaemon(true);
        reader.start();
    }

    public static Track current() {
        return current;
    }

    public static String status() {
        return status;
    }

    /** Position jetzt (läuft zwischen zwei Abfragen von selbst weiter). */
    public static long positionMs(Track t) {
        long p = t.posMs() + (t.playing() ? System.currentTimeMillis() - t.stampMs() : 0);
        if (t.durMs() > 0) p = Math.min(p, t.durMs());
        return Math.max(0, p);
    }

    private static boolean matches(String app, int source) {
        String a = app == null ? "" : app.toLowerCase(Locale.ROOT);
        return switch (source) {
            case 1 -> a.contains("spotify");
            case 2 -> a.contains("chrome") || a.contains("msedge") || a.contains("firefox") || a.contains("opera")
                    || a.contains("brave") || a.contains("vivaldi");
            case 3 -> a.contains("applemusic") || a.contains("apple");
            default -> true;
        };
    }

    private static void run() {
        try {
            Path script = FabricLoader.getInstance().getConfigDir().resolve("texturemixer-media.ps1");
            Files.writeString(script, SCRIPT.replace("%COVER%",
                    Cover.file().toString().replace("'", "''")), StandardCharsets.UTF_8);
            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass", "-File", script.toString());
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            Process p = pb.start();
            synchronized (Media.class) {
                process = p;
            }
            status = "Looking for a player ...";
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                List<String[]> batch = new ArrayList<>();
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.startsWith("C\t")) {
                        if (line.endsWith("new")) Cover.reload();
                        else Cover.clear();
                    } else if (line.startsWith("S\t")) {
                        String[] f = line.split("\t", -1);
                        if (f.length >= 7) batch.add(f);
                    } else if (line.equals("E")) {
                        publish(batch);
                        batch = new ArrayList<>();
                        if (System.currentTimeMillis() - lastWanted > 15000) break; // lange nicht gebraucht: beenden
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            status = "Could not read the player (PowerShell not available)";
        } finally {
            synchronized (Media.class) {
                if (process != null) process.destroy();
                process = null;
                reader = null;
            }
            current = null;
        }
    }

    private static void publish(List<String[]> sessions) {
        int source = MixerConfig.get().musicSource;
        Track best = null;
        long now = System.currentTimeMillis();
        for (String[] f : sessions) {
            if (!matches(f[1], source)) continue;
            String title = f[3].trim();
            if (title.isEmpty()) continue;
            boolean playing = f[2].equals("Playing");
            Track t = new Track(f[1], playing, title, f[4].trim(), parse(f[5]), parse(f[6]), now);
            if (best == null || (!best.playing() && playing)) best = t;
        }
        current = best;
        if (best == null) status = "No player found (start Spotify or a video)";
        else status = (best.playing() ? "Playing: " : "Paused: ") + (best.artist().isEmpty() ? "" : best.artist() + " - ") + best.title();
    }

    private static long parse(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
