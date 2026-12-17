package com.murphy.workstation.controller;

import com.murphy.workstation.common.ApiResponse;
import com.murphy.workstation.dto.LlmProviderRequest;
import com.murphy.workstation.dto.LlmProviderTestRequest;
import com.murphy.workstation.dto.LlmProviderTestResult;
import com.murphy.workstation.dto.LlmProviderView;
import com.murphy.workstation.service.LlmProviderService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端大模型配置接口（MWS-SPEC-003 §4.3）。
 *
 * <p>整组路径由 AdminInterceptor 保护：未登录 401，非 ADMIN 403 FORBIDDEN。
 * 所有响应均不包含明文 API Key。</p>
 */
@RestController
@RequestMapping("/api/llm-providers")
public class LlmProviderController {

    private final LlmProviderService providerService;

    public LlmProviderController(LlmProviderService providerService) {
        this.providerService = providerService;
    }

    @GetMapping
    public ApiResponse<List<LlmProviderView>> list() {
        return ApiResponse.ok(providerService.list());
    }

    @PostMapping
    public ApiResponse<LlmProviderView> create(@RequestBody(required = false) LlmProviderRequest req) {
        return ApiResponse.ok(providerService.create(req));
    }

    @PutMapping("/{id}")
    public ApiResponse<LlmProviderView> update(@PathVariable Long id,
                                               @RequestBody(required = false) LlmProviderRequest req) {
        return ApiResponse.ok(providerService.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        providerService.delete(id);
        return ApiResponse.ok();
    }

    /**
     * 测试连接：无论成功失败都返回 code=0，data 为更新后的 provider 视图，
     * message 为「连接成功 · …」或失败原因（以 lastTestOk=false 表示失败）。
     */
    @PostMapping("/{id}/test")
    public ApiResponse<LlmProviderView> test(@PathVariable Long id) {
        LlmProviderService.TestOutcome outcome = providerService.test(id);
        return ApiResponse.success(outcome.getMessage(), outcome.getView());
    }

    /**
     * 未保存配置的连接测试：用请求给出的配置测试连接，不写入/修改任何数据库字段。
     * 无论成功失败都返回 code=0，data 为 {ok, message, latencyMs, model}；不返回 API Key。
     */
    @PostMapping("/test")
    public ApiResponse<LlmProviderTestResult> testUnsaved(
            @RequestBody(required = false) LlmProviderTestRequest req) {
        LlmProviderTestResult result = providerService.testUnsaved(req);
        return ApiResponse.success(result.getMessage(), result);
    }
}
