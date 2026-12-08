package com.yks.shop.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yks.shop.common.api.BizException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 大模型 Agent 循环：把对话和工具声明交给模型，模型要求调用工具时执行并把结果送回去，直到模型给出最终回复。
 */
@Service
public class ShopAgentService {

    static final String SYSTEM = """
            你是 YKS 市集的导购。只能根据工具返回的数据回答，不要编造价格、库存、订单号或物流。
            买家想买时，先用 search_products 或 introduce_product 确定 skuId，再调用 preview_order 报价。
            只有买家明确说确认下单之后，才调用 create_order。不要在报价的同一次主动创建订单。
            支付、取消、查看订单、物流、确认收货分别调用对应工具。订单号可以省略，工具会使用本会话最近一笔订单。
            收货地址和电话由系统固定，不要向买家索要。
            用简体中文回复，先说结论。""";

    private static final int MAX_STEPS = 6;

    private final AgentMemory memory;
    private final ShopAgentTools tools;
    private final LlmTypes.ChatModel model;
    private final AgentChatRecordRepository records;
    private final ObjectMapper mapper;

    public ShopAgentService(AgentMemory memory, ShopAgentTools tools, LlmTypes.ChatModel model,
                            AgentChatRecordRepository records, ObjectMapper mapper) {
        this.memory = memory;
        this.tools = tools;
        this.model = model;
        this.records = records;
        this.mapper = mapper;
    }

    public List<TranscriptTurn> history(Long userId) {
        List<AgentChatRecord> all = records.findByUserIdOrderByIdAsc(userId);
        int from = Math.max(0, all.size() - 100);
        List<TranscriptTurn> turns = new ArrayList<>();
        for (AgentChatRecord record : all.subList(from, all.size())) {
            turns.add(toTurn(record));
        }
        return turns;
    }

    public AgentReply chat(Long userId, String message) {
        String text = message == null ? "" : message.trim();
        if (text.isBlank()) {
            return empty("说一句想做什么就行。比如：有什么商品、介绍马克杯、买一个雾白。报价后，你确认了我才会下单。");
        }
        AgentSession session = memory.session(userId);
        synchronized (session) {
            List<LlmTypes.LlmMessage> history = session.getMessages();
            if (history.isEmpty()) {
                history.add(LlmTypes.LlmMessage.system(SYSTEM));
            }
            history.add(LlmTypes.LlmMessage.user(text));
            List<AgentReply.Step> steps = new ArrayList<>();
            List<AgentReply.ProductCard> products = List.of();
            com.yks.shop.order.OrderService.OrderView order = null;
            List<com.yks.shop.order.OrderService.OrderView> orders = List.of();
            AgentReply.Logistics logistics = null;
            try {
                for (int i = 0; i < MAX_STEPS; i++) {
                    LlmTypes.ChatTurn turn = model.complete(history, tools.specs());
                    if (turn.toolCalls().isEmpty()) {
                        String content = turn.content() == null || turn.content().isBlank() ? "我暂时没有更多要说的。" : turn.content();
                        history.add(LlmTypes.LlmMessage.assistant(content));
                        trim(history);
                        AgentReply reply = new AgentReply(content, steps, products, order, orders, logistics);
                        remember(userId, text, reply);
                        return reply;
                    }
                    history.add(LlmTypes.LlmMessage.assistantToolCalls(turn.toolCalls()));
                    for (LlmTypes.ToolUse call : turn.toolCalls()) {
                        ShopAgentTools.ToolResult result = tools.run(userId, session, call.name(), call.arguments());
                        steps.add(new AgentReply.Step(call.name(), result.summary()));
                        if (result.products() != null && !result.products().isEmpty()) {
                            products = result.products();
                        }
                        if (result.order() != null) {
                            order = result.order();
                        }
                        if (result.orders() != null && !result.orders().isEmpty()) {
                            orders = result.orders();
                        }
                        if (result.logistics() != null) {
                            logistics = result.logistics();
                        }
                        history.add(LlmTypes.LlmMessage.tool(call.id(), result.observation()));
                    }
                }
                trim(history);
                AgentReply reply = new AgentReply("这次要调用的工具太多了。请把商品名或订单号说得更具体一点。", steps, products, order, orders, logistics);
                remember(userId, text, reply);
                return reply;
            } catch (BizException ex) {
                if (!history.isEmpty() && "user".equals(history.get(history.size() - 1).role())) {
                    history.remove(history.size() - 1);
                }
                AgentReply reply = new AgentReply(ex.getMessage(), steps, products, order, orders, logistics);
                remember(userId, text, reply);
                return reply;
            }
        }
    }

    private void remember(Long userId, String text, AgentReply reply) {
        if (records == null) {
            return;
        }
        saveTurn(userId, "user", text, null);
        saveTurn(userId, "bot", reply.reply(), reply);
    }

    private void saveTurn(Long userId, String role, String text, AgentReply reply) {
        AgentChatRecord record = new AgentChatRecord();
        record.setUserId(userId);
        record.setRole(role);
        record.setText(text == null ? "" : text);
        if (reply != null) {
            try {
                record.setExtraJson(mapper.writeValueAsString(new AgentReply(
                        null, reply.steps(), reply.products(), reply.order(), reply.orders(), reply.logistics())));
            } catch (Exception ignored) {
                record.setExtraJson(null);
            }
        }
        records.save(record);
    }

    private TranscriptTurn toTurn(AgentChatRecord record) {
        AgentReply extra = null;
        if (record.getExtraJson() != null && !record.getExtraJson().isBlank()) {
            try {
                extra = mapper.readValue(record.getExtraJson(), AgentReply.class);
            } catch (Exception ignored) {
                extra = null;
            }
        }
        return new TranscriptTurn(
                record.getRole(),
                record.getText(),
                extra == null || extra.steps() == null ? List.of() : extra.steps(),
                extra == null || extra.products() == null ? List.of() : extra.products(),
                extra == null ? null : extra.order(),
                extra == null || extra.orders() == null ? List.of() : extra.orders(),
                extra == null ? null : extra.logistics()
        );
    }

    public record TranscriptTurn(
            String role,
            String text,
            List<AgentReply.Step> steps,
            List<AgentReply.ProductCard> products,
            com.yks.shop.order.OrderService.OrderView order,
            List<com.yks.shop.order.OrderService.OrderView> orders,
            AgentReply.Logistics logistics
    ) {
    }

    private void trim(List<LlmTypes.LlmMessage> history) {
        while (history.size() > 32) {
            if ("system".equals(history.get(0).role())) {
                history.remove(1);
            } else {
                history.remove(0);
            }
        }
    }

    private AgentReply empty(String text) {
        return new AgentReply(text, List.of(), List.of(), null, List.of(), null);
    }
}
