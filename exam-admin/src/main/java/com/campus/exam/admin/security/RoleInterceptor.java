package com.campus.exam.admin.security;

import com.campus.exam.common.context.LoginUser;
import com.campus.exam.common.context.UserContext;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.common.result.ResultCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 角色校验拦截器：读取 @RequireRole，校验当前登录用户的角色。
 * 未标注的接口只要求登录态，由 JwtInterceptor 负责。
 */
@Component
public class RoleInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole == null) {
            return true;
        }
        LoginUser user = UserContext.get();
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        boolean allowed = Arrays.asList(requireRole.value()).contains(user.getRole());
        if (!allowed) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
        return true;
    }
}
