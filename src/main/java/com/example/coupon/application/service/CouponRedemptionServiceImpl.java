package com.example.coupon.application.service;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.entity.Coupon;
import com.example.coupon.domain.entity.Order;
import com.example.coupon.domain.entity.OrderItem;
import com.example.coupon.domain.entity.OrderCoupon;
import com.example.coupon.domain.entity.User;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.domain.exception.InventoryException;
import com.example.coupon.domain.service.CouponRedemptionService;
import com.example.coupon.domain.service.InventoryService;
import com.example.coupon.infrastructure.repository.CouponRepository;
import com.example.coupon.infrastructure.repository.OrderRepository;
import com.example.coupon.infrastructure.repository.UserRepository;
import com.example.coupon.infrastructure.lock.RedisDistributedLock;
import com.example.coupon.infrastructure.mq.CouponRedemptionProducer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CouponRedemptionServiceImpl implements CouponRedemptionService {

    private final CouponRepository couponRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final InventoryService inventoryService;
    private final RedisDistributedLock distributedLock;
    private final CouponRedemptionProducer mqProducer;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RedeemCouponResponse redeemCoupon(RedeemCouponRequest request) throws CouponRedemptionException {
        String lockName = "coupon-redemption:" + request.getCouponCode() + ":" + request.getOrderNumber();
        String lockToken = null;

        try {
            // Acquire distributed lock to prevent duplicate redemption
            lockToken = distributedLock.acquireLock(lockName);
            if (lockToken == null) {
                log.error("Failed to acquire distributed lock for coupon redemption: {}", lockName);
                throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.DISTRIBUTED_LOCK_FAILED);
            }

            // Validate coupon before redemption
            validateCoupon(request);

            // Get coupon with lock
            Coupon coupon = couponRepository.findByCouponCodeWithLock(request.getCouponCode())
                    .orElseThrow(() -> new CouponRedemptionException(CouponRedemptionException.ErrorCode.COUPON_NOT_FOUND));

            // Calculate discount amount
            BigDecimal discountAmount = calculateDiscountAmount(coupon, request);
            BigDecimal finalAmount = request.getOrderTotalAmount().subtract(discountAmount);
            if (finalAmount.compareTo(BigDecimal.ZERO) < 0) {
                finalAmount = BigDecimal.ZERO;
            }

            // Create order and related entities
            Order order = createOrder(request, coupon, discountAmount, finalAmount);
            orderRepository.save(order);

            // Mark coupon as used
            coupon.markAsUsed();
            couponRepository.save(coupon);

            try {
                // Reserve inventory for the order
                InventoryDeductionRequest inventoryRequest = InventoryDeductionRequest.fromRedeemRequest(request);
                inventoryService.reserveInventory(inventoryRequest);
            } catch (InventoryException e) {
                log.error("Inventory reservation failed for order: {}", request.getOrderNumber(), e);
                throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.INVENTORY_SHORTAGE, e.getMessage());
            }

            // Send success message to MQ for asynchronous processing
            mqProducer.sendRedemptionSuccessMessage(
                    order.getOrderNumber(),
                    coupon.getCouponCode(),
                    order.getUserId(),
                    discountAmount.doubleValue(),
                    finalAmount.doubleValue()
            );

            log.info("Coupon redeemed successfully: Order={}, Coupon={}, Discount={}",
                    order.getOrderNumber(), coupon.getCouponCode(), discountAmount);

            return RedeemCouponResponse.success(order.getOrderNumber(), coupon.getCouponCode(), discountAmount, finalAmount);

        } catch (CouponRedemptionException e) {
            log.error("Coupon redemption failed: Order={}, Coupon={}, Error={}",
                    request.getOrderNumber(), request.getCouponCode(), e.getMessage());
            
            // Send failed message to MQ
            mqProducer.sendRedemptionFailedMessage(
                    request.getOrderNumber(),
                    request.getCouponCode(),
                    request.getUserId(),
                    e.getMessage()
            );
            
            return RedeemCouponResponse.failure(
                    request.getOrderNumber(),
                    request.getCouponCode(),
                    mapErrorCodeToStatus(e.getErrorCode()),
                    e.getMessage()
            );
        } finally {
            // Release distributed lock
            if (lockToken != null) {
                distributedLock.releaseLock(lockName, lockToken);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelCouponRedemption(String orderNumber, String couponCode) throws CouponRedemptionException {
        // Implementation for canceling coupon redemption
        // This would typically involve:
        // 1. Finding the order and coupon
        // 2. Marking the coupon as available again
        // 3. Restoring inventory
        // 4. Sending cancellation message to MQ
        throw new UnsupportedOperationException("Cancel operation not implemented yet");
    }

    @Override
    public void validateCoupon(RedeemCouponRequest request) throws CouponRedemptionException {
        // Check if order already exists
        if (orderRepository.existsByOrderNumberAndCouponCode(request.getOrderNumber(), request.getCouponCode())) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.ORDER_ALREADY_EXISTS);
        }

        // Check if coupon exists and is available
        Coupon coupon = couponRepository.findByCouponCode(request.getCouponCode())
                .orElseThrow(() -> new CouponRedemptionException(CouponRedemptionException.ErrorCode.COUPON_NOT_FOUND));

        // Check if coupon is expired
        if (coupon.isExpired()) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.COUPON_EXPIRED);
        }

        // Check if coupon is already used
        if (coupon.getStatus() == Coupon.CouponStatus.USED) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.COUPON_ALREADY_USED);
        }

        // Check if coupon belongs to the user
        if (!coupon.getUserId().equals(request.getUserId())) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.COUPON_NOT_BELONG_TO_USER);
        }

        // Check if coupon has sufficient quantity
        if (coupon.getUsedQuantity() >= coupon.getTotalQuantity()) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.COUPON_QUANTITY_EXCEEDED);
        }

        // Check if user is valid
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new CouponRedemptionException(CouponRedemptionException.ErrorCode.USER_STATUS_INVALID));

        if (!user.isActive()) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.USER_STATUS_INVALID);
        }

        if (!user.canUseCoupons()) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.USER_CREDIT_INSUFFICIENT);
        }

        // Check if order meets minimum amount requirement
        if (coupon.getMinOrderAmount() != null && 
            request.getOrderTotalAmount().compareTo(coupon.getMinOrderAmount()) < 0) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.MIN_ORDER_AMOUNT_NOT_MET);
        }

        // Check if coupon is applicable to order items
        if (!isCouponApplicableToOrder(coupon, request)) {
            throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.COUPON_NOT_APPLICABLE);
        }

        // Check inventory availability
        checkInventoryAvailability(request);
    }

    /**
     * Check if coupon is applicable to the order
     */
    private boolean isCouponApplicableToOrder(Coupon coupon, RedeemCouponRequest request) {
        // If no specific categories or products are defined, coupon is applicable to all
        if ((coupon.getApplicableCategories() == null || coupon.getApplicableCategories().isEmpty()) &&
            (coupon.getApplicableProducts() == null || coupon.getApplicableProducts().isEmpty())) {
            return true;
        }

        // Check if any order item matches applicable categories
        if (coupon.getApplicableCategories() != null && !coupon.getApplicableCategories().isEmpty()) {
            List<Long> applicableCategoryIds = parseIds(coupon.getApplicableCategories());
            boolean hasMatchingCategory = request.getOrderItems().stream()
                    .anyMatch(item -> applicableCategoryIds.contains(item.getCategoryId()));
            if (hasMatchingCategory) {
                return true;
            }
        }

        // Check if any order item matches applicable products
        if (coupon.getApplicableProducts() != null && !coupon.getApplicableProducts().isEmpty()) {
            List<Long> applicableProductIds = parseIds(coupon.getApplicableProducts());
            boolean hasMatchingProduct = request.getOrderItems().stream()
                    .anyMatch(item -> applicableProductIds.contains(item.getProductId()));
            if (hasMatchingProduct) {
                return true;
            }
        }

        return false;
    }

    /**
     * Check if inventory is available for all order items
     */
    private void checkInventoryAvailability(RedeemCouponRequest request) throws CouponRedemptionException {
        for (RedeemCouponRequest.OrderItemDto item : request.getOrderItems()) {
            boolean isAvailable = inventoryService.checkInventoryAvailability(item.getProductId(), item.getQuantity());
            if (!isAvailable) {
                throw new CouponRedemptionException(CouponRedemptionException.ErrorCode.INVENTORY_SHORTAGE,
                        "Insufficient inventory for product: " + item.getProductId());
            }
        }
    }

    /**
     * Calculate discount amount based on coupon type
     */
    private BigDecimal calculateDiscountAmount(Coupon coupon, RedeemCouponRequest request) {
        switch (coupon.getType()) {
            case FLAT_DISCOUNT:
                return calculateFlatDiscount(coupon, request);
            case PERCENTAGE_DISCOUNT:
                return calculatePercentageDiscount(coupon, request);
            case FREE_SHIPPING:
                return calculateFreeShippingDiscount(coupon, request);
            default:
                return BigDecimal.ZERO;
        }
    }

    private BigDecimal calculateFlatDiscount(Coupon coupon, RedeemCouponRequest request) {
        BigDecimal discount = coupon.getDiscountValue();
        // Ensure discount doesn't exceed order total
        if (discount.compareTo(request.getOrderTotalAmount()) > 0) {
            return request.getOrderTotalAmount();
        }
        return discount;
    }

    private BigDecimal calculatePercentageDiscount(Coupon coupon, RedeemCouponRequest request) {
        BigDecimal discount = request.getOrderTotalAmount()
                .multiply(coupon.getDiscountValue())
                .divide(BigDecimal.valueOf(100));
        
        // Apply max discount limit if specified
        if (coupon.getMaxDiscountAmount() != null && 
            discount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
            return coupon.getMaxDiscountAmount();
        }
        
        return discount;
    }

    private BigDecimal calculateFreeShippingDiscount(Coupon coupon, RedeemCouponRequest request) {
        // For free shipping coupon, we might need to calculate shipping cost
        // This is a simplified implementation
        return BigDecimal.ZERO;
    }

    /**
     * Create order entity from request
     */
    private Order createOrder(RedeemCouponRequest request, Coupon coupon, 
                           BigDecimal discountAmount, BigDecimal finalAmount) {
        Order order = new Order();
        order.setOrderNumber(request.getOrderNumber());
        order.setUserId(request.getUserId());
        order.setTotalAmount(request.getOrderTotalAmount());
        order.setDiscountAmount(discountAmount);
        order.setFinalAmount(finalAmount);
        order.setStatus(Order.OrderStatus.PENDING);
        order.setOrderDate(LocalDateTime.now());

        // Create order items
        List<OrderItem> orderItems = request.getOrderItems().stream()
                .map(itemDto -> {
                    OrderItem orderItem = new OrderItem();
                    orderItem.setOrder(order);
                    orderItem.setProductId(itemDto.getProductId());
                    orderItem.setProductName(itemDto.getProductName());
                    orderItem.setCategoryId(itemDto.getCategoryId());
                    orderItem.setCategoryName(itemDto.getCategoryName());
                    orderItem.setQuantity(itemDto.getQuantity());
                    orderItem.setUnitPrice(itemDto.getUnitPrice());
                    orderItem.calculateTotalPrice();
                    return orderItem;
                })
                .collect(Collectors.toList());
        order.setOrderItems(orderItems);

        // Create order coupon association
        OrderCoupon orderCoupon = new OrderCoupon();
        orderCoupon.setOrder(order);
        orderCoupon.setCoupon(coupon);
        orderCoupon.setCouponCode(coupon.getCouponCode());
        orderCoupon.setDiscountAmount(discountAmount);
        orderCoupon.setCouponType(coupon.getType().name());
        order.setOrderCoupons(List.of(orderCoupon));

        return order;
    }

    /**
     * Parse comma-separated IDs string to list of Long
     */
    private List<Long> parseIds(String idsString) {
        if (idsString == null || idsString.isEmpty()) {
            return List.of();
        }
        return List.of(idsString.split(","))
                .stream()
                .map(String::trim)
                .map(Long::parseLong)
                .collect(Collectors.toList());
    }

    /**
     * Map error code to response status
     */
    private RedeemCouponResponse.RedemptionStatus mapErrorCodeToStatus(CouponRedemptionException.ErrorCode errorCode) {
        switch (errorCode) {
            case COUPON_NOT_FOUND:
            case COUPON_NOT_BELONG_TO_USER:
                return RedeemCouponResponse.RedemptionStatus.INVALID_COUPON;
            case COUPON_EXPIRED:
                return RedeemCouponResponse.RedemptionStatus.EXPIRED;
            case MIN_ORDER_AMOUNT_NOT_MET:
                return RedeemCouponResponse.RedemptionStatus.INSUFFICIENT_FUNDS;
            case INVENTORY_SHORTAGE:
                return RedeemCouponResponse.RedemptionStatus.INVENTORY_SHORTAGE;
            default:
                return RedeemCouponResponse.RedemptionStatus.FAILED;
        }
    }
}
