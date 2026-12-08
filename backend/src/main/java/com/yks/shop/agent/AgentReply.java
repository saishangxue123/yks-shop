package com.yks.shop.agent;

import com.yks.shop.order.OrderService;

import java.math.BigDecimal;
import java.util.List;

public record AgentReply(
        String reply,
        List<Step> steps,
        List<ProductCard> products,
        OrderService.OrderView order,
        List<OrderService.OrderView> orders,
        Logistics logistics
) {
    public record Step(String tool, String summary) {
    }

    public record ProductCard(
            String productId,
            String name,
            String description,
            String coverTone,
            String coverLabel,
            BigDecimal price,
            BigDecimal discountPrice,
            String specText
    ) {
    }

    public record Logistics(String orderNo, String statusText, String carrier, String trackingNo, List<Trace> traces) {
    }

    public record Trace(String time, String text) {
    }
}
