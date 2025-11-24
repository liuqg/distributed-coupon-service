package com.example.coupon.application.service;

import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.entity.Inventory;
import com.example.coupon.domain.exception.InventoryException;
import com.example.coupon.domain.service.InventoryService;
import com.example.coupon.infrastructure.repository.InventoryRepository;
import com.example.coupon.infrastructure.lock.RedisDistributedLock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final RedisDistributedLock distributedLock;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reserveInventory(InventoryDeductionRequest request) throws InventoryException {
        log.info("Reserving inventory for order: {}", request.getOrderNumber());

        // Group items by product ID to handle duplicates
        Map<Long, Integer> productQuantityMap = request.getItems().stream()
                .collect(Collectors.groupingBy(
                        InventoryDeductionRequest.InventoryItemDto::getProductId,
                        Collectors.summingInt(InventoryDeductionRequest.InventoryItemDto::getQuantity)
                ));

        List<Long> productIds = productQuantityMap.keySet().stream().toList();
        
        // Acquire distributed locks for all products to prevent race conditions
        Map<Long, String> lockTokens = acquireProductLocks(productIds, request.getOrderNumber());

        try {
            // Get inventory with pessimistic lock
            List<Inventory> inventories = inventoryRepository.findByProductIdInWithLock(productIds);

            // Check if all inventories exist
            Map<Long, Inventory> inventoryMap = inventories.stream()
                    .collect(Collectors.toMap(Inventory::getProductId, inventory -> inventory));

            for (Long productId : productIds) {
                if (!inventoryMap.containsKey(productId)) {
                    throw new InventoryException(InventoryException.ErrorCode.INVENTORY_NOT_FOUND,
                            "Inventory not found for product: " + productId);
                }
            }

            // Validate and reserve inventory
            for (Map.Entry<Long, Integer> entry : productQuantityMap.entrySet()) {
                Long productId = entry.getKey();
                Integer quantity = entry.getValue();
                Inventory inventory = inventoryMap.get(productId);

                if (!inventory.hasSufficientQuantity(quantity)) {
                    throw new InventoryException(InventoryException.ErrorCode.INSUFFICIENT_INVENTORY,
                            "Insufficient inventory for product: " + productId + 
                            ", available: " + inventory.getAvailableQuantity() + 
                            ", requested: " + quantity);
                }

                inventory.reserveQuantity(quantity);
                log.debug("Reserved {} units for product {}: available={}, reserved={}",
                        quantity, productId, inventory.getAvailableQuantity(), inventory.getReservedQuantity());
            }

            // Save all inventory changes
            inventoryRepository.saveAll(inventories);
            log.info("Successfully reserved inventory for order: {}", request.getOrderNumber());

        } finally {
            // Release all acquired locks
            releaseProductLocks(productIds, lockTokens, request.getOrderNumber());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmInventoryDeduction(InventoryDeductionRequest request) throws InventoryException {
        log.info("Confirming inventory deduction for order: {}", request.getOrderNumber());

        // Group items by product ID
        Map<Long, Integer> productQuantityMap = request.getItems().stream()
                .collect(Collectors.groupingBy(
                        InventoryDeductionRequest.InventoryItemDto::getProductId,
                        Collectors.summingInt(InventoryDeductionRequest.InventoryItemDto::getQuantity)
                ));

        List<Inventory> inventories = inventoryRepository.findByProductIdIn(productQuantityMap.keySet());
        Map<Long, Inventory> inventoryMap = inventories.stream()
                .collect(Collectors.toMap(Inventory::getProductId, inventory -> inventory));

        for (Map.Entry<Long, Integer> entry : productQuantityMap.entrySet()) {
            Long productId = entry.getKey();
            Integer quantity = entry.getValue();
            Inventory inventory = inventoryMap.get(productId);

            if (inventory == null) {
                throw new InventoryException(InventoryException.ErrorCode.INVENTORY_NOT_FOUND,
                        "Inventory not found for product: " + productId);
            }

            inventory.confirmReservation(quantity);
            log.debug("Confirmed deduction of {} units for product {}: total={}, reserved={}",
                    quantity, productId, inventory.getTotalQuantity(), inventory.getReservedQuantity());
        }

        inventoryRepository.saveAll(inventories);
        log.info("Successfully confirmed inventory deduction for order: {}", request.getOrderNumber());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelInventoryReservation(InventoryDeductionRequest request) throws InventoryException {
        log.info("Canceling inventory reservation for order: {}", request.getOrderNumber());

        // Group items by product ID
        Map<Long, Integer> productQuantityMap = request.getItems().stream()
                .collect(Collectors.groupingBy(
                        InventoryDeductionRequest.InventoryItemDto::getProductId,
                        Collectors.summingInt(InventoryDeductionRequest.InventoryItemDto::getQuantity)
                ));

        List<Inventory> inventories = inventoryRepository.findByProductIdIn(productQuantityMap.keySet());
        Map<Long, Inventory> inventoryMap = inventories.stream()
                .collect(Collectors.toMap(Inventory::getProductId, inventory -> inventory));

        for (Map.Entry<Long, Integer> entry : productQuantityMap.entrySet()) {
            Long productId = entry.getKey();
            Integer quantity = entry.getValue();
            Inventory inventory = inventoryMap.get(productId);

            if (inventory == null) {
                throw new InventoryException(InventoryException.ErrorCode.INVENTORY_NOT_FOUND,
                        "Inventory not found for product: " + productId);
            }

            inventory.cancelReservation(quantity);
            log.debug("Canceled reservation of {} units for product {}: available={}, reserved={}",
                    quantity, productId, inventory.getAvailableQuantity(), inventory.getReservedQuantity());
        }

        inventoryRepository.saveAll(inventories);
        log.info("Successfully canceled inventory reservation for order: {}", request.getOrderNumber());
    }

    @Override
    public boolean checkInventoryAvailability(Long productId, Integer quantity) {
        try {
            Inventory inventory = inventoryRepository.findByProductId(productId)
                    .orElse(null);
            return inventory != null && inventory.hasSufficientQuantity(quantity);
        } catch (Exception e) {
            log.error("Error checking inventory availability for product {}: {}", productId, e.getMessage());
            return false;
        }
    }

    /**
     * Acquire distributed locks for all products in the request
     */
    private Map<Long, String> acquireProductLocks(List<Long> productIds, String orderNumber) throws InventoryException {
        Map<Long, String> lockTokens = new java.util.HashMap<>();

        for (Long productId : productIds) {
            String lockName = "inventory:reserve:" + productId;
            String lockToken = distributedLock.acquireLock(lockName);

            if (lockToken == null) {
                // Release already acquired locks
                releaseProductLocks(lockTokens.keySet().stream().toList(), lockTokens, orderNumber);
                throw new InventoryException(InventoryException.ErrorCode.DISTRIBUTED_LOCK_FAILED,
                        "Failed to acquire lock for product: " + productId);
            }

            lockTokens.put(productId, lockToken);
            log.debug("Acquired lock for product {}: {}", productId, lockToken);
        }

        return lockTokens;
    }

    /**
     * Release distributed locks for all products
     */
    private void releaseProductLocks(List<Long> productIds, Map<Long, String> lockTokens, String orderNumber) {
        for (Long productId : productIds) {
            String lockToken = lockTokens.get(productId);
            if (lockToken != null) {
                String lockName = "inventory:reserve:" + productId;
                boolean released = distributedLock.releaseLock(lockName, lockToken);
                if (released) {
                    log.debug("Released lock for product {}: {}", productId, lockToken);
                } else {
                    log.error("Failed to release lock for product {}: {}", productId, lockToken);
                }
            }
        }
    }
}
