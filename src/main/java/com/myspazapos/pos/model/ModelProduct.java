/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.myspazapos.pos.model;

import java.math.BigDecimal;
import java.sql.Timestamp;

/**
 *
 * @author kamogelo-sekati
 */

// quantity, reorder_level, unit_price, id, owner_id, barcode, brand, category, product_name, sku
public class ModelProduct {
    private int id;
    private int ownerId;
    private String barcode;
    private String sku;
    private String productName;
    private String brand;
    private String category;
    private String description;
    private BigDecimal unitPrice;
    private int quantity;
    private int reorderLevel;

    
    public ModelProduct() {}
    
    // Constructor with essential fields
    public ModelProduct(int id, String barcode, String sku, String productName, 
                   String category, BigDecimal unitPrice, int quantity) {
        this.id = id;
        this.barcode = barcode;
        this.sku = sku;
        this.productName = productName;
        this.category = category;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }
    
    // Getters and Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    
    public int getOwnerId() { return ownerId; }
    public void setOwnerId(int ownerId) { this.ownerId = ownerId; }
    
    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }
    
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    
    public int getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }
      
    // Check if item needs reorder
    public boolean needsReorder() {
        return quantity <= reorderLevel;
    }
    
    // Check if item is in stock
    public boolean isInStock() {
        return quantity > 0;
    }
    
    // Check if enough stock
    public boolean hasEnoughStock(int requestedQuantity) {
        return quantity >= requestedQuantity;
    }
    
    @Override
    public String toString() {
        return String.format("%s (SKU: %s) - R%.2f | Stock: %d", 
            productName, sku, unitPrice, quantity);
    }
    
}
