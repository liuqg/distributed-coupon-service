package com.example.coupon.domain.service;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.exception.CouponRedemptionException;

public interface CouponRedemptionService {
    /**
     * 核销优惠券
     * @param request 核销请求
     * @return 核销结果
     * @throws CouponRedemptionException 核销失败时抛出
     */
    RedeemCouponResponse redeemCoupon(RedeemCouponRequest request) throws CouponRedemptionException;

    /**
     * 取消优惠券核销
     * @param orderNumber 订单号
     * @param couponCode 优惠券码
     * @throws CouponRedemptionException 取消失败时抛出
     */
    void cancelCouponRedemption(String orderNumber, String couponCode) throws CouponRedemptionException;

    /**
     * 验证优惠券是否可以被核销
     * @param request 核销请求
     * @throws CouponRedemptionException 验证失败时抛出
     */
    void validateCoupon(RedeemCouponRequest request) throws CouponRedemptionException;
}
