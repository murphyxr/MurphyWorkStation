package com.murphy.workstation.common;

/**
 * 业务错误码（字符串），配合统一响应体中的数值 code 一起使用。
 *
 * <p>数值 code 表达 HTTP 语义（400/401/403/429/500），errorCode 表达具体业务原因。</p>
 */
public final class ErrorCode {

    /** 注册：用户名已存在 */
    public static final String USERNAME_EXISTS = "USERNAME_EXISTS";
    /** 注册：邀请码不存在或已禁用 */
    public static final String INVITE_INVALID = "INVITE_INVALID";
    /** 注册：邀请码已过期 */
    public static final String INVITE_EXPIRED = "INVITE_EXPIRED";
    /** 注册：邀请码使用次数已达上限 */
    public static final String INVITE_EXHAUSTED = "INVITE_EXHAUSTED";
    /** 字段校验失败 */
    public static final String VALIDATION_ERROR = "VALIDATION_ERROR";
    /** 频率限制（NFR-SEC-003） */
    public static final String RATE_LIMITED = "RATE_LIMITED";
    /** 天气数据源不可用 */
    public static final String WEATHER_UNAVAILABLE = "WEATHER_UNAVAILABLE";
    /** 未认证 */
    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    /** 账号被禁用 */
    public static final String FORBIDDEN = "FORBIDDEN";
    /** 服务器内部错误 */
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    private ErrorCode() {
    }
}
