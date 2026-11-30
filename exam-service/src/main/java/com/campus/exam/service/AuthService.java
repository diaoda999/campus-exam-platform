package com.campus.exam.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.campus.exam.common.constant.RedisKeys;
import com.campus.exam.common.exception.BizException;
import com.campus.exam.common.result.ResultCode;
import com.campus.exam.common.utils.JwtUtils;
import com.campus.exam.mapper.SysClassMapper;
import com.campus.exam.mapper.SysUserMapper;
import com.campus.exam.model.dto.ChangePasswordDTO;
import com.campus.exam.model.dto.LoginDTO;
import com.campus.exam.model.entity.SysClass;
import com.campus.exam.model.entity.SysUser;
import com.campus.exam.model.vo.LoginVO;
import com.campus.exam.model.vo.UserVO;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysClassMapper classMapper;
    private final StringRedisTemplate redisTemplate;

    @Value("${exam.jwt.secret:" + JwtUtils.DEFAULT_SECRET + "}")
    private String jwtSecret;

    @Value("${exam.jwt.ttl-millis:28800000}")
    private Long ttlMillis;

    @Value("${exam.auth.allow-plaintext:true}")
    private boolean allowPlaintext;

    public LoginVO login(LoginDTO dto) {
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException("账号已被禁用");
        }
        // 演示数据初始为明文，DataInitializer 启动时加密；生产环境可关闭明文兼容
        boolean plaintext = !user.getPassword().startsWith("$2");
        if (plaintext && !allowPlaintext) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号密码未加密，请联系管理员");
        }
        boolean ok = plaintext
                ? dto.getPassword().equals(user.getPassword())
                : BCrypt.checkpw(dto.getPassword(), user.getPassword());
        if (!ok) {
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        String token = JwtUtils.generate(user.getId(), user.getUsername(), user.getRole(),
                user.getClassId(), user.getRealName(), jwtSecret, ttlMillis);
        return LoginVO.builder()
                .token(token)
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(user.getRole())
                .classId(user.getClassId())
                .build();
    }

    /** 当前登录用户信息，供前端路由守卫校验登录态 */
    public UserVO me(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRole(user.getRole());
        vo.setClassId(user.getClassId());
        vo.setStatus(user.getStatus());
        if (user.getClassId() != null) {
            SysClass clazz = classMapper.selectById(user.getClassId());
            vo.setClassName(clazz == null ? null : clazz.getClassName());
        }
        return vo;
    }

    /** 登出：把当前 Token 加入黑名单，保留到自然过期 */
    public void logout(String token) {
        Claims claims = JwtUtils.parse(token, jwtSecret);
        long ttl = claims.getExpiration().getTime() - System.currentTimeMillis();
        if (ttl > 0) {
            redisTemplate.opsForValue().set(RedisKeys.loginBlacklist(SecureUtil.sha256(token)),
                    "1", ttl, TimeUnit.MILLISECONDS);
        }
    }

    /** 修改密码：校验旧密码，成功后强制该用户全部 Token 失效 */
    @Transactional
    public void changePassword(Long userId, ChangePasswordDTO dto) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        boolean plaintext = !user.getPassword().startsWith("$2");
        boolean ok = plaintext
                ? dto.getOldPassword().equals(user.getPassword())
                : BCrypt.checkpw(dto.getOldPassword(), user.getPassword());
        if (!ok) {
            throw new BizException(ResultCode.UNAUTHORIZED, "旧密码不正确");
        }
        if (StrUtil.isBlank(dto.getNewPassword()) || dto.getNewPassword().length() < 6) {
            throw new BizException("新密码长度不能少于6位");
        }
        SysUser update = new SysUser();
        update.setId(userId);
        update.setPassword(BCrypt.hashpw(dto.getNewPassword()));
        userMapper.updateById(update);
        forceOffline(userId);
    }

    /** 管理员强制下线或密码变更后使旧 Token 失效 */
    public void forceOffline(Long userId) {
        long ttl = ttlMillis == null ? JwtUtils.DEFAULT_TTL_MILLIS : ttlMillis;
        redisTemplate.opsForValue().set(RedisKeys.loginInvalidBefore(userId),
                String.valueOf(System.currentTimeMillis()), ttl, TimeUnit.MILLISECONDS);
    }
}
