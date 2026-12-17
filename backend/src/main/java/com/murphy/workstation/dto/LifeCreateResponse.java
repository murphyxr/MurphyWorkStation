package com.murphy.workstation.dto;

/**
 * 创建推演响应（MWS-SPEC-003 §4.2.2）：{ "id": 12, "status": "PENDING" }。
 */
public class LifeCreateResponse {

    private Long id;
    private String status;

    public LifeCreateResponse() {
    }

    public LifeCreateResponse(Long id, String status) {
        this.id = id;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }
}
