package com.example.coupon.domain.exception;

public class InventoryException extends RuntimeException {

    public enum ErrorCode {
        INVENTORY_NOT_FOUND("Inventory not found for product"),
        INSUFFICIENT_INVENTORY("Insufficient inventory quantity"),
        INSUFFICIENT_RESERVED_QUANTITY("Insufficient reserved quantity"),
        INVENTORY_UPDATE_FAILED("Failed to update inventory"),
        DISTRIBUTED_LOCK_FAILED("Failed to acquire inventory lock"),
        UNKNOWN_ERROR("Unknown error occurred during inventory operation");

        private final String message;

        ErrorCode(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }
    }

    private final ErrorCode errorCode;

    public InventoryException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public InventoryException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public InventoryException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
