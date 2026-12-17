package com.murphy.workstation.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.entity.LifeExploration;
import com.murphy.workstation.mapper.LifeExplorationMapper;
import com.murphy.workstation.service.LifeSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 启动时清理服务重启前遗留的 PENDING / RUNNING 推演任务（NFR-RELI-002）。
 *
 * <p>这些任务的后台线程已随上次进程终止，不可能再推进，统一标记为 FAILED 并给出可读提示；
 * 失败只记录异常类型，不影响启动。</p>
 */
@Component
public class LifeTaskRecovery implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LifeTaskRecovery.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final LifeExplorationMapper explorationMapper;

    public LifeTaskRecovery(LifeExplorationMapper explorationMapper) {
        this.explorationMapper = explorationMapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            LocalDateTime now = LocalDateTime.now(ZONE);
            int updated = explorationMapper.update(null, Wrappers.<LifeExploration>lambdaUpdate()
                    .in(LifeExploration::getStatus, LifeSupport.STATUS_PENDING, LifeSupport.STATUS_RUNNING)
                    .set(LifeExploration::getStatus, LifeSupport.STATUS_FAILED)
                    .set(LifeExploration::getErrorCode, ErrorCode.INTERNAL_ERROR)
                    .set(LifeExploration::getErrorMessage, "服务重启，推演任务已中断，请重新发起")
                    .set(LifeExploration::getCompletedAt, now)
                    .set(LifeExploration::getUpdatedAt, now));
            if (updated > 0) {
                log.info("已处理 {} 条服务重启前未完成的推演任务", updated);
            }
        } catch (Exception e) {
            // 初始化失败不应导致进程退出
            log.warn("推演任务恢复跳过: {}", e.getClass().getSimpleName());
        }
    }
}
