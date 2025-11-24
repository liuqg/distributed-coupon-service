package com.example.coupon.infrastructure.mq;

import com.example.coupon.infrastructure.mq.CouponRedemptionProducer.RedemptionSuccessMessage;
import com.example.coupon.infrastructure.mq.CouponRedemptionProducer.RedemptionFailedMessage;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class CouponRedemptionConsumer {

    /**
     * Listen to coupon redemption success messages
     * @param message Redemption success message
     */
    @RabbitListener(queues = RabbitMQConfig.COUPON_REDEMPTION_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void handleRedemptionSuccess(RedemptionSuccessMessage message) {
        try {
            log.info("Received redemption success message: {}", message.getMessageId());
            log.debug("Message details - Order: {}, Coupon: {}, User: {}, Discount: {}",
                    message.getOrderNumber(),
                    message.getCouponCode(),
                    message.getUserId(),
                    message.getDiscountAmount());

            // TODO: Implement business logic for successful redemption
            // 1. Update user coupon usage history
            // 2. Send notification to user (email/SMS)
            // 3. Update analytics and reporting
            // 4. Any other post-redemption tasks

            log.info("Successfully processed redemption success message: {}", message.getMessageId());
        } catch (Exception e) {
            log.error("Error processing redemption success message: {}", message.getMessageId(), e);
            // Exception will trigger retry mechanism configured in RabbitMQ
            throw e;
        }
    }

    /**
     * Listen to coupon redemption failed messages
     * @param message Redemption failed message
     */
    @RabbitListener(queues = RabbitMQConfig.COUPON_REDEMPTION_FAILED_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void handleRedemptionFailed(RedemptionFailedMessage message) {
        try {
            log.info("Received redemption failed message: {}", message.getMessageId());
            log.debug("Message details - Order: {}, Coupon: {}, User: {}, Error: {}",
                    message.getOrderNumber(),
                    message.getCouponCode(),
                    message.getUserId(),
                    message.getErrorMessage());

            // TODO: Implement business logic for failed redemption
            // 1. Log failed redemption attempt for auditing
            // 2. Notify user about failed redemption (email/SMS)
            // 3. Trigger any compensatory actions
            // 4. Update analytics for failed attempts

            log.info("Successfully processed redemption failed message: {}", message.getMessageId());
        } catch (Exception e) {
            log.error("Error processing redemption failed message: {}", message.getMessageId(), e);
            // Exception will trigger retry mechanism configured in RabbitMQ
            throw e;
        }
    }

    /**
     * Listen to dead letter queue messages
     * @param message Dead letter message
     */
    @RabbitListener(queues = RabbitMQConfig.DEAD_LETTER_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void handleDeadLetter(Object message) {
        try {
            log.error("Received dead letter message: {}", message);
            // TODO: Implement dead letter processing
            // 1. Log dead letter for investigation
            // 2. Notify support team
            // 3. Implement manual retry or cleanup process
        } catch (Exception e) {
            log.error("Error processing dead letter message", e);
        }
    }
}
