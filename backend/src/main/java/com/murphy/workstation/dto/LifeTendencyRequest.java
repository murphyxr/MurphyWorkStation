package com.murphy.workstation.dto;

/**
 * 记下倾向入参（MWS-SPEC-003 §4.2.4）。
 */
public class LifeTendencyRequest {

    private String routeKey;

    public String getRouteKey() {
        return routeKey;
    }

    public void setRouteKey(String routeKey) {
        this.routeKey = routeKey;
    }
}
