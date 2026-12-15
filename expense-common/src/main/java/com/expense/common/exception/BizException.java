package com.expense.common.exception;

import com.expense.common.result.Result;
import lombok.Getter;

/**
 * Business-level exception carrying the response code that should be
 * surfaced to the caller (e.g. employee suspended, limit exceeded,
 * insufficient budget).
 */
@Getter
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int code;

    public BizException(String message) {
        this(Result.FAIL_CODE, message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }
}
