package com.lawfirm.backend.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** A request that is well-formed but not allowed by a business rule; the message is safe to show. */
@Getter
public class BusinessRuleException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public BusinessRuleException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static BusinessRuleException conflict(String message) {
        return new BusinessRuleException(HttpStatus.CONFLICT, "conflict", message);
    }

    public static BusinessRuleException badRequest(String message) {
        return new BusinessRuleException(HttpStatus.BAD_REQUEST, "validation_error", message);
    }

    public static BusinessRuleException unauthorized(String message) {
        return new BusinessRuleException(HttpStatus.UNAUTHORIZED, "unauthorized", message);
    }

    public static BusinessRuleException tooManyRequests() {
        return new BusinessRuleException(HttpStatus.TOO_MANY_REQUESTS, "too_many_requests",
                "Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút.");
    }
}
