package com.example.coupon.interfaces.rest;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.domain.service.CouponRedemptionService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/coupon")
public class CouponRedemptionController {
    private final CouponRedemptionService couponRedemptionService;

    public CouponRedemptionController(CouponRedemptionService couponRedemptionService) {
        this.couponRedemptionService = couponRedemptionService;
    }

    /**
     * 核销优惠券
     * @param request 优惠券核销请求
     * @return 核销结果
     */
    @PostMapping("/redeem")
    public ResponseEntity<RedeemCouponResponse> redeemCoupon(@Valid @RequestBody RedeemCouponRequest request) {
        log.info("Received coupon redemption request: orderNo={}, couponCode={}, userId={}",
                request.getOrderNo(), request.getCouponCode(), request.getUserId());

        try {
            RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);
            return ResponseEntity.ok(response);
        } catch (CouponRedemptionException e) {
            log.error("Coupon redemption failed: orderNo={}, couponCode={}, userId={}, errorCode={}, errorMessage={}",
                    request.getOrderNo(), request.getCouponCode(), request.getUserId(), e.getErrorCode(), e.getErrorMessage());
            RedeemCouponResponse errorResponse = RedeemCouponResponse.builder()
                    .success(false)
                    .message(e.getErrorMessage())
                    .errorCode(e.getErrorCode())
                    .orderNo(request.getOrderNo())
                    .build();
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
        } catch (Exception e) {
            log.error("Unexpected error during coupon redemption: orderNo={}, couponCode={}, userId={}, error={}",
                    request.getOrderNo(), request.getCouponCode(), request.getUserId(), e.getMessage(), e);
            RedeemCouponResponse errorResponse = RedeemCouponResponse.builder()
                    .success(false)
                    .message("Unexpected error occurred, please try again later")
                    .errorCode("UNKNOWN_ERROR")
                    .orderNo(request.getOrderNo())
                    .build();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
}