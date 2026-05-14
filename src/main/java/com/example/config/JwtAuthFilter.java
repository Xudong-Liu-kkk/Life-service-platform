package com.example.config;

import com.example.common.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT 认证过滤器——每个请求进入 Controller 前，校验 access_token 并注入当前用户信息
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    /** 不需要认证就能访问的路径 */
    private static final String[] WHITE_LIST = {
            "/api/user/register",
            "/api/user/login",
            "/api/merchant/categories",
            "/api/search/hot-keywords",
            "/api/search/record",
            "/api/upload",
            "/api/upload/batch"
    };

    public static final String USER_ID_ATTR = "currentUserId";
    public static final String USER_ROLE_ATTR = "currentUserRole";

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        String requestUri = request.getRequestURI();

        // 不需要认证的路径直接放行
        if (!requiresAuth(requestUri, request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        // 从 Header 中取 token
        String token = extractToken(request);
        if (!StringUtils.hasText(token)) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"请先登录\",\"data\":null}");
            return;
        }

        // 校验 token
        if (!jwtUtil.validateToken(token)) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"登录已过期，请重新登录\",\"data\":null}");
            return;
        }

        // 将用户信息存入 request attribute，Controller 中可以取用
        Claims claims = jwtUtil.parseToken(token);
        request.setAttribute(USER_ID_ATTR, claims.get("userId", Long.class));
        request.setAttribute(USER_ROLE_ATTR, claims.get("role", Integer.class));

        chain.doFilter(request, response);
    }

    /** 从 Authorization 头中提取 token（Bearer xxx） */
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
     * 判断当前请求是否需要认证
     */
    private boolean requiresAuth(String uri, String method) {
        if (isWhiteListed(uri)) {
            return false;
        }
        // GET 请求的商家/评价/优惠券/笔记/用户主页/关注列表公开
        // 但个人中心接口 /api/user/profile 仍然需要登录态
        if ("GET".equalsIgnoreCase(method)
                && (uri.startsWith("/api/merchant")
                || uri.startsWith("/api/review")
                || uri.startsWith("/api/coupon")
                || uri.startsWith("/api/post")
                || (uri.startsWith("/api/user/") && !"/api/user/profile".equals(uri))
                || uri.startsWith("/api/follow")
                || uri.startsWith("/api/search"))) {
            return false;
        }
        return true;
    }
}
