package com.murphy.workstation.dto;

/**
 * 创建邀请码入参（MWS-SPEC-002 §4.3.3）。
 *
 * <p>所有字段校验在 {@code InviteCodeService} 中显式完成，
 * 以便返回统一的中文 message 与 VALIDATION_ERROR / INVITE_CODE_EXISTS。</p>
 */
public class InviteCodeCreateRequest {

    /** 缺省或空字符串表示由服务端自动生成 */
    private String code;

    /** 1–1000，缺省为 1 */
    private Integer maxUses;

    /** 可为 null/空（长期有效），或 "yyyy-MM-dd HH:mm:ss" / "yyyy-MM-dd'T'HH:mm:ss" */
    private String expireAt;

    /** 可选，最长 255 字符 */
    private String remark;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public Integer getMaxUses() {
        return maxUses;
    }

    public void setMaxUses(Integer maxUses) {
        this.maxUses = maxUses;
    }

    public String getExpireAt() {
        return expireAt;
    }

    public void setExpireAt(String expireAt) {
        this.expireAt = expireAt;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
