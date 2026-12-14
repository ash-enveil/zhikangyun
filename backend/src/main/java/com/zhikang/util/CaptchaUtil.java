package com.zhikang.util;

import com.wf.captcha.SpecCaptcha;
import com.wf.captcha.base.Captcha;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 验证码工具类，封装 EasyCaptcha（课程 10-22 讲的库）。
 *
 * <p>注意返回结构：这里只返回<b>平铺</b>的 {base64, code}，
 * 组装成 {tiger: {...}} 这种对外结构是 Controller/Service 的事。
 * 如果这里就包一层 tiger，上层再包一层，取 code 时就会取到 null。
 */
@Slf4j
@Component
public class CaptchaUtil {

    /**
     * 生成验证码。
     *
     * @return {base64: "data:image/png;base64,xxx", code: "ab3d"}
     */
    public Map<String, Object> generate() {
        log.info("CaptchaUtil.generate - 生成字符验证码");
        // 宽 130、高 48、字符位数 4
        SpecCaptcha captcha = new SpecCaptcha(130, 48, 4);
        captcha.setCharType(Captcha.TYPE_DEFAULT);

        // EasyCaptcha 内部 checkAlpha() 会保证字符已生成，先取图后取字符都可以
        String base64 = captcha.toBase64();
        String code = captcha.text();

        Map<String, Object> result = new HashMap<>();
        result.put("base64", base64);
        result.put("code", code);
        return result;
    }
}
