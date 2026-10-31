package com.myspazapos.pos.service;

import com.myspazapos.pos.util.ApiClient;
import com.myspazapos.pos.util.Log;

import com.google.gson.JsonObject;

import javax.swing.Timer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Tells the Hub this till is alive, and how long it was not.
 *
 * <p>Without this the operator's only evidence a shop exists was a licence row. A till can be
 * switched off, flung offline, or sitting on a queue of sales it cannot send, and none of those
 * states were visible anywhere - which is exactly the moment someone should be ringing the shop.
 *
 * <p>The till reports its own outage on recovery. That is the only way to know: from the Hub's side,
 * silence is silence, and a powered-off till looks identical to a broken network.
 *
 * <p>Everything here is best-effort. A heartbeat that could interrupt trading would be a worse
 * problem than the one it solves, so nothing throws out of {@link #beat()}.
 */
public class TerminalHeartbeatService {

    private static final int INTERVAL_MS = 60_000;

    /** Written on first run so this install keeps one identity across restarts. */
    private static final Path ID_FILE =
            Paths.get(System.getProperty("user.home"), ".spazahub", "terminal-id");

    private final ApiClient api;
    private final SaleSyncService saleSync;

    private Timer timer;

    /** When the till last failed to reach the Hub, or null while it is healthy. */
    private volatile Instant offlineSince;

    public TerminalHeartbeatService(ApiClient api, SaleSyncService saleSync) {
        this.api = api;
        this.saleSync = saleSync;
    }

    public void start() {
        // One immediately, so the operator sees the till within seconds of it opening rather than a
        // minute later.
        beat();
        timer = new Timer(INTERVAL_MS, e -> beat());
        timer.start();
    }

    public void stop() {
        if (timer != null) {
            timer.stop();
        }
    }

    /**
     * Records that the till could not reach the Hub.
     *
     * <p>Called by the places that already discover this - a failed sync, a failed payment call -
     * so the outage is timed from the first failure rather than from the next successful beat.
     */
    public void noteUnreachable() {
        if (offlineSince == null) {
            offlineSince = Instant.now();
            Log.warn("Hub unreachable; timing the outage from now");
        }
    }

    /**
     * Sends one beat.
     *
     * <p>Reports the offline window when this is the first successful contact after a failure, and
     * only then - repeating it every minute would make one outage look like dozens.
     */
    public void beat() {
        Integer offlineSeconds = null;
        Instant failedAt = offlineSince;
        if (failedAt != null) {
            long seconds = Duration.between(failedAt, Instant.now()).getSeconds();
            // Under a few seconds is a blip, not an outage worth reporting.
            offlineSeconds = seconds >= 30 ? (int) Math.min(Integer.MAX_VALUE, seconds) : null;
        }

        JsonObject body = new JsonObject();
        body.addProperty("terminalId", terminalId());
        body.addProperty("appVersion", appVersion());
        body.addProperty("pendingQueue", safePendingCount());
        if (offlineSeconds != null) {
            body.addProperty("offlineSeconds", offlineSeconds);
        }

        try {
            api.post("/heartbeat", body, JsonObject.class);
            if (failedAt != null) {
                Log.info("Hub reachable again" + (offlineSeconds != null
                        ? " after " + offlineSeconds + "s offline" : ""));
                offlineSince = null;
            }
        } catch (Exception e) {
            // Not logged every minute: a shop offline for a day would fill its own log with one
            // repeating line, which is how a real error gets missed.
            if (failedAt == null) {
                offlineSince = Instant.now();
                Log.warn("Could not reach the Hub: " + e.getMessage());
            }
        }
    }

    private int safePendingCount() {
        try {
            return saleSync.pendingCount();
        } catch (Exception e) {
            return 0;
        }
    }

    private String appVersion() {
        String version = TerminalHeartbeatService.class.getPackage() == null
                ? null
                : TerminalHeartbeatService.class.getPackage().getImplementationVersion();
        if (version != null && !version.isBlank()) {
            return version;
        }
        try {
            Path jar = Paths.get(TerminalHeartbeatService.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            String name = jar.getFileName().toString();
            return name.endsWith(".jar") ? name.replace(".jar", "") : "dev";
        } catch (Exception e) {
            return "dev";
        }
    }

    /** Stable per install. Generated once and kept, so a rename does not look like a new till. */
    private String terminalId() {
        try {
            if (Files.exists(ID_FILE)) {
                String saved = new String(Files.readAllBytes(ID_FILE), StandardCharsets.UTF_8).trim();
                if (!saved.isEmpty()) {
                    return saved;
                }
            }
            String created = UUID.randomUUID().toString();
            Files.createDirectories(ID_FILE.getParent());
            Files.write(ID_FILE, created.getBytes(StandardCharsets.UTF_8));
            Log.info("Registered this till as terminal " + created);
            return created;
        } catch (IOException e) {
            // A till that cannot persist its id still trades; it just checks in under a temporary
            // identity that changes on restart.
            Log.warn("Could not persist the terminal id: " + e.getMessage());
            return "unstable-" + System.nanoTime();
        }
    }
}
