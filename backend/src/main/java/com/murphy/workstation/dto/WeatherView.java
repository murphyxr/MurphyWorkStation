package com.murphy.workstation.dto;

/**
 * 天气出参（§4.2.3 / FR-WTH-004）。
 */
public class WeatherView {

    private String city;
    private String condition;
    private Integer temp;
    private Integer high;
    private Integer low;
    private Integer feelsLike;
    private Integer humidity;
    private String aqi;
    private String clothingTip;
    private String updatedAt;

    /** {@code ip} 表示按访问者定位；{@code default} 表示回退默认城市 */
    private String locationSource;
    /** 实际用于取天气的坐标，便于排查定位偏差 */
    private Double latitude;
    private Double longitude;

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getCondition() {
        return condition;
    }

    public void setCondition(String condition) {
        this.condition = condition;
    }

    public Integer getTemp() {
        return temp;
    }

    public void setTemp(Integer temp) {
        this.temp = temp;
    }

    public Integer getHigh() {
        return high;
    }

    public void setHigh(Integer high) {
        this.high = high;
    }

    public Integer getLow() {
        return low;
    }

    public void setLow(Integer low) {
        this.low = low;
    }

    public Integer getFeelsLike() {
        return feelsLike;
    }

    public void setFeelsLike(Integer feelsLike) {
        this.feelsLike = feelsLike;
    }

    public Integer getHumidity() {
        return humidity;
    }

    public void setHumidity(Integer humidity) {
        this.humidity = humidity;
    }

    public String getAqi() {
        return aqi;
    }

    public void setAqi(String aqi) {
        this.aqi = aqi;
    }

    public String getClothingTip() {
        return clothingTip;
    }

    public void setClothingTip(String clothingTip) {
        this.clothingTip = clothingTip;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getLocationSource() {
        return locationSource;
    }

    public void setLocationSource(String locationSource) {
        this.locationSource = locationSource;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }
}
