package com.murphy.workstation.security;

import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 管理接口管理员校验（FR-AUTH-003 / NFR-SEC-001）。
 *
 * <p>只挂载在 {@code /api/users/**} 与 {@code /api/invite-codes/**} 上，且在
 * {@link AuthInterceptor} 之后执行（由 WebConfig 注册顺序保证）：未登录/无效 token
 * 仍由 AuthInterceptor 返回 HTTP 401；角色取自 <b>JWT claims</b>（请求属性
 * {@link AuthInterceptor#ATTR_ROLE}），客户端无法通过篡改本地存储提升权限。</p>
 *
 * <p>非 ADMIN 抛出 {@code BizException(403, "需要管理员权限", FORBIDDEN)}，
 * 由 GlobalExceptionHandler 转成统一响应体（HTTP 200 + code 403）。</p>
 */
@Component
public class AdminInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        Object role = request.getAttribute(AuthInterceptor.ATTR_ROLE);
        if (!"ADMIN".equals(role)) {
            throw new BizException(403, "需要管理员权限", ErrorCode.FORBIDDEN);
        }
        return true;
    }
}
