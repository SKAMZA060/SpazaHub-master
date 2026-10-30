/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.myspazapos.pos.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import java.util.Map;

public class ModelShoppingCart {

    private final List<ModelCartItem> items;
    private final Map<Integer, ModelCartItem> itemMap; // For quick lookup by product ID
    private static final BigDecimal VAT_RATE = new BigDecimal("0.15"); // 15% VAT, included in the price
    private BigDecimal discount = BigDecimal.ZERO;
    private String discountCode = null;

    public ModelShoppingCart() {
        this.items = new ArrayList<>();
        this.itemMap = new HashMap<>();
    }

    // Add item by product
    public boolean addItem(ModelProduct product, int quantity) {
        if (product == null || quantity <= 0) {
            return false;
        }

        // Check stock
        if (!product.hasEnoughStock(quantity)) {
            return false;
        }

        // Check if already in cart
        if (itemMap.containsKey(product.getId())) {
            ModelCartItem existingItem = itemMap.get(product.getId());
            int newQuantity = existingItem.getQuantity() + quantity;

            // Check stock for new total
            if (!product.hasEnoughStock(newQuantity)) {
                return false;
            }

            existingItem.setQuantity(newQuantity);
        } else {
            ModelCartItem newItem = new ModelCartItem(product, quantity);
            items.add(newItem);
            itemMap.put(product.getId(), newItem);
        }

        return true;
    }

    // Add item by barcode
    public boolean addItemByBarcode(ModelProduct product, int quantity) {
        return addItem(product, quantity);
    }

    // Add item by SKU
    public boolean addItemBySku(ModelProduct product, int quantity) {
        return addItem(product, quantity);
    }

    // Remove item
    public void removeItem(int productId) {
        ModelCartItem removed = itemMap.remove(productId);
        if (removed != null) {
            items.remove(removed);
        }
    }

    // Update item quantity
    public boolean updateQuantity(int productId, int quantity) {
        if (quantity <= 0) {
            removeItem(productId);
            return true;
        }

        ModelCartItem item = itemMap.get(productId);
        if (item == null) {
            return false;
        }

        // Check stock
        if (quantity > item.GetProduct().getQuantity()) {
            return false;
        }

        item.setQuantity(quantity);
        return true;
    }

    // Clear cart
    public void clearCart() {
        items.clear();
        itemMap.clear();
        discount = BigDecimal.ZERO;
        discountCode = null;
    }

    // Get all items
    public List<ModelCartItem> getItems() {
        return new ArrayList<>(items);
    }

    // Get total number of items
    public int getTotalItems() {
        int total = 0;
        for (ModelCartItem item : items) {
            total += item.getQuantity();
        }
        return total;
    }

    // Get unique product count
    public int getUniqueProductCount() {
        return items.size();
    }

    // Calculate subtotal (before tax and discount)
    public BigDecimal getSubtotal() {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (ModelCartItem item : items) {
            subtotal = subtotal.add(item.subtotal());
        }
        return subtotal.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * VAT already contained in the shelf price.
     *
     * <p>Shelf prices in a spaza shop are VAT inclusive, which is the same basis the server uses
     * when it records a sale. Adding VAT on top of the subtotal charged every customer 15% more
     * than the price on the shelf and saved 15% less than was collected.
     */
    public BigDecimal getTax() {
        BigDecimal gross = getSubtotal();
        return gross.subtract(gross.divide(BigDecimal.ONE.add(VAT_RATE), 2, RoundingMode.HALF_UP))
                .setScale(2, RoundingMode.HALF_UP);
    }

    // Apply discount
    public void applyDiscount(BigDecimal discountAmount) {
        this.discount = discountAmount.setScale(2, RoundingMode.HALF_UP);
    }

    public void applyDiscountCode(String code, BigDecimal discountAmount) {
        this.discountCode = code;
        this.discount = discountAmount.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public String getDiscountCode() {
        return discountCode;
    }

    // Total payable: shelf prices already include VAT, so the tax is not added on top.
    public BigDecimal getTotal() {
        BigDecimal total = getSubtotal().subtract(discount);
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    // Check if cart is empty
    public boolean isEmpty() {
        return items.isEmpty();
    }

    // Get item count
    public int getItemCount() {
        return items.size();
    }

    // Get cart items as list of product IDs
    public List<Integer> getProductIds() {
        return new ArrayList<>(itemMap.keySet());
    }

    // Get cart summary
    public String getCartSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("🛒 Shopping Cart\n");
        sb.append("================================\n");

        for (ModelCartItem item : items) {
            ModelProduct p = item.GetProduct();
            sb.append(String.format("%-30s x%d @ R%.2f = R%.2f\n",
                    p.getProductName(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.subtotal()
            ));

            // Show barcode/SKU if available
            if (p.getBarcode() != null) {
                sb.append(String.format("  📱 Barcode: %s\n", p.getBarcode()));
            }
            if (p.getSku() != null) {
                sb.append(String.format("  🔢 SKU: %s\n", p.getSku()));
            }
        }

        sb.append("--------------------------------\n");
        sb.append(String.format("Subtotal: R%.2f\n", getSubtotal()));
        sb.append(String.format("Tax (15%%): R%.2f\n", getTax()));
        if (discount.compareTo(BigDecimal.ZERO) > 0) {
            sb.append(String.format("Discount: -R%.2f\n", discount));
            if (discountCode != null) {
                sb.append(String.format("  Code: %s\n", discountCode));
            }
        }
        sb.append(String.format("Total: R%.2f\n", getTotal()));
        sb.append("================================\n");
        sb.append(String.format("Items: %d (%d unique)\n", getTotalItems(), getUniqueProductCount()));

        return sb.toString();
    }
}
