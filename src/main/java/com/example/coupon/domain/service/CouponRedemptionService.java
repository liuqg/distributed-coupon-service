package com.example.coupon.domain.service;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.exception.CouponRedemptionException;

public interface CouponRedemptionService {
    /**
     * 核销优惠券
     * @param request 优惠券核销请求
     * @return 核销结果
     * @throws CouponRedemptionException 核销失败时抛出
     */
    RedeemCouponResponse redeemCoupon(RedeemCouponRequest request) throws CouponRedemptionException;
}