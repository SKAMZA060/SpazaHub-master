package com.myspazapos.pos.util;

import com.myspazapos.pos.dto.SaleItemDTO;
import com.myspazapos.pos.dto.SaleOrderDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The offline queue is the till's memory when the internet is down.
 *
 * <p>Two properties matter and nothing else does: a queued sale survives a restart, and queueing the
 * same sale twice does not produce two sales. The second is the seed of a much larger rule - when a
 * wholesale credit sale is added, the debtor's ledger entry has to be keyed by this same
 * {@code requestId}, or a retry after a dropped connection posts the invoice twice and the customer
 * is chased for money they do not owe.
 *
 * <p>Runs against a forked JVM whose {@code user.home} is under {@code target/}, set by the surefire
 * {@code argLine} in the pom. The queue resolves its folder once, at class load, so the isolation
 * has to be at JVM level.
 */
class SaleQueueTest {

    private static final Path PENDING = AppHome.resolve("pending-sales");
    private static final Path REJECTED = AppHome.resolve("rejected-sales");

    @BeforeEach
    void cleanSlate() throws IOException {
        deleteTree(PENDING);
        deleteTree(REJECTED);
    }

    @AfterEach
    void leaveNothingBehind() throws IOException {
        deleteTree(PENDING);
        deleteTree(REJECTED);
    }

    private static void deleteTree(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // A failed cleanup must not fail the assertion that follows it.
                }
            });
        }
    }

    private static SaleOrderDTO sale(String requestId, String total) {
        SaleItemDTO line = new SaleItemDTO(7L, "Cola 330ml", 2, new BigDecimal("12.50"), "6007770001112");
        SaleOrderDTO sale = new SaleOrderDTO(null, new BigDecimal(total), "Cash", 3L,
                "2026-11-20T09:15:00", List.of(line));
        sale.setRequestId(requestId);
        return sale;
    }

    @Test
    @DisplayName("a queued sale comes back with its own idempotency key")
    void aQueuedSaleComesBackWithItsKey() throws IOException {
        SaleQueue.enqueue(sale("req-abc", "25.00"));

        List<SaleQueue.QueuedSale> pending = SaleQueue.pending();

        assertEquals(1, pending.size());
        assertEquals("req-abc", pending.get(0).requestId());
        assertEquals("25.00", pending.get(0).sale().getTotalAmount().toPlainString());
        assertEquals(1, pending.get(0).sale().getItems().size());
        assertTrue(Files.exists(pending.get(0).file()), "the queued sale is on disk, not in memory");
    }

    @Test
    @DisplayName("queueing the same sale twice leaves one entry, not two")
    void queueingTheSameKeyTwiceIsIdempotent() throws IOException {
        SaleQueue.enqueue(sale("req-dup", "25.00"));
        SaleQueue.enqueue(sale("req-dup", "25.00"));

        assertEquals(1, SaleQueue.count());
        assertEquals(1, SaleQueue.pending().size());
    }

    @Test
    @DisplayName("a sale with no idempotency key is refused at the door")
    void aSaleWithoutAKeyIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> SaleQueue.enqueue(sale(null, "25.00")));
        assertThrows(IllegalArgumentException.class, () -> SaleQueue.enqueue(sale("  ", "25.00")));
        assertThrows(IllegalArgumentException.class, () -> SaleQueue.enqueue(null));
        assertEquals(0, SaleQueue.count());
    }

    @Test
    @DisplayName("different sales are kept in the order they were taken")
    void pendingIsOldestFirst() throws IOException {
        SaleQueue.enqueue(sale("req-001", "10.00"));
        SaleQueue.enqueue(sale("req-002", "20.00"));
        SaleQueue.enqueue(sale("req-003", "30.00"));

        List<String> order = SaleQueue.pending().stream().map(SaleQueue.QueuedSale::requestId).toList();

        assertEquals(List.of("req-001", "req-002", "req-003"), order);
    }

    @Test
    @DisplayName("a synced sale is removed and stops counting")
    void removingASyncedSaleClearsIt() throws IOException {
        SaleQueue.enqueue(sale("req-gone", "25.00"));
        assertEquals(1, SaleQueue.count());

        SaleQueue.remove("req-gone");

        assertEquals(0, SaleQueue.count());
        assertTrue(SaleQueue.pending().isEmpty());
    }

    @Test
    @DisplayName("removing a key that is not queued is harmless")
    void removingAnUnknownKeyIsHarmless() {
        SaleQueue.remove("never-existed");
        assertEquals(0, SaleQueue.count());
    }

    /**
     * A refused sale is parked, not dropped. The customer was served and the shop still needs the
     * record, or the till's day will not reconcile against the Hub's.
     */
    @Test
    @DisplayName("a sale the server refused is parked with the reason, not deleted")
    void aRejectedSaleIsParkedWithItsReason() throws IOException {
        SaleQueue.enqueue(sale("req-bad", "25.00"));
        SaleQueue.QueuedSale queued = SaleQueue.pending().get(0);

        SaleQueue.markRejected(queued, "Insufficient stock for Cola 330ml");

        assertTrue(SaleQueue.pending().isEmpty(), "it must leave the pending queue");
        assertTrue(Files.exists(REJECTED.resolve("req-bad.json")));
        String reason = Files.readString(REJECTED.resolve("req-bad.reason.txt"));
        assertTrue(reason.contains("Insufficient stock"));
    }

    @Test
    @DisplayName("an unreadable file in the queue is skipped rather than blocking the rest")
    void anUnreadableFileDoesNotBlockTheQueue() throws IOException {
        SaleQueue.enqueue(sale("req-good", "25.00"));
        Files.createDirectories(PENDING);
        Files.writeString(PENDING.resolve("req-corrupt.json"), "{ this is not json");

        List<SaleQueue.QueuedSale> pending = SaleQueue.pending();

        assertEquals(1, pending.size(), "the good sale still comes through");
        assertEquals("req-good", pending.get(0).requestId());
        assertFalse(pending.stream().anyMatch(q -> q.requestId().equals("req-corrupt")));
    }
}
