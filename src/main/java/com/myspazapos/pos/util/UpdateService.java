package com.myspazapos.pos.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Keeps the till current without ever interrupting a trade.
 *
 * <p>The rule this class exists to enforce: an update may download whenever, but it may only be
 * <em>installed</em> when nobody is mid-sale. A till that restarts itself between a customer's cash
 * and their receipt is worse than a till running last month's build.
 *
 * <p>So downloading and installing are separate. The download happens quietly in the background and
 * is verified against the hash in the manifest; the file waits until the operator closes the till,
 * at which point the pending sales queue has already been flushed and the swap is safe.
 *
 * <p>The one exception is a build the server says is too old to talk to it ({@code minSupported}).
 * That is a genuine trading failure - every sale would be rejected - so it is surfaced as such
 * rather than hidden behind a dismissal.
 */
public final class UpdateService {

    /** Directory the verified downloads wait in. */
    private static final Path STAGE_DIR =
            Paths.get(System.getProperty("user.home"), ".spazahub", "updates");

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    /** Stateless, so a caller can make one wherever it needs to, including off the UI thread. */
    public UpdateService() {
    }

    /** What the server says is available. */
    public record UpdateInfo(String version, String url, String sha256, String notes,
            boolean mandatory, String minSupported) {

        /** True when this build can no longer trade against the server. */
        public boolean blocking(String currentVersion) {
            return minSupported != null && !minSupported.isBlank()
                    && compare(currentVersion, minSupported) < 0;
        }
    }

    /** A downloaded, hash-checked file waiting for approval. */
    public record Staged(UpdateInfo info, Path jar) {
    }

    // ------------------------------------------------------------------ settings

    public static boolean autoDownloadEnabled() {
        return AppConfig.getBool("update.autoDownload", true);
    }

    public static void setAutoDownload(boolean enabled) throws IOException {
        AppConfig.setBool("update.autoDownload", enabled);
    }

    public static boolean autoInstallEnabled() {
        // Off by default, and deliberately so: installing is a decision for the person at the till.
        return AppConfig.getBool("update.autoInstall", false);
    }

    public static void setAutoInstall(boolean enabled) throws IOException {
        AppConfig.setBool("update.autoInstall", enabled);
    }

    public static String manifestUrl() {
        return AppConfig.get("update.manifest.url", null);
    }

    public static void setManifestUrl(String url) throws IOException {
        AppConfig.set("update.manifest.url", url);
    }

    /** The version this build reports. Prefers the jar manifest, falls back to the pom version. */
    public static String currentVersion() {
        Package pkg = UpdateService.class.getPackage();
        String version = pkg == null ? null : pkg.getImplementationVersion();
        return version == null || version.isBlank() ? "dev" : version;
    }

    // ------------------------------------------------------------------ check

    /**
     * Asks the server what is available.
     *
     * @return empty when the till is current, the feature is unconfigured, or the server cannot be
     *     reached - an update check must never surface as an error the shop has to deal with
     */
    public Optional<UpdateInfo> check() {
        String url = manifestUrl();
        if (url == null) {
            return Optional.empty();
        }
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                Log.warn("Update check returned HTTP " + response.statusCode());
                return Optional.empty();
            }

            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            UpdateInfo info = new UpdateInfo(
                    text(json, "version"),
                    text(json, "url"),
                    text(json, "sha256"),
                    text(json, "notes"),
                    json.has("mandatory") && json.get("mandatory").getAsBoolean(),
                    text(json, "minSupported"));

            if (info.version() == null || compare(currentVersion(), info.version()) >= 0) {
                return Optional.empty();
            }
            return Optional.of(info);
        } catch (Exception e) {
            Log.warn("Could not check for updates: " + e.getMessage());
            return Optional.empty();
        }
    }

    // ------------------------------------------------------------------ download

    /**
     * Downloads and verifies an update, then leaves it staged.
     *
     * <p>A file whose hash does not match the manifest is deleted rather than kept: half a download
     * or a tampered payload must never become the thing that replaces the till.
     */
    public Optional<Path> download(UpdateInfo info) {
        if (info.url() == null || info.sha256() == null || info.version() == null) {
            Log.warn("Update manifest is incomplete; not downloading");
            return Optional.empty();
        }
        Path target = STAGE_DIR.resolve("MySpazaPOS-" + info.version() + ".jar");
        try {
            Files.createDirectories(STAGE_DIR);
            Path partial = target.resolveSibling(target.getFileName() + ".part");

            HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(info.url()))
                    .timeout(Duration.ofMinutes(10))
                    .GET()
                    .build();
            HttpResponse<InputStream> response = client.send(request,
                    HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                Log.warn("Update download returned HTTP " + response.statusCode());
                return Optional.empty();
            }
            try (InputStream in = response.body()) {
                Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING);
            }

            String actual = sha256(partial);
            if (!actual.equalsIgnoreCase(info.sha256())) {
                Files.deleteIfExists(partial);
                Log.warn("Downloaded update failed its checksum and was discarded");
                return Optional.empty();
            }
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
            writeSidecar(info, target);
            Log.info("Update " + info.version() + " downloaded and verified");
            return Optional.of(target);
        } catch (Exception e) {
            Log.warn("Could not download the update: " + e.getMessage());
            return Optional.empty();
        }
    }

    /** The verified download waiting to be installed, if there is one. */
    public Optional<Staged> staged() {
        if (!Files.isDirectory(STAGE_DIR)) {
            return Optional.empty();
        }
        try (var stream = Files.list(STAGE_DIR)) {
            Path sidecar = stream.filter(p -> p.toString().endsWith(".json")).findFirst().orElse(null);
            if (sidecar == null) {
                return Optional.empty();
            }
            JsonObject json = JsonParser.parseString(Files.readString(sidecar)).getAsJsonObject();
            Path jar = STAGE_DIR.resolve(text(json, "file"));
            if (!Files.exists(jar)) {
                return Optional.empty();
            }
            UpdateInfo info = new UpdateInfo(
                    text(json, "version"), text(json, "url"), text(json, "sha256"),
                    text(json, "notes"),
                    json.has("mandatory") && json.get("mandatory").getAsBoolean(),
                    text(json, "minSupported"));
            if (compare(currentVersion(), info.version()) >= 0) {
                return Optional.empty();
            }
            return Optional.of(new Staged(info, jar));
        } catch (Exception e) {
            Log.warn("Could not read a staged update: " + e.getMessage());
            return Optional.empty();
        }
    }

    /** Throws a staged update away, so it is offered again next time rather than nagging. */
    public void discardStaged() {
        try (var stream = Files.list(STAGE_DIR)) {
            for (Path path : stream.toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException e) {
            Log.warn("Could not clear staged updates: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ install

    /**
     * Swaps the running jar for the staged one and restarts the till.
     *
     * <p>Never called while a sale is waiting. The caller is expected to have flushed the queue
     * first; this method refuses on its own as a second line of defence, because an update that
     * loses a sale would be a data-loss bug dressed up as maintenance.
     *
     * <p>The new jar is written beside the current one under its own version name rather than
     * overwriting it. A running jar is held open by the JVM on Windows, and overwriting the file the
     * process is executing from is how a till ends up not starting at all.
     */
    public boolean installAndRestart() {
        Optional<Staged> maybe = staged();
        if (maybe.isEmpty()) {
            Log.warn("No staged update to install");
            return false;
        }
        Staged update = maybe.get();

        if (SaleQueue.count() > 0) {
            Log.warn("Refusing to install an update with sales still waiting to sync");
            return false;
        }

        try {
            Path current = currentJar();
            if (current == null) {
                Log.warn("Cannot locate the running jar; update not installed");
                return false;
            }
            Path target = current.resolveSibling(
                    "MySpazaPOS-" + update.info().version() + ".jar");
            Files.copy(update.jar(), target, StandardCopyOption.REPLACE_EXISTING);

            String java = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
            new ProcessBuilder(java, "-jar", target.toString())
                    .inheritIO()
                    .start();

            Log.info("Installed " + update.info().version() + " and restarted the till");
            discardStaged();
            System.exit(0);
            return true;
        } catch (Exception e) {
            Log.error("Could not install the update", e);
            return false;
        }
    }

    /** The jar this process is running from, or null when started from a class directory. */
    private static Path currentJar() {
        try {
            Path path = Paths.get(UpdateService.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            return Files.isRegularFile(path) ? path : null;
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void writeSidecar(UpdateInfo info, Path jar) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("version", info.version());
        json.addProperty("url", info.url());
        json.addProperty("sha256", info.sha256());
        json.addProperty("notes", info.notes());
        json.addProperty("mandatory", info.mandatory());
        json.addProperty("minSupported", info.minSupported());
        json.addProperty("file", jar.getFileName().toString());
        Files.writeString(jar.resolveSibling(jar.getFileName() + ".json"), json.toString());
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /**
     * Compares two versions segment by segment.
     *
     * <p>Lexical comparison would call 1.10.0 older than 1.9.0, and a till that refuses to update
     * because of a string comparison is a support call nobody can diagnose over the phone.
     */
    static int compare(String left, String right) {
        if (left == null) {
            return -1;
        }
        if (right == null) {
            return 1;
        }
        String[] a = left.split("[.\\-+]");
        String[] b = right.split("[.\\-+]");
        int length = Math.max(a.length, b.length);
        for (int i = 0; i < length; i++) {
            int x = i < a.length ? numeric(a[i]) : 0;
            int y = i < b.length ? numeric(b[i]) : 0;
            if (x != y) {
                return Integer.compare(x, y);
            }
        }
        return 0;
    }

    private static int numeric(String segment) {
        try {
            return Integer.parseInt(segment.trim());
        } catch (NumberFormatException e) {
            // A qualifier such as "SNAPSHOT" or "rc1" sorts before the number it follows.
            return 0;
        }
    }

    private static String text(JsonObject json, String key) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsString() : null;
    }
}
