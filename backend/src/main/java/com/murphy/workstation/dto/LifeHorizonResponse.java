package com.murphy.workstation.dto;

/**
 * 场景分析出参（MWS-SPEC-003 §4.2.1）：{recommendedHorizon:{value,unit}, reason}。
 */
public class LifeHorizonResponse {

    private Horizon recommendedHorizon;
    private String reason;

    public LifeHorizonResponse() {
    }

    public LifeHorizonResponse(int value, String unit, String reason) {
        this.recommendedHorizon = new Horizon(value, unit);
        this.reason = reason;
    }

    public Horizon getRecommendedHorizon() {
        return recommendedHorizon;
    }

    public String getReason() {
        return reason;
    }

    /** 推演窗口：正整数 + 六种单位之一。 */
    public static class Horizon {
        private int value;
        private String unit;

        public Horizon() {
        }

        public Horizon(int value, String unit) {
            this.value = value;
            this.unit = unit;
        }

        public int getValue() {
            return value;
        }

        public String getUnit() {
            return unit;
        }
    }
}
