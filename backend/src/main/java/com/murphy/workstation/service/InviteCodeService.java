package com.murphy.workstation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.InviteCodeCreateRequest;
import com.murphy.workstation.dto.InviteCodeStats;
import com.murphy.workstation.dto.InviteCodeView;
import com.murphy.workstation.dto.PageResult;
import com.murphy.workstation.entity.InviteCode;
import com.murphy.workstation.mapper.InviteCodeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 邀请码管理（MWS-SPEC-002 §3.4 / §4.3）。
 *
 * <p>仅管理端接口调用（ADMIN 校验由 {@code AdminInterceptor} 在控制器之前完成）。
 * 注册核销逻辑（{@link InviteCodeMapper#consumeOne}、RegisterService）保持不动，
 * 本类只做列表、统计、创建、启停、删除。</p>
 */
@Service
public class InviteCodeService {

    private static final Logger log = LoggerFactory.getLogger(InviteCodeService.class);

    /** 自动生成邀请码：MWS- + 8 位（字符集排除易混淆的 0/O/1/I，NFR-SEC-002） */
    private static final String GENERATE_PREFIX = "MWS-";
    private static final String GENERATE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int GENERATE_LENGTH = 8;
    /** 自动生成时与已有记录冲突的最大重试次数 */
    private static final int MAX_GENERATE_ATTEMPTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 自定义 code：1–64 位，仅 A-Za-z0-9_- */
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    private static final int MAX_USES_MIN = 1;
    private static final int MAX_USES_MAX = 1000;
    private static final int MAX_USES_DEFAULT = 1;
    private static final int REMARK_MAX_LENGTH = 255;

    private static final DateTimeFormatter SPACE_DATE_TIME =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter ISO_DATE_TIME =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    private final InviteCodeMapper inviteCodeMapper;

    public InviteCodeService(InviteCodeMapper inviteCodeMapper) {
        this.inviteCodeMapper = inviteCodeMapper;
    }

    /**
     * 分页列表（FR-INV-003）：keyword 模糊匹配 code 或 remark，按 id 倒序。
     */
    public PageResult<InviteCodeView> page(int pageNo, int size, String keyword) {
        long current = Math.max(pageNo, 1);
        long pageSize = Math.min(Math.max(size, 1), 100);

        LambdaQueryWrapper<InviteCode> wrapper = Wrappers.lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(InviteCode::getCode, kw).or().like(InviteCode::getRemark, kw));
        }
        wrapper.orderByDesc(InviteCode::getId);

        Page<InviteCode> result = inviteCodeMapper.selectPage(new Page<>(current, pageSize), wrapper);
        LocalDateTime now = LocalDateTime.now();
        List<InviteCodeView> records = result.getRecords().stream()
                .map(code -> InviteCodeView.from(code, now))
                .collect(Collectors.toList());
        return new PageResult<>(records, result.getTotal(), (int) current, (int) pageSize);
    }

    /**
     * 统计（FR-INV-002 / FR-INV-004）：数据库单条聚合查询，五类互斥且之和等于总数。
     */
    public InviteCodeStats stats() {
        InviteCodeStats stats = inviteCodeMapper.stats(LocalDateTime.now());
        return stats == null ? new InviteCodeStats() : stats;
    }

    /**
     * 创建邀请码（FR-INV-005）。code 留空时服务端生成 MWS-xxxxxxxx（冲突则重试）。
     */
    @Transactional(rollbackFor = Exception.class)
    public InviteCodeView create(InviteCodeCreateRequest req) {
        if (req == null) {
            throw validation("请求参数不能为空");
        }
        int maxUses = normalizeMaxUses(req.getMaxUses());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireAt = parseExpireAt(req.getExpireAt(), now);
        String remark = normalizeRemark(req.getRemark());

        String rawCode = req.getCode() == null ? "" : req.getCode().trim();
        if (rawCode.isEmpty()) {
            return createWithGeneratedCode(maxUses, expireAt, remark, now);
        }
        if (!CODE_PATTERN.matcher(rawCode).matches()) {
            throw validation("邀请码长度需为 1-64 个字符，仅支持字母、数字、下划线和短横线");
        }
        if (codeExists(rawCode)) {
            throw new BizException(400, "邀请码已存在", ErrorCode.INVITE_CODE_EXISTS);
        }

        InviteCode inviteCode = newInviteCode(rawCode, maxUses, expireAt, remark);
        try {
            inviteCodeMapper.insert(inviteCode);
        } catch (DuplicateKeyException e) {
            // 并发创建同一自定义 code：唯一键冲突按「已存在」返回
            throw new BizException(400, "邀请码已存在", ErrorCode.INVITE_CODE_EXISTS);
        }
        // NFR-SEC-003：日志不得出现完整邀请码，只记录 id 与可用次数
        log.info("已创建邀请码: id={}, maxUses={}", inviteCode.getId(), maxUses);
        return InviteCodeView.from(inviteCode, now);
    }

    /**
     * 启用 / 禁用（FR-INV-006）：只改 status 与 updated_at，
     * 不整行覆盖，避免与注册核销并发自增 used_count 冲突。
     */
    @Transactional(rollbackFor = Exception.class)
    public InviteCodeView updateStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw validation("状态值只能为 0 或 1");
        }
        InviteCode inviteCode = inviteCodeMapper.selectById(id);
        if (inviteCode == null) {
            throw new BizException(404, "邀请码不存在", ErrorCode.INVITE_CODE_NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        inviteCodeMapper.update(null, Wrappers.<InviteCode>lambdaUpdate()
                .eq(InviteCode::getId, id)
                .set(InviteCode::getStatus, status)
                .set(InviteCode::getUpdatedAt, now));

        inviteCode.setStatus(status);
        inviteCode.setUpdatedAt(now);
        return InviteCodeView.from(inviteCode, now);
    }

    /**
     * 删除邀请码（FR-INV-007）：永久删除，成功返回 null data。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        InviteCode inviteCode = inviteCodeMapper.selectById(id);
        if (inviteCode == null) {
            throw new BizException(404, "邀请码不存在", ErrorCode.INVITE_CODE_NOT_FOUND);
        }
        inviteCodeMapper.deleteById(id);
        log.info("已删除邀请码: id={}", id);
    }

    /**
     * 生成并插入随机邀请码；与已有记录冲突时重试。
     */
    private InviteCodeView createWithGeneratedCode(int maxUses, LocalDateTime expireAt,
                                                   String remark, LocalDateTime now) {
        for (int attempt = 0; attempt < MAX_GENERATE_ATTEMPTS; attempt++) {
            String code = generateCode();
            if (codeExists(code)) {
                continue;
            }
            InviteCode inviteCode = newInviteCode(code, maxUses, expireAt, remark);
            try {
                inviteCodeMapper.insert(inviteCode);
            } catch (DuplicateKeyException e) {
                // 极小概率并发撞码，重新生成
                log.warn("自动生成邀请码与已有记录冲突，重试第 {} 次", attempt + 1);
                continue;
            }
            // NFR-SEC-003：日志不得出现完整邀请码，只记录 id 与可用次数
            log.info("已创建邀请码: id={}, maxUses={}", inviteCode.getId(), maxUses);
            return InviteCodeView.from(inviteCode, now);
        }
        throw new BizException(500, "邀请码生成失败，请重试", ErrorCode.INTERNAL_ERROR);
    }

    private static InviteCode newInviteCode(String code, int maxUses, LocalDateTime expireAt, String remark) {
        InviteCode inviteCode = new InviteCode();
        inviteCode.setCode(code);
        inviteCode.setMaxUses(maxUses);
        inviteCode.setUsedCount(0);
        inviteCode.setExpireAt(expireAt);
        inviteCode.setStatus(1);
        inviteCode.setRemark(remark);
        return inviteCode;
    }

    private static String generateCode() {
        StringBuilder sb = new StringBuilder(GENERATE_PREFIX);
        for (int i = 0; i < GENERATE_LENGTH; i++) {
            sb.append(GENERATE_ALPHABET.charAt(RANDOM.nextInt(GENERATE_ALPHABET.length())));
        }
        return sb.toString();
    }

    private boolean codeExists(String code) {
        Long count = inviteCodeMapper.selectCount(
                Wrappers.<InviteCode>lambdaQuery().eq(InviteCode::getCode, code));
        return count != null && count > 0;
    }

    private static int normalizeMaxUses(Integer maxUses) {
        if (maxUses == null) {
            return MAX_USES_DEFAULT;
        }
        if (maxUses < MAX_USES_MIN || maxUses > MAX_USES_MAX) {
            throw validation("可用次数需在 1-1000 之间");
        }
        return maxUses;
    }

    private static LocalDateTime parseExpireAt(String raw, LocalDateTime now) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        LocalDateTime parsed = parseDateTime(value);
        if (parsed == null) {
            throw validation("过期时间格式不正确");
        }
        if (!parsed.isAfter(now)) {
            throw validation("过期时间必须晚于当前时间");
        }
        return parsed;
    }

    private static LocalDateTime parseDateTime(String value) {
        try {
            return LocalDateTime.parse(value, SPACE_DATE_TIME);
        } catch (DateTimeParseException e) {
            try {
                return LocalDateTime.parse(value, ISO_DATE_TIME);
            } catch (DateTimeParseException e2) {
                return null;
            }
        }
    }

    private static String normalizeRemark(String remark) {
        if (remark == null) {
            return null;
        }
        String value = remark.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > REMARK_MAX_LENGTH) {
            throw validation("备注不能超过 255 个字符");
        }
        return value;
    }

    private static BizException validation(String message) {
        return new BizException(400, message, ErrorCode.VALIDATION_ERROR);
    }
}
