package com.example.coupon.application.service;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.entity.Coupon;
import com.example.coupon.domain.entity.User;
import com.example.coupon.domain.entity.Order;
import com.example.coupon.domain.entity.OrderItem;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.domain.service.CouponRedemptionService;
import com.example.coupon.domain.service.InventoryService;
import com.example.coupon.infrastructure.lock.RedisDistributedLock;
import com.example.coupon.infrastructure.mq.CouponRedemptionProducer;
import com.example.coupon.infrastructure.repository.CouponRepository;
import com.example.coupon.infrastructure.repository.UserRepository;
import com.example.coupon.infrastructure.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CouponRedemptionServiceImpl implements CouponRedemptionService {
    private static final String ERROR_CODE_COUPON_NOT_FOUND = "COUPON_NOT_FOUND";
    private static final String ERROR_CODE_COUPON_EXPIRED = "COUPON_EXPIRED";
    private static final String ERROR_CODE_COUPON_NOT_BELONG_TO_USER = "COUPON_NOT_BELONG_TO_USER";
    private static final String ERROR_CODE_COUPON_ALREADY_USED = "COUPON_ALREADY_USED";
    private static final String ERROR_CODE_COUPON_OUT_OF_USAGE = "COUPON_OUT_OF_USAGE";
    private static final String ERROR_CODE_COUPON_NOT_APPLICABLE = "COUPON_NOT_APPLICABLE";
    private static final String ERROR_CODE_USER_STATUS_INVALID = "USER_STATUS_INVALID";
    private static final String ERROR_CODE_ORDER_ALREADY_EXISTS = "ORDER_ALREADY_EXISTS";
    private static final String ERROR_CODE_INVENTORY_INSUFFICIENT = "INVENTORY_INSUFFICIENT";
    private static final String ERROR_CODE_LOCK_ACQUIRE_FAILED = "LOCK_ACQUIRE_FAILED";
    private static final String ERROR_CODE_UNKNOWN = "UNKNOWN_ERROR";

    private final CouponRepository couponRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final InventoryService inventoryService;
    private final RedisDistributedLock redisDistributedLock;
    private final CouponRedemptionProducer couponRedemptionProducer;

    public CouponRedemptionServiceImpl(
            CouponRepository couponRepository,
            UserRepository userRepository,
            OrderRepository orderRepository,
            InventoryService inventoryService,
            RedisDistributedLock redisDistributedLock,
            CouponRedemptionProducer couponRedemptionProducer) {
        this.couponRepository = couponRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.inventoryService = inventoryService;
        this.redisDistributedLock = redisDistributedLock;
        this.couponRedemptionProducer = couponRedemptionProducer;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RedeemCouponResponse redeemCoupon(RedeemCouponRequest request) throws CouponRedemptionException {
        log.info("Start redeeming coupon: orderNo={}, couponCode={}, userId={}",
                request.getOrderNo(), request.getCouponCode(), request.getUserId());

        // 1. 生成唯一请求ID
        String requestId = UUID.randomUUID().toString();
        String lockKey = redisDistributedLock.getCouponLockKey(request.getCouponCode(), request.getUserId());

        try {
            // 2. 获取分布式锁
            boolean lockAcquired = redisDistributedLock.acquireLock(lockKey, requestId, 30, java.util.concurrent.TimeUnit.SECONDS);
            if (!lockAcquired) {
                log.error("Failed to acquire lock for coupon redemption: orderNo={}, couponCode={}, userId={}",
                        request.getOrderNo(), request.getCouponCode(), request.getUserId());
                throw new CouponRedemptionException(ERROR_CODE_LOCK_ACQUIRE_FAILED, "Failed to acquire lock, please try again later");
            }

            // 3. 执行核销逻辑
            return processCouponRedemption(request);
        } catch (CouponRedemptionException e) {
            log.error("Coupon redemption failed: orderNo={}, couponCode={}, userId={}, errorCode={}, errorMessage={}",
                    request.getOrderNo(), request.getCouponCode(), request.getUserId(), e.getErrorCode(), e.getErrorMessage(), e);
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error during coupon redemption: orderNo={}, couponCode={}, userId={}, error={}",
                    request.getOrderNo(), request.getCouponCode(), request.getUserId(), e.getMessage(), e);
            throw new CouponRedemptionException(ERROR_CODE_UNKNOWN, "Unexpected error occurred, please try again later", e);
        } finally {
            // 4. 释放分布式锁
            boolean lockReleased = redisDistributedLock.releaseLock(lockKey, requestId);
            if (!lockReleased) {
                log.warn("Failed to release lock for coupon redemption: orderNo={}, couponCode={}, userId={}",
                        request.getOrderNo(), request.getCouponCode(), request.getUserId());
            }
        }
    }

    /**
     * 处理优惠券核销逻辑
     * @param request 核销请求
     * @return 核销结果
     * @throws CouponRedemptionException 核销失败时抛出
     */
    private RedeemCouponResponse processCouponRedemption(RedeemCouponRequest request) throws CouponRedemptionException {
        // 1. 校验订单是否已存在
        orderRepository.findByOrderNo(request.getOrderNo())
                .ifPresent(order -> {
                    throw new CouponRedemptionException(ERROR_CODE_ORDER_ALREADY_EXISTS, "Order already exists");
                });

        // 2. 校验用户状态
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new CouponRedemptionException(ERROR_CODE_USER_STATUS_INVALID, "User not found"));
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new CouponRedemptionException(ERROR_CODE_USER_STATUS_INVALID, "User status is invalid");
        }

        // 3. 校验优惠券
        Coupon coupon = couponRepository.findByCouponCodeWithLock(request.getCouponCode())
                .orElseThrow(() -> new CouponRedemptionException(ERROR_CODE_COUPON_NOT_FOUND, "Coupon not found"));

        validateCoupon(coupon, request);

        // 4. 计算折扣金额
        BigDecimal discountAmount = calculateDiscountAmount(coupon, request.getTotalAmount());
        BigDecimal finalAmount = request.getTotalAmount().subtract(discountAmount);

        // 5. 扣减库存
        InventoryDeductionRequest inventoryRequest = buildInventoryDeductionRequest(request);
        try {
            inventoryService.deductInventory(inventoryRequest);
        } catch (CouponRedemptionException e) {
            if (ERROR_CODE_INVENTORY_INSUFFICIENT.equals(e.getErrorCode())) {
                throw e;
            }
            // 其他库存错误，尝试恢复库存
            inventoryService.restoreInventory(inventoryRequest);
            throw e;
        }

        // 6. 更新优惠券使用次数
        updateCouponUsage(coupon);

        // 7. 创建订单
        Order order = createOrder(request, coupon, discountAmount, finalAmount);
        orderRepository.save(order);

        // 8. 发送核销成功消息
        RedeemCouponResponse response = buildSuccessResponse(order, coupon, discountAmount, finalAmount);
        couponRedemptionProducer.sendRedemptionSuccessMessage(request, response);

        log.info("Coupon redemption successful: orderNo={}, couponCode={}, userId={}, discountAmount={}, finalAmount={}",
                request.getOrderNo(), request.getCouponCode(), request.getUserId(), discountAmount, finalAmount);

        return response;
    }

    /**
     * 校验优惠券
     * @param coupon 优惠券
     * @param request 核销请求
     * @throws CouponRedemptionException 校验失败时抛出
     */
    private void validateCoupon(Coupon coupon, RedeemCouponRequest request) throws CouponRedemptionException {
        // 校验优惠券是否属于当前用户
        if (!coupon.getUserId().equals(request.getUserId())) {
            throw new CouponRedemptionException(ERROR_CODE_COUPON_NOT_BELONG_TO_USER, "Coupon does not belong to current user");
        }

        // 校验优惠券状态
        if (!"ACTIVE".equals(coupon.getStatus())) {
            throw new CouponRedemptionException(ERROR_CODE_COUPON_ALREADY_USED, "Coupon is already used or invalid");
        }

        // 校验优惠券有效期
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(coupon.getValidFrom()) || now.isAfter(coupon.getValidTo())) {
            throw new CouponRedemptionException(ERROR_CODE_COUPON_EXPIRED, "Coupon is expired");
        }

        // 校验优惠券使用次数
        if (coupon.getUsedCount() >= coupon.getMaxUsage()) {
            throw new CouponRedemptionException(ERROR_CODE_COUPON_OUT_OF_USAGE, "Coupon has reached maximum usage limit");
        }

        // 校验优惠券适用范围
        if (!isCouponApplicable(coupon, request)) {
            throw new CouponRedemptionException(ERROR_CODE_COUPON_NOT_APPLICABLE, "Coupon is not applicable to this order");
        }
    }

    /**
     * 校验优惠券是否适用于当前订单
     * @param coupon 优惠券
     * @param request 核销请求
     * @return 是否适用
     */
    private boolean isCouponApplicable(Coupon coupon, RedeemCouponRequest request) {
        // 校验满减条件
        if (coupon.getMinOrderAmount() != null && request.getTotalAmount().compareTo(coupon.getMinOrderAmount()) < 0) {
            return false;
        }

        // 校验适用品类
        if (coupon.getApplicableCategories() != null && !coupon.getApplicableCategories().isEmpty()) {
            List<Long> applicableCategories = List.of(coupon.getApplicableCategories().split(","))
                    .stream().map(Long::parseLong).collect(Collectors.toList());
            boolean hasMatchingCategory = request.getOrderItems().stream()
                    .anyMatch(item -> applicableCategories.contains(item.getCategoryId()));
            if (!hasMatchingCategory) {
                return false;
            }
        }

        // 校验适用商品
        if (coupon.getApplicableProducts() != null && !coupon.getApplicableProducts().isEmpty()) {
            List<Long> applicableProducts = List.of(coupon.getApplicableProducts().split(","))
                    .stream().map(Long::parseLong).collect(Collectors.toList());
            boolean hasMatchingProduct = request.getOrderItems().stream()
                    .anyMatch(item -> applicableProducts.contains(item.getProductId()));
            if (!hasMatchingProduct) {
                return false;
            }
        }

        return true;
    }

    /**
     * 计算折扣金额
     * @param coupon 优惠券
     * @param totalAmount 订单总金额
     * @return 折扣金额
     */
    private BigDecimal calculateDiscountAmount(Coupon coupon, BigDecimal totalAmount) {
        BigDecimal discountAmount = BigDecimal.ZERO;

        if ("FIXED_AMOUNT".equals(coupon.getCouponType()) && coupon.getDiscountAmount() != null) {
            discountAmount = coupon.getDiscountAmount();
        } else if ("PERCENTAGE".equals(coupon.getCouponType()) && coupon.getDiscountPercentage() != null) {
            discountAmount = totalAmount.multiply(BigDecimal.valueOf(coupon.getDiscountPercentage())).divide(BigDecimal.valueOf(100));
        }

        // 折扣金额不能超过订单总金额
        return discountAmount.min(totalAmount);
    }

    /**
     * 构建库存扣减请求
     * @param request 核销请求
     * @return 库存扣减请求
     */
    private InventoryDeductionRequest buildInventoryDeductionRequest(RedeemCouponRequest request) {
        List<InventoryDeductionRequest.InventoryItemDto> inventoryItems = request.getOrderItems().stream()
                .map(item -> InventoryDeductionRequest.InventoryItemDto.builder()
                        .productId(item.getProductId())
                        .quantity(item.getQuantity())
                        .build())
                .collect(Collectors.toList());

        return InventoryDeductionRequest.builder()
                .orderNo(request.getOrderNo())
                .inventoryItems(inventoryItems)
                .build();
    }

    /**
     * 更新优惠券使用次数
     * @param coupon 优惠券
     */
    private void updateCouponUsage(Coupon coupon) {
        coupon.setUsedCount(coupon.getUsedCount() + 1);
        if (coupon.getUsedCount() >= coupon.getMaxUsage()) {
            coupon.setStatus("USED");
        }
        coupon.setUpdatedAt(LocalDateTime.now());
        couponRepository.save(coupon);
    }

    /**
     * 创建订单
     * @param request 核销请求
     * @param coupon 优惠券
     * @param discountAmount 折扣金额
     * @param finalAmount 最终金额
     * @return 订单
     */
    private Order createOrder(RedeemCouponRequest request, Coupon coupon, BigDecimal discountAmount, BigDecimal finalAmount) {
        List<OrderItem> orderItems = request.getOrderItems().stream()
                .map(item -> OrderItem.builder()
                        .orderId(null) // 订单ID将由数据库生成
                        .productId(item.getProductId())
                        .productName("Product " + item.getProductId()) // 实际应用中应从商品服务获取
                        .categoryId(item.getCategoryId())
                        .categoryName("Category " + item.getCategoryId()) // 实际应用中应从商品服务获取
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .totalPrice(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                        .build())
                .collect(Collectors.toList());

        return Order.builder()
                .orderNo(request.getOrderNo())
                .userId(request.getUserId())
                .totalAmount(request.getTotalAmount())
                .discountAmount(discountAmount)
                .finalAmount(finalAmount)
                .couponId(coupon.getId())
                .status("PENDING_PAYMENT")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .orderItems(orderItems)
                .build();
    }

    /**
     * 构建成功响应
     * @param order 订单
     * @param coupon 优惠券
     * @param discountAmount 折扣金额
     * @param finalAmount 最终金额
     * @return 成功响应
     */
    private RedeemCouponResponse buildSuccessResponse(Order order, Coupon coupon, BigDecimal discountAmount, BigDecimal finalAmount) {
        return RedeemCouponResponse.builder()
                .success(true)
                .message("Coupon redemption successful")
                .couponId(coupon.getId())
                .discountAmount(discountAmount)
                .finalAmount(finalAmount)
                .orderNo(order.getOrderNo())
                .build();
    }
}