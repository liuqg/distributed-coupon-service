package com.example.coupon.application.service;

import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.dto.InventoryDeductionRequest.InventoryItemDto;
import com.example.coupon.domain.entity.Inventory;
import com.example.coupon.domain.exception.InventoryException;
import com.example.coupon.infrastructure.repository.InventoryRepository;
import com.example.coupon.infrastructure.lock.RedisDistributedLock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private RedisDistributedLock distributedLock;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    private InventoryDeductionRequest request;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        // Initialize test data
        request = createInventoryDeductionRequest();
        inventory = createInventory();
    }

    @Test
    void testReserveInventory_Success() throws Exception {
        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(inventoryRepository.findByProductIdWithLock(anyLong())).thenReturn(Optional.of(inventory));

        // Execute test
        assertDoesNotThrow(() -> inventoryService.reserveInventory(request));

        // Verify results
        assertEquals(95, inventory.getAvailableQuantity());
        assertEquals(5, inventory.getReservedQuantity());
        verify(inventoryRepository).save(inventory);
    }

    @Test
    void testReserveInventory_InsufficientStock() throws Exception {
        // Create inventory with insufficient stock
        Inventory insufficientInventory = createInventory();
        insufficientInventory.setAvailableQuantity(3);

        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(inventoryRepository.findByProductIdWithLock(anyLong())).thenReturn(Optional.of(insufficientInventory));

        // Execute test - should throw exception
        InventoryException exception = assertThrows(InventoryException.class,
                () -> inventoryService.reserveInventory(request));

        assertEquals(InventoryException.ErrorCode.INSUFFICIENT_INVENTORY, exception.getErrorCode());
    }

    @Test
    void testReserveInventory_InventoryNotFound() throws Exception {
        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(inventoryRepository.findByProductIdWithLock(anyLong())).thenReturn(Optional.empty());

        // Execute test - should throw exception
        InventoryException exception = assertThrows(InventoryException.class,
                () -> inventoryService.reserveInventory(request));

        assertEquals(InventoryException.ErrorCode.INVENTORY_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void testReserveInventory_DistributedLockFailed() throws Exception {
        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn(null);

        // Execute test - should throw exception
        InventoryException exception = assertThrows(InventoryException.class,
                () -> inventoryService.reserveInventory(request));

        assertEquals(InventoryException.ErrorCode.LOCK_ACQUISITION_FAILED, exception.getErrorCode());
    }

    @Test
    void testConfirmInventoryDeduction_Success() throws Exception {
        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(inventoryRepository.findByProductIdWithLock(anyLong())).thenReturn(Optional.of(inventory));

        // Execute test
        assertDoesNotThrow(() -> inventoryService.confirmInventoryDeduction(request));

        // Verify results
        assertEquals(95, inventory.getAvailableQuantity());
        assertEquals(0, inventory.getReservedQuantity());
        assertEquals(5, inventory.getSoldQuantity());
        verify(inventoryRepository).save(inventory);
    }

    @Test
    void testCancelInventoryReservation_Success() throws Exception {
        // Create inventory with reserved quantity
        Inventory inventoryWithReservation = createInventory();
        inventoryWithReservation.setAvailableQuantity(95);
        inventoryWithReservation.setReservedQuantity(5);

        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(inventoryRepository.findByProductIdWithLock(anyLong())).thenReturn(Optional.of(inventoryWithReservation));

        // Execute test
        assertDoesNotThrow(() -> inventoryService.cancelInventoryReservation(request));

        // Verify results
        assertEquals(100, inventoryWithReservation.getAvailableQuantity());
        assertEquals(0, inventoryWithReservation.getReservedQuantity());
        verify(inventoryRepository).save(inventoryWithReservation);
    }

    @Test
    void testCheckInventoryAvailability_Success() {
        // Mock dependencies
        when(inventoryRepository.findByProductId(anyLong())).thenReturn(Optional.of(inventory));

        // Execute test
        boolean isAvailable = inventoryService.checkInventoryAvailability(101L, 3);

        // Verify results
        assertTrue(isAvailable);
    }

    @Test
    void testCheckInventoryAvailability_Insufficient() {
        // Mock dependencies
        when(inventoryRepository.findByProductId(anyLong())).thenReturn(Optional.of(inventory));

        // Execute test
        boolean isAvailable = inventoryService.checkInventoryAvailability(101L, 15);

        // Verify results
        assertFalse(isAvailable);
    }

    @Test
    void testCheckInventoryAvailability_NotFound() {
        // Mock dependencies
        when(inventoryRepository.findByProductId(anyLong())).thenReturn(Optional.empty());

        // Execute test
        boolean isAvailable = inventoryService.checkInventoryAvailability(999L, 10);

        // Verify results
        assertFalse(isAvailable);
    }

    // Helper methods to create test data
    private InventoryDeductionRequest createInventoryDeductionRequest() {
        InventoryDeductionRequest request = new InventoryDeductionRequest();
        request.setOrderNumber("ORDER-2023-001");

        List<InventoryItemDto> items = new ArrayList<>();
        InventoryItemDto item = new InventoryItemDto();
        item.setProductId(101L);
        item.setReservedQuantity(5);
        items.add(item);

        request.setItems(items);
        return request;
    }

    private Inventory createInventory() {
        Inventory inventory = new Inventory();
        inventory.setId(1L);
        inventory.setProductId(101L);
        inventory.setProductName("Test Product");
        inventory.setTotalQuantity(100);
        inventory.setAvailableQuantity(100);
        inventory.setReservedQuantity(0);
        inventory.setSoldQuantity(0);
        inventory.setStatus(Inventory.InventoryStatus.AVAILABLE);
        return inventory;
    }
}
