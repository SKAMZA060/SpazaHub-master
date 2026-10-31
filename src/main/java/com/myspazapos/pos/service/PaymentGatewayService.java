package com.myspazapos.pos.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.myspazapos.pos.util.ApiClient;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Talks to the Hub's payment endpoints.
 *
 * <p>The till never holds a gateway key: it asks Hub to start a payment and receives a string to
 * render as a QR code. Hub is the only party that knows the merchant's credential, which is also why
 * this class has no field for a secret.
 *
 * <p>Every call blocks; call them off the event-dispatch thread.
 */
public class PaymentGatewayService {

    /** Which client is asking. The server uses it to decide what a provider may do here. */
    public static final String CHANNEL_DESKTOP = "DESKTOP";

    private final ApiClient api;

    public PaymentGatewayService() {
        this.api = ApiClient.getInstance();
    }

    /**
     * How a gateway should be written for a person, rather than its storage id.
     *
     * <p>Kept identical to the Android client so the same shop reads the same way on both tills.
     */
    public static String displayName(String providerId) {
        if (providerId == null) {
            return "";
        }
        switch (providerId.toLowerCase()) {
            case "ikhokha":
                return "iKhokha";
            case "snapscan":
                return "SnapScan";
            case "zapper":
                return "Zapper";
            case "ozow":
                return "Ozow";
            case "peach":
                return "Peach Payments";
            case "yoco":
                return "Yoco";
            default:
                return providerId;
        }
    }

    /** What this shop can do right now, so the UI never offers a button that cannot work. */
    public Capabilities capabilities() throws IOException {
        return api.get("/payments/capabilities?channel=" + CHANNEL_DESKTOP, Capabilities.class);
    }

    /**
     * Starts a payment for an already-recorded sale.
     *
     * @param saleRequestId the idempotency key the sale was recorded with
     * @param provider gateway id chosen by the merchant in their settings
     */
    public Intent createIntent(String saleRequestId, String provider) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("saleRequestId", saleRequestId);
        body.addProperty("provider", provider);
        body.addProperty("channel", CHANNEL_DESKTOP);
        body.addProperty("clientIntentId", UUID.randomUUID().toString());
        return api.post("/payments/intents", body, Intent.class);
    }

    /** Current state of an intent. Terminal states never change once reached. */
    public Intent status(long intentId) throws IOException {
        return api.get("/payments/intents/" + intentId, Intent.class);
    }

    public void cancel(long intentId) throws IOException {
        api.postVoid("/payments/intents/" + intentId + "/cancel", new JsonObject());
    }

    // ------------------------------------------------------------------ payloads

    /** Mirrors {@code PaymentDtos.Capabilities}. */
    public static class Capabilities {
        public boolean mfaEnabled;
        public boolean integratedPaymentsAvailable;
        public boolean recordedCheckoutOnly;
        public String reason;
        public String preferredProvider;
        public JsonArray providers;

        /** True when no gateway can be used and the operator must record what they took. */
        public boolean isRecordedOnly() {
            return recordedCheckoutOnly || !integratedPaymentsAvailable;
        }
    }

    /** Mirrors {@code PaymentDtos.IntentView}. */
    public static class Intent {
        public long id;
        public String status;
        public String provider;
        public String mode;
        public long amountCents;
        public String currency;
        /** The string to render as a QR code. Null when this channel may not use the provider. */
        public String qrPayload;
        public String checkoutUrl;
        public String expiresAt;
        public String failureReason;

        /**
         * Whether the gateway signed this payment's code.
         *
         * <p>False means the code was built from a SnapCode alone: the amount is carried but
         * nothing vouches for it and no callback will arrive. Defaults to true so an older server
         * that never sends the field is treated as signed, which is what it would have been.
         */
        public boolean qrSigned = true;

        /** True when the cashier has to check the customer's phone before this can be settled. */
        public boolean requiresManualConfirmation() {
            return !qrSigned && !isTerminal();
        }

        public boolean isPaid() {
            return "PAID".equals(status);
        }

        /** True once nothing further can happen, so polling should stop. */
        public boolean isTerminal() {
            return isPaid() || "FAILED".equals(status)
                    || "EXPIRED".equals(status) || "CANCELLED".equals(status);
        }
    }

    /**
     * Records that a human checked the payment at the gateway and it went through.
     *
     * <p>Owner-only on the server: reversing or confirming money is not a cashier's decision. The
     * reason is required and stored, because "I checked" is a claim that has to outlive the shift.
     */
    public Intent confirmManually(long intentId, String reason) throws IOException {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("reason", reason);
        return api.post("/payments/intents/" + intentId + "/confirm-manual", body, Intent.class);
    }

    /** Convenience for callers that only need to know whether a gateway is chargeable. */
    public static boolean canCharge(Capabilities caps) {
        return caps != null && !caps.isRecordedOnly()
                && caps.preferredProvider != null && !caps.preferredProvider.isBlank();
    }

    /** Providers this shop may use, newest-safe default first. Never null. */
    public static List<String> providerIds(Capabilities caps) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        if (caps != null && caps.providers != null) {
            caps.providers.forEach(el -> {
                JsonObject o = el.getAsJsonObject();
                if (o.has("id") && !o.get("id").isJsonNull()) {
                    ids.add(o.get("id").getAsString());
                }
            });
        }
        return ids;
    }
}
