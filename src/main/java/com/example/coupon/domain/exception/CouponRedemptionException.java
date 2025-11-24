package com.example.coupon.domain.exception;

public class CouponRedemptionException extends RuntimeException {

    public enum ErrorCode {
        COUPON_NOT_FOUND("Coupon not found"),
        COUPON_EXPIRED("Coupon has expired"),
        COUPON_ALREADY_USED("Coupon has already been used"),
        COUPON_NOT_BELONG_TO_USER("Coupon does not belong to the user"),
        USER_STATUS_INVALID("User status is invalid"),
        USER_CREDIT_INSUFFICIENT("User credit score is insufficient"),
        MIN_ORDER_AMOUNT_NOT_MET("Minimum order amount not met"),
        COUPON_NOT_APPLICABLE("Coupon is not applicable to this order"),
        COUPON_QUANTITY_EXCEEDED("Coupon quantity has been exhausted"),
        INVENTORY_SHORTAGE("Inventory shortage"),
        ORDER_ALREADY_EXISTS("Order already exists"),
        DISTRIBUTED_LOCK_FAILED("Failed to acquire distributed lock"),
        UNKNOWN_ERROR("Unknown error occurred during coupon redemption");

        private final String message;

        ErrorCode(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }
    }

    private final ErrorCode errorCode;

    public CouponRedemptionException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public CouponRedemptionException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public CouponRedemptionException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
