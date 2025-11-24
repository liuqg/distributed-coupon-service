package com.example.coupon.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "coupon")
public class Coupon extends BaseEntity {

    public enum CouponType {
        FLAT_DISCOUNT, PERCENTAGE_DISCOUNT, FREE_SHIPPING
    }

    public enum CouponStatus {
        ACTIVE, EXPIRED, USED, CANCELLED
    }

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "coupon_code", nullable = false, unique = true, length = 32)
    private String couponCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private CouponType type;

    @Column(name = "discount_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal discountValue;

    @Column(name = "min_order_amount", precision = 10, scale = 2)
    private BigDecimal minOrderAmount;

    @Column(name = "max_discount_amount", precision = 10, scale = 2)
    private BigDecimal maxDiscountAmount;

    @Column(name = "valid_from", nullable = false)
    private LocalDateTime validFrom;

    @Column(name = "valid_to", nullable = false)
    private LocalDateTime validTo;

    @Column(name = "applicable_categories", length = 512)
    private String applicableCategories;

    @Column(name = "applicable_products", length = 512)
    private String applicableProducts;

    @Column(name = "max_usage_per_user", nullable = false)
    private Integer maxUsagePerUser;

    @Column(name = "total_quantity", nullable = false)
    private Integer totalQuantity;

    @Column(name = "used_quantity", nullable = false)
    private Integer usedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CouponStatus status;

    @OneToMany(mappedBy = "coupon", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<OrderCoupon> orderCoupons;

    // Business methods
    public boolean isExpired() {
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(validTo) || now.isBefore(validFrom);
    }

    public boolean isAvailable() {
        return status == CouponStatus.ACTIVE && !isExpired() && usedQuantity < totalQuantity;
    }

    public boolean canBeUsedBy(Long userId) {
        return this.userId.equals(userId) && isAvailable();
    }

    public void markAsUsed() {
        this.status = CouponStatus.USED;
        this.usedQuantity++;
    }

    public void markAsCancelled() {
        this.status = CouponStatus.CANCELLED;
        if (usedQuantity > 0) {
            this.usedQuantity--;
        }
    }
}