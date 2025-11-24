package com.example.coupon.interface.rest;

import com.example.coupon.domain.dto.RedeemCouponRequest;
import com.example.coupon.domain.dto.RedeemCouponResponse;
import com.example.coupon.domain.exception.CouponRedemptionException;
import com.example.coupon.domain.service.CouponRedemptionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/coupon")
@RequiredArgsConstructor
@Slf4j
public class CouponRedemptionController {

    private final CouponRedemptionService couponRedemptionService;

    /**
     * Redeem a coupon for an order
     * @param request Redemption request
     * @return Redemption response
     */
    @PostMapping("/redeem")
    public ResponseEntity<RedeemCouponResponse> redeemCoupon(@Valid @RequestBody RedeemCouponRequest request) {
        long startTime = System.currentTimeMillis();
        log.info("Received coupon redemption request: Order={}, Coupon={}, User={}",
                request.getOrderNumber(), request.getCouponCode(), request.getUserId());

        try {
            RedeemCouponResponse response = couponRedemptionService.redeemCoupon(request);
            long responseTime = System.currentTimeMillis() - startTime;
            log.info("Coupon redemption completed in {}ms: Order={}, Status={}",
                    responseTime, request.getOrderNumber(), response.getStatus());

            if (response.getStatus() == RedeemCouponResponse.RedemptionStatus.SUCCESS) {
                return ResponseEntity.ok(response);
            } else {
                return ResponseEntity.badRequest().body(response);
            }
        } catch (Exception e) {
            long responseTime = System.currentTimeMillis() - startTime;
            log.error("Coupon redemption failed in {}ms: Order={}, Error={}",
                    responseTime, request.getOrderNumber(), e.getMessage());

            // Create error response
            RedeemCouponResponse response = new RedeemCouponResponse();
            response.setOrderNumber(request.getOrderNumber());
            response.setCouponCode(request.getCouponCode());
            response.setStatus(RedeemCouponResponse.RedemptionStatus.FAILED);
            response.setRedemptionTime(LocalDateTime.now());
            response.setMessage(e.getMessage());

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    /**
     * Cancel a coupon redemption
     * @param orderNumber Order number
     * @param couponCode Coupon code
     * @return Response entity
     */
    @PostMapping("/cancel/{orderNumber}/{couponCode}")
    public ResponseEntity<Void> cancelCouponRedemption(
            @PathVariable String orderNumber,
            @PathVariable String couponCode) {
        log.info("Received coupon redemption cancellation request: Order={}, Coupon={}",
                orderNumber, couponCode);

        try {
            couponRedemptionService.cancelCouponRedemption(orderNumber, couponCode);
            log.info("Successfully canceled coupon redemption: Order={}, Coupon={}",
                    orderNumber, couponCode);
            return ResponseEntity.ok().build();
        } catch (CouponRedemptionException e) {
            log.error("Failed to cancel coupon redemption: Order={}, Coupon={}, Error={}",
                    orderNumber, couponCode, e.getMessage());
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            log.error("Error canceling coupon redemption: Order={}, Coupon={}, Error={}",
                    orderNumber, couponCode, e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Health check endpoint
     * @return Health status
     */
    @GetMapping("/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok("Coupon Service is running");
    }

    /**
     * Validate coupon without redemption
     * @param request Redemption request
     * @return Validation result
     */
    @PostMapping("/validate")
    public ResponseEntity<String> validateCoupon(@Valid @RequestBody RedeemCouponRequest request) {
        log.info("Received coupon validation request: Order={}, Coupon={}, User={}",
                request.getOrderNumber(), request.getCouponCode(), request.getUserId());

        try {
            couponRedemptionService.validateCoupon(request);
            return ResponseEntity.ok("Coupon is valid for redemption");
        } catch (CouponRedemptionException e) {
            log.error("Coupon validation failed: Order={}, Coupon={}, Error={}",
                    request.getOrderNumber(), request.getCouponCode(), e.getMessage());
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            log.error("Error validating coupon: Order={}, Coupon={}, Error={}",
                    request.getOrderNumber(), request.getCouponCode(), e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error validating coupon");
        }
    }

    /**
     * Global exception handler for CouponRedemptionException
     * @param e Exception
     * @return Error response
     */
    @ExceptionHandler(CouponRedemptionException.class)
    public ResponseEntity<String> handleCouponRedemptionException(CouponRedemptionException e) {
        log.error("Coupon redemption exception: {}", e.getMessage());
        return ResponseEntity.badRequest().body(e.getMessage());
    }

    /**
     * Global exception handler for all other exceptions
     * @param e Exception
     * @return Error response
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleGeneralException(Exception e) {
        log.error("General exception: {}", e.getMessage(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("An unexpected error occurred. Please try again later.");
    }
}
