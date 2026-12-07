package com.yks.shop.pricing;

import com.yks.shop.common.Labels;
import com.yks.shop.common.Money;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.marketing.CouponInstance;
import com.yks.shop.marketing.CouponInstanceRepository;
import com.yks.shop.marketing.CouponService;
import com.yks.shop.marketing.CouponTemplate;
import com.yks.shop.marketing.CouponTemplateRepository;
import com.yks.shop.marketing.DirectDiscount;
import com.yks.shop.marketing.DirectDiscountRepository;
import com.yks.shop.marketing.PurchaseLimitLedger;
import com.yks.shop.marketing.PurchaseLimitLedgerRepository;
import com.yks.shop.marketing.PurchaseLimitRule;
import com.yks.shop.marketing.PurchaseLimitRuleRepository;
import com.yks.shop.product.Product;
import com.yks.shop.product.ProductRepository;
import com.yks.shop.product.Sku;
import com.yks.shop.product.SkuRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 计价顺序：SKU 原价，命中进行中的单品直降后改为促销价，再叠加一张优惠券。
 * 未到开售时间、超出限购、库存不足都记在行上，下单时直接拒绝。
 */
@Service
public class PricingService {

    private final SkuRepository skus;
    private final ProductRepository products;
    private final DirectDiscountRepository discounts;
    private final PurchaseLimitRuleRepository limitRules;
    private final PurchaseLimitLedgerRepository ledgers;
    private final CouponService couponService;
    private final CouponTemplateRepository couponTemplates;
    private final CouponInstanceRepository couponInstances;

    public PricingService(SkuRepository skus,
                          ProductRepository products,
                          DirectDiscountRepository discounts,
                          PurchaseLimitRuleRepository limitRules,
                          PurchaseLimitLedgerRepository ledgers,
                          CouponService couponService,
                          CouponTemplateRepository couponTemplates,
                          CouponInstanceRepository couponInstances) {
        this.skus = skus;
        this.products = products;
        this.discounts = discounts;
        this.limitRules = limitRules;
        this.ledgers = ledgers;
        this.couponService = couponService;
        this.couponTemplates = couponTemplates;
        this.couponInstances = couponInstances;
    }

    public Quote quote(Long userId, List<SkuQty> items, Long couponInstanceId, boolean strict) {
        List<QuoteLine> lines = inspect(userId, items);
        Quote quote = new Quote();
        quote.setLines(lines);
        for (QuoteLine line : lines) {
            line.setCouponShare(Money.ZERO);
        }
        BigDecimal goods = lines.stream().map(QuoteLine::getLineAmount).reduce(Money.ZERO, BigDecimal::add);
        quote.setGoodsAmount(Money.scale(goods));
        quote.setCouponDiscount(Money.ZERO);
        quote.setPayAmount(Money.scale(goods));
        String block = lines.stream()
                .map(QuoteLine::getBlock)
                .filter(item -> item != null && !item.isBlank())
                .findFirst()
                .orElse(null);
        if (userId != null) {
            quote.setCoupons(couponService.evaluate(userId, lines));
        }
        if (block == null && couponInstanceId != null) {
            block = applyCoupon(userId, couponInstanceId, lines, quote);
        }
        quote.setCanSubmit(block == null);
        quote.setBlockReason(block);
        if (strict && block != null) {
            throw new BizException(block);
        }
        return quote;
    }

    public List<QuoteLine> inspect(Long userId, List<SkuQty> items) {
        Map<String, Integer> qtyMap = mergeQty(items);
        Map<String, Sku> skuMap = new HashMap<>();
        skus.findBySkuIdIn(qtyMap.keySet()).forEach(sku -> skuMap.put(sku.getSkuId(), sku));
        List<String> productIds = skuMap.values().stream().map(Sku::getProductId).distinct().toList();
        Map<String, Product> productMap = new HashMap<>();
        if (!productIds.isEmpty()) {
            products.findByProductIdIn(productIds).forEach(product -> productMap.put(product.getProductId(), product));
        }
        Map<String, DirectDiscount> discountMap = activeDiscounts(qtyMap.keySet());
        Map<String, PurchaseLimitRule> ruleMap = new HashMap<>();
        limitRules.findBySkuIdInAndStatus(qtyMap.keySet(), "ENABLED")
                .forEach(rule -> ruleMap.put(rule.getSkuId(), rule));
        Map<Long, PurchaseLimitLedger> ledgerMap = new HashMap<>();
        if (userId != null && !ruleMap.isEmpty()) {
            List<Long> ruleIds = ruleMap.values().stream().map(PurchaseLimitRule::getId).toList();
            ledgers.findByUserIdAndRuleIdIn(userId, ruleIds)
                    .forEach(ledger -> ledgerMap.put(ledger.getRuleId(), ledger));
        }
        List<QuoteLine> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : qtyMap.entrySet()) {
            lines.add(buildLine(entry.getKey(), entry.getValue(), skuMap, productMap, discountMap, ruleMap, ledgerMap));
        }
        return lines;
    }

    private String applyCoupon(Long userId, Long couponInstanceId, List<QuoteLine> lines, Quote quote) {
        CouponChoice chosen = quote.getCoupons().stream()
                .filter(item -> couponInstanceId.equals(item.instanceId()))
                .findFirst()
                .orElse(null);
        if (chosen == null) {
            return "优惠券不存在或已使用";
        }
        if (!chosen.usable()) {
            return chosen.reason() == null ? "优惠券不可用" : chosen.reason();
        }
        CouponInstance instance = couponInstances.findById(couponInstanceId).orElse(null);
        if (instance == null || !userId.equals(instance.getUserId())) {
            return "优惠券不存在或已使用";
        }
        CouponTemplate template = couponTemplates.findById(instance.getTemplateId()).orElse(null);
        if (template == null) {
            return "优惠券不存在或已使用";
        }
        couponService.allocate(lines, template, chosen.discountAmount());
        quote.setCouponInstanceId(couponInstanceId);
        quote.setCouponTitle(chosen.title());
        quote.setCouponDiscount(chosen.discountAmount());
        BigDecimal pay = quote.getGoodsAmount().subtract(chosen.discountAmount());
        quote.setPayAmount(pay.signum() < 0 ? Money.ZERO : Money.scale(pay));
        return null;
    }

    private QuoteLine buildLine(String skuId,
                                int quantity,
                                Map<String, Sku> skuMap,
                                Map<String, Product> productMap,
                                Map<String, DirectDiscount> discountMap,
                                Map<String, PurchaseLimitRule> ruleMap,
                                Map<Long, PurchaseLimitLedger> ledgerMap) {
        QuoteLine line = new QuoteLine();
        line.setSkuId(skuId);
        line.setQuantity(quantity);
        line.setCouponShare(Money.ZERO);
        line.setOriginPrice(Money.ZERO);
        line.setDealPrice(Money.ZERO);
        line.setLineAmount(Money.ZERO);
        line.setLimit(LimitSnapshot.none());
        Sku sku = skuMap.get(skuId);
        if (sku == null || sku.isClosed()) {
            line.setBlock("规格已失效");
            line.setProductName("商品");
            line.setSpec("");
            return line;
        }
        line.setProductId(sku.getProductId());
        line.setSpec(sku.getSpec());
        line.setStock(sku.getStock());
        line.setOriginPrice(Money.scale(sku.getPrice()));
        Product product = productMap.get(sku.getProductId());
        if (product == null || product.isClosed()) {
            line.setProductName("商品");
            line.setDealPrice(line.getOriginPrice());
            line.setLineAmount(Money.mul(line.getDealPrice(), quantity));
            line.setBlock("商品已下架");
            return line;
        }
        line.setProductName(product.getName());
        line.setCoverTone(product.getCoverTone());
        line.setCoverLabel(product.getCoverLabel());
        line.setSaleStartTime(product.getSaleStartTime());
        line.setSaleStartEpoch(Times.epoch(product.getSaleStartTime()));
        line.setPendingSale(Times.pendingSale(product.getSaleStartTime(), product.getStatus()));
        BigDecimal deal = line.getOriginPrice();
        DirectDiscount discount = discountMap.get(skuId);
        if (discount != null && discount.getDiscountPrice().compareTo(sku.getPrice()) < 0) {
            deal = Money.scale(discount.getDiscountPrice());
            line.setDirectName(discount.getName());
        }
        line.setDealPrice(deal);
        line.setLineAmount(Money.mul(deal, quantity));
        PurchaseLimitRule rule = ruleMap.get(skuId);
        if (rule != null) {
            PurchaseLimitLedger ledger = ledgerMap.get(rule.getId());
            int occupied = ledger == null ? 0 : ledger.getOccupied();
            int consumed = ledger == null ? 0 : ledger.getConsumed();
            int remain = Math.max(rule.getLimitQty() - occupied - consumed, 0);
            line.setLimit(new LimitSnapshot(true, rule.getLimitQty(), occupied, consumed, remain, rule.getId()));
        }
        if (product.getStatus() != 1) {
            line.setBlock("商品已下架");
        } else if (sku.getStock() <= 0) {
            line.setBlock("已售罄");
        } else if (quantity > sku.getStock()) {
            line.setBlock("库存不足");
        } else if (line.getLimit().limited() && quantity > line.getLimit().remain()) {
            line.setBlock("超出限购，还可购买" + line.getLimit().remain() + "件");
        } else if (line.isPendingSale()) {
            line.setBlock(Labels.NOT_ON_SALE);
        }
        return line;
    }

    private Map<String, DirectDiscount> activeDiscounts(Collection<String> skuIds) {
        Map<String, DirectDiscount> result = new HashMap<>();
        if (skuIds.isEmpty()) {
            return result;
        }
        String now = Times.now();
        for (DirectDiscount discount : discounts.findBySkuIdInAndStatus(skuIds, 1)) {
            if (now.compareTo(discount.getStartTime()) < 0 || now.compareTo(discount.getEndTime()) >= 0) {
                continue;
            }
            DirectDiscount current = result.get(discount.getSkuId());
            if (current == null || discount.getDiscountPrice().compareTo(current.getDiscountPrice()) < 0) {
                result.put(discount.getSkuId(), discount);
            }
        }
        return result;
    }

    private Map<String, Integer> mergeQty(List<SkuQty> items) {
        if (items == null || items.isEmpty()) {
            throw new BizException("请选择商品");
        }
        Map<String, Integer> qtyMap = new LinkedHashMap<>();
        for (SkuQty item : items) {
            if (item.skuId() == null || item.skuId().isBlank()) {
                throw new BizException("请选择规格");
            }
            if (item.quantity() < 1) {
                throw new BizException("购买数量不正确");
            }
            qtyMap.merge(item.skuId(), item.quantity(), Integer::sum);
        }
        return qtyMap;
    }
}
