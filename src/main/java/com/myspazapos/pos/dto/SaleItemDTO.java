package com.myspazapos.pos.dto;

import java.math.BigDecimal;

public class SaleItemDTO {
    private Long productId;
    private String productName;
    private Integer quantity;
    private BigDecimal price;  // Use BigDecimal for currency
    private String barcode;

    public SaleItemDTO() {}

    public SaleItemDTO(Long productId, String productName, Integer quantity, BigDecimal price, String barcode) {
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.price = price;
        this.barcode = barcode;
    }

    // Getters
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public Integer getQuantity() { return quantity; }
    public BigDecimal getPrice() { return price; }
    public String getBarcode() { return barcode; }

    // Setters
    public void setProductId(Long productId) { this.productId = productId; }
    public void setProductName(String productName) { this.productName = productName; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setBarcode(String barcode) { this.barcode = barcode; }
}