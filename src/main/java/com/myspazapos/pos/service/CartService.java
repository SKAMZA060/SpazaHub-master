package com.myspazapos.pos.service;

import com.myspazapos.pos.util.Log;

import com.myspazapos.pos.util.ApiClient;
import com.myspazapos.pos.util.ApiHttpException;
import com.myspazapos.pos.model.ModelCartItem;
import com.myspazapos.pos.model.ModelProduct;
import com.myspazapos.pos.model.ModelShoppingCart;
import com.myspazapos.pos.dto.SaleItemDTO;
import com.myspazapos.pos.dto.SaleOrderDTO;
import com.myspazapos.pos.dto.SaleOrderResponseDTO;
import java.io.IOException;
import raven.toast.Notifications;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CartService {

    private final ModelShoppingCart cart;
    private final ProductService productService;
    private final int currentUserId;
    private final ApiClient apiClient;

    /**
     * Idempotency key for the sale currently being submitted.
     *
     * <p>A submit that times out may still have been recorded by the server, so the cashier's retry
     * must carry the same key or the sale (and the stock deduction) happens twice. The key is only
     * cleared once the sale succeeds or the basket changes - either way the next request is a
     * genuinely different sale.
     */
    private String pendingRequestId;
    /** Idempotency key of the sale most recently recorded, so a gateway charge can reference it. */
    private String lastRequestId;

    /** Reference of the most recent sale, printed on the customer receipt. */
    private String lastSaleReference;
    /** Hub's sale ID, present only after the backend has accepted this sale. */
    private Long lastSaleId;

    public CartService(int userId, ProductService productService) {
        this.cart = new ModelShoppingCart();
        this.productService = productService;
        this.currentUserId = userId;
        this.apiClient = ApiClient.getInstance();
    }

    // ----- Cart operations -----
    public boolean addToCart(int productId, int quantity) {
        ModelProduct product = productService.getProductById(productId);
        if (product == null) return false;
        pendingRequestId = null;
        return cart.addItem(product, quantity);
    }

    public boolean addToCartByBarcode(String barcode, int quantity) throws SQLException {
        ModelProduct product = productService.getProductbyBacrode(barcode);
        if (product == null) {
            productService.logBarcodeScan(barcode, currentUserId, "failed");
            return false;
        }
        productService.logBarcodeScan(barcode, currentUserId, "add");
        pendingRequestId = null;
        return cart.addItem(product, quantity);
    }

    public boolean addToCartBySku(String sku, int quantity) {
        ModelProduct product = productService.getProductBySku(sku);
        if (product == null) return false;
        pendingRequestId = null;
        return cart.addItem(product, quantity);
    }

    public void removeFromCart(int productId) {
        pendingRequestId = null;
        cart.removeItem(productId);
    }

    public boolean updateQuantity(int productId, int quantity) {
        pendingRequestId = null;
        return cart.updateQuantity(productId, quantity);
    }

    public void clearCart() {
        pendingRequestId = null;
        cart.clearCart();
    }

    public List<ModelCartItem> getCartItems() {
        return cart.getItems();
    }

    public BigDecimal getSubtotal() {
        return cart.getSubtotal();
    }

    public BigDecimal getTax() {
        return cart.getTax();
    }

    public BigDecimal getDiscount() {
        return cart.getDiscount();
    }

    public BigDecimal getTotal() {
        return cart.getTotal();
    }

    public int getTotalItems() {
        return cart.getTotalItems();
    }

    public int getUniqueProductCount() {
        return cart.getUniqueProductCount();
    }

    public boolean isEmpty() {
        return cart.isEmpty();
    }

    public void applyDiscount(BigDecimal discount) {
        cart.applyDiscount(discount);
    }

    public void applyDiscountCode(String code, BigDecimal discount) {
        cart.applyDiscountCode(code, discount);
    }

    public String getCartSummary() {
        return cart.getCartSummary();
    }

    /**
     * The idempotency key of the sale most recently recorded by {@link #checkout(String, int)}.
     *
     * <p>The server prices a gateway charge from the recorded sale, so this key is the only handle
     * the till needs to start one.
     */
    public String getLastRequestId() {
        return lastRequestId;
    }

    public Long getLastSaleId() {
        return lastSaleId;
    }

    public ModelProduct getProductByBarcode(String barcode) throws SQLException {
        return productService.getProductbyBacrode(barcode);
    }

    // ----- CHECKOUT (uses API, falls back to the offline queue) -----
public boolean checkout(String paymentMethod, int ownerId) {
    if (cart.isEmpty()) {
        Notifications.getInstance().show(Notifications.Type.WARNING, "Cart is empty!");
        return false;
    }

    // Build the sale order DTO
    SaleOrderDTO order = new SaleOrderDTO();
    order.setTotalAmount(getTotal());
    order.setPaymentMethod(paymentMethod);
    order.setOwnerId((long) ownerId);
    if (pendingRequestId == null) {
        pendingRequestId = java.util.UUID.randomUUID().toString();
    }
    order.setRequestId(pendingRequestId);
    // Cleared here and set only when the server accepts the sale: a queued sale does not exist
    // server-side yet, so a gateway charge cannot reference it.
    lastRequestId = null;
    lastSaleId = null;

    // Build sale items
    List<SaleItemDTO> items = new ArrayList<>();
    for (ModelCartItem cartItem : cart.getItems()) {
        ModelProduct product = cartItem.GetProduct();
        SaleItemDTO item = new SaleItemDTO();
        item.setProductId((long) product.getId());
        item.setProductName(product.getProductName());
        item.setQuantity(cartItem.getQuantity());
        item.setPrice(product.getUnitPrice());
        item.setBarcode(product.getBarcode());
        items.add(item);
    }
    order.setItems(items);

    if (apiClient.getToken() == null || apiClient.getToken().isEmpty()) {
        // No token, and no way to obtain one right now: ring it up and sync when the line is back.
        return acceptOffline(order, items, "Saved offline - will sync when the connection returns.");
    }

    try {
        SaleOrderResponseDTO result = apiClient.post("/sales", order, SaleOrderResponseDTO.class);

        if (result != null && result.getId() != null) {
            lastRequestId = order.getRequestId();
            lastSaleId = result.getId();
            cart.clearCart();
            pendingRequestId = null;
            lastSaleReference = "#" + result.getId();
            Notifications.getInstance().show(Notifications.Type.SUCCESS, "Sale completed successfully!");
            return true;
        }
        Notifications.getInstance().show(Notifications.Type.ERROR,
            "Checkout failed. No response from server.");
        return false;

    } catch (ApiHttpException e) {
        // The server answered and refused (no stock, licence suspended, bad request). Retrying the
        // same request cannot fix it, so say so rather than pretending the sale went through.
        Notifications.getInstance().show(Notifications.Type.ERROR,
            "Checkout rejected: " + e.getMessage());
        return false;

    } catch (IOException e) {
        // The server could not be reached at all. The customer is standing here and the sale is
        // real, so keep it on disk; it syncs later under the same idempotency key.
        Log.info("Offline checkout: " + e.getMessage());
        return acceptOffline(order, items, "No connection - sale saved and will sync automatically.");
    }
}

/** Records a sale locally when the server cannot be reached. */
private boolean acceptOffline(SaleOrderDTO order, List<SaleItemDTO> items, String message) {
    try {
        new SaleSyncService().queue(order);
        productService.applyOfflineSale(items);
        cart.clearCart();
        lastSaleId = null;
        lastSaleReference = "OFF-" + order.getRequestId().substring(0, 8).toUpperCase();
        pendingRequestId = null;
        Notifications.getInstance().show(Notifications.Type.WARNING, message);
        return true;
    } catch (Exception e) {
        Log.info("Could not queue the offline sale: " + e.getMessage());
        Notifications.getInstance().show(Notifications.Type.ERROR,
            "Checkout failed and the sale could not be saved: " + e.getMessage());
        return false;
    }
}

/** Reference printed on the receipt of the most recent sale. */
public String getLastSaleReference() {
    return lastSaleReference;
}
}
