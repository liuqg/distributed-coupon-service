package com.example.coupon.application.service;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.entity.Coupon;
import com.example.coupon.domain.entity.User;
import com.example.coupon.domain.entity.Order;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.infrastructure.lock.RedisDistributedLock;
import com.example.coupon.infrastructure.mq.CouponRedemptionProducer;
import com.example.coupon.infrastructure.repository.CouponRepository;
import com.example.coupon.infrastructure.repository.UserRepository;
import com.example.coupon.infrastructure.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CouponRedemptionServiceImplTest {
    @Mock
    private CouponRepository couponRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private RedisDistributedLock redisDistributedLock;

    @Mock
    private CouponRedemptionProducer couponRedemptionProducer;

    @InjectMocks
    private CouponRedemptionServiceImpl couponRedemptionService;

    private RedeemCouponRequest request;
    private Coupon coupon;
    private User user;

    @BeforeEach
    void setUp() {
        // 初始化测试数据
        request = RedeemCouponRequest.builder()
                .userId(1L)
                .couponCode("TEST_COUPON_001")
                .orderNo("ORDER_001")
                .totalAmount(new BigDecimal(100))
                .orderItems(Collections.singletonList(
                        RedeemCouponRequest.OrderItemDto.builder()
                                .productId(1L)
                                .categoryId(1L)
                                .quantity(1)
                                .unitPrice(new BigDecimal(100))
                                .build()
                ))
                .build();

        coupon = Coupon.builder()
                .id(1L)
                .userId(1L)
                .couponCode("TEST_COUPON_001")
                .couponType("FIXED_AMOUNT")
                .discountAmount(new BigDecimal(10))
                .minOrderAmount(new BigDecimal(50))
                .validFrom(LocalDateTime.now().minusDays(1))
                .validTo(LocalDateTime.now().plusDays(1))
                .maxUsage(1)
                .usedCount(0)
                .status("ACTIVE")
                .createdAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusDays(2))
                .build();

        user = User.builder()
                .id(1L)
                .username("test_user")
                .email("test@example.com")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now().minusDays(3))
                .updatedAt(LocalDateTime.now().minusDays(3))
                .build();
    }

    @Test
    void testRedeemCoupon_Success() throws CouponRedemptionException {
        // 模拟依赖
        when(orderRepository.findByOrderNo(request.getOrderNo())).thenReturn(Optional.empty());
        when(userRepository.findById(request.getUserId())).thenReturn(Optional.of(user));
        when(couponRepository.findByCouponCodeWithLock(request.getCouponCode())).thenReturn(Optional.of(coupon));
        when(redisDistributedLock.acquireLock(anyString(), anyString(), anyLong(), any())).thenReturn(true);
        doNothing().when(inventoryService).deductInventory(any(InventoryDeductionRequest.class));
        doNothing().when(couponRedemptionProducer).sendRedemptionSuccessMessage(any(RedeemCouponRequest.class), any(RedeemCouponResponse.class));

        // 执行测试
        RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);

        // 验证结果
        assertTrue(response.isSuccess());
        assertEquals("Coupon redemption successful", response.getMessage());
        assertEquals(coupon.getId(), response.getCouponId());
        assertEquals(new BigDecimal(10), response.getDiscountAmount());
        assertEquals(new BigDecimal(90), response.getFinalAmount());
        assertEquals(request.getOrderNo(), response.getOrderNo());

        // 验证依赖调用
        verify(orderRepository, times(1)).findByOrderNo(request.getOrderNo());
        verify(userRepository, times(1)).findById(request.getUserId());
        verify(couponRepository, times(1)).findByCouponCodeWithLock(request.getCouponCode());
        verify(inventoryService, times(1)).deductInventory(any(InventoryDeductionRequest.class));
        verify(couponRepository, times(1)).save(coupon);
        verify(orderRepository, times(1)).save(any(Order.class));
        verify(couponRedemptionProducer, times(1)).sendRedemptionSuccessMessage(any(RedeemCouponRequest.class), any(RedeemCouponResponse.class));
        verify(redisDistributedLock, times(1)).releaseLock(anyString(), anyString());
    }

    @Test
    void testRedeemCoupon_CouponNotFound() {
        // 模拟依赖
        when(orderRepository.findByOrderNo(request.getOrderNo())).thenReturn(Optional.empty());
        when(userRepository.findById(request.getUserId())).thenReturn(Optional.of(user));
        when(couponRepository.findByCouponCodeWithLock(request.getCouponCode())).thenReturn(Optional.empty());
        when(redisDistributedLock.acquireLock(anyString(), anyString(), anyLong(), any())).thenReturn(true);

        // 执行测试并验证结果
        CouponRedemptionException exception = assertThrows(CouponRedemptionException.class,
                () -> couponRedemptionService.redeemCoupon(request));

        assertEquals("COUPON_NOT_FOUND", exception.getErrorCode());
        assertEquals("Coupon not found", exception.getErrorMessage());

        // 验证依赖调用
        verify(orderRepository, times(1)).findByOrderNo(request.getOrderNo());
        verify(userRepository, times(1)).findById(request.getUserId());
        verify(couponRepository, times(1)).findByCouponCodeWithLock(request.getCouponCode());
        verify(inventoryService, never()).deductInventory(any(InventoryDeductionRequest.class));
        verify(couponRepository, never()).save(any(Coupon.class));
        verify(orderRepository, never()).save(any(Order.class));
        verify(couponRedemptionProducer, never()).sendRedemptionSuccessMessage(any(RedeemCouponRequest.class), any(RedeemCouponResponse.class));
        verify(redisDistributedLock, times(1)).releaseLock(anyString(), anyString());
    }

    @Test
    void testRedeemCoupon_CouponExpired() {
        // 修改优惠券有效期为已过期
        coupon.setValidTo(LocalDateTime.now().minusDays(1));

        // 模拟依赖
        when(orderRepository.findByOrderNo(request.getOrderNo())).thenReturn(Optional.empty());
        when(userRepository.findById(request.getUserId())).thenReturn(Optional.of(user));
        when(couponRepository.findByCouponCodeWithLock(request.getCouponCode())).thenReturn(Optional.of(coupon));
        when(redisDistributedLock.acquireLock(anyString(), anyString(), anyLong(), any())).thenReturn(true);

        // 执行测试并验证结果
        CouponRedemptionException exception = assertThrows(CouponRedemptionException.class,
                () -> couponRedemptionService.redeemCoupon(request));

        assertEquals("COUPON_EXPIRED", exception.getErrorCode());
        assertEquals("Coupon is expired", exception.getErrorMessage());

        // 验证依赖调用
        verify(orderRepository, times(1)).findByOrderNo(request.getOrderNo());
        verify(userRepository, times(1)).findById(request.getUserId());
        verify(couponRepository, times(1)).findByCouponCodeWithLock(request.getCouponCode());
        verify(inventoryService, never()).deductInventory(any(InventoryDeductionRequest.class));
        verify(couponRepository, never()).save(any(Coupon.class));
        verify(orderRepository, never()).save(any(Order.class));
        verify(couponRedemptionProducer, never()).sendRedemptionSuccessMessage(any(RedeemCouponRequest.class), any(RedeemCouponResponse.class));
        verify(redisDistributedLock, times(1)).releaseLock(anyString(), anyString());
    }

    @Test
    void testRedeemCoupon_CouponNotBelongToUser() {
        // 修改优惠券所属用户ID
        coupon.setUserId(2L);

        // 模拟依赖
        when(orderRepository.findByOrderNo(request.getOrderNo())).thenReturn(Optional.empty());
        when(userRepository.findById(request.getUserId())).thenReturn(Optional.of(user));
        when(couponRepository.findByCouponCodeWithLock(request.getCouponCode())).thenReturn(Optional.of(coupon));
        when(redisDistributedLock.acquireLock(anyString(), anyString(), anyLong(), any())).thenReturn(true);

        // 执行测试并验证结果
        CouponRedemptionException exception = assertThrows(CouponRedemptionException.class,
                () -> couponRedemptionService.redeemCoupon(request));

        assertEquals("COUPON_NOT_BELONG_TO_USER", exception.getErrorCode());
        assertEquals("Coupon does not belong to current user", exception.getErrorMessage());

        // 验证依赖调用
        verify(orderRepository, times(1)).findByOrderNo(request.getOrderNo());
        verify(userRepository, times(1)).findById(request.getUserId());
        verify(couponRepository, times(1)).findByCouponCodeWithLock(request.getCouponCode());
        verify(inventoryService, never()).deductInventory(any(InventoryDeductionRequest.class));
        verify(couponRepository, never()).save(any(Coupon.class));
        verify(orderRepository, never()).save(any(Order.class));
        verify(couponRedemptionProducer, never()).sendRedemptionSuccessMessage(any(RedeemCouponRequest.class), any(RedeemCouponResponse.class));
        verify(redisDistributedLock, times(1)).releaseLock(anyString(), anyString());
    }

    @Test
    void testRedeemCoupon_InventoryInsufficient() {
        // 模拟依赖
        when(orderRepository.findByOrderNo(request.getOrderNo())).thenReturn(Optional.empty());
        when(userRepository.findById(request.getUserId())).thenReturn(Optional.of(user));
        when(couponRepository.findByCouponCodeWithLock(request.getCouponCode())).thenReturn(Optional.of(coupon));
        when(redisDistributedLock.acquireLock(anyString(), anyString(), anyLong(), any())).thenReturn(true);
        doThrow(new CouponRedemptionException("INVENTORY_INSUFFICIENT", "Insufficient inventory"))
                .when(inventoryService).deductInventory(any(InventoryDeductionRequest.class));

        // 执行测试并验证结果
        CouponRedemptionException exception = assertThrows(CouponRedemptionException.class,
                () -> couponRedemptionService.redeemCoupon(request));

        assertEquals("INVENTORY_INSUFFICIENT", exception.getErrorCode());
        assertEquals("Insufficient inventory", exception.getErrorMessage());

        // 验证依赖调用
        verify(orderRepository, times(1)).findByOrderNo(request.getOrderNo());
        verify(userRepository, times(1)).findById(request.getUserId());
        verify(couponRepository, times(1)).findByCouponCodeWithLock(request.getCouponCode());
        verify(inventoryService, times(1)).deductInventory(any(InventoryDeductionRequest.class));
        verify(couponRepository, never()).save(any(Coupon.class));
        verify(orderRepository, never()).save(any(Order.class));
        verify(couponRedemptionProducer, never()).sendRedemptionSuccessMessage(any(RedeemCouponRequest.class), any(RedeemCouponResponse.class));
        verify(redisDistributedLock, times(1)).releaseLock(anyString(), anyString());
    }

    @Test
    void testRedeemCoupon_LockAcquireFailed() {
        // 模拟依赖
        when(redisDistributedLock.acquireLock(anyString(), anyString(), anyLong(), any())).thenReturn(false);

        // 执行测试并验证结果
        CouponRedemptionException exception = assertThrows(CouponRedemptionException.class,
                () -> couponRedemptionService.redeemCoupon(request));

        assertEquals("LOCK_ACQUIRE_FAILED", exception.getErrorCode());
        assertEquals("Failed to acquire lock, please try again later", exception.getErrorMessage());

        // 验证依赖调用
        verify(orderRepository, never()).findByOrderNo(anyString());
        verify(userRepository, never()).findById(anyLong());
        verify(couponRepository, never()).findByCouponCodeWithLock(anyString());
        verify(inventoryService, never()).deductInventory(any(InventoryDeductionRequest.class));
        verify(couponRepository, never()).save(any(Coupon.class));
        verify(orderRepository, never()).save(any(Order.class));
        verify(couponRedemptionProducer, never()).sendRedemptionSuccessMessage(any(RedeemCouponRequest.class), any(RedeemCouponResponse.class));
        verify(redisDistributedLock, never()).releaseLock(anyString(), anyString());
    }
}
