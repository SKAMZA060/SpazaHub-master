package com.myspazapos.pos.dto;

import java.math.BigDecimal;
import java.util.List;

public class SaleOrderResponseDTO {
    private Long id;
    private BigDecimal totalAmount;
    private String paymentMethod;
    private Long ownerId;
    private String timestamp;
    private List<SaleItemResponseDTO> items;

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
    public List<SaleItemResponseDTO> getItems() { return items; }
    public void setItems(List<SaleItemResponseDTO> items) { this.items = items; }
}