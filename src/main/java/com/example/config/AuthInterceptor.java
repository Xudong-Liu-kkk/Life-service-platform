package com.example.config;

import com.example.common.JwtUtil;
import com.example.common.UserContext;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 认证拦截器——校验 token 并将用户信息注入 ThreadLocal
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String[] WHITE_LIST = {
            "/api/user/register", "/api/user/login",
            "/api/merchant/categories", "/api/search/hot-keywords",
            "/api/search/record", "/api/upload", "/api/upload/batch"
    };

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        String method = request.getMethod();

        // 可选认证：有 token 就解析注入 UserContext，没有也不拦截
        if (isOptionalAuth(uri, method)) {
            trySetUserContext(request);
            return true;
        }

        // 白名单：完全不认证
        if (isWhiteListed(uri)) {
            return true;
        }

        // 必须认证
        String token = extractToken(request);
        if (!StringUtils.hasText(token)) {
            send401(response, "请先登录");
            return false;
        }

        if (!jwtUtil.validateToken(token)) {
            send401(response, "登录已过期，请重新登录");
            return false;
        }

        Claims claims = jwtUtil.parseToken(token);
        UserContext.set(claims.get("userId", Long.class), claims.get("role", Integer.class));
        return true;
    }

    /**
     * 尝试从请求头解析 token 并注入 UserContext，失败静默忽略
     */
    private void trySetUserContext(HttpServletRequest request) {
        try {
            String token = extractToken(request);
            if (StringUtils.hasText(token) && jwtUtil.validateToken(token)) {
                Claims claims = jwtUtil.parseToken(token);
                UserContext.set(claims.get("userId", Long.class), claims.get("role", Integer.class));
            }
        } catch (Exception ignored) {
            // token 无效或过期，忽略（可选认证）
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }

    private boolean isWhiteListed(String uri) {
        for (String path : WHITE_LIST) {
            if (uri.startsWith(path)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 可选认证：公开 GET 接口，但如果有 token 就注入 UserContext
     */
    private boolean isOptionalAuth(String uri, String method) {
        if (!"GET".equalsIgnoreCase(method)) {
            return false;
        }
        if ("/api/merchant/my".equals(uri) || "/api/merchant/my/".equals(uri)) {
            return false;
        }
        boolean publicCouponGet = "/api/coupon".equals(uri) || "/api/coupon/".equals(uri);
        return publicCouponGet
                || uri.startsWith("/api/merchant")
                || uri.startsWith("/api/review")
                || uri.startsWith("/api/post")
                || (uri.startsWith("/api/user/") && !"/api/user/profile".equals(uri))
                || uri.startsWith("/api/follow")
                || uri.startsWith("/api/search");
    }

    private void send401(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(401);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":401,\"message\":\"" + msg + "\",\"data\":null}");
    }
}
