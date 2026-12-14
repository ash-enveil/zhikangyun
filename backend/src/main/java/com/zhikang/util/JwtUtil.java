package com.zhikang.util;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * JWT 工具类。
 *
 * <p>课程要求：密钥长度必须超过 512 bit，且不能含点号（点号是 JWT 三段的天然分隔符），
 * 算法用 HS512。Token 里放用户名、角色、过期时间。
 */
@Slf4j
@Component
public class JwtUtil {

    /** 密钥，从 application.yml 读，长度远超 512bit */
    @Value("${zhikang.jwt.secret}")
    private String secret;

    /** 正式 Token 有效期（分钟） */
    @Value("${zhikang.jwt.expire-minutes}")
    private Long expireMinutes;

    /** 验证码临时 Token 有效期（分钟） */
    @Value("${zhikang.jwt.temp-expire-minutes}")
    private Long tempExpireMinutes;

    private Algorithm algorithm() {
        return Algorithm.HMAC512(secret);
    }

    /**
     * 生成正式登录 Token。
     *
     * @param username 用户名
     * @param role     角色 ADMIN/DOCTOR/EMPLOYEE
     * @param empId    关联员工 ID（员工角色必须有，用于"只能操作本人"的数据权限判断）
     */
    public String createToken(String username, String role, Long empId) {
        log.info("JwtUtil.createToken - 为用户 {} 签发 Token，角色 {}，empId {}", username, role, empId);
        long now = System.currentTimeMillis();
        com.auth0.jwt.JWTCreator.Builder builder = JWT.create()
                .withClaim("username", username)
                .withClaim("role", role)
                .withIssuedAt(new Date(now))
                .withExpiresAt(new Date(now + expireMinutes * 60 * 1000));
        if (empId != null) {
            builder.withClaim("empId", empId);
        }
        return builder.sign(algorithm());
    }

    /**
     * 生成验证码专用临时 Token（课程 10-23 的玩法：验证码答案藏在 Token 里下发）。
     *
     * @param code 验证码明文
     */
    public String createTempToken(String code) {
        log.info("JwtUtil.createTempToken - 签发验证码临时 Token");
        long now = System.currentTimeMillis();
        return JWT.create()
                .withClaim("code", code)
                .withClaim("type", "captcha")
                .withIssuedAt(new Date(now))
                .withExpiresAt(new Date(now + tempExpireMinutes * 60 * 1000))
                .sign(algorithm());
    }

    /** 校验并解析 Token，失败返回 null（不抛异常，交给调用方决定怎么处理） */
    public DecodedJWT verify(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            JWTVerifier verifier = JWT.require(algorithm()).build();
            return verifier.verify(token);
        } catch (Exception e) {
            log.warn("JwtUtil.verify - Token 校验失败: {}", e.getMessage());
            return null;
        }
    }

    /** 从 Token 取用户名 */
    public String getUsername(String token) {
        DecodedJWT jwt = verify(token);
        return jwt == null ? null : jwt.getClaim("username").asString();
    }

    /** 从 Token 取角色 */
    public String getRole(String token) {
        DecodedJWT jwt = verify(token);
        return jwt == null ? null : jwt.getClaim("role").asString();
    }

    /** 从 Token 取关联员工 ID（管理员/医生没有，返回 null） */
    public Long getEmpId(String token) {
        DecodedJWT jwt = verify(token);
        if (jwt == null) {
            return null;
        }
        Long empId = jwt.getClaim("empId").asLong();
        return empId;
    }

    /** 从验证码临时 Token 取验证码答案 */
    public String getCaptchaCode(String token) {
        DecodedJWT jwt = verify(token);
        return jwt == null ? null : jwt.getClaim("code").asString();
    }
}
