package com.example.coupon.infrastructure.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RedemptionSuccessMessage {
    private Long userId;
    private String couponCode;
    private Long couponId;
    private String orderNo;
    private BigDecimal discountAmount;
    private BigDecimal finalAmount;
}
