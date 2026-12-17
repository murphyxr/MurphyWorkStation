package com.murphy.workstation.controller;

import com.murphy.workstation.common.ApiResponse;
import com.murphy.workstation.dto.InviteCodeCreateRequest;
import com.murphy.workstation.dto.InviteCodeStats;
import com.murphy.workstation.dto.InviteCodeStatusRequest;
import com.murphy.workstation.dto.InviteCodeView;
import com.murphy.workstation.dto.PageResult;
import com.murphy.workstation.service.InviteCodeService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 邀请码管理接口（MWS-SPEC-002 §4.2 / §4.3）。
 *
 * <p>整组路径已在 WebConfig 中挂载 {@code AdminInterceptor}，
 * 非 ADMIN 用户统一返回 403/FORBIDDEN。</p>
 */
@RestController
@RequestMapping("/api/invite-codes")
public class InviteCodeController {

    private final InviteCodeService inviteCodeService;

    public InviteCodeController(InviteCodeService inviteCodeService) {
        this.inviteCodeService = inviteCodeService;
    }

    @GetMapping
    public ApiResponse<PageResult<InviteCodeView>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(inviteCodeService.page(page, size, keyword));
    }

    @GetMapping("/stats")
    public ApiResponse<InviteCodeStats> stats() {
        return ApiResponse.ok(inviteCodeService.stats());
    }

    @PostMapping
    public ApiResponse<InviteCodeView> create(
            @RequestBody(required = false) InviteCodeCreateRequest req) {
        return ApiResponse.ok(inviteCodeService.create(req));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<InviteCodeView> updateStatus(
            @PathVariable Long id,
            @RequestBody(required = false) InviteCodeStatusRequest req) {
        return ApiResponse.ok(inviteCodeService.updateStatus(id, req == null ? null : req.getStatus()));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        inviteCodeService.delete(id);
        return ApiResponse.ok();
    }
}
