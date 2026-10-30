package com.myspazapos.pos.service;

import com.myspazapos.pos.util.ApiClient;
import com.myspazapos.pos.util.ApiHttpException;
import com.myspazapos.pos.util.SaleQueue;
import com.myspazapos.pos.dto.SaleOrderDTO;
import com.myspazapos.pos.dto.SaleOrderResponseDTO;

import java.io.IOException;
import java.util.List;

/**
 * Pushes sales that were rung up while the till was offline.
 *
 * <p>Every queued sale carries the idempotency key it was created with, so replaying the queue is
 * safe even when a previous attempt reached the server and only the reply was lost.
 */
public class SaleSyncService {

    private final ApiClient apiClient = ApiClient.getInstance();
    private boolean syncing;

    /**
     * Sends everything waiting in the queue, oldest first.
     *
     * @return how many sales reached the server on this pass
     */
    public synchronized int syncPending() {
        if (syncing) {
            return 0;
        }
        syncing = true;
        int synced = 0;
        try {
            List<SaleQueue.QueuedSale> queuedSales = SaleQueue.pending();
            if (queuedSales.isEmpty()) {
                return 0;
            }
            // A terminal that has been offline overnight may have no usable token at all; get one
            // before trying to push, otherwise every attempt fails before it reaches the network.
            if (apiClient.getToken() == null || apiClient.getToken().isEmpty()) {
                if (!apiClient.renewToken()) {
                    System.out.println("📴 No token yet - offline sales stay queued.");
                    return 0;
                }
            }
            for (SaleQueue.QueuedSale queued : queuedSales) {
                try {
                    SaleOrderResponseDTO result = apiClient.post(
                            "/sales", queued.sale(), SaleOrderResponseDTO.class);
                    // The server either stored it or recognised the key and returned the original.
                    SaleQueue.remove(queued.requestId());
                    synced++;
                    System.out.println("✅ Synced offline sale " + queued.requestId()
                            + (result != null && result.getId() != null ? " as order " + result.getId() : ""));
                } catch (ApiHttpException e) {
                    int status = e.getStatusCode();
                    if (status >= 500 || status == 401 || status == 403) {
                        // Server trouble or an auth problem: keep the sale and try again later.
                        System.out.println("⏳ Server could not take sale " + queued.requestId()
                                + " yet (HTTP " + status + ")");
                        break;
                    }
                    // A business refusal cannot be fixed by retrying: park it for the owner.
                    SaleQueue.markRejected(queued, e.getMessage());
                } catch (IOException e) {
                    // Still offline - stop here so the queue keeps its order.
                    System.out.println("📴 Still offline: " + e.getMessage());
                    break;
                } catch (RuntimeException e) {
                    // Never let one bad record kill the sync loop.
                    System.out.println("⚠️ Skipping queued sale " + queued.requestId() + ": " + e.getMessage());
                    break;
                }
            }
        } finally {
            syncing = false;
        }
        return synced;
    }

    public int pendingCount() {
        return SaleQueue.count();
    }

    /** Queues a sale locally. Used when the server cannot be reached during checkout. */
    public void queue(SaleOrderDTO sale) throws IOException {
        SaleQueue.enqueue(sale);
    }
}
