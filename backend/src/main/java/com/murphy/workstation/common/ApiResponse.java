package com.murphy.workstation.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 统一响应体：code 为 0 表示成功。
 *
 * <p>契约：{@code {code: number, message: string, data: any, errorCode?: string}}，
 * errorCode 为业务错误码，成功时不下发该字段。</p>
 */
public class ApiResponse<T> {

    private int code;
    private String message;
    private T data;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String errorCode;

    public ApiResponse() {
    }

    public ApiResponse(int code, String message, T data) {
        this(code, message, data, null);
    }

    public ApiResponse(int code, String message, T data, String errorCode) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.errorCode = errorCode;
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data);
    }

    public static <T> ApiResponse<T> ok() {
        return new ApiResponse<>(0, "ok", null);
    }

    /** 成功但需要自定义 message（如注册返回「已创建」）。 */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(0, message, data);
    }

    public static <T> ApiResponse<T> fail(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }

    public static <T> ApiResponse<T> fail(int code, String message, String errorCode) {
        return new ApiResponse<>(code, message, null, errorCode);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }
}
