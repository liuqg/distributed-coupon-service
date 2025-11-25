package com.example.coupon.application.service;

import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.entity.Inventory;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.infrastructure.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class InventoryServiceImplTest {
    @Mock
    private InventoryRepository inventoryRepository;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    private InventoryDeductionRequest request;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        // 初始化测试数据
        request = InventoryDeductionRequest.builder()
                .orderNo("ORDER_001")
                .inventoryItems(Collections.singletonList(
                        InventoryDeductionRequest.InventoryItemDto.builder()
                                .productId(1L)
                                .quantity(2)
                                .build()
                ))
                .build();

        inventory = Inventory.builder()
                .id(1L)
                .productId(1L)
                .totalStock(10)
                .availableStock(10)
                .reservedStock(0)
                .status("ACTIVE")
                .build();
    }

    @Test
    void testDeductInventory_Success() throws CouponRedemptionException {
        // 模拟依赖
        when(inventoryRepository.findByProductIdWithLock(1L)).thenReturn(Optional.of(inventory));

        // 执行测试
        inventoryService.deductInventory(request);

        // 验证结果
        assertEquals(8, inventory.getAvailableStock());
        assertEquals(2, inventory.getReservedStock());

        // 验证依赖调用
        verify(inventoryRepository, times(1)).findByProductIdWithLock(1L);
        verify(inventoryRepository, times(1)).save(inventory);
    }

    @Test
    void testDeductInventory_InventoryNotFound() {
        // 模拟依赖
        when(inventoryRepository.findByProductIdWithLock(1L)).thenReturn(Optional.empty());

        // 执行测试并验证结果
        CouponRedemptionException exception = assertThrows(CouponRedemptionException.class,
                () -> inventoryService.deductInventory(request));

        assertEquals("INVENTORY_NOT_FOUND", exception.getErrorCode());
        assertEquals("Inventory not found for product: 1", exception.getErrorMessage());

        // 验证依赖调用
        verify(inventoryRepository, times(1)).findByProductIdWithLock(1L);
        verify(inventoryRepository, never()).save(any(Inventory.class));
    }

    @Test
    void testDeductInventory_InsufficientInventory() {
        // 修改库存数量为不足
        inventory.setAvailableStock(1);

        // 模拟依赖
        when(inventoryRepository.findByProductIdWithLock(1L)).thenReturn(Optional.of(inventory));

        // 执行测试并验证结果
        CouponRedemptionException exception = assertThrows(CouponRedemptionException.class,
                () -> inventoryService.deductInventory(request));

        assertEquals("INVENTORY_INSUFFICIENT", exception.getErrorCode());
        assertEquals("Insufficient inventory for product: 1, available: 1, required: 2", exception.getErrorMessage());

        // 验证依赖调用
        verify(inventoryRepository, times(1)).findByProductIdWithLock(1L);
        verify(inventoryRepository, never()).save(any(Inventory.class));
    }

    @Test
    void testRestoreInventory_Success() {
        // 初始化库存为已扣减状态
        inventory.setAvailableStock(8);
        inventory.setReservedStock(2);

        // 模拟依赖
        when(inventoryRepository.findByProductIdIn(Collections.singletonList(1L))).thenReturn(Collections.singletonList(inventory));

        // 执行测试
        inventoryService.restoreInventory(request);

        // 验证结果
        assertEquals(10, inventory.getAvailableStock());
        assertEquals(0, inventory.getReservedStock());

        // 验证依赖调用
        verify(inventoryRepository, times(1)).findByProductIdIn(Collections.singletonList(1L));
        verify(inventoryRepository, times(1)).save(inventory);
    }

    @Test
    void testRestoreInventory_InventoryNotFound() {
        // 模拟依赖
        when(inventoryRepository.findByProductIdIn(Collections.singletonList(1L))).thenReturn(Collections.emptyList());

        // 执行测试（应该不会抛出异常）
        assertDoesNotThrow(() -> inventoryService.restoreInventory(request));

        // 验证依赖调用
        verify(inventoryRepository, times(1)).findByProductIdIn(Collections.singletonList(1L));
        verify(inventoryRepository, never()).save(any(Inventory.class));
    }
}
