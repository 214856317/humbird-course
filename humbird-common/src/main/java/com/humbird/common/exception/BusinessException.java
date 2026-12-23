package com.humbird.common.exception;

import com.humbird.common.result.ErrorCode;
import lombok.Getter;

/**
 * 业务异常：只在"业务规则不允许"时抛出，系统级异常不要包装成它。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
