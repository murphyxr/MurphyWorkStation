package com.murphy.workstation.dto;

import com.murphy.workstation.entity.LlmProvider;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 大模型配置对外视图（MWS-SPEC-003 §4.3）：不返回明文 Key，仅返回掩码（•••• + 末 4 位）。
 */
public class LlmProviderView {

    private static final String MASK_PREFIX = "\u2022\u2022\u2022\u2022";

    private Long id;
    private String name;
    private String providerType;
    private String baseUrl;
    private String model;
    private String apiKeyMasked;
    private BigDecimal temperature;
    private Integer maxTokens;
    private Integer timeoutSeconds;
    private Boolean enabled;
    private Boolean isDefault;
    private Integer sortOrder;
    private LocalDateTime lastTestAt;
    private Boolean lastTestOk;
    private String lastTestMessage;
    private Integer lastTestLatencyMs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static LlmProviderView from(LlmProvider provider) {
        LlmProviderView view = new LlmProviderView();
        view.id = provider.getId();
        view.name = provider.getName();
        view.providerType = provider.getProviderType();
        view.baseUrl = provider.getBaseUrl();
        view.model = provider.getModel();
        String last4 = provider.getApiKeyLast4() == null ? "" : provider.getApiKeyLast4();
        view.apiKeyMasked = MASK_PREFIX + last4;
        view.temperature = provider.getTemperature();
        view.maxTokens = provider.getMaxTokens();
        view.timeoutSeconds = provider.getTimeoutSeconds();
        view.enabled = provider.getEnabled() != null && provider.getEnabled() == 1;
        view.isDefault = provider.getIsDefault() != null && provider.getIsDefault() == 1;
        view.sortOrder = provider.getSortOrder();
        view.lastTestAt = provider.getLastTestAt();
        view.lastTestOk = provider.getLastTestOk() == null ? null : provider.getLastTestOk() == 1;
        view.lastTestMessage = provider.getLastTestMessage();
        view.lastTestLatencyMs = provider.getLastTestLatencyMs();
        view.createdAt = provider.getCreatedAt();
        view.updatedAt = provider.getUpdatedAt();
        return view;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getProviderType() {
        return providerType;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public String getModel() {
        return model;
    }

    public String getApiKeyMasked() {
        return apiKeyMasked;
    }

    public BigDecimal getTemperature() {
        return temperature;
    }

    public Integer getMaxTokens() {
        return maxTokens;
    }

    public Integer getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public Boolean getIsDefault() {
        return isDefault;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public LocalDateTime getLastTestAt() {
        return lastTestAt;
    }

    public Boolean getLastTestOk() {
        return lastTestOk;
    }

    public String getLastTestMessage() {
        return lastTestMessage;
    }

    public Integer getLastTestLatencyMs() {
        return lastTestLatencyMs;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
