package com.murphy.workstation.common;

/**
 * 业务异常，交由全局异常处理器转换成统一响应体。
 */
public class BizException extends RuntimeException {

    private final int code;
    private final String errorCode;

    public BizException(String message) {
        this(400, message, null);
    }

    public BizException(int code, String message) {
        this(code, message, null);
    }

    public BizException(int code, String message, String errorCode) {
        super(message);
        this.code = code;
        this.errorCode = errorCode;
    }

    public int getCode() {
        return code;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
