package com.murphy.workstation.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 平行人生推演记录（MWS-SPEC-003 §6.2）。
 *
 * <p>补充材料只在请求期间存在于内存，本表仅保存 {@code attachmentCount}；
 * 不保存文件名、原文或解析文本。</p>
 */
@TableName("life_exploration")
public class LifeExploration {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String problem;

    private String background;

    private String focus;

    private Integer horizonValue;

    private String horizonUnit;

    /** 选项文本数组 JSON，顺序即 A/B/C/D */
    private String optionsJson;

    private Integer attachmentCount;

    /** PENDING / RUNNING / SUCCEEDED / FAILED / BLOCKED */
    private String status;

    private String resultJson;

    /** 失败信息 / 危机模式下的关心文案 */
    private String errorMessage;

    private String errorCode;

    private String promptVersion;

    private String researchPromptVersion;

    /** SUCCEEDED / FAILED */
    private String researchStatus;

    private String researchJson;

    private String providerName;

    private String modelName;

    private String chosenRoute;

    private LocalDateTime chosenAt;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    private LocalDateTime completedAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getProblem() {
        return problem;
    }

    public void setProblem(String problem) {
        this.problem = problem;
    }

    public String getBackground() {
        return background;
    }

    public void setBackground(String background) {
        this.background = background;
    }

    public String getFocus() {
        return focus;
    }

    public void setFocus(String focus) {
        this.focus = focus;
    }

    public Integer getHorizonValue() {
        return horizonValue;
    }

    public void setHorizonValue(Integer horizonValue) {
        this.horizonValue = horizonValue;
    }

    public String getHorizonUnit() {
        return horizonUnit;
    }

    public void setHorizonUnit(String horizonUnit) {
        this.horizonUnit = horizonUnit;
    }

    public String getOptionsJson() {
        return optionsJson;
    }

    public void setOptionsJson(String optionsJson) {
        this.optionsJson = optionsJson;
    }

    public Integer getAttachmentCount() {
        return attachmentCount;
    }

    public void setAttachmentCount(Integer attachmentCount) {
        this.attachmentCount = attachmentCount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getResultJson() {
        return resultJson;
    }

    public void setResultJson(String resultJson) {
        this.resultJson = resultJson;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public void setPromptVersion(String promptVersion) {
        this.promptVersion = promptVersion;
    }

    public String getResearchPromptVersion() {
        return researchPromptVersion;
    }

    public void setResearchPromptVersion(String researchPromptVersion) {
        this.researchPromptVersion = researchPromptVersion;
    }

    public String getResearchStatus() {
        return researchStatus;
    }

    public void setResearchStatus(String researchStatus) {
        this.researchStatus = researchStatus;
    }

    public String getResearchJson() {
        return researchJson;
    }

    public void setResearchJson(String researchJson) {
        this.researchJson = researchJson;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getChosenRoute() {
        return chosenRoute;
    }

    public void setChosenRoute(String chosenRoute) {
        this.chosenRoute = chosenRoute;
    }

    public LocalDateTime getChosenAt() {
        return chosenAt;
    }

    public void setChosenAt(LocalDateTime chosenAt) {
        this.chosenAt = chosenAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
