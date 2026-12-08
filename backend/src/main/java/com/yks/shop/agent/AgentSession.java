package com.yks.shop.agent;

import com.yks.shop.order.OrderService;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 一个买家的导购会话。服务重启后清空，和登录令牌一样只放在内存里。 */
@Getter
@Setter
public class AgentSession {

    private final List<LlmTypes.LlmMessage> messages = new ArrayList<>();
    private String lastOrderNo;
    private String lastProductId;
    private Pending pending;

    @Getter
    @Setter
    public static class Pending {
        private String skuId;
        private int quantity;
        private String submitToken;
        private String productName;
        private String spec;
        private BigDecimal payAmount;
    }
}
