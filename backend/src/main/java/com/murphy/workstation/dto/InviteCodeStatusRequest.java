package com.murphy.workstation.dto;

/**
 * 邀请码状态切换入参（MWS-SPEC-002 §4.3.4）：仅允许 0（禁用）/ 1（启用）。
 */
public class InviteCodeStatusRequest {

    private Integer status;

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
