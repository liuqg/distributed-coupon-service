package com.example.coupon.domain.service;

import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.exception.CouponRedemptionException;

public interface InventoryService {
    /**
     * 扣减库存
     * @param request 库存扣减请求
     * @throws CouponRedemptionException 扣减失败时抛出
     */
    void deductInventory(InventoryDeductionRequest request) throws CouponRedemptionException;

    /**
     * 恢复库存
     * @param request 库存扣减请求
     */
    void restoreInventory(InventoryDeductionRequest request);
}