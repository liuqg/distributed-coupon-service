package com.example.coupon.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryDeductionRequest {
    @NotNull(message = "Order number cannot be null")
    private String orderNo;

    @NotNull(message = "Inventory items cannot be null")
    private List<InventoryItemDto> inventoryItems;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InventoryItemDto {
        @NotNull(message = "Product ID cannot be null")
        @Positive(message = "Product ID must be positive")
        private Long productId;

        @NotNull(message = "Quantity cannot be null")
        @Positive(message = "Quantity must be positive")
        private Integer quantity;
    }
}