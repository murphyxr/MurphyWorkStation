package com.murphy.workstation.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 推演读取出参（MWS-SPEC-003 §4.2.3）。
 *
 * <p>{@code research} 仅在 {@code researchStatus=SUCCEEDED} 时非空；
 * {@code result} 仅在成功生成时非空。</p>
 */
public class LifeExplorationView {

    private Long id;
    private String status;
    private String problem;
    private String background;
    private String focus;
    private Integer horizonValue;
    private String horizonUnit;
    private List<String> options;
    private Integer attachmentCount;
    private String promptVersion;
    private String researchPromptVersion;
    private String researchStatus;
    private JsonNode research;
    private JsonNode result;
    private String chosenRoute;
    private LocalDateTime chosenAt;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public List<String> getOptions() {
        return options;
    }

    public void setOptions(List<String> options) {
        this.options = options;
    }

    public Integer getAttachmentCount() {
        return attachmentCount;
    }

    public void setAttachmentCount(Integer attachmentCount) {
        this.attachmentCount = attachmentCount;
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

    public JsonNode getResearch() {
        return research;
    }

    public void setResearch(JsonNode research) {
        this.research = research;
    }

    public JsonNode getResult() {
        return result;
    }

    public void setResult(JsonNode result) {
        this.result = result;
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

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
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
}
