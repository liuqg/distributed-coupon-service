package com.example.coupon.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RedeemCouponResponse {
    private boolean success;
    private String message;
    private String errorCode;
    private Long couponId;
    private BigDecimal discountAmount;
    private BigDecimal finalAmount;
    private String orderNo;
}