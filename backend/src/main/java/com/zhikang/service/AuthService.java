package com.zhikang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhikang.common.BizException;
import com.zhikang.dto.LoginRequest;
import com.zhikang.entity.SysUser;
import com.zhikang.mapper.SysUserMapper;
import com.zhikang.util.CaptchaUtil;
import com.zhikang.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 登录与验证码服务。
 *
 * <p>登录流程（课程 10-23 的验证码方案）：
 * ① 前端 GET /api/common/captcha
 * ② 后端生成图片 Base64 + 答案 code，把 code 签进一个短效临时 Token 一起返回
 * ③ 前端把临时 Token 存起来，登录时连同用户输入的验证码一起提交
 * ④ 后端从临时 Token 里取出正确答案，和用户输入做忽略大小写的比对
 *
 * <p>这样做的好处：后端不需要存 Session，天然支持前后端分离与多实例部署。
 */
@Slf4j
@Service
public class AuthService {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private CaptchaUtil captchaUtil;

    @Autowired
    private JwtUtil jwtUtil;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    /** 生成验证码（图片 + 临时 Token） */
    public Map<String, Object> captcha() {
        log.info("AuthService.captcha - 生成验证码");
        // CaptchaUtil 返回的是平铺结构 {base64, code}
        Map<String, Object> raw = captchaUtil.generate();
        String base64 = String.valueOf(raw.get("base64"));
        // EasyCaptcha 给的答案可能带大小写，统一转小写，前端也转小写比对
        String code = String.valueOf(raw.get("code")).toLowerCase();
        String tempToken = jwtUtil.createTempToken(code);

        // 对外结构按接口契约：{tiger: {base64, code(临时Token)}}
        Map<String, Object> tiger = new HashMap<>();
        tiger.put("base64", base64);
        // 注意：这里返回的是临时 Token，不是验证码明文，明文永远不出后端
        tiger.put("code", tempToken);

        Map<String, Object> wrapper = new HashMap<>();
        wrapper.put("tiger", tiger);
        return wrapper;
    }

    /**
     * 登录。
     *
     * @return 含 token / username / realName / role 的 Map
     */
    public Map<String, Object> login(LoginRequest req) {
        log.info("AuthService.login - 用户 {} 尝试登录", req.getUsername());

        // ① 先校验验证码，验证码错了就不用查库了
        String answer = jwtUtil.getCaptchaCode(req.getCaptchaToken());
        if (answer == null) {
            throw BizException.param("验证码已失效，请点击图片刷新");
        }
        if (req.getCode() == null || !answer.equalsIgnoreCase(req.getCode().trim())) {
            throw BizException.param("验证码不正确");
        }

        // ② 查用户
        if (req.getUsername() == null || req.getUsername().isBlank()) {
            throw BizException.param("请输入用户名");
        }
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.getUsername().trim()));
        if (user == null) {
            throw BizException.param("用户名或密码错误");
        }

        // ③ 校验密码（库里存的是 BCrypt 密文，绝不明文比对）
        if (!encoder.matches(req.getPassword(), user.getPassword())) {
            log.warn("AuthService.login - 用户 {} 密码错误", req.getUsername());
            throw BizException.param("用户名或密码错误");
        }

        // ④ 签发 Token（带上 empId，员工角色后续靠它做"只能操作本人"的数据权限判断）
        String token = jwtUtil.createToken(user.getUsername(), user.getRole(), user.getEmpId());
        log.info("AuthService.login - 用户 {} 登录成功，角色 {}", user.getUsername(), user.getRole());

        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("username", user.getUsername());
        result.put("realName", user.getRealName());
        result.put("role", user.getRole());
        result.put("empId", user.getEmpId());
        return result;
    }
}
