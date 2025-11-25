package com.example.coupon.infrastructure.mq;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class CouponRedemptionProducer {
    private final RabbitTemplate rabbitTemplate;

    public CouponRedemptionProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * 发送优惠券核销成功消息
     * @param request 核销请求
     * @param response 核销响应
     */
    public void sendRedemptionSuccessMessage(RedeemCouponRequest request, RedeemCouponResponse response) {
        try {
            // 创建消息体
            RedemptionSuccessMessage message = RedemptionSuccessMessage.builder()
                    .userId(request.getUserId())
                    .couponCode(request.getCouponCode())
                    .couponId(response.getCouponId())
                    .orderNo(request.getOrderNo())
                    .discountAmount(response.getDiscountAmount())
                    .finalAmount(response.getFinalAmount())
                    .build();

            // 发送消息
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.COUPON_REDEMPTION_EXCHANGE,
                    RabbitMQConfig.COUPON_REDEMPTION_ROUTING_KEY,
                    message
            );

            log.info("Successfully sent coupon redemption message: orderNo={}, couponCode={}, userId={}",
                    request.getOrderNo(), request.getCouponCode(), request.getUserId());
        } catch (Exception e) {
            log.error("Failed to send coupon redemption message: orderNo={}, couponCode={}, userId={}, error={}",
                    request.getOrderNo(), request.getCouponCode(), request.getUserId(), e.getMessage(), e);
        }
    }

    // 消息体类
    public static class RedemptionSuccessMessage {
        private Long userId;
        private String couponCode;
        private Long couponId;
        private String orderNo;
        private java.math.BigDecimal discountAmount;
        private java.math.BigDecimal finalAmount;

        // Getters and Setters
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getCouponCode() { return couponCode; }
        public void setCouponCode(String couponCode) { this.couponCode = couponCode; }
        public Long getCouponId() { return couponId; }
        public void setCouponId(Long couponId) { this.couponId = couponId; }
        public String getOrderNo() { return orderNo; }
        public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
        public java.math.BigDecimal getDiscountAmount() { return discountAmount; }
        public void setDiscountAmount(java.math.BigDecimal discountAmount) { this.discountAmount = discountAmount; }
        public java.math.BigDecimal getFinalAmount() { return finalAmount; }
        public void setFinalAmount(java.math.BigDecimal finalAmount) { this.finalAmount = finalAmount; }

        // Builder
        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private final RedemptionSuccessMessage message = new RedemptionSuccessMessage();
            public Builder userId(Long userId) { message.setUserId(userId); return this; }
            public Builder couponCode(String couponCode) { message.setCouponCode(couponCode); return this; }
            public Builder couponId(Long couponId) { message.setCouponId(couponId); return this; }
            public Builder orderNo(String orderNo) { message.setOrderNo(orderNo); return this; }
            public Builder discountAmount(java.math.BigDecimal discountAmount) { message.setDiscountAmount(discountAmount); return this; }
            public Builder finalAmount(java.math.BigDecimal finalAmount) { message.setFinalAmount(finalAmount); return this; }
            public RedemptionSuccessMessage build() { return message; }
        }
    }
}