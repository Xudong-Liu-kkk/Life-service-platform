package com.example.config;

import com.example.common.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 认证拦截器——校验 token 并将用户信息注入 request attribute
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String[] WHITE_LIST = {
            "/api/user/register", "/api/user/login",
            "/api/merchant/categories", "/api/search/hot-keywords",
            "/api/search/record", "/api/upload", "/api/upload/batch"
    };

    public static final String USER_ID_ATTR = "currentUserId";
    public static final String USER_ROLE_ATTR = "currentUserRole";

    @Autowired private JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();

        if (!requiresAuth(uri, request.getMethod())) {
            return true;
        }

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
        request.setAttribute(USER_ID_ATTR, claims.get("userId", Long.class));
        request.setAttribute(USER_ROLE_ATTR, claims.get("role", Integer.class));
        return true;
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
            if (uri.startsWith(path)) return true;
        }
        return false;
    }

    private boolean requiresAuth(String uri, String method) {
        if (isWhiteListed(uri)) return false;
        boolean publicCouponGet = "GET".equalsIgnoreCase(method)
                && ("/api/coupon".equals(uri) || "/api/coupon/".equals(uri));
        if ("GET".equalsIgnoreCase(method)
                && (uri.startsWith("/api/merchant")
                || uri.startsWith("/api/review")
                || publicCouponGet
                || uri.startsWith("/api/post")
                || (uri.startsWith("/api/user/") && !"/api/user/profile".equals(uri))
                || uri.startsWith("/api/follow")
                || uri.startsWith("/api/search"))) {
            return false;
        }
        return true;
    }

    private void send401(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(401);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":401,\"message\":\"" + msg + "\",\"data\":null}");
    }
}
