package com.expense.common.result;

import lombok.Data;

import java.io.Serializable;

/**
 * Unified API response wrapper returned by every service.
 *
 * @param <T> payload type
 */
@Data
public class Result<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int SUCCESS_CODE = 200;
    public static final int FAIL_CODE = 500;

    /** Business status code: 200 = success, otherwise failure. */
    private int code;
    /** Human-readable message. */
    private String msg;
    /** Response payload, {@code null} on failure. */
    private T data;

    public static <T> Result<T> success() {
        return build(SUCCESS_CODE, "success", null);
    }

    public static <T> Result<T> success(T data) {
        return build(SUCCESS_CODE, "success", data);
    }

    public static <T> Result<T> success(T data, String msg) {
        return build(SUCCESS_CODE, msg, data);
    }

    public static <T> Result<T> fail(String msg) {
        return build(FAIL_CODE, msg, null);
    }

    public static <T> Result<T> fail(int code, String msg) {
        return build(code, msg, null);
    }

    private static <T> Result<T> build(int code, String msg, T data) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMsg(msg);
        result.setData(data);
        return result;
    }
}
