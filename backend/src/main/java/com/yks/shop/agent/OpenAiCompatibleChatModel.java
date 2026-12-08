package com.yks.shop.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yks.shop.common.api.BizException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 调用兼容 OpenAI Chat Completions 的接口，并把 tools 交给模型选择。
 */
@Component
@EnableConfigurationProperties(AgentLlmProperties.class)
public class OpenAiCompatibleChatModel implements LlmTypes.ChatModel {

    private final AgentLlmProperties properties;
    private final ObjectMapper mapper;
    private final RestClient http;

    public OpenAiCompatibleChatModel(AgentLlmProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public LlmTypes.ChatTurn complete(List<LlmTypes.LlmMessage> messages, List<LlmTypes.ToolSpec> tools) {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new BizException("还没有配置大模型。请在启动接口的进程里设置环境变量 AGENT_LLM_API_KEY。接口需要兼容 OpenAI 的 /chat/completions，并支持 tools。可选 AGENT_LLM_BASE_URL、AGENT_LLM_MODEL。");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getModel());
        body.put("messages", messages.stream().map(this::messageBody).toList());
        body.put("tools", tools.stream().map(this::toolBody).toList());
        body.put("temperature", 0.2);
        if (urlContainsDeepSeek(properties.getBaseUrl())) {
            // DeepSeek 默认开启思考。思考模式下多步工具调用要求回传 reasoning_content，这里关掉思考。
            body.put("thinking", Map.of("type", "disabled"));
        }
        String url = trimSlash(properties.getBaseUrl()) + "/chat/completions";
        String raw;
        try {
            raw = http.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + properties.getApiKey())
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException ex) {
            throw new BizException("大模型请求失败：" + excerpt(ex.getResponseBodyAsString()));
        } catch (RuntimeException ex) {
            throw new BizException("大模型暂时不可用：" + ex.getMessage());
        }
        return parse(raw);
    }

    private LlmTypes.ChatTurn parse(String raw) {
        try {
            JsonNode root = mapper.readTree(raw == null ? "" : raw);
            JsonNode message = root.path("choices").path(0).path("message");
            if (message.isMissingNode() || message.isNull()) {
                throw new BizException("大模型没有返回消息。");
            }
            JsonNode calls = message.path("tool_calls");
            if (calls.isArray() && !calls.isEmpty()) {
                List<LlmTypes.ToolUse> uses = new ArrayList<>();
                for (JsonNode call : calls) {
                    uses.add(new LlmTypes.ToolUse(
                            call.path("id").asText(""),
                            call.path("function").path("name").asText(""),
                            call.path("function").path("arguments").asText("{}")
                    ));
                }
                return LlmTypes.ChatTurn.tools(uses);
            }
            String content = message.path("content").isNull() ? "" : message.path("content").asText("");
            return LlmTypes.ChatTurn.text(content);
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BizException("无法解析大模型返回。");
        }
    }

    private Map<String, Object> messageBody(LlmTypes.LlmMessage message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("role", message.role());
        if ("tool".equals(message.role())) {
            body.put("tool_call_id", message.toolCallId());
            body.put("content", message.content());
            return body;
        }
        if (message.toolCalls() != null && !message.toolCalls().isEmpty()) {
            body.put("content", message.content());
            body.put("tool_calls", message.toolCalls().stream().map(call -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", call.id());
                item.put("type", "function");
                item.put("function", Map.of("name", call.name(), "arguments", call.arguments() == null ? "{}" : call.arguments()));
                return item;
            }).toList());
            return body;
        }
        body.put("content", message.content() == null ? "" : message.content());
        return body;
    }

    private Map<String, Object> toolBody(LlmTypes.ToolSpec spec) {
        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", spec.name());
        function.put("description", spec.description());
        function.put("parameters", spec.parameters());
        return Map.of("type", "function", "function", function);
    }

    private boolean urlContainsDeepSeek(String value) {
        return value != null && value.toLowerCase().contains("deepseek");
    }

    private String trimSlash(String value) {
        if (value == null || value.isBlank()) {
            return "https://api.openai.com/v1";
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private String excerpt(String body) {
        if (body == null || body.isBlank()) {
            return "空响应";
        }
        String compact = body.replaceAll("\\s+", " ").trim();
        return compact.length() > 180 ? compact.substring(0, 180) : compact;
    }
}
