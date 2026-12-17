package com.murphy.workstation.dto;

/**
 * 未保存配置的连接测试结果（POST /api/llm-providers/test 的 data）。
 *
 * <p>始终以 code=0 返回；连接失败用 {@code ok=false} 与 {@code message} 表达。
 * 不包含 API Key 或任何密文。</p>
 */
public class LlmProviderTestResult {

    private final boolean ok;
    private final String message;
    private final int latencyMs;
    private final String model;

    public LlmProviderTestResult(boolean ok, String message, int latencyMs, String model) {
        this.ok = ok;
        this.message = message;
        this.latencyMs = latencyMs;
        this.model = model;
    }

    public boolean isOk() {
        return ok;
    }

    public String getMessage() {
        return message;
    }

    public int getLatencyMs() {
        return latencyMs;
    }

    public String getModel() {
        return model;
    }
}
