package com.murphy.workstation.dto;

import java.util.Locale;

/**
 * 一次天气请求的地理位置（FR-WTH-004）。
 *
 * <p>要么来自 IP 归属地定位（{@code source = "ip"}），要么来自配置的默认城市
 * （{@code source = "default"}）。</p>
 */
public class GeoLocation {

    public static final String SOURCE_IP = "ip";
    public static final String SOURCE_DEFAULT = "default";

    private final String city;
    private final double latitude;
    private final double longitude;
    private final String source;

    public GeoLocation(String city, double latitude, double longitude, String source) {
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.source = source;
    }

    /**
     * 坐标是否可用于取天气。
     */
    public boolean isUsable() {
        if (city == null || city.trim().isEmpty()) {
            return false;
        }
        if (Double.isNaN(latitude) || Double.isNaN(longitude)
                || Double.isInfinite(latitude) || Double.isInfinite(longitude)) {
            return false;
        }
        return Math.abs(latitude) <= 90.0 && Math.abs(longitude) <= 180.0;
    }

    /**
     * 天气缓存的键：同一城市 + 同一坐标归并为一条，避免同一城市按不同 IP 各存一份。
     */
    public String cacheKey() {
        return city + "@" + String.format(Locale.ROOT, "%.2f,%.2f", latitude, longitude);
    }

    public String getCity() {
        return city;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public String getSource() {
        return source;
    }
}
