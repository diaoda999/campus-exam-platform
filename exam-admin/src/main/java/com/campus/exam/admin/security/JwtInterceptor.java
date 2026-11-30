package com.campus.exam.admin.security;

import com.campus.exam.common.context.LoginUser;
import com.campus.exam.common.context.UserContext;
import com.campus.exam.common.constant.RedisKeys;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.common.result.ResultCode;
import com.campus.exam.common.utils.JwtUtils;
import cn.hutool.crypto.SecureUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录态 JWT 拦截器：解析长 Token，写入 UserContext。
 * 考试接口的“一次性考试 Token”双重校验在 ExamService 内完成。
 */
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final StringRedisTemplate redisTemplate;

    @Value("${exam.jwt.secret:" + JwtUtils.DEFAULT_SECRET + "}")
    private String jwtSecret;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 预检请求直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        try {
            String token = authorization.substring(7);
            Claims claims = JwtUtils.parse(token, jwtSecret);
            if (redisTemplate.hasKey(RedisKeys.loginBlacklist(SecureUtil.sha256(token)))) {
                throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
            }
            Long userId = JwtUtils.getUserId(claims);
            String invalidBefore = redisTemplate.opsForValue().get(RedisKeys.loginInvalidBefore(userId));
            if (invalidBefore != null && claims.getIssuedAt() != null
                    && claims.getIssuedAt().getTime() <= Long.parseLong(invalidBefore)) {
                throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
            }
            LoginUser user = LoginUser.builder()
                    .userId(userId)
                    .username(claims.get("username", String.class))
                    .realName(claims.get("realName", String.class))
                    .role(claims.get("role", String.class))
                    .classId(JwtUtils.getClassId(claims))
                    .build();
            UserContext.set(user);
            return true;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }
}
