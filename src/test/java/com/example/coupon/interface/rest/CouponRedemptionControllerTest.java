package com.example.coupon.interfaces.rest;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.domain.service.CouponRedemptionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Collections;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CouponRedemptionController.class)
public class CouponRedemptionControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CouponRedemptionService couponRedemptionService;

    @Autowired
    private ObjectMapper objectMapper;

    private RedeemCouponRequest request;
    private RedeemCouponResponse successResponse;
    private RedeemCouponResponse errorResponse;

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

        successResponse = RedeemCouponResponse.builder()
                .success(true)
                .message("Coupon redemption successful")
                .couponId(1L)
                .discountAmount(new BigDecimal(10))
                .finalAmount(new BigDecimal(90))
                .orderNo("ORDER_001")
                .build();

        errorResponse = RedeemCouponResponse.builder()
                .success(false)
                .message("Coupon not found")
                .errorCode("COUPON_NOT_FOUND")
                .orderNo("ORDER_001")
                .build();
    }

    @Test
    void testRedeemCoupon_Success() throws Exception {
        // 模拟依赖
        when(couponRedemptionService.redeemCoupon(request)).thenReturn(successResponse);

        // 执行测试
        mockMvc.perform(post("/api/coupon/redeem")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Coupon redemption successful"))
                .andExpect(jsonPath("$.couponId").value(1))
                .andExpect(jsonPath("$.discountAmount").value(10))
                .andExpect(jsonPath("$.finalAmount").value(90))
                .andExpect(jsonPath("$.orderNo").value("ORDER_001"));

        // 验证依赖调用
        verify(couponRedemptionService, times(1)).redeemCoupon(request);
    }

    @Test
    void testRedeemCoupon_BadRequest() throws Exception {
        // 模拟依赖
        when(couponRedemptionService.redeemCoupon(request))
                .thenThrow(new CouponRedemptionException("COUPON_NOT_FOUND", "Coupon not found"));

        // 执行测试
        mockMvc.perform(post("/api/coupon/redeem")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Coupon not found"))
                .andExpect(jsonPath("$.errorCode").value("COUPON_NOT_FOUND"))
                .andExpect(jsonPath("$.orderNo").value("ORDER_001"));

        // 验证依赖调用
        verify(couponRedemptionService, times(1)).redeemCoupon(request);
    }

    @Test
    void testRedeemCoupon_InternalServerError() throws Exception {
        // 模拟依赖
        when(couponRedemptionService.redeemCoupon(request))
                .thenThrow(new RuntimeException("Unexpected error"));

        // 执行测试
        mockMvc.perform(post("/api/coupon/redeem")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Unexpected error occurred, please try again later"))
                .andExpect(jsonPath("$.errorCode").value("UNKNOWN_ERROR"))
                .andExpect(jsonPath("$.orderNo").value("ORDER_001"));

        // 验证依赖调用
        verify(couponRedemptionService, times(1)).redeemCoupon(request);
    }

    @Test
    void testRedeemCoupon_ValidationError() throws Exception {
        // 创建无效的请求（缺少必填字段）
        RedeemCouponRequest invalidRequest = RedeemCouponRequest.builder()
                .userId(null)
                .couponCode("")
                .orderNo(null)
                .totalAmount(null)
                .orderItems(null)
                .build();

        // 执行测试
        mockMvc.perform(post("/api/coupon/redeem")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        // 验证依赖调用
        verify(couponRedemptionService, never()).redeemCoupon(any(RedeemCouponRequest.class));
    }
}
