package com.zhikang.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * AI 微服务客户端（后端 → Python 服务）。
 *
 * <p>为什么不让前端直接调 AI 服务？
 * ① 跨域多一个来源要配；② API Key 会暴露在浏览器里；
 * ③ 业务数据（员工档案、报告明细）得先由后端校验，
 * 所以走"前端 → Java 后端 → Python AI 微服务"这条链，答辩时这也是"微服务解耦"的证据。
 *
 * <p>超时设计：AI 生成可能十几秒，RestTemplate 必须显式设置读超时，否则默认无超时会一直挂着。
 */
@Slf4j
@Component
public class AiClient {

    @Value("${zhikang.ai.base-url}")
    private String baseUrl;

    @Value("${zhikang.ai.timeout}")
    private Integer timeout;

    private final ObjectMapper mapper = new ObjectMapper();

    /** 按配置的超时时间构造 RestTemplate（懒加载，避免每次请求重建） */
    private RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        // 读超时单独给足，大模型生成本来就慢
        factory.setReadTimeout(timeout);
        return new RestTemplate(factory);
    }

    /**
     * 调用 AI 微服务的健康检查。
     *
     * @return true 表示 AI 服务活着
     */
    public boolean isHealthy() {
        try {
            ResponseEntity<String> resp = restTemplate().getForEntity(baseUrl + "/ai/health", String.class);
            boolean ok = resp.getStatusCode().is2xxSuccessful();
            log.info("AiClient.isHealthy - AI 微服务健康检查: {}", ok);
            return ok;
        } catch (Exception e) {
            log.warn("AiClient.isHealthy - AI 微服务不可达: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 拉取 AI 微服务的详细状态。
     *
     * <p>关键区别：isHealthy() 只能说明"Python 进程活着"，
     * 说明不了"大模型能不能用"——因为没配 Key 时 Python 照样活着，只是走规则兜底。
     * 所以界面上要如实区分这两种状态，不能把"服务在线"说成"大模型在线"。
     *
     * @return 含 llmAvailable / mode / model 的 Map，服务不可达时返回空 Map
     */
    public Map<String, Object> status() {
        Map<String, Object> result = new HashMap<>();
        try {
            ResponseEntity<String> resp = restTemplate().getForEntity(baseUrl + "/ai/health", String.class);
            String body = resp.getBody();
            if (body != null) {
                JsonNode node = mapper.readTree(body);
                result.put("aiServiceOnline", true);
                result.put("llmAvailable", node.path("llmAvailable").asBoolean(false));
                result.put("mode", node.path("mode").asText("未知"));
                result.put("model", node.path("model").asText("未知"));
            }
        } catch (Exception e) {
            log.warn("AiClient.status - AI 微服务不可达: {}", e.getMessage());
            result.put("aiServiceOnline", false);
            result.put("llmAvailable", false);
            result.put("mode", "AI 服务未启动，后端本地规则兜底");
            result.put("model", "rule-engine");
        }
        return result;
    }

    /**
     * 调套餐推荐。
     *
     * @param payload 已组装好的请求体
     * @return 解析后的 JSON，失败返回 null（由调用方走规则兜底）
     */
    public JsonNode recommend(Map<String, Object> payload) {
        return post("/ai/recommend", payload);
    }

    /**
     * 调报告解读。
     *
     * @param payload 已组装好的请求体
     * @return 解析后的 JSON，失败返回 null
     */
    public JsonNode interpret(Map<String, Object> payload) {
        return post("/ai/interpret", payload);
    }

    /** 统一的 POST 逻辑 */
    private JsonNode post(String path, Map<String, Object> payload) {
        String url = baseUrl + path;
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String body = mapper.writeValueAsString(payload);
            log.info("AiClient.post - 请求 {} , 载荷长度 {}", url, body.length());

            HttpEntity<String> entity = new HttpEntity<>(body, headers);
            ResponseEntity<String> resp = restTemplate().postForEntity(url, entity, String.class);
            String respBody = resp.getBody();
            log.info("AiClient.post - 响应长度 {}", respBody == null ? 0 : respBody.length());
            return respBody == null ? null : mapper.readTree(respBody);
        } catch (Exception e) {
            log.error("AiClient.post - 调用 {} 失败: {}", url, e.getMessage());
            return null;
        }
    }
}
