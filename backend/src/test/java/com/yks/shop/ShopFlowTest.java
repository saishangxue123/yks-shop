package com.yks.shop;

import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.mall.MallCouponService;
import com.yks.shop.marketing.CouponInstance;
import com.yks.shop.marketing.CouponInstanceRepository;
import com.yks.shop.marketing.CouponIssueTaskService;
import com.yks.shop.marketing.CouponService;
import com.yks.shop.marketing.CouponTemplate;
import com.yks.shop.marketing.CouponTemplateRepository;
import com.yks.shop.marketing.PurchaseLimitLedger;
import com.yks.shop.marketing.PurchaseLimitLedgerRepository;
import com.yks.shop.order.OrderService;
import com.yks.shop.pricing.PricingService;
import com.yks.shop.pricing.Quote;
import com.yks.shop.pricing.QuoteLine;
import com.yks.shop.pricing.SkuQty;
import com.yks.shop.product.SkuRepository;
import com.yks.shop.product.StockLog;
import com.yks.shop.product.StockLogRepository;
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
    @Autowired
    private StockLogRepository stockLogs;
    @Autowired
    private CouponTemplateRepository templates;
    @Autowired
    private CouponService couponGrants;
    @Autowired
    private MallCouponService mallCoupons;
    @Autowired
    private CouponIssueTaskService issueTasks;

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
        List<StockLog> deducts = stockLogs.findByBizNoAndSkuIdOrderByIdAsc(created.orderNo(), "S1001");
        assertEquals(1, deducts.size());
        assertEquals(-3, deducts.get(0).getChangeQty());
        assertEquals(40, deducts.get(0).getStockBefore());
        assertEquals(37, deducts.get(0).getStockAfter());
        assertEquals("DEDUCT", deducts.get(0).getOrderAction());

        OrderService.OrderView repeated = orders.create(demo.getId(), submitToken, false, List.of(new SkuQty("S1001", 3)), couponId,
                "演示买家", "13800000000", "杭州市西湖区演示路 1 号", "");
        assertEquals(created.orderNo(), repeated.orderNo());
        assertEquals(37, skus.findBySkuId("S1001").orElseThrow().getStock());
        assertEquals(1, stockLogs.findByBizNoAndSkuIdOrderByIdAsc(created.orderNo(), "S1001").size());

        orders.cancel(demo.getId(), created.orderNo());
        assertEquals(40, skus.findBySkuId("S1001").orElseThrow().getStock());
        assertEquals("UNUSED", coupons.findById(couponId).orElseThrow().getStatus());
        List<StockLog> restored = stockLogs.findByBizNoAndSkuIdOrderByIdAsc(created.orderNo(), "S1001");
        assertEquals(2, restored.size());
        assertEquals(3, restored.get(1).getChangeQty());
        assertEquals(37, restored.get(1).getStockBefore());
        assertEquals(40, restored.get(1).getStockAfter());
        assertEquals("RELEASE", restored.get(1).getOrderAction());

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

    @Test
    void promotionChannelAndIssueTask() {
        ShopUser demo = users.findByUsername("demo").orElseThrow();
        ShopUser buyer = users.findByUsername("buyer").orElseThrow();
        CouponTemplate newbie = template("NEW_USER");
        CouponTemplate crowd = template("CROWD");

        assertTrue(mallCoupons.claimable(demo.getId()).stream().anyMatch(item -> item.templateId().equals(newbie.getId())));
        assertTrue(mallCoupons.claimable(demo.getId()).stream().noneMatch(item -> item.templateId().equals(crowd.getId())));

        buyer.setCreatedAt(Times.nowDateTime().minusDays(31));
        users.saveAndFlush(buyer);
        BizException tooOld = assertThrows(BizException.class, () -> couponGrants.claim(buyer.getId(), newbie.getId()));
        assertTrue(tooOld.getMessage().contains("新人"));
        assertTrue(mallCoupons.claimable(buyer.getId()).stream().noneMatch(item -> item.templateId().equals(newbie.getId())));

        couponGrants.claim(demo.getId(), newbie.getId());
        BizException second = assertThrows(BizException.class, () -> couponGrants.claim(demo.getId(), newbie.getId()));
        assertTrue(second.getMessage().contains("已经领取过新人券"));
        BizException crowdClaim = assertThrows(BizException.class, () -> couponGrants.claim(demo.getId(), crowd.getId()));
        assertTrue(crowdClaim.getMessage().contains("发券管理"));

        crowd.setTotalStock(1);
        templates.saveAndFlush(crowd);
        CouponIssueTaskService.TaskDetail task = issueTasks.create(new CouponIssueTaskService.TaskRequest(
                crowd.getId(), "演示发放", java.util.List.of(demo.getId(), buyer.getId(), demo.getId())));
        assertEquals(2, task.totalCount());
        assertEquals(1, task.successCount());
        assertEquals(1, task.failCount());
        assertEquals("PARTIAL", task.status());
        assertTrue(task.items().get(1).failReason().contains("已领完"));

        crowd.setTotalStock(2);
        templates.saveAndFlush(crowd);
        CouponIssueTaskService.TaskDetail retried = issueTasks.retry(task.id());
        assertEquals(2, retried.successCount());
        assertEquals(0, retried.failCount());
        assertEquals("ALL_SUCCESS", retried.status());

        CouponIssueTaskService.TaskDetail limited = issueTasks.create(new CouponIssueTaskService.TaskRequest(
                crowd.getId(), "重复发放", java.util.List.of(demo.getId())));
        assertEquals("ALL_FAILED", limited.status());
        assertTrue(limited.items().get(0).failReason().contains("限领"));
    }

    private CouponTemplate template(String promotion) {
        return templates.findAll().stream()
                .filter(item -> promotion.equals(item.promotionTypeValue()))
                .findFirst()
                .orElseThrow();
    }

    private String token(Long userId) {
        return orders.preview(userId, false, List.of(new SkuQty("S1002", 1)), null, "杭州市西湖区演示路 1 号").getSubmitToken();
    }
}
