package com.myspazapos.pos.dto;

import java.math.BigDecimal;
import java.util.List;

public class SaleOrderDTO {
    private Long id;
    private BigDecimal totalAmount;
    private String paymentMethod;
    private Long ownerId;
    private String timestamp;
    private String requestId;
    private List<SaleItemDTO> items;

    public SaleOrderDTO() {}

    public SaleOrderDTO(Long id, BigDecimal totalAmount, String paymentMethod, Long ownerId, String timestamp, List<SaleItemDTO> items) {
        this.id = id;
        this.totalAmount = totalAmount;
        this.paymentMethod = paymentMethod;
        this.ownerId = ownerId;
        this.timestamp = timestamp;
        this.items = items;
    }

    // Getters
    public Long getId() { return id; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getPaymentMethod() { return paymentMethod; }
    public Long getOwnerId() { return ownerId; }
    public String getTimestamp() { return timestamp; }
    public String getRequestId() { return requestId; }
    public List<SaleItemDTO> getItems() { return items; }

    // Setters
    public void setId(Long id) { this.id = id; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public void setItems(List<SaleItemDTO> items) { this.items = items; }
}