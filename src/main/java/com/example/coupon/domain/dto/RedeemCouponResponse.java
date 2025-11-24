package com.example.coupon.domain.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class RedeemCouponResponse {

    public enum RedemptionStatus {
        SUCCESS, FAILED, INVALID_COUPON, EXPIRED, INSUFFICIENT_FUNDS, INVENTORY_SHORTAGE
    }

    private String orderNumber;
    private String couponCode;
    private RedemptionStatus status;
    private BigDecimal discountAmount;
    private BigDecimal finalAmount;
    private LocalDateTime redemptionTime;
    private String message;

    // Static factory methods for easy response creation
    public static RedeemCouponResponse success(String orderNumber, String couponCode, BigDecimal discountAmount, BigDecimal finalAmount) {
        RedeemCouponResponse response = new RedeemCouponResponse();
        response.setOrderNumber(orderNumber);
        response.setCouponCode(couponCode);
        response.setStatus(RedemptionStatus.SUCCESS);
        response.setDiscountAmount(discountAmount);
        response.setFinalAmount(finalAmount);
        response.setRedemptionTime(LocalDateTime.now());
        response.setMessage("Coupon redeemed successfully");
        return response;
    }

    public static RedeemCouponResponse failure(String orderNumber, String couponCode, RedemptionStatus status, String message) {
        RedeemCouponResponse response = new RedeemCouponResponse();
        response.setOrderNumber(orderNumber);
        response.setCouponCode(couponCode);
        response.setStatus(status);
        response.setDiscountAmount(BigDecimal.ZERO);
        response.setFinalAmount(null);
        response.setRedemptionTime(LocalDateTime.now());
        response.setMessage(message);
        return response;
    }
}
