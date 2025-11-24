package com.example.coupon.infrastructure.mq;

import com.example.coupon.domain.dto.RedeemCouponResponse;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.stereotype.Component;
import lombok.RequiredArgsConstructor;
import java.time.LocalDateTime;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CouponRedemptionProducer {

    private final RabbitTemplate rabbitTemplate;

    /**
     * Send coupon redemption success message
     * @param orderNumber Order number
     * @param couponCode Coupon code
     * @param userId User ID
     * @param discountAmount Discount amount
     * @param finalAmount Final order amount
     */
    public void sendRedemptionSuccessMessage(
            String orderNumber,
            String couponCode,
            Long userId,
            Double discountAmount,
            Double finalAmount) {

        RedemptionSuccessMessage message = new RedemptionSuccessMessage();
        message.setMessageId(UUID.randomUUID().toString());
        message.setOrderNumber(orderNumber);
        message.setCouponCode(couponCode);
        message.setUserId(userId);
        message.setDiscountAmount(discountAmount);
        message.setFinalAmount(finalAmount);
        message.setRedemptionTime(LocalDateTime.now());
        message.setTimestamp(System.currentTimeMillis());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.COUPON_EXCHANGE,
                RabbitMQConfig.COUPON_REDEMPTION_ROUTING_KEY,
                message,
                messagePostProcessor(message.getMessageId())
        );
    }

    /**
     * Send coupon redemption failed message
     * @param orderNumber Order number
     * @param couponCode Coupon code
     * @param userId User ID
     * @param errorMessage Error message
     */
    public void sendRedemptionFailedMessage(
            String orderNumber,
            String couponCode,
            Long userId,
            String errorMessage) {

        RedemptionFailedMessage message = new RedemptionFailedMessage();
        message.setMessageId(UUID.randomUUID().toString());
        message.setOrderNumber(orderNumber);
        message.setCouponCode(couponCode);
        message.setUserId(userId);
        message.setErrorMessage(errorMessage);
        message.setTimestamp(System.currentTimeMillis());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.COUPON_EXCHANGE,
                RabbitMQConfig.COUPON_REDEMPTION_FAILED_ROUTING_KEY,
                message,
                messagePostProcessor(message.getMessageId())
        );
    }

    /**
     * Create message post processor for setting correlation ID
     * @param messageId Message ID
     * @return Message post processor
     */
    private MessagePostProcessor messagePostProcessor(String messageId) {
        return message -> {
            message.getMessageProperties().setCorrelationId(messageId);
            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            return message;
        };
    }

    // Message DTOs
    public static class RedemptionSuccessMessage {
        private String messageId;
        private String orderNumber;
        private String couponCode;
        private Long userId;
        private Double discountAmount;
        private Double finalAmount;
        private LocalDateTime redemptionTime;
        private Long timestamp;

        // Getters and Setters
        public String getMessageId() { return messageId; }
        public void setMessageId(String messageId) { this.messageId = messageId; }
        public String getOrderNumber() { return orderNumber; }
        public void setOrderNumber(String orderNumber) { this.orderNumber = orderNumber; }
        public String getCouponCode() { return couponCode; }
        public void setCouponCode(String couponCode) { this.couponCode = couponCode; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public Double getDiscountAmount() { return discountAmount; }
        public void setDiscountAmount(Double discountAmount) { this.discountAmount = discountAmount; }
        public Double getFinalAmount() { return finalAmount; }
        public void setFinalAmount(Double finalAmount) { this.finalAmount = finalAmount; }
        public LocalDateTime getRedemptionTime() { return redemptionTime; }
        public void setRedemptionTime(LocalDateTime redemptionTime) { this.redemptionTime = redemptionTime; }
        public Long getTimestamp() { return timestamp; }
        public void setTimestamp(Long timestamp) { this.timestamp = timestamp; }
    }

    public static class RedemptionFailedMessage {
        private String messageId;
        private String orderNumber;
        private String couponCode;
        private Long userId;
        private String errorMessage;
        private Long timestamp;

        // Getters and Setters
        public String getMessageId() { return messageId; }
        public void setMessageId(String messageId) { this.messageId = messageId; }
        public String getOrderNumber() { return orderNumber; }
        public void setOrderNumber(String orderNumber) { this.orderNumber = orderNumber; }
        public String getCouponCode() { return couponCode; }
        public void setCouponCode(String couponCode) { this.couponCode = couponCode; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        public Long getTimestamp() { return timestamp; }
        public void setTimestamp(Long timestamp) { this.timestamp = timestamp; }
    }
}
