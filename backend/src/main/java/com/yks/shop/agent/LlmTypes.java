package com.yks.shop.agent;

import java.util.List;
import java.util.Map;

/** 一轮对话补全里用到的消息和工具声明。形状对齐 OpenAI Chat Completions。 */
public final class LlmTypes {

    private LlmTypes() {
    }

    public record ToolSpec(String name, String description, Map<String, Object> parameters) {
    }

    public record ToolUse(String id, String name, String arguments) {
    }

    public static final class LlmMessage {
        private final String role;
        private final String content;
        private final String toolCallId;
        private final List<ToolUse> toolCalls;

        private LlmMessage(String role, String content, String toolCallId, List<ToolUse> toolCalls) {
            this.role = role;
            this.content = content;
            this.toolCallId = toolCallId;
            this.toolCalls = toolCalls;
        }

        public static LlmMessage system(String content) {
            return new LlmMessage("system", content, null, null);
        }

        public static LlmMessage user(String content) {
            return new LlmMessage("user", content, null, null);
        }

        public static LlmMessage assistant(String content) {
            return new LlmMessage("assistant", content, null, null);
        }

        public static LlmMessage assistantToolCalls(List<ToolUse> toolCalls) {
            return new LlmMessage("assistant", null, null, toolCalls);
        }

        public static LlmMessage tool(String toolCallId, String content) {
            return new LlmMessage("tool", content, toolCallId, null);
        }

        public String role() {
            return role;
        }

        public String content() {
            return content;
        }

        public String toolCallId() {
            return toolCallId;
        }

        public List<ToolUse> toolCalls() {
            return toolCalls;
        }
    }

    /** 模型这一步要么给出最终文字，要么要求调用工具。 */
    public record ChatTurn(String content, List<ToolUse> toolCalls) {
        public ChatTurn {
            toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        }

        public static ChatTurn text(String content) {
            return new ChatTurn(content, List.of());
        }

        public static ChatTurn tools(List<ToolUse> toolCalls) {
            return new ChatTurn(null, toolCalls);
        }
    }

    public interface ChatModel {
        ChatTurn complete(List<LlmMessage> messages, List<ToolSpec> tools);
    }
}
