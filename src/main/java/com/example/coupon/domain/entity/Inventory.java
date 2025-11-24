package com.example.coupon.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "inventory")
public class Inventory extends BaseEntity {

    @Column(name = "product_id", nullable = false, unique = true)
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 255)
    private String productName;

    @Column(name = "available_quantity", nullable = false)
    private Integer availableQuantity;

    @Column(name = "reserved_quantity", nullable = false)
    private Integer reservedQuantity;

    @Column(name = "total_quantity", nullable = false)
    private Integer totalQuantity;

    // Business methods
    public boolean hasSufficientQuantity(int quantity) {
        return availableQuantity >= quantity;
    }

    public void reserveQuantity(int quantity) {
        if (!hasSufficientQuantity(quantity)) {
            throw new IllegalArgumentException("Insufficient inventory quantity");
        }
        this.availableQuantity -= quantity;
        this.reservedQuantity += quantity;
    }

    public void confirmReservation(int quantity) {
        if (reservedQuantity < quantity) {
            throw new IllegalArgumentException("Insufficient reserved quantity");
        }
        this.reservedQuantity -= quantity;
        this.totalQuantity -= quantity;
    }

    public void cancelReservation(int quantity) {
        if (reservedQuantity < quantity) {
            throw new IllegalArgumentException("Insufficient reserved quantity");
        }
        this.reservedQuantity -= quantity;
        this.availableQuantity += quantity;
    }
}
