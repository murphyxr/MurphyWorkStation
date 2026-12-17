package com.murphy.workstation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.LifeCreateResponse;
import com.murphy.workstation.dto.LifeExplorationView;
import com.murphy.workstation.entity.LifeExploration;
import com.murphy.workstation.mapper.LifeExplorationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 平行人生推演用户侧服务（MWS-SPEC-003 §4.2）。
 *
 * <p>仅所有者可读、可记倾向（管理员也不通过普通接口查看他人推演）；
 * 补充材料只在本次请求内存中解析，持久化仅 {@code attachment_count}。</p>
 */
@Service
public class LifeExplorationService {

    private static final Logger log = LoggerFactory.getLogger(LifeExplorationService.class);

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final LifeExplorationMapper explorationMapper;
    private final LifeAsyncExecutor asyncExecutor;
    private final LifeExplorationProcessor processor;
    private final AttachmentTextExtractor attachmentExtractor;
    private final ObjectMapper objectMapper;
    private final int dailyLimit;

    public LifeExplorationService(LifeExplorationMapper explorationMapper,
                                  LifeAsyncExecutor asyncExecutor,
                                  LifeExplorationProcessor processor,
                                  AttachmentTextExtractor attachmentExtractor,
                                  ObjectMapper objectMapper,
                                  @Value("${app.life.daily-limit:10}") int dailyLimit) {
        this.explorationMapper = explorationMapper;
        this.asyncExecutor = asyncExecutor;
        this.processor = processor;
        this.attachmentExtractor = attachmentExtractor;
        this.objectMapper = objectMapper;
        this.dailyLimit = dailyLimit > 0 ? dailyLimit : 10;
    }

    /**
     * 创建推演任务（FR-LIFE-018/019）：校验 → 配额 → 解析补充材料 → 落库 PENDING → 异步执行。
     */
    public LifeCreateResponse create(Long userId, String problem, String background, String focus,
                                     List<String> options, Integer horizonValue, String horizonUnit,
                                     MultipartFile[] files) {
        String normalizedProblem = LifeSupport.normalizeProblem(problem);
        String normalizedBackground = LifeSupport.normalizeBackground(background);
        String normalizedFocus = LifeSupport.normalizeFocus(focus);
        List<String> normalizedOptions = LifeSupport.normalizeOptions(options);
        Integer normalizedHorizonValue = LifeSupport.normalizeHorizonValue(horizonValue);
        String normalizedHorizonUnit = LifeSupport.normalizeHorizonUnit(horizonUnit);
        LifeSupport.validateHorizon(normalizedHorizonValue, normalizedHorizonUnit);

        LocalDateTime dayStart = LocalDate.now(ZONE).atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);
        Long todayCount = explorationMapper.selectCount(Wrappers.<LifeExploration>lambdaQuery()
                .eq(LifeExploration::getUserId, userId)
                .ge(LifeExploration::getCreatedAt, dayStart)
                .lt(LifeExploration::getCreatedAt, dayEnd));
        if (todayCount != null && todayCount >= dailyLimit) {
            throw new BizException(429, "今日推演次数已用完", ErrorCode.LIFE_DAILY_LIMIT);
        }

        // 补充材料只在内存中解析；文件名/原文不落库、不落盘、不写日志
        String evidenceExcerpt = attachmentExtractor.extractCombined(files);
        int attachmentCount = 0;
        if (files != null) {
            for (MultipartFile file : files) {
                if (file != null && !file.isEmpty()) {
                    attachmentCount++;
                }
            }
        }

        LifeExploration exploration = new LifeExploration();
        exploration.setUserId(userId);
        exploration.setProblem(normalizedProblem);
        exploration.setBackground(normalizedBackground);
        exploration.setFocus(normalizedFocus);
        exploration.setHorizonValue(normalizedHorizonValue);
        exploration.setHorizonUnit(normalizedHorizonUnit);
        try {
            exploration.setOptionsJson(objectMapper.writeValueAsString(normalizedOptions));
        } catch (Exception e) {
            throw new BizException(500, "服务器内部错误", ErrorCode.INTERNAL_ERROR);
        }
        exploration.setAttachmentCount(attachmentCount);
        exploration.setStatus(LifeSupport.STATUS_PENDING);
        exploration.setPromptVersion(PromptService.VERSION_EXPLORE);
        exploration.setResearchPromptVersion(PromptService.VERSION_RESEARCH);
        explorationMapper.insert(exploration);

        final Long explorationId = exploration.getId();
        final String excerptForTask = evidenceExcerpt;
        try {
            asyncExecutor.submit(new Runnable() {
                @Override
                public void run() {
                    processor.process(explorationId, excerptForTask);
                }
            });
        } catch (RuntimeException e) {
            // 线程池拒绝（如应用停机中）：确保任务落到 FAILED 终态
            markFailedQuietly(explorationId, ErrorCode.INTERNAL_ERROR, "这次推演没有成功，请重试");
            throw new BizException(500, "这次推演没有成功，请重试", ErrorCode.INTERNAL_ERROR);
        }
        log.info("已创建推演任务: id={}, attachmentCount={}", explorationId, attachmentCount);
        return new LifeCreateResponse(explorationId, LifeSupport.STATUS_PENDING);
    }

    /**
     * 读取推演状态与结果（仅所有者）。
     */
    public LifeExplorationView get(Long userId, Long id) {
        LifeExploration exploration = explorationMapper.selectById(id);
        if (exploration == null) {
            throw new BizException(404, "推演不存在", ErrorCode.LIFE_NOT_FOUND);
        }
        if (!exploration.getUserId().equals(userId)) {
            throw new BizException(403, "无权访问该推演", ErrorCode.FORBIDDEN);
        }
        return toView(exploration);
    }

    /**
     * 记下倾向（FR-LIFE-043）：routeKey 必须属于该次推演选项；重复提交覆盖。
     */
    public LifeExplorationView updateTendency(Long userId, Long id, String routeKey) {
        LifeExploration exploration = explorationMapper.selectById(id);
        if (exploration == null) {
            throw new BizException(404, "推演不存在", ErrorCode.LIFE_NOT_FOUND);
        }
        if (!exploration.getUserId().equals(userId)) {
            throw new BizException(403, "无权访问该推演", ErrorCode.FORBIDDEN);
        }
        List<String> options = readOptions(exploration.getOptionsJson());
        String key = routeKey == null ? "" : routeKey.trim().toUpperCase(Locale.ROOT);
        boolean valid = options != null && key.length() == 1;
        if (valid) {
            char letter = key.charAt(0);
            valid = letter >= 'A' && letter < 'A' + options.size();
        }
        if (!valid) {
            throw new BizException(400, "路线不存在", ErrorCode.VALIDATION_ERROR);
        }

        LocalDateTime now = LocalDateTime.now(ZONE);
        explorationMapper.update(null, Wrappers.<LifeExploration>lambdaUpdate()
                .eq(LifeExploration::getId, id)
                .set(LifeExploration::getChosenRoute, key)
                .set(LifeExploration::getChosenAt, now)
                .set(LifeExploration::getUpdatedAt, now));
        LifeExploration updated = explorationMapper.selectById(id);
        return toView(updated == null ? exploration : updated);
    }

    private void markFailedQuietly(Long id, String errorCode, String message) {
        try {
            LocalDateTime now = LocalDateTime.now(ZONE);
            explorationMapper.update(null, Wrappers.<LifeExploration>lambdaUpdate()
                    .eq(LifeExploration::getId, id)
                    .set(LifeExploration::getStatus, LifeSupport.STATUS_FAILED)
                    .set(LifeExploration::getErrorCode, errorCode)
                    .set(LifeExploration::getErrorMessage, message)
                    .set(LifeExploration::getCompletedAt, now)
                    .set(LifeExploration::getUpdatedAt, now));
        } catch (Exception e) {
            log.warn("写入推演失败状态异常: id={}, type={}", id, e.getClass().getSimpleName());
        }
    }

    private LifeExplorationView toView(LifeExploration exploration) {
        LifeExplorationView view = new LifeExplorationView();
        view.setId(exploration.getId());
        view.setStatus(exploration.getStatus());
        view.setProblem(exploration.getProblem());
        view.setBackground(exploration.getBackground());
        view.setFocus(exploration.getFocus());
        view.setHorizonValue(exploration.getHorizonValue());
        view.setHorizonUnit(exploration.getHorizonUnit());
        List<String> options = readOptions(exploration.getOptionsJson());
        view.setOptions(options == null ? Collections.<String>emptyList() : options);
        view.setAttachmentCount(exploration.getAttachmentCount());
        view.setPromptVersion(exploration.getPromptVersion());
        view.setResearchPromptVersion(exploration.getResearchPromptVersion());
        view.setResearchStatus(exploration.getResearchStatus());
        if (LifeSupport.STATUS_SUCCEEDED.equals(exploration.getResearchStatus())
                && exploration.getResearchJson() != null) {
            view.setResearch(readTree(exploration.getResearchJson()));
        }
        if (LifeSupport.STATUS_SUCCEEDED.equals(exploration.getStatus())
                && exploration.getResultJson() != null) {
            view.setResult(readTree(exploration.getResultJson()));
        }
        view.setChosenRoute(exploration.getChosenRoute());
        view.setChosenAt(exploration.getChosenAt());
        view.setErrorMessage(exploration.getErrorMessage());
        view.setCreatedAt(exploration.getCreatedAt());
        view.setCompletedAt(exploration.getCompletedAt());
        return view;
    }

    private List<String> readOptions(String optionsJson) {
        try {
            return objectMapper.readValue(optionsJson, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return null;
        }
    }

    private JsonNode readTree(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }
}
