package com.example.coupon.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import java.util.List;

@Data
public class InventoryDeductionRequest {

    @NotBlank(message = "Order number cannot be blank")
    private String orderNumber;

    @NotEmpty(message = "Inventory items cannot be empty")
    @Valid
    private List<InventoryItemDto> items;

    @Data
    public static class InventoryItemDto {
        private Long productId;
        private Integer quantity;
    }

    // Static factory method
    public static InventoryDeductionRequest fromRedeemRequest(RedeemCouponRequest request) {
        InventoryDeductionRequest dto = new InventoryDeductionRequest();
        dto.setOrderNumber(request.getOrderNumber());
        List<InventoryItemDto> items = request.getOrderItems().stream()
                .map(orderItem -> {
                    InventoryItemDto inventoryItem = new InventoryItemDto();
                    inventoryItem.setProductId(orderItem.getProductId());
                    inventoryItem.setQuantity(orderItem.getQuantity());
                    return inventoryItem;
                })
                .toList();
        dto.setItems(items);
        return dto;
    }
}
