package com.arcane.additions;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Checks for a newer version of this mod when the game starts. A newer jar is downloaded in the background, checked
 * against the sha256 of the manifest, and swapped in when the game closes (the running jar is locked on Windows).
 * Settings are in config/arcane_additions_update.properties (enabled, manifest).
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public final class SelfUpdater {
    private static final Logger LOG = LoggerFactory.getLogger("ArcaneAdditions/Update");
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9._-]+\\.jar");
    private static final String DEFAULT_MANIFEST =
            "https://github.com/sharkfin13/arcane-additions/releases/download/private-latest/update.json";
    private static volatile String pendingVersion = null;
    private static volatile boolean hookSet = false;
    /** Shown on the title screen; null while the updater does nothing. */
    static volatile String status = null;

    private SelfUpdater() {}

    public static void start() {
        try {
            if (!FMLLoader.isProduction()) return; // not inside a development environment
            Path cfg = FMLPaths.CONFIGDIR.get().resolve("arcane_additions_update.properties");
            Properties props = new Properties();
            if (Files.exists(cfg)) {
                try (InputStream in = Files.newInputStream(cfg)) {
                    props.load(in);
                }
            } else {
                props.setProperty("enabled", "true");
                props.setProperty("manifest", DEFAULT_MANIFEST);
                try (var out = Files.newOutputStream(cfg)) {
                    props.store(out, "Arcane Additions self update. enabled=false turns it off. manifest is an https address of an update.json.");
                }
            }
            if (!"true".equalsIgnoreCase(props.getProperty("enabled", "true"))) return;
            String manifest = props.getProperty("manifest", DEFAULT_MANIFEST).trim();
            if (!manifest.startsWith("https://")) return;
            status = "Arcane Additions: 更新を確認中...";
            Thread t = new Thread(() -> check(manifest), "ArcaneAdditions-update");
            t.setDaemon(true);
            t.start();
        } catch (Throwable e) {
            LOG.warn("Update check could not start: {}", e.toString());
        }
    }

    private static void check(String manifestUrl) {
        try {
            Path current = ModList.get().getModFileById(ArcaneAdditions.MODID).getFile().getFilePath();
            if (!current.getFileName().toString().endsWith(".jar")) return;
            String have = ModList.get().getModContainerById(ArcaneAdditions.MODID).orElseThrow().getModInfo().getVersion().toString();
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(manifestUrl)).timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() != 200) {
                LOG.info("No update manifest (HTTP {}).", res.statusCode());
                status = "Arcane Additions: 更新を確認できませんでした";
                return;
            }
            JsonObject m = JsonParser.parseString(res.body()).getAsJsonObject();
            String version = m.get("version").getAsString();
            String file = m.get("file").getAsString();
            String url = m.get("url").getAsString();
            String sha = m.get("sha256").getAsString().toLowerCase();
            if (!SAFE_NAME.matcher(file).matches() || !url.startsWith("https://") || !sha.matches("[0-9a-f]{64}")) {
                LOG.warn("The update manifest has an unsafe or broken entry; ignored.");
                return;
            }
            if (compare(version, have) <= 0) {
                LOG.info("Arcane Additions {} is up to date.", have);
                status = "Arcane Additions " + have + " は最新です";
                return;
            }
            Path dir = FMLPaths.CONFIGDIR.get().resolve("arcane_additions_update");
            Files.createDirectories(dir);
            Path ready = dir.resolve(file + ".new");
            if (!Files.exists(ready) || !sha.equals(sha256(ready))) {
                Path part = dir.resolve(file + ".part");
                HttpResponse<Path> dl = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(5)).GET().build(),
                        HttpResponse.BodyHandlers.ofFile(part));
                if (dl.statusCode() != 200 || !sha.equals(sha256(part))) {
                    Files.deleteIfExists(part);
                    LOG.warn("The downloaded update did not match; discarded.");
                    status = "Arcane Additions: 更新のダウンロードに失敗しました";
                    return;
                }
                Files.move(part, ready, StandardCopyOption.REPLACE_EXISTING);
            }
            Path mods = current.toAbsolutePath().getParent();
            schedule(current.toAbsolutePath(), ready.toAbsolutePath(), mods.resolve(file));
            pendingVersion = version;
            status = "Arcane Additions " + version + " を用意しました。ゲームを終了すると入れ替わります";
            LOG.info("Arcane Additions {} is ready. It will replace {} when the game closes.", version, have);
        } catch (Throwable e) {
            LOG.warn("Update check failed: {}", e.toString());
            status = "Arcane Additions: 更新を確認できませんでした";
        }
    }

    private static synchronized void schedule(Path old, Path fresh, Path dest) {
        if (hookSet) return;
        hookSet = true;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
                Path script = fresh.resolveSibling(win ? "apply.bat" : "apply.sh");
                String o = old.toString(), n = fresh.toString(), d = dest.toString();
                boolean same = old.equals(dest);
                String body;
                if (win) {
                    StringBuilder sb = new StringBuilder();
                    sb.append("@echo off\r\nset /a c=0\r\n:retry\r\nping -n 3 127.0.0.1 >nul\r\n");
                    sb.append("if exist \"").append(n).append("\" move /y \"").append(n).append("\" \"").append(d).append("\" >nul 2>nul\r\n");
                    if (!same) sb.append("if exist \"").append(o).append("\" del /f /q \"").append(o).append("\" >nul 2>nul\r\n");
                    sb.append("set pending=0\r\nif exist \"").append(n).append("\" set pending=1\r\n");
                    if (!same) sb.append("if exist \"").append(o).append("\" set pending=1\r\n");
                    sb.append("if %pending%==0 goto done\r\nset /a c+=1\r\nif %c% LSS 120 goto retry\r\n:done\r\ndel \"%~f0\"\r\n");
                    body = sb.toString();
                } else {
                    body = "#!/bin/sh\nsleep 3\n" + (same ? "" : "rm -f '" + o + "'\n") + "mv -f '" + n + "' '" + d + "'\nrm -- \"$0\"\n";
                }
                Files.writeString(script, body, StandardCharsets.UTF_8);
                ProcessBuilder pb = win
                        ? new ProcessBuilder("cmd", "/c", "start", "\"\"", "/min", "cmd", "/c", script.toString())
                        : new ProcessBuilder("sh", script.toString());
                pb.redirectErrorStream(true);
                pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
                pb.start();
            } catch (Throwable ignored) {
                // the new jar stays in config/arcane_additions_update and is tried again at the next start
            }
        }, "ArcaneAdditions-apply"));
    }

    private static String sha256(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(p)) {
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) md.update(buf, 0, r);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    /** Compares dotted version numbers; letters and suffixes after a dash are ignored. */
    static int compare(String a, String b) {
        int[] x = nums(a), y = nums(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    private static int[] nums(String v) {
        String core = v.split("[-+]")[0];
        String[] parts = core.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException e) {
                out[i] = 0;
            }
        }
        return out;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        String v = pendingVersion;
        if (v != null && event.getEntity() instanceof ServerPlayer p && (p.server.isSingleplayer() || p.hasPermissions(2))) {
            p.sendSystemMessage(Component.literal("[Arcane Additions] 新しいバージョン " + v + " を用意しました。ゲームを終了すると自動で入れ替わります。"));
        }
    }
}
