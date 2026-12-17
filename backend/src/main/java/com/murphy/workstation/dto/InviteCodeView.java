package com.murphy.workstation.dto;

import com.murphy.workstation.entity.InviteCode;

import java.time.LocalDateTime;

/**
 * 邀请码管理视图（MWS-SPEC-002 §4.3）。
 *
 * <p>{@code state} 为派生字段，按 FR-INV-004 的优先级计算：
 * 已禁用（status != 1）> 已过期（expire_at 非空且 <= 当前时间）> 已用完（used_count >= max_uses）> 可用。
 * 与注册核销（{@code InviteCodeMapper.consumeOne} / RegisterService）的校验顺序保持一致。</p>
 */
public class InviteCodeView {

    public static final String STATE_AVAILABLE = "AVAILABLE";
    public static final String STATE_EXHAUSTED = "EXHAUSTED";
    public static final String STATE_EXPIRED = "EXPIRED";
    public static final String STATE_DISABLED = "DISABLED";

    private Long id;

    private String code;

    private Integer maxUses;

    private Integer usedCount;

    private LocalDateTime expireAt;

    private Integer status;

    /** 派生状态，前端只做展示 */
    private String state;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /**
     * @param inviteCode 数据库行
     * @param now        统一的“当前时间”，保证同一响应内状态判定口径一致
     */
    public static InviteCodeView from(InviteCode inviteCode, LocalDateTime now) {
        InviteCodeView view = new InviteCodeView();
        view.id = inviteCode.getId();
        view.code = inviteCode.getCode();
        view.maxUses = inviteCode.getMaxUses();
        view.usedCount = inviteCode.getUsedCount();
        view.expireAt = inviteCode.getExpireAt();
        view.status = inviteCode.getStatus();
        view.state = resolveState(inviteCode, now);
        view.remark = inviteCode.getRemark();
        view.createdAt = inviteCode.getCreatedAt();
        view.updatedAt = inviteCode.getUpdatedAt();
        return view;
    }

    /**
     * FR-INV-004 状态判定：禁用 &gt; 过期 &gt; 用完 &gt; 可用。
     */
    public static String resolveState(InviteCode inviteCode, LocalDateTime now) {
        if (inviteCode.getStatus() == null || inviteCode.getStatus() != 1) {
            return STATE_DISABLED;
        }
        LocalDateTime expireAt = inviteCode.getExpireAt();
        if (expireAt != null && !expireAt.isAfter(now)) {
            return STATE_EXPIRED;
        }
        int maxUses = inviteCode.getMaxUses() == null ? 0 : inviteCode.getMaxUses();
        int usedCount = inviteCode.getUsedCount() == null ? 0 : inviteCode.getUsedCount();
        if (usedCount >= maxUses) {
            return STATE_EXHAUSTED;
        }
        return STATE_AVAILABLE;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Integer getMaxUses() {
        return maxUses;
    }

    public Integer getUsedCount() {
        return usedCount;
    }

    public LocalDateTime getExpireAt() {
        return expireAt;
    }

    public Integer getStatus() {
        return status;
    }

    public String getState() {
        return state;
    }

    public String getRemark() {
        return remark;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
