package com.example.coupon.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RedeemCouponRequest {
    @NotNull(message = "User ID cannot be null")
    @Positive(message = "User ID must be positive")
    private Long userId;

    @NotBlank(message = "Coupon code cannot be blank")
    private String couponCode;

    @NotBlank(message = "Order number cannot be blank")
    private String orderNo;

    @NotNull(message = "Total amount cannot be null")
    @Positive(message = "Total amount must be positive")
    private BigDecimal totalAmount;

    @NotNull(message = "Order items cannot be null")
    private List<OrderItemDto> orderItems;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemDto {
        @NotNull(message = "Product ID cannot be null")
        @Positive(message = "Product ID must be positive")
        private Long productId;

        @NotNull(message = "Category ID cannot be null")
        @Positive(message = "Category ID must be positive")
        private Long categoryId;

        @NotNull(message = "Quantity cannot be null")
        @Positive(message = "Quantity must be positive")
        private Integer quantity;

        @NotNull(message = "Unit price cannot be null")
        @Positive(message = "Unit price must be positive")
        private BigDecimal unitPrice;
    }
}