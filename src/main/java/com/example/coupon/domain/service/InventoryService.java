package com.example.coupon.domain.service;

import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.exception.InventoryException;

public interface InventoryService {
    /**
     * 预占库存
     * @param request 库存预占请求
     * @throws InventoryException 预占失败时抛出
     */
    void reserveInventory(InventoryDeductionRequest request) throws InventoryException;

    /**
     * 确认库存扣减
     * @param request 库存扣减请求
     * @throws InventoryException 确认失败时抛出
     */
    void confirmInventoryDeduction(InventoryDeductionRequest request) throws InventoryException;

    /**
     * 取消库存预占
     * @param request 库存取消请求
     * @throws InventoryException 取消失败时抛出
     */
    void cancelInventoryReservation(InventoryDeductionRequest request) throws InventoryException;

    /**
     * 检查库存是否充足
     * @param productId 商品ID
     * @param quantity 数量
     * @return 是否充足
     */
    boolean checkInventoryAvailability(Long productId, Integer quantity);
}
