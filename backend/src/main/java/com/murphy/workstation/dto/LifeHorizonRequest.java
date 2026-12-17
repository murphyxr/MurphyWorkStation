package com.murphy.workstation.dto;

import java.util.List;

/**
 * 场景分析入参（MWS-SPEC-003 §4.2.1）。
 */
public class LifeHorizonRequest {

    private String problem;
    private String background;
    private String focus;
    private List<String> options;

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

    public List<String> getOptions() {
        return options;
    }

    public void setOptions(List<String> options) {
        this.options = options;
    }
}
