package com.myspazapos.pos.util;

import com.google.gson.Gson;
import com.myspazapos.pos.dto.SaleOrderDTO;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Sales taken while the server could not be reached, kept on disk until they can be sent.
 *
 * <p>One file per sale, named after the client's idempotency key. If a sync reaches the server but
 * the reply is lost, the next attempt sends the same key and the server returns the original sale
 * instead of charging the customer twice - so a queued sale can be retried as often as needed.
 *
 * <p>Files are written to a temporary name and then moved into place, so a power cut mid-write
 * cannot leave half a JSON document that could never be parsed or deleted.
 */
public class SaleQueue {

    private static final Path BASE = Paths.get(System.getProperty("user.home"), ".spazahub");
    private static final Path PENDING_DIR = BASE.resolve("pending-sales");
    private static final Path REJECTED_DIR = BASE.resolve("rejected-sales");
    private static final Gson GSON = new Gson();

    private SaleQueue() {
    }

    /** A sale waiting to reach the server, together with the file that holds it. */
    public record QueuedSale(String requestId, SaleOrderDTO sale, Path file) {
    }

    public static void enqueue(SaleOrderDTO sale) throws IOException {
        if (sale == null || sale.getRequestId() == null || sale.getRequestId().isBlank()) {
            throw new IllegalArgumentException("A queued sale must carry its idempotency key");
        }
        Files.createDirectories(PENDING_DIR);
        String name = sale.getRequestId();
        Path target = PENDING_DIR.resolve(name + ".json");
        Path temp = PENDING_DIR.resolve(name + ".tmp");
        Files.writeString(temp, GSON.toJson(sale), StandardCharsets.UTF_8);
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public static List<QueuedSale> pending() {
        List<QueuedSale> queued = new ArrayList<>();
        if (!Files.isDirectory(PENDING_DIR)) {
            return queued;
        }
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(PENDING_DIR, "*.json")) {
            for (Path file : stream) {
                files.add(file);
            }
        } catch (IOException e) {
            System.out.println("⚠️ Could not list queued sales: " + e.getMessage());
            return queued;
        }
        // Oldest first, so the books are written in the order the shop actually traded.
        files.sort(Comparator.comparing(path -> path.getFileName().toString()));

        for (Path file : files) {
            try {
                String json = Files.readString(file, StandardCharsets.UTF_8);
                SaleOrderDTO sale = GSON.fromJson(json, SaleOrderDTO.class);
                if (sale == null || sale.getItems() == null || sale.getItems().isEmpty()) {
                    System.out.println("⚠️ Skipping unreadable queued sale " + file.getFileName());
                    continue;
                }
                String requestId = sale.getRequestId();
                if (requestId == null || requestId.isBlank()) {
                    requestId = file.getFileName().toString().replace(".json", "");
                    sale.setRequestId(requestId);
                }
                queued.add(new QueuedSale(requestId, sale, file));
            } catch (Exception e) {
                System.out.println("⚠️ Skipping unreadable queued sale " + file.getFileName()
                        + ": " + e.getMessage());
            }
        }
        return queued;
    }

    public static void remove(String requestId) {
        try {
            Files.deleteIfExists(PENDING_DIR.resolve(requestId + ".json"));
        } catch (IOException e) {
            System.out.println("⚠️ Could not delete synced sale " + requestId + ": " + e.getMessage());
        }
    }

    /**
     * Parks a sale the server refused for a business reason (unknown product, no stock left).
     *
     * <p>Retrying cannot fix these, so they are moved aside rather than blocking the queue - and
     * kept, because the customer was served and the shop still needs to know about it.
     */
    public static void markRejected(QueuedSale queued, String reason) {
        try {
            Files.createDirectories(REJECTED_DIR);
            Path target = REJECTED_DIR.resolve(queued.requestId() + ".json");
            Files.move(queued.file(), target, StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(REJECTED_DIR.resolve(queued.requestId() + ".reason.txt"),
                    reason == null ? "" : reason, StandardCharsets.UTF_8);
            System.out.println("⚠️ Sale " + queued.requestId() + " was rejected by the server: " + reason);
        } catch (IOException e) {
            System.out.println("⚠️ Could not park rejected sale " + queued.requestId() + ": " + e.getMessage());
        }
    }

    public static int count() {
        if (!Files.isDirectory(PENDING_DIR)) {
            return 0;
        }
        int count = 0;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(PENDING_DIR, "*.json")) {
            for (Path ignored : stream) {
                count++;
            }
        } catch (IOException e) {
            return 0;
        }
        return count;
    }
}
