package com.murphy.workstation.security;

import javax.servlet.http.HttpServletRequest;

/**
 * 客户端真实 IP 解析（FR-WTH-004）。
 *
 * <p>优先级：{@code X-Real-IP}（Nginx 以 {@code $remote_addr} 写入）→
 * {@code X-Forwarded-For} 第一项 → {@code request.getRemoteAddr()}。</p>
 *
 * <p><b>隐私（NFR-PRIV-001）</b>：本类只负责取值，调用方<b>不得</b>把返回值写进日志；
 * 确需在日志中标识来源时使用 {@link #mask(String)}（仅保留前两段）。</p>
 */
public final class ClientIpResolver {

    private ClientIpResolver() {
    }

    /**
     * @return 归一化后的 IP；无法取得时返回 {@code null}
     */
    public static String resolve(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String realIp = normalize(request.getHeader("X-Real-IP"));
        if (realIp != null) {
            return realIp;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null) {
            int comma = forwarded.indexOf(',');
            String first = normalize(comma >= 0 ? forwarded.substring(0, comma) : forwarded);
            if (first != null) {
                return first;
            }
        }
        return normalize(request.getRemoteAddr());
    }

    /**
     * 内网 / 回环 / 非法地址判定：无法用于归属地定位。
     */
    public static boolean isPrivateOrLoopback(String ip) {
        if (ip == null || ip.isEmpty()) {
            return true;
        }
        // FR-WTH-004 只要求 IPv4 归属地；IPv6（含 ::1、fc00::/7）一律视为不可定位
        if (ip.indexOf(':') >= 0) {
            return true;
        }
        String[] parts = ip.split("\\.");
        if (parts.length != 4) {
            return true;
        }
        int a;
        int b;
        try {
            a = Integer.parseInt(parts[0]);
            b = Integer.parseInt(parts[1]);
            Integer.parseInt(parts[2]);
            Integer.parseInt(parts[3]);
        } catch (NumberFormatException e) {
            return true;
        }
        if (a < 0 || a > 255 || b < 0 || b > 255) {
            return true;
        }
        if (a == 0 || a == 127 || a == 10) {
            return true;
        }
        if (a == 172 && b >= 16 && b <= 31) {
            return true;
        }
        if (a == 192 && b == 168) {
            return true;
        }
        if (a == 169 && b == 254) {
            // 链路本地
            return true;
        }
        // 组播 / 保留段
        return a >= 224;
    }

    /**
     * 日志脱敏：仅保留 IPv4 前两段（{@code 203.0.*.*}），IPv6 与非 IP 一律打码。
     */
    public static String mask(String ip) {
        if (ip == null || ip.isEmpty()) {
            return "unknown";
        }
        String[] parts = ip.split("\\.");
        if (parts.length == 4) {
            return parts[0] + "." + parts[1] + ".*.*";
        }
        return "***";
    }

    private static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            if (end > 1) {
                return value.substring(1, end);
            }
        }
        // 去掉 IPv4:port 形式的端口
        int colon = value.indexOf(':');
        if (colon > 0 && value.indexOf(':', colon + 1) < 0) {
            String host = value.substring(0, colon).trim();
            String port = value.substring(colon + 1).trim();
            if (!host.isEmpty() && isDigits(port)) {
                return host;
            }
        }
        return value;
    }

    private static boolean isDigits(String value) {
        if (value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
