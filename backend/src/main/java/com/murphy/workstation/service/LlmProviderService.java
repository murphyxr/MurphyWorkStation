package com.murphy.workstation.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.LlmProviderRequest;
import com.murphy.workstation.dto.LlmProviderView;
import com.murphy.workstation.entity.LlmProvider;
import com.murphy.workstation.mapper.LlmProviderMapper;
import com.murphy.workstation.security.LlmKeyCipher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 管理端大模型配置（MWS-SPEC-003 FR-LLM-001~007）。
 *
 * <p>API Key 加密存储、只回传掩码；默认配置全表最多一个（设为默认时先清除旧默认）；
 * 启停、删除立即生效（调用方每次读取最新配置）。</p>
 */
@Service
public class LlmProviderService {

    private static final Logger log = LoggerFactory.getLogger(LlmProviderService.class);

    public static final String PROVIDER_TYPE_OPENAI = "OPENAI_COMPATIBLE";

    private static final int NAME_MAX = 50;
    private static final int BASE_URL_MAX = 255;
    private static final int MODEL_MAX = 100;
    private static final int API_KEY_MAX = 512;
    private static final int MESSAGE_MAX = 255;

    private static final BigDecimal DEFAULT_TEMPERATURE = new BigDecimal("0.80");
    private static final int DEFAULT_MAX_TOKENS = 3000;
    private static final int DEFAULT_TIMEOUT_SECONDS = 90;

    private static final BigDecimal TEMPERATURE_MIN = new BigDecimal("0");
    private static final BigDecimal TEMPERATURE_MAX = new BigDecimal("2");
    private static final int MAX_TOKENS_MIN = 256;
    private static final int MAX_TOKENS_MAX = 8192;
    private static final int TIMEOUT_MIN = 5;
    private static final int TIMEOUT_MAX = 180;
    private static final int SORT_ORDER_MIN = 0;
    private static final int SORT_ORDER_MAX = 100000;

    private final LlmProviderMapper providerMapper;
    private final LlmKeyCipher cipher;
    private final LlmService llmService;

    public LlmProviderService(LlmProviderMapper providerMapper, LlmKeyCipher cipher,
                              LlmService llmService) {
        this.providerMapper = providerMapper;
        this.cipher = cipher;
        this.llmService = llmService;
    }

    public List<LlmProviderView> list() {
        List<LlmProvider> rows = providerMapper.selectList(Wrappers.<LlmProvider>lambdaQuery()
                .orderByAsc(LlmProvider::getSortOrder)
                .orderByAsc(LlmProvider::getId));
        List<LlmProviderView> views = new ArrayList<>(rows.size());
        for (LlmProvider row : rows) {
            views.add(LlmProviderView.from(row));
        }
        return views;
    }

    @Transactional(rollbackFor = Exception.class)
    public LlmProviderView create(LlmProviderRequest req) {
        if (req == null) {
            throw validation("请求参数不能为空");
        }
        String name = normalizeName(req.getName());
        String baseUrl = normalizeBaseUrl(req.getBaseUrl());
        String model = normalizeModel(req.getModel());
        String apiKey = normalizeApiKey(req.getApiKey());
        if (apiKey == null) {
            throw validation("请输入 API Key");
        }
        BigDecimal temperature = req.getTemperature() == null ? DEFAULT_TEMPERATURE
                : normalizeTemperature(req.getTemperature());
        int maxTokens = req.getMaxTokens() == null ? DEFAULT_MAX_TOKENS
                : normalizeMaxTokens(req.getMaxTokens());
        int timeoutSeconds = req.getTimeoutSeconds() == null ? DEFAULT_TIMEOUT_SECONDS
                : normalizeTimeoutSeconds(req.getTimeoutSeconds());
        boolean enabled = req.getEnabled() == null || req.getEnabled();
        boolean isDefault = req.getIsDefault() != null && req.getIsDefault();
        int sortOrder = req.getSortOrder() == null ? nextSortOrder()
                : normalizeSortOrder(req.getSortOrder());

        if (nameExists(name, null)) {
            throw validation("名称已存在");
        }

        LocalDateTime now = LocalDateTime.now();
        if (isDefault) {
            clearDefault(null, now);
        }

        LlmProvider provider = new LlmProvider();
        provider.setName(name);
        provider.setProviderType(PROVIDER_TYPE_OPENAI);
        provider.setBaseUrl(baseUrl);
        provider.setModel(model);
        provider.setApiKeyCipher(cipher.encrypt(apiKey));
        provider.setApiKeyLast4(LlmKeyCipher.last4(apiKey));
        provider.setTemperature(temperature);
        provider.setMaxTokens(maxTokens);
        provider.setTimeoutSeconds(timeoutSeconds);
        provider.setEnabled(enabled ? 1 : 0);
        provider.setIsDefault(isDefault ? 1 : 0);
        provider.setSortOrder(sortOrder);
        provider.setUpdatedAt(now);
        try {
            providerMapper.insert(provider);
        } catch (DuplicateKeyException e) {
            throw validation("名称已存在");
        }
        // 只记录 id 与名称，不记录 Key
        log.info("已新增大模型配置: id={}, name={}", provider.getId(), provider.getName());
        return LlmProviderView.from(provider);
    }

    @Transactional(rollbackFor = Exception.class)
    public LlmProviderView update(Long id, LlmProviderRequest req) {
        if (req == null) {
            throw validation("请求参数不能为空");
        }
        LlmProvider existing = providerMapper.selectById(id);
        if (existing == null) {
            throw notFound();
        }

        if (req.getName() != null) {
            String name = normalizeName(req.getName());
            if (!name.equals(existing.getName())) {
                if (nameExists(name, id)) {
                    throw validation("名称已存在");
                }
                existing.setName(name);
            }
        }
        if (req.getBaseUrl() != null) {
            existing.setBaseUrl(normalizeBaseUrl(req.getBaseUrl()));
        }
        if (req.getModel() != null) {
            existing.setModel(normalizeModel(req.getModel()));
        }
        String apiKey = normalizeApiKey(req.getApiKey());
        if (apiKey != null) {
            // 留空/缺省保持原值；填写则重新加密
            existing.setApiKeyCipher(cipher.encrypt(apiKey));
            existing.setApiKeyLast4(LlmKeyCipher.last4(apiKey));
        }
        if (req.getTemperature() != null) {
            existing.setTemperature(normalizeTemperature(req.getTemperature()));
        }
        if (req.getMaxTokens() != null) {
            existing.setMaxTokens(normalizeMaxTokens(req.getMaxTokens()));
        }
        if (req.getTimeoutSeconds() != null) {
            existing.setTimeoutSeconds(normalizeTimeoutSeconds(req.getTimeoutSeconds()));
        }
        if (req.getEnabled() != null) {
            existing.setEnabled(req.getEnabled() ? 1 : 0);
        }
        if (req.getSortOrder() != null) {
            existing.setSortOrder(normalizeSortOrder(req.getSortOrder()));
        }

        LocalDateTime now = LocalDateTime.now();
        if (req.getIsDefault() != null) {
            if (req.getIsDefault()) {
                // 设为默认：先清除其它记录的默认标记（同一事务内）
                clearDefault(id, now);
                existing.setIsDefault(1);
            } else {
                existing.setIsDefault(0);
            }
        }

        // 目标更新：不整行覆盖，避免把并发「测试连接」写入的 last_test_* 字段冲掉
        LambdaUpdateWrapper<LlmProvider> update = Wrappers.<LlmProvider>lambdaUpdate()
                .eq(LlmProvider::getId, id)
                .set(LlmProvider::getName, existing.getName())
                .set(LlmProvider::getBaseUrl, existing.getBaseUrl())
                .set(LlmProvider::getModel, existing.getModel())
                .set(LlmProvider::getApiKeyCipher, existing.getApiKeyCipher())
                .set(LlmProvider::getApiKeyLast4, existing.getApiKeyLast4())
                .set(LlmProvider::getTemperature, existing.getTemperature())
                .set(LlmProvider::getMaxTokens, existing.getMaxTokens())
                .set(LlmProvider::getTimeoutSeconds, existing.getTimeoutSeconds())
                .set(LlmProvider::getEnabled, existing.getEnabled())
                .set(LlmProvider::getIsDefault, existing.getIsDefault())
                .set(LlmProvider::getSortOrder, existing.getSortOrder())
                .set(LlmProvider::getUpdatedAt, now);
        try {
            providerMapper.update(null, update);
        } catch (DuplicateKeyException e) {
            throw validation("名称已存在");
        }
        existing.setUpdatedAt(now);
        log.info("已更新大模型配置: id={}, name={}", id, existing.getName());
        return LlmProviderView.from(existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        LlmProvider existing = providerMapper.selectById(id);
        if (existing == null) {
            throw notFound();
        }
        providerMapper.deleteById(id);
        log.info("已删除大模型配置: id={}", id);
    }

    /**
     * 测试连接（FR-LLM-004）：用当前保存的配置发一个最小 chat 请求，记录 last_test_*。
     * 无论成功失败都返回结果对象（调用方返回 code=0 + 更新后的视图 + 结果 message）。
     */
    public TestOutcome test(Long id) {
        LlmProvider provider = providerMapper.selectById(id);
        if (provider == null) {
            throw notFound();
        }
        LlmService.ChatMessage ping = new LlmService.ChatMessage("user", "ping");
        List<LlmService.ChatMessage> messages = Collections.singletonList(ping);
        int configuredTimeout = provider.getTimeoutSeconds() == null ? DEFAULT_TIMEOUT_SECONDS
                : provider.getTimeoutSeconds();
        int timeout = Math.max(1, Math.min(configuredTimeout, 30));
        int configuredMaxTokens = provider.getMaxTokens() == null ? DEFAULT_MAX_TOKENS
                : provider.getMaxTokens();
        int maxTokens = Math.max(1, Math.min(configuredMaxTokens, 32));

        LlmService.ChatResult result = llmService.callProvider(provider, messages, 0.0, maxTokens, timeout);
        boolean ok = result.isSuccess();
        String message = ok
                ? ("连接成功 · " + result.getLatencyMs() + " ms · " + provider.getModel() + " 已响应")
                : (result.getErrorMessage() == null ? "连接失败" : result.getErrorMessage());
        if (message.length() > MESSAGE_MAX) {
            message = message.substring(0, MESSAGE_MAX);
        }
        int latency = (int) Math.min(result.getLatencyMs(), Integer.MAX_VALUE);
        LocalDateTime now = LocalDateTime.now();

        providerMapper.update(null, Wrappers.<LlmProvider>lambdaUpdate()
                .eq(LlmProvider::getId, id)
                .set(LlmProvider::getLastTestAt, now)
                .set(LlmProvider::getLastTestOk, ok ? 1 : 0)
                .set(LlmProvider::getLastTestMessage, message)
                .set(LlmProvider::getLastTestLatencyMs, latency)
                .set(LlmProvider::getUpdatedAt, now));

        provider.setLastTestAt(now);
        provider.setLastTestOk(ok ? 1 : 0);
        provider.setLastTestMessage(message);
        provider.setLastTestLatencyMs(latency);
        provider.setUpdatedAt(now);

        // 只记录 id 与成功与否，不记录 Key 或上游正文
        log.info("大模型连接测试: id={}, ok={}, latencyMs={}", id, ok, latency);
        return new TestOutcome(LlmProviderView.from(provider), message);
    }

    private void clearDefault(Long exceptId, LocalDateTime now) {
        LambdaUpdateWrapper<LlmProvider> wrapper = Wrappers.<LlmProvider>lambdaUpdate()
                .eq(LlmProvider::getIsDefault, 1)
                .set(LlmProvider::getIsDefault, 0)
                .set(LlmProvider::getUpdatedAt, now);
        if (exceptId != null) {
            wrapper.ne(LlmProvider::getId, exceptId);
        }
        providerMapper.update(null, wrapper);
    }

    private int nextSortOrder() {
        List<LlmProvider> all = providerMapper.selectList(Wrappers.<LlmProvider>lambdaQuery()
                .orderByDesc(LlmProvider::getSortOrder)
                .last("LIMIT 1"));
        if (all == null || all.isEmpty() || all.get(0).getSortOrder() == null) {
            return 1;
        }
        return all.get(0).getSortOrder() + 1;
    }

    private boolean nameExists(String name, Long exceptId) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<LlmProvider> wrapper =
                Wrappers.<LlmProvider>lambdaQuery().eq(LlmProvider::getName, name);
        if (exceptId != null) {
            wrapper.ne(LlmProvider::getId, exceptId);
        }
        Long count = providerMapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    private static String normalizeName(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw validation("请输入名称");
        }
        String value = raw.trim();
        if (value.length() > NAME_MAX) {
            throw validation("名称不能超过 50 个字符");
        }
        return value;
    }

    private static String normalizeBaseUrl(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw validation("请输入接口地址");
        }
        String value = raw.trim();
        if (value.length() > BASE_URL_MAX) {
            throw validation("接口地址不能超过 255 个字符");
        }
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                throw validation("接口地址需以 http:// 或 https:// 开头");
            }
            if (uri.getHost() == null || uri.getHost().isEmpty()) {
                throw validation("接口地址格式不正确");
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw validation("接口地址格式不正确");
        }
        return value;
    }

    private static String normalizeModel(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw validation("请输入模型名");
        }
        String value = raw.trim();
        if (value.length() > MODEL_MAX) {
            throw validation("模型名不能超过 100 个字符");
        }
        return value;
    }

    private static String normalizeApiKey(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String value = raw.trim();
        if (value.length() > API_KEY_MAX) {
            throw validation("API Key 不能超过 512 个字符");
        }
        return value;
    }

    private static BigDecimal normalizeTemperature(BigDecimal raw) {
        if (raw.compareTo(TEMPERATURE_MIN) < 0 || raw.compareTo(TEMPERATURE_MAX) > 0) {
            throw validation("温度需在 0-2 之间");
        }
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    private static int normalizeMaxTokens(Integer raw) {
        if (raw < MAX_TOKENS_MIN || raw > MAX_TOKENS_MAX) {
            throw validation("最大输出 tokens 需在 256-8192 之间");
        }
        return raw;
    }

    private static int normalizeTimeoutSeconds(Integer raw) {
        if (raw < TIMEOUT_MIN || raw > TIMEOUT_MAX) {
            throw validation("超时秒数需在 5-180 之间");
        }
        return raw;
    }

    private static int normalizeSortOrder(Integer raw) {
        if (raw < SORT_ORDER_MIN || raw > SORT_ORDER_MAX) {
            throw validation("排序值需在 0-100000 之间");
        }
        return raw;
    }

    private static BizException validation(String message) {
        return new BizException(400, message, ErrorCode.VALIDATION_ERROR);
    }

    private static BizException notFound() {
        return new BizException(404, "大模型配置不存在", ErrorCode.LLM_PROVIDER_NOT_FOUND);
    }

    /** 测试连接结果：更新后的视图 + 结果摘要 message。 */
    public static final class TestOutcome {
        private final LlmProviderView view;
        private final String message;

        public TestOutcome(LlmProviderView view, String message) {
            this.view = view;
            this.message = message;
        }

        public LlmProviderView getView() {
            return view;
        }

        public String getMessage() {
            return message;
        }
    }
}
