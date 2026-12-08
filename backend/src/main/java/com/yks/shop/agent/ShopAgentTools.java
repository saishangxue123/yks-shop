package com.yks.shop.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.common.api.BizException;
import com.yks.shop.mall.MallCatalogService;
import com.yks.shop.order.OrderService;
import com.yks.shop.pricing.Quote;
import com.yks.shop.pricing.SkuQty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 导购工具。模型只看到 JSON 观察结果，价格和订单号都从这里来。
 */
@Component
public class ShopAgentTools {

    static final String ADDRESS = "北京市海淀区演示路 1 号";
    static final String PHONE = "13800000000";

    private final MallCatalogService catalog;
    private final OrderService orders;
    private final ShopUserRepository users;
    private final ObjectMapper mapper;

    public ShopAgentTools(MallCatalogService catalog, OrderService orders, ShopUserRepository users, ObjectMapper mapper) {
        this.catalog = catalog;
        this.orders = orders;
        this.users = users;
        this.mapper = mapper;
    }

    public List<LlmTypes.ToolSpec> specs() {
        return List.of(
                spec("list_products", "列出当前在售商品。", Map.of(), List.of()),
                spec("search_products", "按商品名或规格搜索在售商品，返回可购买的 skuId。", Map.of("keyword", stringProp("商品名或规格，如雾白马克杯")), List.of("keyword")),
                spec("introduce_product", "介绍一件商品的卖点、属性和规格价格。", Map.of("keyword", stringProp("商品名；省略则介绍刚才看过的商品")), List.of()),
                spec("preview_order", "按 skuId 报价。不会创建订单。", Map.of(
                        "skuId", stringProp("规格 ID，来自搜索或介绍结果"),
                        "quantity", Map.of("type", "integer", "description", "购买件数，默认 1")
                ), List.of("skuId")),
                spec("create_order", "买家明确确认后，提交刚才报价的订单。", Map.of(), List.of()),
                spec("pay_order", "模拟支付订单。", Map.of("orderNo", stringProp("订单号，可省略以使用最近一笔")), List.of()),
                spec("cancel_order", "取消未支付订单。", Map.of("orderNo", stringProp("订单号，可省略以使用最近一笔")), List.of()),
                spec("list_orders", "查看这个买家最近的订单。", Map.of(), List.of()),
                spec("order_detail", "查看一笔订单的商品、金额和收货信息。", Map.of("orderNo", stringProp("订单号，可省略以使用最近一笔")), List.of()),
                spec("order_logistics", "查看物流轨迹。未发货时没有运单。", Map.of("orderNo", stringProp("订单号，可省略以使用最近一笔")), List.of()),
                spec("confirm_receipt", "确认收货。只有已发货的订单可以确认。", Map.of("orderNo", stringProp("订单号，可省略以使用最近一笔")), List.of())
        );
    }

    public ToolResult run(Long userId, AgentSession session, String name, String arguments) {
        try {
            JsonNode args = parseArgs(arguments);
            return switch (name == null ? "" : name) {
                case "list_products" -> listProducts(userId);
                case "search_products" -> search(userId, text(args, "keyword"));
                case "introduce_product" -> introduce(userId, session, text(args, "keyword"));
                case "preview_order" -> preview(userId, session, text(args, "skuId"), number(args, "quantity"));
                case "create_order" -> create(userId, session);
                case "pay_order" -> pay(userId, session, text(args, "orderNo"));
                case "cancel_order" -> cancel(userId, session, text(args, "orderNo"));
                case "list_orders" -> listOrders(userId);
                case "order_detail" -> detail(userId, session, text(args, "orderNo"));
                case "order_logistics" -> logistics(userId, session, text(args, "orderNo"));
                case "confirm_receipt" -> confirm(userId, session, text(args, "orderNo"));
                default -> observe(name, "没有这个工具", Map.of("ok", false, "error", "未知工具 " + name), List.of(), null, List.of(), null);
            };
        } catch (BizException ex) {
            return observe(name, ex.getMessage(), Map.of("ok", false, "error", ex.getMessage()), List.of(), null, List.of(), null);
        }
    }

    private ToolResult listProducts(Long userId) {
        List<AgentReply.ProductCard> cards = cardsOf(catalog.home(userId, null, null).products());
        List<Map<String, Object>> rows = cards.stream().map(this::productJson).toList();
        return observe("list_products", "列出在售商品", Map.of("ok", true, "products", rows), cards, null, List.of(), null);
    }

    private ToolResult search(Long userId, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new BizException("请提供要搜索的商品名或规格");
        }
        List<MallCatalogService.Card> found = find(userId, keyword);
        List<Map<String, Object>> rows = new ArrayList<>();
        List<AgentReply.ProductCard> cards = new ArrayList<>();
        for (MallCatalogService.Card card : found) {
            MallCatalogService.Detail detail = catalog.detail(userId, card.productId());
            rows.add(detailJson(detail));
            cards.add(cardOf(detail));
        }
        return observe("search_products", "搜索「" + keyword + "」", Map.of("ok", true, "keyword", keyword, "products", rows), cards, null, List.of(), null);
    }

    private ToolResult introduce(Long userId, AgentSession session, String keyword) {
        MallCatalogService.Detail detail;
        if ((keyword == null || keyword.isBlank()) && session.getLastProductId() != null) {
            detail = catalog.detail(userId, session.getLastProductId());
        } else {
            List<MallCatalogService.Card> found = find(userId, keyword == null ? "" : keyword);
            if (found.isEmpty()) {
                throw new BizException("没有找到要介绍的商品");
            }
            detail = catalog.detail(userId, found.get(0).productId());
        }
        session.setLastProductId(detail.productId());
        return observe("introduce_product", "介绍「" + detail.name() + "」", detailJson(detail), List.of(cardOf(detail)), null, List.of(), null);
    }

    private ToolResult preview(Long userId, AgentSession session, String skuId, int quantity) {
        if (skuId == null || skuId.isBlank()) {
            throw new BizException("报价需要 skuId");
        }
        int qty = Math.max(quantity, 1);
        Quote quote = orders.preview(userId, false, List.of(new SkuQty(skuId, qty)), null, ADDRESS);
        if (!quote.isCanSubmit()) {
            throw new BizException(quote.getBlockReason() == null ? "这件商品现在不能下单" : quote.getBlockReason());
        }
        var line = quote.getLines().get(0);
        AgentSession.Pending pending = new AgentSession.Pending();
        pending.setSkuId(skuId);
        pending.setQuantity(qty);
        pending.setSubmitToken(quote.getSubmitToken());
        pending.setProductName(line.getProductName());
        pending.setSpec(line.getSpec());
        pending.setPayAmount(quote.getPayAmount());
        session.setPending(pending);
        session.setLastProductId(line.getProductId());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("productName", line.getProductName());
        body.put("spec", line.getSpec());
        body.put("quantity", qty);
        body.put("goodsAmount", money(quote.getGoodsAmount()));
        body.put("freightAmount", money(quote.getFreightAmount()));
        body.put("payAmount", money(quote.getPayAmount()));
        body.put("receiverPhone", PHONE);
        body.put("address", ADDRESS);
        body.put("needConfirm", true);
        return observe("preview_order", "报价 " + money(quote.getPayAmount()), body, List.of(), null, List.of(), null);
    }

    private ToolResult create(Long userId, AgentSession session) {
        AgentSession.Pending pending = session.getPending();
        if (pending == null) {
            throw new BizException("还没有待确认的报价，请先报价");
        }
        ShopUser user = users.findById(userId).orElseThrow(() -> new BizException("请先登录"));
        OrderService.OrderView order = orders.create(
                userId,
                pending.getSubmitToken(),
                false,
                List.of(new SkuQty(pending.getSkuId(), pending.getQuantity())),
                null,
                user.getNickname(),
                PHONE,
                ADDRESS,
                "导购下单"
        );
        session.setPending(null);
        session.setLastOrderNo(order.orderNo());
        return observe("create_order", "创建订单 " + order.orderNo(), orderJson(order), List.of(), order, List.of(), null);
    }

    private ToolResult pay(Long userId, AgentSession session, String orderNo) {
        OrderService.OrderView order = orders.pay(userId, requireOrderNo(session, orderNo));
        session.setLastOrderNo(order.orderNo());
        return observe("pay_order", "支付 " + order.orderNo(), orderJson(order), List.of(), order, List.of(), null);
    }

    private ToolResult cancel(Long userId, AgentSession session, String orderNo) {
        OrderService.OrderView order = orders.cancel(userId, requireOrderNo(session, orderNo));
        session.setLastOrderNo(order.orderNo());
        return observe("cancel_order", "取消 " + order.orderNo(), orderJson(order), List.of(), order, List.of(), null);
    }

    private ToolResult confirm(Long userId, AgentSession session, String orderNo) {
        OrderService.OrderView order = orders.confirm(userId, requireOrderNo(session, orderNo));
        session.setLastOrderNo(order.orderNo());
        return observe("confirm_receipt", "确认收货 " + order.orderNo(), orderJson(order), List.of(), order, List.of(), null);
    }

    private ToolResult listOrders(Long userId) {
        List<OrderService.OrderView> list = orders.myOrders(userId, 1, 5).getList().stream()
                .map(item -> orders.detail(userId, item.orderNo(), false))
                .toList();
        return observe("list_orders", "查看最近订单", Map.of("ok", true, "orders", list.stream().map(this::orderJson).toList()),
                List.of(), null, list, null);
    }

    private ToolResult detail(Long userId, AgentSession session, String orderNo) {
        OrderService.OrderView order = orders.detail(userId, requireOrderNo(session, orderNo), false);
        session.setLastOrderNo(order.orderNo());
        return observe("order_detail", "查看 " + order.orderNo(), orderJson(order), List.of(), order, List.of(), null);
    }

    private ToolResult logistics(Long userId, AgentSession session, String orderNo) {
        OrderService.OrderView order = orders.detail(userId, requireOrderNo(session, orderNo), false);
        session.setLastOrderNo(order.orderNo());
        List<AgentReply.Trace> traces = new ArrayList<>();
        if (order.createdAt() != null) {
            traces.add(new AgentReply.Trace(order.createdAt(), "订单已提交"));
        }
        if (order.paidAt() != null) {
            traces.add(new AgentReply.Trace(order.paidAt(), "已支付，仓库准备发货"));
        }
        String carrier = null;
        String trackingNo = null;
        if (order.shippedAt() != null) {
            carrier = "演示快递";
            trackingNo = "YT" + order.orderNo().substring(Math.max(0, order.orderNo().length() - 8));
            traces.add(new AgentReply.Trace(order.shippedAt(), "已交给" + carrier + "，运单 " + trackingNo));
        }
        if (order.completedAt() != null) {
            traces.add(new AgentReply.Trace(order.completedAt(), "已确认收货"));
        }
        String stage = switch (order.status()) {
            case "PENDING_PAY" -> "未支付，没有物流";
            case "CANCELLED" -> "已取消，没有物流";
            case "PAID" -> "已支付，仓库拣货中";
            case "SHIPPED" -> "运输中";
            case "COMPLETED" -> "已签收";
            default -> order.statusText();
        };
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("orderNo", order.orderNo());
        body.put("status", order.status());
        body.put("stage", stage);
        body.put("carrier", carrier);
        body.put("trackingNo", trackingNo);
        body.put("traces", traces.stream().map(trace -> Map.of("time", trace.time(), "text", trace.text())).toList());
        AgentReply.Logistics logistics = new AgentReply.Logistics(order.orderNo(), order.statusText(), carrier, trackingNo, traces);
        return observe("order_logistics", "查看 " + order.orderNo() + " 的物流", body, List.of(), null, List.of(), logistics);
    }

    private List<MallCatalogService.Card> find(Long userId, String keyword) {
        String key = keyword == null ? "" : keyword.trim();
        List<MallCatalogService.Card> named = key.isBlank()
                ? catalog.home(userId, null, null).products()
                : catalog.home(userId, null, key).products();
        if (!named.isEmpty() || key.isBlank()) {
            return named;
        }
        List<MallCatalogService.Card> matched = new ArrayList<>();
        for (MallCatalogService.Card card : catalog.home(userId, null, null).products()) {
            if (card.name().contains(key) || key.contains(card.name())) {
                matched.add(card);
                continue;
            }
            MallCatalogService.Detail detail = catalog.detail(userId, card.productId());
            boolean hit = detail.skus().stream().anyMatch(sku ->
                    key.contains(sku.spec()) || sku.spec().contains(key)
                            || (detail.description() != null && detail.description().contains(key)));
            if (hit) {
                matched.add(card);
            }
        }
        return matched;
    }

    private Map<String, Object> detailJson(MallCatalogService.Detail detail) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("productId", detail.productId());
        body.put("name", detail.name());
        body.put("description", detail.description());
        body.put("detail", detail.detail());
        body.put("category", detail.categoryName());
        body.put("freight", detail.freightText());
        body.put("attributes", detail.attributes().stream()
                .map(item -> Map.of("name", item.name(), "value", item.value())).toList());
        body.put("skus", detail.skus().stream().map(sku -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("skuId", sku.skuId());
            row.put("spec", sku.spec());
            row.put("price", money(sku.price()));
            row.put("dealPrice", money(sku.discountPrice()));
            row.put("stock", sku.stock());
            row.put("canBuy", sku.canBuy());
            row.put("block", sku.block());
            return row;
        }).toList());
        return body;
    }

    private Map<String, Object> productJson(AgentReply.ProductCard card) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("productId", card.productId());
        row.put("name", card.name());
        row.put("description", card.description());
        row.put("price", money(card.price()));
        row.put("discountPrice", card.discountPrice() == null ? null : money(card.discountPrice()));
        return row;
    }

    private Map<String, Object> orderJson(OrderService.OrderView order) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("orderNo", order.orderNo());
        body.put("status", order.status());
        body.put("statusText", order.statusText());
        body.put("payAmount", money(order.payAmount()));
        body.put("goodsAmount", money(order.goodsAmount()));
        body.put("freightAmount", money(order.freightAmount()));
        body.put("couponTitle", order.couponTitle());
        body.put("receiverName", order.receiverName());
        body.put("receiverPhone", order.receiverPhone());
        body.put("address", order.address());
        body.put("lines", order.lines() == null ? List.of() : order.lines().stream().map(line -> Map.of(
                "productName", line.productName(),
                "spec", line.spec(),
                "quantity", line.quantity(),
                "dealPrice", money(line.dealPrice())
        )).toList());
        return body;
    }

    private ToolResult observe(String tool, String summary, Map<String, Object> body, List<AgentReply.ProductCard> products,
                               OrderService.OrderView order, List<OrderService.OrderView> orders, AgentReply.Logistics logistics) {
        String json;
        try {
            json = mapper.writeValueAsString(body);
        } catch (Exception ex) {
            json = "{\"ok\":false,\"error\":\"结果无法序列化\"}";
        }
        return new ToolResult(tool, summary, json, products, order, orders, logistics);
    }

    private JsonNode parseArgs(String arguments) {
        if (arguments == null || arguments.isBlank()) {
            return mapper.createObjectNode();
        }
        try {
            JsonNode node = mapper.readTree(arguments);
            return node.isObject() ? node : mapper.createObjectNode();
        } catch (Exception ex) {
            throw new BizException("工具参数不是合法的 JSON");
        }
    }

    private String text(JsonNode args, String field) {
        JsonNode node = args.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        String value = node.asText("").trim();
        return value.isEmpty() ? null : value;
    }

    private int number(JsonNode args, String field) {
        JsonNode node = args.get(field);
        if (node == null || node.isNull() || !node.isNumber()) {
            return 1;
        }
        return node.asInt(1);
    }

    private String requireOrderNo(AgentSession session, String orderNo) {
        if (orderNo != null && !orderNo.isBlank()) {
            return orderNo.trim();
        }
        if (session.getLastOrderNo() != null) {
            return session.getLastOrderNo();
        }
        throw new BizException("缺少订单号，本会话也还没有订单");
    }

    private List<AgentReply.ProductCard> cardsOf(List<MallCatalogService.Card> cards) {
        return cards.stream().map(card -> new AgentReply.ProductCard(
                card.productId(), card.name(), card.description(), card.coverTone(), card.coverLabel(),
                card.price(), card.discountPrice(), null
        )).toList();
    }

    private AgentReply.ProductCard cardOf(MallCatalogService.Detail detail) {
        String spec = detail.skus().stream().map(MallCatalogService.SkuItem::spec).reduce((a, b) -> a + "、" + b).orElse("");
        BigDecimal price = detail.skus().stream().map(MallCatalogService.SkuItem::price).min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        BigDecimal deal = detail.skus().stream().map(MallCatalogService.SkuItem::discountPrice).min(BigDecimal::compareTo).orElse(price);
        return new AgentReply.ProductCard(detail.productId(), detail.name(), detail.description(), detail.coverTone(),
                detail.coverLabel(), price, deal.compareTo(price) == 0 ? null : deal, spec);
    }

    private String money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private LlmTypes.ToolSpec spec(String name, String description, Map<String, Object> properties, List<String> required) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", properties);
        if (!required.isEmpty()) {
            parameters.put("required", required);
        }
        return new LlmTypes.ToolSpec(name, description, parameters);
    }

    private Map<String, Object> stringProp(String description) {
        return Map.of("type", "string", "description", description);
    }

    public record ToolResult(
            String tool,
            String summary,
            String observation,
            List<AgentReply.ProductCard> products,
            OrderService.OrderView order,
            List<OrderService.OrderView> orders,
            AgentReply.Logistics logistics
    ) {
    }
}
