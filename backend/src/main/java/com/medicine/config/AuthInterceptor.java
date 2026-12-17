package com.medicine.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.auth.entity.SysUser;
import com.medicine.auth.mapper.SysUserMapper;
import com.medicine.util.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Arrays;

/**
 * 模块名称：登录与角色鉴权拦截器
 * 模块功能：校验 Bearer Token、实时核验员工在职状态与岗位变更、校验 @RequireRole 权限
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final SysUserMapper userMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AuthInterceptor(JwtUtil jwtUtil, SysUserMapper userMapper) {
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, 401, "请先登录系统");
            return false;
        }
        String token = authHeader.substring(7);
        Long userId;
        String tokenRole;
        try {
            Claims claims = jwtUtil.parseToken(token);
            userId = Long.valueOf(claims.getSubject());
            tokenRole = claims.get("role", String.class);
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, 401, "登录状态已过期，请重新登录");
            return false;
        }

        // 实时校验数据库中的员工在职状态与岗位角色，确保离职立即踢下线、调岗强制重登
        SysUser dbUser = userMapper.selectById(userId);
        if (dbUser == null || dbUser.getStatus() == null || dbUser.getStatus() != 1) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, 401, "该账号已离职或停用，已强制退出");
            return false;
        }
        if (tokenRole == null || !tokenRole.equals(dbUser.getRole())) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, 401, "您的岗位角色已调整，请重新登录");
            return false;
        }

        request.setAttribute("userId", dbUser.getId());
        request.setAttribute("username", dbUser.getUsername());
        request.setAttribute("role", dbUser.getRole());

        if (handler instanceof HandlerMethod handlerMethod) {
            RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
            if (requireRole == null) {
                requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
            }
            if (requireRole != null) {
                boolean allowed = Arrays.asList(requireRole.value()).contains(dbUser.getRole());
                if (!allowed) {
                    writeError(response, HttpServletResponse.SC_FORBIDDEN, 403, "当前账号无权访问此功能");
                    return false;
                }
            }
        }
        return true;
    }

    private void writeError(HttpServletResponse response, int httpStatus, int code, String msg) throws IOException {
        response.setStatus(httpStatus);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(code, msg)));
    }
}
