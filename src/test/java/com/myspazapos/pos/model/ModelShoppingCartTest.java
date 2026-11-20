package com.myspazapos.pos.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the arithmetic the till shows the customer.
 *
 * <p>The one thing this class exists to protect is the VAT basis. South African shelf prices are
 * VAT inclusive and the Hub records a sale on that basis, so the till must treat tax as the portion
 * already inside the shelf price. The Android till got this wrong once - it added 15% on top, so the
 * customer paid R14.38 for a R12.50 item while the Hub recorded R12.50 and logged a total mismatch.
 * The same mistake here would be just as invisible and just as expensive.
 */
class ModelShoppingCartTest {

    private static ModelProduct product(int id, String price, int stock) {
        return new ModelProduct(id, "600" + id, "SKU-" + id, "Item " + id,
                "General", new BigDecimal(price), stock);
    }

    @Test
    @DisplayName("the subtotal is the sum of the shelf prices")
    void subtotalIsTheSumOfShelfPrices() {
        ModelShoppingCart cart = new ModelShoppingCart();
        cart.addItem(product(1, "12.50", 10), 2);
        cart.addItem(product(2, "5.00", 10), 3);

        assertEquals(new BigDecimal("40.00"), cart.getSubtotal());
    }

    @Test
    @DisplayName("VAT is the part inside the shelf price, never added on top")
    void vatIsContainedInTheShelfPriceNotAddedOnTop() {
        ModelShoppingCart cart = new ModelShoppingCart();
        cart.addItem(product(1, "115.00", 5), 1);

        assertEquals(new BigDecimal("115.00"), cart.getSubtotal());
        assertEquals(new BigDecimal("15.00"), cart.getTax());
        assertEquals(new BigDecimal("115.00"), cart.getTotal(),
                "the customer pays the shelf price, not the shelf price plus tax");
    }

    @Test
    @DisplayName("the total is the subtotal less the discount")
    void totalIsSubtotalMinusDiscount() {
        ModelShoppingCart cart = new ModelShoppingCart();
        cart.addItem(product(1, "100.00", 5), 1);
        cart.applyDiscount(new BigDecimal("10.00"));

        assertEquals(new BigDecimal("10.00"), cart.getDiscount());
        assertEquals(new BigDecimal("90.00"), cart.getTotal());
        assertEquals(new BigDecimal("100.00"), cart.getSubtotal(),
                "a discount must not rewrite the subtotal the receipt prints");
    }

    @Test
    @DisplayName("a discount code is kept with the amount it produced")
    void discountCodeIsKept() {
        ModelShoppingCart cart = new ModelShoppingCart();
        cart.addItem(product(1, "50.00", 5), 1);
        cart.applyDiscountCode("WEEKEND", new BigDecimal("5.00"));

        assertEquals("WEEKEND", cart.getDiscountCode());
        assertEquals(new BigDecimal("45.00"), cart.getTotal());
    }

    @Test
    @DisplayName("more than the shelf has cannot be added")
    void addingMoreThanStockIsRefused() {
        ModelShoppingCart cart = new ModelShoppingCart();
        ModelProduct cola = product(1, "12.50", 3);

        assertTrue(cart.addItem(cola, 3));
        assertFalse(cart.addItem(cola, 1), "the cart already holds all three");
        assertEquals(3, cart.getTotalItems());
    }

    @Test
    @DisplayName("adding the same product twice accumulates it rather than duplicating the line")
    void addingTheSameProductAccumulatesItsQuantity() {
        ModelShoppingCart cart = new ModelShoppingCart();
        ModelProduct cola = product(1, "12.50", 10);

        cart.addItem(cola, 2);
        cart.addItem(cola, 3);

        assertEquals(1, cart.getUniqueProductCount(), "one line, not two");
        assertEquals(5, cart.getTotalItems());
        assertEquals(new BigDecimal("62.50"), cart.getSubtotal());
    }

    @Test
    @DisplayName("a zero or negative quantity is refused rather than reducing the line")
    void nonPositiveQuantityIsRefused() {
        ModelShoppingCart cart = new ModelShoppingCart();
        ModelProduct cola = product(1, "12.50", 10);

        assertFalse(cart.addItem(cola, 0));
        assertFalse(cart.addItem(cola, -5));
        assertTrue(cart.isEmpty());
    }

    @Test
    @DisplayName("clearing the cart empties both the lines and the total")
    void clearingEmptiesEverything() {
        ModelShoppingCart cart = new ModelShoppingCart();
        cart.addItem(product(1, "12.50", 5), 2);
        cart.applyDiscount(new BigDecimal("5.00"));

        cart.clearCart();

        assertTrue(cart.isEmpty());
        assertEquals(0, cart.getTotalItems());
        assertEquals(new BigDecimal("0.00"), cart.getSubtotal());
        assertEquals(new BigDecimal("0.00"), cart.getTotal());
    }

    @Test
    @DisplayName("a cart with nothing in it totals zero, not null")
    void emptyCartTotalsZero() {
        ModelShoppingCart cart = new ModelShoppingCart();

        assertEquals(new BigDecimal("0.00"), cart.getSubtotal());
        assertEquals(new BigDecimal("0.00"), cart.getTax());
        assertEquals(new BigDecimal("0.00"), cart.getTotal());
    }

    /**
     * Documents a known divergence rather than asserting that a bug is correct.
     *
     * <p>The cart stores the discount it is given and will go negative; the Hub refuses an
     * over-discount instead of clamping it ({@code SaleService} - "the discount is more than the
     * value of the sale"). Nothing in the shipped UI calls {@code applyDiscount} today, so this is
     * dormant rather than broken, but anyone wiring a discount button into the till must refuse the
     * amount here or the sale will be rejected by the server after the customer has been served.
     */
    @Test
    @DisplayName("an over-discount is stored as given - the server is the authority that refuses it")
    void overDiscountIsStoredAsGivenAndTheServerRefusesIt() {
        ModelShoppingCart cart = new ModelShoppingCart();
        cart.addItem(product(1, "20.00", 5), 1);
        cart.applyDiscount(new BigDecimal("25.00"));

        assertEquals(new BigDecimal("-5.00"), cart.getTotal(),
                "the cart does not clamp; SaleService refuses this sale outright");
    }
}
