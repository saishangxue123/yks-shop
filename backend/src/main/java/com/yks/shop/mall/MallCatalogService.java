package com.yks.shop.mall;

import com.yks.shop.common.Labels;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.marketing.CouponService;
import com.yks.shop.marketing.CouponTemplate;
import com.yks.shop.marketing.CouponTemplateRepository;
import com.yks.shop.pricing.PricingService;
import com.yks.shop.pricing.QuoteLine;
import com.yks.shop.pricing.SkuQty;
import com.yks.shop.product.CategoryRepository;
import com.yks.shop.product.CategoryService;
import com.yks.shop.product.FreightService;
import com.yks.shop.product.Product;
import com.yks.shop.product.ProductAttributeRepository;
import com.yks.shop.product.ProductRepository;
import com.yks.shop.product.Sku;
import com.yks.shop.product.SkuRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class MallCatalogService {

    private final ProductRepository products;
    private final SkuRepository skus;
    private final CategoryRepository categories;
    private final CategoryService categoryService;
    private final PricingService pricing;
    private final CouponTemplateRepository templates;
    private final CouponService coupons;
    private final FreightService freight;
    private final ProductAttributeRepository productAttributes;

    public MallCatalogService(ProductRepository products,
                              SkuRepository skus,
                              CategoryRepository categories,
                              CategoryService categoryService,
                              PricingService pricing,
                              CouponTemplateRepository templates,
                              CouponService coupons,
                              FreightService freight,
                              ProductAttributeRepository productAttributes) {
        this.products = products;
        this.skus = skus;
        this.categories = categories;
        this.categoryService = categoryService;
        this.pricing = pricing;
        this.templates = templates;
        this.coupons = coupons;
        this.freight = freight;
        this.productAttributes = productAttributes;
    }

    public Home home(Long userId, Long categoryId, String keyword) {
        List<Product> list = products.mallList(null, blank(keyword));
        if (categoryId != null) {
            java.util.Set<Long> ids = categoryService.descendantIds(categoryId);
            list = list.stream().filter(item -> ids.contains(item.getCategoryId())).toList();
        }
        Map<String, List<QuoteLine>> grouped = quoteByProduct(userId, list);
        String now = Times.now();
        List<CouponTemplate> running = runningCoupons(now);
        List<Card> cards = new ArrayList<>();
        for (Product product : list) {
            cards.add(toCard(product, grouped.getOrDefault(product.getProductId(), List.of()), running));
        }
        List<CategoryItem> categoryItems = categoryService.roots().stream()
                .map(item -> new CategoryItem(item.getId(), item.getName()))
                .toList();
        return new Home(System.currentTimeMillis(), categoryItems, cards);
    }

    public Detail detail(Long userId, String productId) {
        Product product = products.findByProductId(productId)
                .filter(item -> !item.isClosed() && item.getStatus() == 1)
                .orElseThrow(() -> new BizException("商品不存在或已下架"));
        List<QuoteLine> lines = quoteByProduct(userId, List.of(product))
                .getOrDefault(productId, List.of());
        String categoryName = categoryService.path(product.getCategoryId());
        String phase = Times.salePhase(product.getSaleStartTime(), product.getStatus());
        List<SkuItem> skuItems = lines.stream().map(line -> new SkuItem(
                line.getSkuId(),
                line.getSpec(),
                line.getOriginPrice(),
                line.getDealPrice(),
                line.getDirectName(),
                line.getStock(),
                line.getBlock() == null,
                line.getBlock(),
                line.isPendingSale(),
                line.getLimit()
        )).toList();
        return new Detail(
                product.getProductId(),
                product.getName(),
                product.getDescription(),
                product.getDetail(),
                categoryName,
                product.getCoverTone(),
                product.getCoverLabel(),
                product.getShippingMode(),
                Labels.shipping(product.getShippingMode()),
                product.getSaleStartTime(),
                Times.epoch(product.getSaleStartTime()),
                phase,
                Labels.salePhase(phase),
                System.currentTimeMillis(),
                tags(product, lines, runningCoupons(Times.now())),
                freight.describe(product),
                productAttributes.findByProductIdOrderByIdAsc(productId).stream()
                        .filter(item -> item.getAttributeType() != 2)
                        .map(item -> new AttrItem(item.getAttributeName(), item.getAttributeValue()))
                        .toList(),
                skuItems
        );
    }

    private Map<String, List<QuoteLine>> quoteByProduct(Long userId, List<Product> list) {
        if (list.isEmpty()) {
            return Map.of();
        }
        List<String> productIds = list.stream().map(Product::getProductId).toList();
        List<Sku> skuList = skus.findByProductIdInAndClosedFalse(productIds);
        Map<String, List<QuoteLine>> grouped = new HashMap<>();
        if (skuList.isEmpty()) {
            return grouped;
        }
        List<QuoteLine> lines = pricing.inspect(userId, skuList.stream()
                .map(sku -> new SkuQty(sku.getSkuId(), 1))
                .toList());
        for (QuoteLine line : lines) {
            grouped.computeIfAbsent(line.getProductId(), key -> new ArrayList<>()).add(line);
        }
        return grouped;
    }

    private Card toCard(Product product, List<QuoteLine> lines, List<CouponTemplate> running) {
        BigDecimal price = lines.stream().map(QuoteLine::getOriginPrice).min(Comparator.naturalOrder()).orElse(product.getPrice());
        BigDecimal deal = lines.stream().map(QuoteLine::getDealPrice).min(Comparator.naturalOrder()).orElse(price);
        boolean discounted = lines.stream().anyMatch(line -> line.getDirectName() != null);
        boolean soldOut = !lines.isEmpty() && lines.stream().allMatch(line -> line.getStock() <= 0);
        String phase = Times.salePhase(product.getSaleStartTime(), product.getStatus());
        return new Card(
                product.getProductId(),
                product.getName(),
                product.getDescription(),
                product.getCoverTone(),
                product.getCoverLabel(),
                price,
                discounted ? deal : null,
                soldOut,
                product.getSaleStartTime(),
                Times.epoch(product.getSaleStartTime()),
                phase,
                Labels.salePhase(phase),
                tags(product, lines, running)
        );
    }

    private List<String> tags(Product product, List<QuoteLine> lines, List<CouponTemplate> running) {
        List<String> tags = new ArrayList<>();
        if (product.getSaleStartTime() != null && !product.getSaleStartTime().isBlank()) {
            tags.add("限时开售");
        }
        if (lines.stream().anyMatch(line -> line.getDirectName() != null)) {
            tags.add("单品直降");
        }
        if (lines.stream().anyMatch(line -> line.getLimit() != null && line.getLimit().limited())) {
            tags.add("限购");
        }
        for (CouponTemplate template : running) {
            if (coupons.matches(template, product.getProductId())) {
                tags.add(coupons.shortTag(template));
                break;
            }
        }
        return tags;
    }

    private List<CouponTemplate> runningCoupons(String now) {
        return templates.findByStatus("ENABLED").stream()
                .filter(item -> "RUNNING".equals(Labels.couponPhase(item.getStatus(), item.getStartTime(), item.getEndTime(), now)))
                .toList();
    }

    private String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record CategoryItem(Long id, String name) {
    }

    public record Card(
            String productId,
            String name,
            String description,
            String coverTone,
            String coverLabel,
            BigDecimal price,
            BigDecimal discountPrice,
            boolean soldOut,
            String saleStartTime,
            Long saleStartEpoch,
            String salePhase,
            String salePhaseText,
            List<String> tags
    ) {
    }

    public record SkuItem(
            String skuId,
            String spec,
            BigDecimal price,
            BigDecimal discountPrice,
            String directName,
            int stock,
            boolean canBuy,
            String block,
            boolean pendingSale,
            com.yks.shop.pricing.LimitSnapshot limit
    ) {
    }

    public record Home(long serverNow, List<CategoryItem> categories, List<Card> products) {
    }

    public record Detail(
            String productId,
            String name,
            String description,
            String detail,
            String categoryName,
            String coverTone,
            String coverLabel,
            int shippingMode,
            String shippingText,
            String saleStartTime,
            Long saleStartEpoch,
            String salePhase,
            String salePhaseText,
            long serverNow,
            List<String> tags,
            String freightText,
            List<AttrItem> attributes,
            List<SkuItem> skus
    ) {
    }

    public record AttrItem(String name, String value) {
    }
}
