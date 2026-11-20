package com.myspazapos.pos.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The order code is the QR a restaurant scans to clear a completed sale.
 *
 * <p>It is deliberately NOT the payment QR. A till that confused the two would either clear sales
 * that were never paid, or refuse to clear ones that were. These tests pin the separation: a
 * payload that is not an order code must decode to null, whatever it looks like.
 */
class OrderClearCodeTest {

    @Test
    @DisplayName("an order code round-trips to the sale it names")
    void roundTripsToTheSaleId() {
        String code = OrderClearCode.encode(4821L);

        assertTrue(OrderClearCode.isOrderCode(code));
        assertEquals(4821L, OrderClearCode.decode(code));
    }

    @Test
    @DisplayName("a sale id of zero or less cannot be encoded")
    void nonPositiveSaleIdCannotBeEncoded() {
        assertThrows(IllegalArgumentException.class, () -> OrderClearCode.encode(0));
        assertThrows(IllegalArgumentException.class, () -> OrderClearCode.encode(-7));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SPAZA-ORDER:12",
            "  SPAZA-ORDER:12  ",
            "spaza-order:12",
            "Spaza-Order:12"})
    @DisplayName("the prefix is matched regardless of case or surrounding space")
    void prefixIsMatchedLoosely(String scanned) {
        assertTrue(OrderClearCode.isOrderCode(scanned));
        assertEquals(12L, OrderClearCode.decode(scanned));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://pay.example.com/intent/abc123",
            "00020126580014ZA.CO.ABCD",
            "ORDER-12",
            "SPAZA-ORDER:",
            "SPAZA-ORDER:abc",
            "SPAZA-ORDER:0",
            "SPAZA-ORDER:-3",
            ""})
    @DisplayName("anything that is not an order code decodes to null")
    void foreignPayloadsDecodeToNull(String scanned) {
        assertNull(OrderClearCode.decode(scanned), scanned);
    }

    @Test
    @DisplayName("null and blank are rejected without throwing")
    void nullAndBlankAreSafe() {
        assertFalse(OrderClearCode.isOrderCode(null));
        assertFalse(OrderClearCode.isOrderCode(""));
        assertFalse(OrderClearCode.isOrderCode("   "));
        assertNull(OrderClearCode.decode(null));
        assertNull(OrderClearCode.decode("   "));
    }

    @Test
    @DisplayName("a payment QR is never mistaken for an order code")
    void aPaymentPayloadIsNotEmptyAnOrderCode() {
        String paymentPayload = "00020101021226880014za.co.yoco.qr0215SPAZA-ORDER:99";

        assertFalse(OrderClearCode.isOrderCode(paymentPayload),
                "an order marker embedded inside another payload must not be honoured");
        assertNull(OrderClearCode.decode(paymentPayload));
    }
}
