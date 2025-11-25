package com.example.coupon.application.service;

import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.entity.Inventory;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.domain.service.InventoryService;
import com.example.coupon.infrastructure.repository.InventoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class InventoryServiceImpl implements InventoryService {
    private static final String ERROR_CODE_INVENTORY_NOT_FOUND = "INVENTORY_NOT_FOUND";
    private static final String ERROR_CODE_INVENTORY_INSUFFICIENT = "INVENTORY_INSUFFICIENT";

    private final InventoryRepository inventoryRepository;

    public InventoryServiceImpl(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deductInventory(InventoryDeductionRequest request) throws CouponRedemptionException {
        log.info("Start deducting inventory for order: orderNo={}", request.getOrderNo());

        // 获取所有需要扣减的商品ID
        List<Long> productIds = request.getInventoryItems().stream()
                .map(InventoryDeductionRequest.InventoryItemDto::getProductId)
                .distinct()
                .collect(Collectors.toList());

        // 查询库存（加悲观锁）
        List<Inventory> inventories = productIds.stream()
                .map(productId -> inventoryRepository.findByProductIdWithLock(productId)
                        .orElseThrow(() -> new CouponRedemptionException(
                                ERROR_CODE_INVENTORY_NOT_FOUND,
                                String.format("Inventory not found for product: %d", productId))))
                .collect(Collectors.toList());

        // 将库存按商品ID分组
        Map<Long, Inventory> inventoryMap = inventories.stream()
                .collect(Collectors.toMap(Inventory::getProductId, inventory -> inventory));

        // 校验库存是否充足
        for (InventoryDeductionRequest.InventoryItemDto item : request.getInventoryItems()) {
            Inventory inventory = inventoryMap.get(item.getProductId());
            if (inventory == null) {
                throw new CouponRedemptionException(
                        ERROR_CODE_INVENTORY_NOT_FOUND,
                        String.format("Inventory not found for product: %d", item.getProductId()));
            }

            if (inventory.getAvailableStock() < item.getQuantity()) {
                throw new CouponRedemptionException(
                        ERROR_CODE_INVENTORY_INSUFFICIENT,
                        String.format("Insufficient inventory for product: %d, available: %d, required: %d",
                                item.getProductId(), inventory.getAvailableStock(), item.getQuantity()));
            }
        }

        // 扣减库存
        for (InventoryDeductionRequest.InventoryItemDto item : request.getInventoryItems()) {
            Inventory inventory = inventoryMap.get(item.getProductId());
            if (inventory != null) {
                inventory.setAvailableStock(inventory.getAvailableStock() - item.getQuantity());
                inventory.setReservedStock(inventory.getReservedStock() + item.getQuantity());
                inventoryRepository.save(inventory);
                log.info("Deducted inventory for product: productId={}, quantity={}, availableStock={}, reservedStock={}",
                        item.getProductId(), item.getQuantity(), inventory.getAvailableStock(), inventory.getReservedStock());
            }
        }

        log.info("Inventory deduction completed for order: orderNo={}", request.getOrderNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restoreInventory(InventoryDeductionRequest request) {
        log.info("Start restoring inventory for order: orderNo={}", request.getOrderNo());

        try {
            // 获取所有需要恢复的商品ID
            List<Long> productIds = request.getInventoryItems().stream()
                    .map(InventoryDeductionRequest.InventoryItemDto::getProductId)
                    .distinct()
                    .collect(Collectors.toList());

            // 查询库存
            List<Inventory> inventories = inventoryRepository.findByProductIdIn(productIds);

            // 将库存按商品ID分组
            Map<Long, Inventory> inventoryMap = inventories.stream()
                    .collect(Collectors.toMap(Inventory::getProductId, inventory -> inventory));

            // 恢复库存
            for (InventoryDeductionRequest.InventoryItemDto item : request.getInventoryItems()) {
                Inventory inventory = inventoryMap.get(item.getProductId());
                if (inventory != null) {
                    inventory.setAvailableStock(inventory.getAvailableStock() + item.getQuantity());
                    inventory.setReservedStock(inventory.getReservedStock() - item.getQuantity());
                    inventoryRepository.save(inventory);
                    log.info("Restored inventory for product: productId={}, quantity={}, availableStock={}, reservedStock={}",
                            item.getProductId(), item.getQuantity(), inventory.getAvailableStock(), inventory.getReservedStock());
                }
            }

            log.info("Inventory restoration completed for order: orderNo={}", request.getOrderNo());
        } catch (Exception e) {
            log.error("Failed to restore inventory for order: orderNo={}, error={}", request.getOrderNo(), e.getMessage(), e);
        }
    }
}