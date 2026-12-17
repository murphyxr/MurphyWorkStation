package com.murphy.workstation.controller;

import com.murphy.workstation.common.ApiResponse;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.LifeCreateResponse;
import com.murphy.workstation.dto.LifeExplorationView;
import com.murphy.workstation.dto.LifeHorizonRequest;
import com.murphy.workstation.dto.LifeHorizonResponse;
import com.murphy.workstation.dto.LifeTendencyRequest;
import com.murphy.workstation.security.AuthInterceptor;
import com.murphy.workstation.service.LifeExplorationService;
import com.murphy.workstation.service.LifeHorizonService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 平行人生选择器用户侧接口（MWS-SPEC-003 §4.2）。
 *
 * <p>均需登录（AuthInterceptor 已覆盖 /api/life/**）；推演仅所有者可读、可记倾向。</p>
 */
@RestController
@RequestMapping("/api/life")
public class LifeController {

    private final LifeHorizonService horizonService;
    private final LifeExplorationService explorationService;

    public LifeController(LifeHorizonService horizonService,
                          LifeExplorationService explorationService) {
        this.horizonService = horizonService;
        this.explorationService = explorationService;
    }

    /**
     * 场景分析：推荐推演窗口（FR-LIFE-016）。
     */
    @PostMapping("/horizon-suggestion")
    public ApiResponse<LifeHorizonResponse> horizonSuggestion(
            @RequestBody(required = false) LifeHorizonRequest req,
            HttpServletRequest request) {
        return ApiResponse.ok(horizonService.suggest(currentUserId(request), req));
    }

    /**
     * 创建推演任务（FR-LIFE-018）。multipart；options 为重复字段（options=A&options=B…），
     * files 为可选补充材料（≤3 个、每个 ≤5MB）。
     */
    @PostMapping(value = "/explorations", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<LifeCreateResponse> createExploration(
            @RequestParam(value = "problem", required = false) String problem,
            @RequestParam(value = "background", required = false) String background,
            @RequestParam(value = "focus", required = false) String focus,
            @RequestParam(value = "options", required = false) List<String> options,
            @RequestParam(value = "horizonValue", required = false) Integer horizonValue,
            @RequestParam(value = "horizonUnit", required = false) String horizonUnit,
            @RequestParam(value = "files", required = false) MultipartFile[] files,
            HttpServletRequest request) {
        return ApiResponse.ok(explorationService.create(currentUserId(request), problem,
                background, focus, options, horizonValue, horizonUnit, files));
    }

    /**
     * 读取推演状态与结果（仅所有者）。
     */
    @GetMapping("/explorations/{id}")
    public ApiResponse<LifeExplorationView> getExploration(@PathVariable Long id,
                                                           HttpServletRequest request) {
        return ApiResponse.ok(explorationService.get(currentUserId(request), id));
    }

    /**
     * 记下倾向（仅所有者）：成功返回更新后的推演对象。
     */
    @PutMapping("/explorations/{id}/tendency")
    public ApiResponse<LifeExplorationView> updateTendency(
            @PathVariable Long id,
            @RequestBody(required = false) LifeTendencyRequest req,
            HttpServletRequest request) {
        return ApiResponse.ok(explorationService.updateTendency(currentUserId(request), id,
                req == null ? null : req.getRouteKey()));
    }

    private static Long currentUserId(HttpServletRequest request) {
        Object value = request.getAttribute(AuthInterceptor.ATTR_USER_ID);
        if (!(value instanceof Long)) {
            throw new BizException(401, "未登录或登录已过期", ErrorCode.UNAUTHORIZED);
        }
        return (Long) value;
    }
}
