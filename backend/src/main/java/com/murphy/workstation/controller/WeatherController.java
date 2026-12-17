package com.murphy.workstation.controller;

import com.murphy.workstation.common.ApiResponse;
import com.murphy.workstation.dto.WeatherView;
import com.murphy.workstation.security.ClientIpResolver;
import com.murphy.workstation.service.WeatherService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    /**
     * GET /api/weather —— 位置由访问者 IP 归属地决定（FR-WTH-004）。
     *
     * <p>{@code city} 查询参数保留只为向后兼容，服务端不再采用；定位失败或内网地址时
     * 回退配置的默认城市，并通过 {@code locationSource=default} 告知前端。</p>
     */
    @GetMapping("/weather")
    public ApiResponse<WeatherView> weather(
            @RequestParam(value = "city", required = false) String city,
            HttpServletRequest request) {
        return ApiResponse.ok(weatherService.getWeather(ClientIpResolver.resolve(request)));
    }
}
