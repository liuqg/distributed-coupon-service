package com.example.coupon.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class RedeemCouponRequest {

    @NotBlank(message = "Order number cannot be blank")
    private String orderNumber;

    @NotNull(message = "User ID cannot be null")
    @Positive(message = "User ID must be positive")
    private Long userId;

    @NotBlank(message = "Coupon code cannot be blank")
    private String couponCode;

    @NotNull(message = "Order total amount cannot be null")
    @Positive(message = "Order total amount must be positive")
    private BigDecimal orderTotalAmount;

    @NotEmpty(message = "Order items cannot be empty")
    @Valid
    private List<OrderItemDto> orderItems;

    @Data
    public static class OrderItemDto {
        @NotNull(message = "Product ID cannot be null")
        @Positive(message = "Product ID must be positive")
        private Long productId;

        @NotBlank(message = "Product name cannot be blank")
        private String productName;

        @NotNull(message = "Category ID cannot be null")
        @Positive(message = "Category ID must be positive")
        private Long categoryId;

        @NotBlank(message = "Category name cannot be blank")
        private String categoryName;

        @NotNull(message = "Quantity cannot be null")
        @Positive(message = "Quantity must be positive")
        private Integer quantity;

        @NotNull(message = "Unit price cannot be null")
        @Positive(message = "Unit price must be positive")
        private BigDecimal unitPrice;
    }
}
