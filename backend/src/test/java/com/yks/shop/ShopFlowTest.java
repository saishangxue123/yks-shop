package com.yks.shop;

import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.common.api.BizException;
import com.yks.shop.marketing.CouponInstance;
import com.yks.shop.marketing.CouponInstanceRepository;
import com.yks.shop.marketing.PurchaseLimitLedger;
import com.yks.shop.marketing.PurchaseLimitLedgerRepository;
import com.yks.shop.order.OrderService;
import com.yks.shop.pricing.PricingService;
import com.yks.shop.pricing.Quote;
import com.yks.shop.pricing.QuoteLine;
import com.yks.shop.pricing.SkuQty;
import com.yks.shop.product.SkuRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class ShopFlowTest {

    @Autowired
    private PricingService pricing;
    @Autowired
    private OrderService orders;
    @Autowired
    private ShopUserRepository users;
    @Autowired
    private CouponInstanceRepository coupons;
    @Autowired
    private SkuRepository skus;
    @Autowired
    private PurchaseLimitLedgerRepository ledgers;

    @Test
    void discountCouponLimitAndTimedSale() {
        ShopUser demo = users.findByUsername("demo").orElseThrow();
        QuoteLine plain = pricing.inspect(demo.getId(), List.of(new SkuQty("S1002", 1))).get(0);
        assertEquals(0, plain.getDealPrice().compareTo(new BigDecimal("89.00")));

        QuoteLine dropped = pricing.inspect(demo.getId(), List.of(new SkuQty("S1001", 1))).get(0);
        assertEquals(0, dropped.getDealPrice().compareTo(new BigDecimal("69.00")));
        assertEquals("春日杯盏直降", dropped.getDirectName());

        Long couponId = coupons.findByUserIdAndStatus(demo.getId(), "UNUSED").stream()
                .map(CouponInstance::getId)
                .findFirst()
                .orElseThrow();
        Quote quote = pricing.quote(demo.getId(), List.of(new SkuQty("S1001", 3)), couponId, false);
        assertTrue(quote.isCanSubmit());
        assertEquals(0, quote.getGoodsAmount().compareTo(new BigDecimal("207.00")));
        assertEquals(0, quote.getCouponDiscount().compareTo(new BigDecimal("30.00")));
        assertEquals(0, quote.getPayAmount().compareTo(new BigDecimal("177.00")));

        String submitToken = token(demo.getId());
        OrderService.OrderView created = orders.create(demo.getId(), submitToken, false, List.of(new SkuQty("S1001", 3)), couponId,
                "演示买家", "13800000000", "杭州市西湖区演示路 1 号", "");
        assertEquals("PENDING_PAY", created.status());
        assertEquals(37, skus.findBySkuId("S1001").orElseThrow().getStock());
        assertEquals("USED", coupons.findById(couponId).orElseThrow().getStatus());

        OrderService.OrderView repeated = orders.create(demo.getId(), submitToken, false, List.of(new SkuQty("S1001", 3)), couponId,
                "演示买家", "13800000000", "杭州市西湖区演示路 1 号", "");
        assertEquals(created.orderNo(), repeated.orderNo());
        assertEquals(37, skus.findBySkuId("S1001").orElseThrow().getStock());

        orders.cancel(demo.getId(), created.orderNo());
        assertEquals(40, skus.findBySkuId("S1001").orElseThrow().getStock());
        assertEquals("UNUSED", coupons.findById(couponId).orElseThrow().getStatus());

        BizException pending = assertThrows(BizException.class, () -> orders.create(
                demo.getId(), token(demo.getId()), false, List.of(new SkuQty("S1005", 1)), null,
                "演示买家", "13800000000", "杭州市西湖区演示路 1 号", ""));
        assertTrue(pending.getMessage().contains("未到开售时间"));

        BizException overLimit = assertThrows(BizException.class, () -> orders.create(
                demo.getId(), token(demo.getId()), false, List.of(new SkuQty("S1004", 3)), null,
                "演示买家", "13800000000", "杭州市西湖区演示路 1 号", ""));
        assertTrue(overLimit.getMessage().contains("超出限购"));

        OrderService.OrderView limited = orders.create(demo.getId(), token(demo.getId()), false, List.of(new SkuQty("S1004", 2)), null,
                "演示买家", "13800000000", "杭州市西湖区演示路 1 号", "");
        orders.pay(demo.getId(), limited.orderNo());
        PurchaseLimitLedger ledger = ledgers.findAll().stream()
                .filter(item -> demo.getId().equals(item.getUserId()) && "S1004".equals(item.getSkuId()))
                .findFirst()
                .orElseThrow();
        assertEquals(0, ledger.getOccupied());
        assertEquals(2, ledger.getConsumed());

        BizException again = assertThrows(BizException.class, () -> orders.create(
                demo.getId(), token(demo.getId()), false, List.of(new SkuQty("S1004", 1)), null,
                "演示买家", "13800000000", "杭州市西湖区演示路 1 号", ""));
        assertTrue(again.getMessage().contains("超出限购"));
    }

    private String token(Long userId) {
        return orders.preview(userId, false, List.of(new SkuQty("S1002", 1)), null, "杭州市西湖区演示路 1 号").getSubmitToken();
    }
}
