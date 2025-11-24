package com.example.coupon.application.service;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.dto.InventoryDeductionRequest;
import com.example.coupon.domain.entity.Coupon;
import com.example.coupon.domain.entity.Order;
import com.example.coupon.domain.entity.User;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.domain.exception.InventoryException;
import com.example.coupon.infrastructure.repository.CouponRepository;
import com.example.coupon.infrastructure.repository.OrderRepository;
import com.example.coupon.infrastructure.repository.UserRepository;
import com.example.coupon.infrastructure.lock.RedisDistributedLock;
import com.example.coupon.infrastructure.mq.CouponRedemptionProducer;
import com.example.coupon.infrastructure.mq.CouponRedemptionProducer.RedemptionSuccessMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CouponRedemptionServiceImplTest {

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private RedisDistributedLock distributedLock;

    @Mock
    private CouponRedemptionProducer mqProducer;

    @InjectMocks
    private CouponRedemptionServiceImpl couponRedemptionService;

    private RedeemCouponRequest request;
    private Coupon coupon;
    private User user;

    @BeforeEach
    void setUp() {
        // Initialize test data
        request = createRedeemCouponRequest();
        coupon = createCoupon();
        user = createUser();
    }

    @Test
    void testRedeemCoupon_Success() throws Exception {
        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(orderRepository.existsByOrderNumberAndCouponCode(anyString(), anyString())).thenReturn(false);
        when(couponRepository.findByCouponCode(anyString())).thenReturn(Optional.of(coupon));
        when(userRepository.findById(anyLong())).thenReturn(Optional.of(user));
        when(couponRepository.findByCouponCodeWithLock(anyString())).thenReturn(Optional.of(coupon));
        doNothing().when(inventoryService).reserveInventory(any(InventoryDeductionRequest.class));

        // Execute test
        RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);

        // Verify results
        assertNotNull(response);
        assertEquals(RedeemCouponResponse.RedemptionStatus.SUCCESS, response.getStatus());
        assertEquals(BigDecimal.valueOf(10.00), response.getDiscountAmount());
        assertEquals(BigDecimal.valueOf(90.00), response.getFinalAmount());

        // Verify interactions
        verify(couponRepository).save(coupon);
        verify(inventoryService).reserveInventory(any(InventoryDeductionRequest.class));
        verify(mqProducer).sendRedemptionSuccessMessage(
                eq(request.getOrderNumber()),
                eq(request.getCouponCode()),
                eq(request.getUserId()),
                eq(10.00),
                eq(90.00)
        );
    }

    @Test
    void testRedeemCoupon_CouponNotFound() throws Exception {
        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(orderRepository.existsByOrderNumberAndCouponCode(anyString(), anyString())).thenReturn(false);
        when(couponRepository.findByCouponCode(anyString())).thenReturn(Optional.empty());

        // Execute test
        RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);

        // Verify results
        assertNotNull(response);
        assertEquals(RedeemCouponResponse.RedemptionStatus.INVALID_COUPON, response.getStatus());
        assertEquals(BigDecimal.ZERO, response.getDiscountAmount());

        // Verify interactions
        verify(mqProducer).sendRedemptionFailedMessage(
                eq(request.getOrderNumber()),
                eq(request.getCouponCode()),
                eq(request.getUserId()),
                anyString()
        );
    }

    @Test
    void testRedeemCoupon_CouponExpired() throws Exception {
        // Create expired coupon
        Coupon expiredCoupon = createCoupon();
        expiredCoupon.setValidFrom(LocalDateTime.now().minusDays(10));
        expiredCoupon.setValidTo(LocalDateTime.now().minusDays(1));

        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(orderRepository.existsByOrderNumberAndCouponCode(anyString(), anyString())).thenReturn(false);
        when(couponRepository.findByCouponCode(anyString())).thenReturn(Optional.of(expiredCoupon));

        // Execute test
        RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);

        // Verify results
        assertNotNull(response);
        assertEquals(RedeemCouponResponse.RedemptionStatus.EXPIRED, response.getStatus());
    }

    @Test
    void testRedeemCoupon_CouponAlreadyUsed() throws Exception {
        // Create used coupon
        Coupon usedCoupon = createCoupon();
        usedCoupon.setStatus(Coupon.CouponStatus.USED);

        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(orderRepository.existsByOrderNumberAndCouponCode(anyString(), anyString())).thenReturn(false);
        when(couponRepository.findByCouponCode(anyString())).thenReturn(Optional.of(usedCoupon));

        // Execute test
        RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);

        // Verify results
        assertNotNull(response);
        assertEquals(RedeemCouponResponse.RedemptionStatus.FAILED, response.getStatus());
    }

    @Test
    void testRedeemCoupon_MinOrderAmountNotMet() throws Exception {
        // Create coupon with min order amount higher than request
        Coupon couponWithMinAmount = createCoupon();
        couponWithMinAmount.setMinOrderAmount(BigDecimal.valueOf(200.00));

        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(orderRepository.existsByOrderNumberAndCouponCode(anyString(), anyString())).thenReturn(false);
        when(couponRepository.findByCouponCode(anyString())).thenReturn(Optional.of(couponWithMinAmount));
        when(userRepository.findById(anyLong())).thenReturn(Optional.of(user));

        // Execute test
        RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);

        // Verify results
        assertNotNull(response);
        assertEquals(RedeemCouponResponse.RedemptionStatus.INSUFFICIENT_FUNDS, response.getStatus());
    }

    @Test
    void testRedeemCoupon_InventoryShortage() throws Exception {
        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn("test-lock-token");
        when(orderRepository.existsByOrderNumberAndCouponCode(anyString(), anyString())).thenReturn(false);
        when(couponRepository.findByCouponCode(anyString())).thenReturn(Optional.of(coupon));
        when(userRepository.findById(anyLong())).thenReturn(Optional.of(user));
        when(couponRepository.findByCouponCodeWithLock(anyString())).thenReturn(Optional.of(coupon));
        doThrow(new InventoryException(InventoryException.ErrorCode.INSUFFICIENT_INVENTORY))
                .when(inventoryService).reserveInventory(any(InventoryDeductionRequest.class));

        // Execute test
        RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);

        // Verify results
        assertNotNull(response);
        assertEquals(RedeemCouponResponse.RedemptionStatus.INVENTORY_SHORTAGE, response.getStatus());
    }

    @Test
    void testRedeemCoupon_DistributedLockFailed() throws Exception {
        // Mock dependencies
        when(distributedLock.acquireLock(anyString())).thenReturn(null);

        // Execute test
        RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);

        // Verify results
        assertNotNull(response);
        assertEquals(RedeemCouponResponse.RedemptionStatus.FAILED, response.getStatus());
    }

    @Test
    void testValidateCoupon_Success() throws Exception {
        // Mock dependencies
        when(orderRepository.existsByOrderNumberAndCouponCode(anyString(), anyString())).thenReturn(false);
        when(couponRepository.findByCouponCode(anyString())).thenReturn(Optional.of(coupon));
        when(userRepository.findById(anyLong())).thenReturn(Optional.of(user));
        when(inventoryService.checkInventoryAvailability(anyLong(), anyInt())).thenReturn(true);

        // Execute test - should not throw exception
        assertDoesNotThrow(() -> couponRedemptionService.validateCoupon(request));
    }

    @Test
    void testValidateCoupon_CouponNotApplicable() throws Exception {
        // Create coupon with specific category restriction
        Coupon restrictedCoupon = createCoupon();
        restrictedCoupon.setApplicableCategories("999"); // Category not in order

        // Mock dependencies
        when(orderRepository.existsByOrderNumberAndCouponCode(anyString(), anyString())).thenReturn(false);
        when(couponRepository.findByCouponCode(anyString())).thenReturn(Optional.of(restrictedCoupon));
        when(userRepository.findById(anyLong())).thenReturn(Optional.of(user));
        when(inventoryService.checkInventoryAvailability(anyLong(), anyInt())).thenReturn(true);

        // Execute test - should throw exception
        assertThrows(CouponRedemptionException.class,
                () -> couponRedemptionService.validateCoupon(request),
                "Coupon is not applicable to this order");
    }

    // Helper methods to create test data
    private RedeemCouponRequest createRedeemCouponRequest() {
        RedeemCouponRequest request = new RedeemCouponRequest();
        request.setOrderNumber("ORDER-2023-001");
        request.setUserId(123L);
        request.setCouponCode("COUPON-2023-001");
        request.setOrderTotalAmount(BigDecimal.valueOf(100.00));

        List<RedeemCouponRequest.OrderItemDto> items = new ArrayList<>();
        RedeemCouponRequest.OrderItemDto item = new RedeemCouponRequest.OrderItemDto();
        item.setProductId(101L);
        item.setProductName("Test Product");
        item.setCategoryId(1L);
        item.setCategoryName("Test Category");
        item.setQuantity(2);
        item.setUnitPrice(BigDecimal.valueOf(50.00));
        items.add(item);

        request.setOrderItems(items);
        return request;
    }

    private Coupon createCoupon() {
        Coupon coupon = new Coupon();
        coupon.setId(1L);
        coupon.setUserId(123L);
        coupon.setCouponCode("COUPON-2023-001");
        coupon.setType(Coupon.CouponType.FLAT_DISCOUNT);
        coupon.setDiscountValue(BigDecimal.valueOf(10.00));
        coupon.setMinOrderAmount(BigDecimal.valueOf(50.00));
        coupon.setMaxDiscountAmount(null);
        coupon.setValidFrom(LocalDateTime.now().minusDays(1));
        coupon.setValidTo(LocalDateTime.now().plusDays(30));
        coupon.setApplicableCategories("1,2,3");
        coupon.setApplicableProducts(null);
        coupon.setMaxUsagePerUser(1);
        coupon.setTotalQuantity(100);
        coupon.setUsedQuantity(0);
        coupon.setStatus(Coupon.CouponStatus.ACTIVE);
        return coupon;
    }

    private User createUser() {
        User user = new User();
        user.setId(123L);
        user.setUsername("testuser");
        user.setEmail("test@example.com");
        user.setStatus(User.UserStatus.ACTIVE);
        user.setCreditScore(600);
        return user;
    }
}
