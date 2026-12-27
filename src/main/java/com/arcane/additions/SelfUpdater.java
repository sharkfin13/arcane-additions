package com.arcane.additions;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.ModList;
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
import java.util.zip.ZipFile;

/**
 * Checks for a newer version when the game starts. The title screen then asks whether to update; the new jar is
 * downloaded next to the old one and {@link Swap}, a separate process, exchanges them after the game has closed.
 * Settings are in config/arcane_additions_update.properties (enabled, manifest).
 */
public final class SelfUpdater {
    private static final Logger LOG = LoggerFactory.getLogger("ArcaneAdditions/Update");
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9._-]+\\.jar");
    private static final String DEFAULT_MANIFEST =
            "https://github.com/sharkfin13/arcane-additions/releases/download/private-latest/update.json";

    record Release(String version, String file, String url, String sha256) {}

    static volatile Release found = null;
    static volatile String current = "";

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
            Thread t = new Thread(() -> check(manifest), "ArcaneAdditions-update");
            t.setDaemon(true);
            t.start();
        } catch (Throwable e) {
            LOG.warn("Update check could not start: {}", e.toString());
        }
    }

    private static void check(String manifestUrl) {
        try {
            String have = ModList.get().getModContainerById(ArcaneAdditions.MODID).orElseThrow().getModInfo().getVersion().toString();
            HttpResponse<String> res = client().send(HttpRequest.newBuilder(URI.create(manifestUrl)).timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() != 200) {
                LOG.info("No update manifest (HTTP {}).", res.statusCode());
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
                return;
            }
            current = have;
            found = new Release(version, file, url, sha);
            LOG.info("Arcane Additions {} is available (now {}).", version, have);
        } catch (Throwable e) {
            LOG.warn("Update check failed: {}", e.toString());
        }
    }

    private static HttpClient client() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
    }

    /** Downloads the release and starts the helper that swaps the jars once the game has closed. */
    static void install(Release release) throws Exception {
        Path old = ModList.get().getModFileById(ArcaneAdditions.MODID).getFile().getFilePath().toAbsolutePath();
        if (!Files.isRegularFile(old) || !old.toString().endsWith(".jar")) throw new IllegalStateException("not started from a jar");
        // a name that does not end in .jar, so the game never loads it before the swap
        Path download = old.resolveSibling(release.file() + ".download");
        HttpResponse<Path> dl = client().send(HttpRequest.newBuilder(URI.create(release.url())).timeout(Duration.ofMinutes(5)).GET().build(),
                HttpResponse.BodyHandlers.ofFile(download));
        boolean ok = dl.statusCode() == 200 && release.sha256().equals(sha256(download));
        if (ok) {
            try (ZipFile zip = new ZipFile(download.toFile())) {
                ok = zip.getEntry("META-INF/mods.toml") != null;
            }
        }
        if (!ok) {
            Files.deleteIfExists(download);
            throw new IllegalStateException("the downloaded file did not match");
        }
        Path helper = Files.createTempFile("arcane-updater", ".jar");
        Files.copy(download, helper, StandardCopyOption.REPLACE_EXISTING);
        String java = ProcessHandle.current().info().command()
                .orElse(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        new ProcessBuilder(java, "-cp", helper.toString(), Swap.class.getName(),
                String.valueOf(ProcessHandle.current().pid()), old.toString(), download.toString(),
                old.resolveSibling(release.file()).toString())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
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
}
