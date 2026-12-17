package com.murphy.workstation.controller;

import com.murphy.workstation.common.ApiResponse;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.LoginRequest;
import com.murphy.workstation.dto.RegisterRequest;
import com.murphy.workstation.dto.UserView;
import com.murphy.workstation.entity.User;
import com.murphy.workstation.security.AuthInterceptor;
import com.murphy.workstation.security.RegisterRateLimiter;
import com.murphy.workstation.service.RegisterService;
import com.murphy.workstation.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final UserService userService;
    private final RegisterService registerService;
    private final RegisterRateLimiter registerRateLimiter;

    public AuthController(UserService userService,
                          RegisterService registerService,
                          RegisterRateLimiter registerRateLimiter) {
        this.userService = userService;
        this.registerService = registerService;
        this.registerRateLimiter = registerRateLimiter;
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        Map<String, Object> body = new HashMap<>();
        body.put("status", "UP");
        body.put("app", "murphy-workstation");
        return ApiResponse.ok(body);
    }

    @PostMapping("/auth/login")
    public ApiResponse<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return ApiResponse.ok(userService.login(req.getUsername().trim(), req.getPassword()));
    }

    /**
     * 注册（FR-REG-005）。NFR-SEC-003：同 IP 每分钟 ≤ 5 次。
     */
    @PostMapping("/auth/register")
    public ApiResponse<Map<String, Object>> register(@RequestBody(required = false) RegisterRequest req,
                                                     HttpServletRequest request) {
        registerRateLimiter.check(RegisterRateLimiter.clientKey(request));
        if (req == null) {
            throw new BizException(400, "注册信息不能为空", ErrorCode.VALIDATION_ERROR);
        }
        User user = registerService.register(req);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        data.put("username", user.getUsername());
        return ApiResponse.success("已创建", data);
    }

    @GetMapping("/auth/me")
    public ApiResponse<UserView> me(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.ATTR_USER_ID);
        return ApiResponse.ok(userService.getById(userId));
    }
}
