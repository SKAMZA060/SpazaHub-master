/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.myspazapos.pos.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 *
 * @author kamogelo-sekati
 */
public class ModelCartItem {
    
    private ModelProduct product;
    private int quantity;
    private BigDecimal unitPrice; // Store price at time of adding to cart

    public ModelCartItem() {
    }

    public ModelCartItem(ModelProduct product, int quantity) {
        this.product = product;
        this.quantity = quantity;
        this.unitPrice = product.getUnitPrice();
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }
    
    
    
    public ModelProduct GetProduct(){
        return product;
    }
    
    
    public void setProduct(ModelProduct product) { 
        this.product = product;
        this.unitPrice = product.getUnitPrice();
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }
    
    public BigDecimal subtotal(){
        if(unitPrice == null){
           return BigDecimal.ZERO; 
        }
        return unitPrice.multiply(BigDecimal.valueOf(quantity))
                         .setScale(2, RoundingMode.HALF_UP);
    }
    public int getTotalQuantity() {
        return quantity;
    }

    @Override
    public String toString() {
        return String.format("%s x%d @ R%.2f = R%.2f",
                product.getProductName(), quantity, unitPrice, subtotal());
    }
    
}
