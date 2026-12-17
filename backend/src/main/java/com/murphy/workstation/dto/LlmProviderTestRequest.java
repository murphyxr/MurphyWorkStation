package com.murphy.workstation.dto;

import java.math.BigDecimal;

/**
 * 未保存配置的连接测试入参（POST /api/llm-providers/test）。
 *
 * <p>{@code id} 可选：编辑已有 provider 时传入，若 {@code apiKey} 为空则使用已保存的加密 Key；
 * 新建（无 id）时 {@code apiKey} 必填。{@code name} 不需要。该接口不会写入/修改任何数据库字段。</p>
 */
public class LlmProviderTestRequest {

    /** 可选：已保存 provider 的 id（编辑场景，apiKey 留空时复用其密钥） */
    private Long id;

    private String baseUrl;

    /** 新建必填；编辑时可留空以沿用已保存的 Key */
    private String apiKey;

    private String model;

    private BigDecimal temperature;

    private Integer maxTokens;

    private Integer timeoutSeconds;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public BigDecimal getTemperature() {
        return temperature;
    }

    public void setTemperature(BigDecimal temperature) {
        this.temperature = temperature;
    }

    public Integer getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(Integer maxTokens) {
        this.maxTokens = maxTokens;
    }

    public Integer getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(Integer timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }
}
