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
    /** 管理端：邀请码 code 重复 */
    public static final String INVITE_CODE_EXISTS = "INVITE_CODE_EXISTS";
    /** 管理端：邀请码不存在（状态切换/删除） */
    public static final String INVITE_CODE_NOT_FOUND = "INVITE_CODE_NOT_FOUND";
    /** 平行人生：推演不存在或不可见 */
    public static final String LIFE_NOT_FOUND = "LIFE_NOT_FOUND";
    /** 平行人生：超过每日生成配额 */
    public static final String LIFE_DAILY_LIMIT = "LIFE_DAILY_LIMIT";
    /** 大模型：无启用 provider */
    public static final String LLM_NOT_CONFIGURED = "LLM_NOT_CONFIGURED";
    /** 大模型：所有 provider 调用失败/超时 */
    public static final String LLM_UPSTREAM_ERROR = "LLM_UPSTREAM_ERROR";
    /** 大模型：两次输出校验均失败 */
    public static final String LLM_RESPONSE_INVALID = "LLM_RESPONSE_INVALID";
    /** 补充材料：格式/解析/大小不合规 */
    public static final String ATTACHMENT_INVALID = "ATTACHMENT_INVALID";
    /** 管理端：大模型配置不存在 */
    public static final String LLM_PROVIDER_NOT_FOUND = "LLM_PROVIDER_NOT_FOUND";

    private ErrorCode() {
    }
}
