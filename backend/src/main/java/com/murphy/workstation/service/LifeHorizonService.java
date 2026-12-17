package com.murphy.workstation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.LifeHorizonRequest;
import com.murphy.workstation.dto.LifeHorizonResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 场景分析（FR-LIFE-016 / §4.2.1 / §5.2）：推荐推演窗口。
 *
 * <p>不计入每日生成配额；按用户每分钟限流（默认 20 次）。未配置模型抛
 * {@code 503 LLM_NOT_CONFIGURED}；模型失败抛 {@code 502 LLM_UPSTREAM_ERROR}；
 * 输出不合法抛 {@code 502 LLM_RESPONSE_INVALID}。失败不阻塞生成（前端静默回退默认 1 年）。</p>
 */
@Service
public class LifeHorizonService {

    private static final double TEMPERATURE = 0.2;
    private static final int MAX_TOKENS = 200;
    private static final int TIMEOUT_SECONDS = 20;

    private final PromptService promptService;
    private final LlmService llmService;
    private final LifeRateLimiter rateLimiter;
    private final int rateLimitPerMinute;

    public LifeHorizonService(PromptService promptService, LlmService llmService,
                              LifeRateLimiter rateLimiter,
                              @Value("${app.life.horizon-rate-per-minute:20}") int rateLimitPerMinute) {
        this.promptService = promptService;
        this.llmService = llmService;
        this.rateLimiter = rateLimiter;
        this.rateLimitPerMinute = rateLimitPerMinute;
    }

    public LifeHorizonResponse suggest(Long userId, LifeHorizonRequest req) {
        rateLimiter.check("horizon:" + userId, rateLimitPerMinute);
        if (req == null) {
            throw new BizException(400, "请求参数不能为空", ErrorCode.VALIDATION_ERROR);
        }
        String problem = LifeSupport.normalizeProblem(req.getProblem());
        String background = LifeSupport.normalizeBackground(req.getBackground());
        String focus = LifeSupport.normalizeFocus(req.getFocus());
        List<String> options = LifeSupport.normalizeOptions(req.getOptions());

        String system = promptService.system(PromptService.VERSION_HORIZON);
        String user = promptService.buildHorizonUser(problem, background, focus, options);
        List<LlmService.ChatMessage> messages = new ArrayList<>();
        messages.add(new LlmService.ChatMessage("system", system));
        messages.add(new LlmService.ChatMessage("user", user));

        LlmService.ChatOutcome completion = llmService.chatWithFallback(
                messages, TEMPERATURE, MAX_TOKENS, TIMEOUT_SECONDS);
        JsonNode root = LifeOutputParser.extractJsonObject(completion.getContent());
        LifeOutputParser.HorizonResult parsed = LifeOutputParser.parseHorizon(root);
        if (parsed == null) {
            throw new BizException(502, "这次分析没有成功，请重试", ErrorCode.LLM_RESPONSE_INVALID);
        }
        return new LifeHorizonResponse(parsed.getValue(), parsed.getUnit(), parsed.getReason());
    }
}
