package com.yks.shop.marketing;

import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.product.CategoryRepository;
import com.yks.shop.common.Labels;
import com.yks.shop.common.Money;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.common.api.PageData;
import com.yks.shop.product.Product;
import com.yks.shop.product.ProductRepository;
import com.yks.shop.product.Sku;
import com.yks.shop.product.SkuRepository;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MarketingAdminService {

    private final CouponTemplateRepository templates;
    private final CouponService coupons;
    private final DirectDiscountRepository discounts;
    private final PurchaseLimitRuleRepository limits;
    private final ProductRepository products;
    private final SkuRepository skus;
    private final ShopUserRepository users;
    private final CategoryRepository categories;

    public MarketingAdminService(CouponTemplateRepository templates,
                                 CouponService coupons,
                                 DirectDiscountRepository discounts,
                                 PurchaseLimitRuleRepository limits,
                                 ProductRepository products,
                                 SkuRepository skus,
                                 ShopUserRepository users,
                                 CategoryRepository categories) {
        this.templates = templates;
        this.coupons = coupons;
        this.discounts = discounts;
        this.limits = limits;
        this.products = products;
        this.skus = skus;
        this.users = users;
        this.categories = categories;
    }

    public PageData<CouponRow> coupons(String keyword, int page, int size) {
        String now = Times.now();
        String key = blank(keyword);
        List<CouponRow> rows = templates.findAll().stream()
                .sorted(Comparator.comparing(CouponTemplate::getId).reversed())
                .filter(item -> key == null || item.getName().contains(key))
                .map(item -> toCoupon(item, now))
                .toList();
        return PageData.slice(rows, page, size);
    }

    @Transactional
    public CouponRow createCoupon(CouponSaveRequest request) {
        if (!"AMOUNT".equals(request.couponType()) && !"PERCENT".equals(request.couponType())) {
            throw new BizException("优惠券类型不正确");
        }
        if (!"ALL".equals(request.scopeType()) && !"PRODUCT".equals(request.scopeType())) {
            throw new BizException("适用范围不正确");
        }
        String start = Times.normalize(request.startTime());
        String end = Times.normalize(request.endTime());
        if (end.compareTo(start) <= 0) {
            throw new BizException("结束时间必须晚于开始时间");
        }
        if ("PRODUCT".equals(request.scopeType()) && (request.scopeProductIds() == null || request.scopeProductIds().isEmpty())) {
            throw new BizException("请选择指定商品");
        }
        if ("AMOUNT".equals(request.couponType()) && (request.discountAmount() == null || request.discountAmount().signum() <= 0)) {
            throw new BizException("请填写减免金额");
        }
        if ("PERCENT".equals(request.couponType()) && (request.discountRate() == null || request.discountRate() < 1 || request.discountRate() > 99)) {
            throw new BizException("折扣需在 1 到 99 之间");
        }
        String promotion = request.promotionType();
        if (!"PUBLIC".equals(promotion) && !"NEW_USER".equals(promotion) && !"CROWD".equals(promotion)) {
            throw new BizException("推广方式不正确");
        }
        CouponTemplate template = new CouponTemplate();
        template.setName(request.name().trim());
        template.setCouponType(request.couponType());
        template.setThresholdAmount(Money.scale(request.thresholdAmount()));
        template.setDiscountAmount(request.discountAmount() == null ? Money.ZERO : Money.scale(request.discountAmount()));
        template.setDiscountRate(request.discountRate());
        template.setScopeType(request.scopeType());
        template.setScopeProductIds(request.scopeProductIds() == null ? "" : String.join(",", request.scopeProductIds()));
        template.setStartTime(start);
        template.setEndTime(end);
        template.setTotalStock(request.totalStock());
        template.setIssuedCount(0);
        template.setPerUserLimit(request.perUserLimit());
        template.setStatus("ENABLED");
        template.setPromotionType(promotion);
        templates.save(template);
        return toCoupon(template, Times.now());
    }

    @Transactional
    public CouponRow changeCouponStatus(Long id, String status) {
        if (!"ENABLED".equals(status) && !"DISABLED".equals(status)) {
            throw new BizException("状态不正确");
        }
        CouponTemplate template = templates.findById(id).orElseThrow(() -> new BizException("优惠券不存在"));
        template.setStatus(status);
        return toCoupon(template, Times.now());
    }

    public void issueCoupon(Long templateId, Long userId) {
        users.findById(userId).filter(user -> "USER".equals(user.getRole()))
                .orElseThrow(() -> new BizException("买家不存在"));
        coupons.issue(templateId, userId);
    }

    public List<Buyer> buyers() {
        return users.findByRoleOrderByIdAsc("USER").stream()
                .map(user -> new Buyer(user.getId(), user.getUsername(), user.getNickname()))
                .toList();
    }

    public PageData<DiscountRow> discounts(String keyword, String phase, int page, int size) {
        String now = Times.now();
        String key = blank(keyword);
        Map<String, Product> productMap = productMap();
        Map<String, Sku> skuMap = skuMap();
        List<DiscountRow> rows = new ArrayList<>();
        List<DirectDiscount> all = discounts.findAll();
        all.sort(Comparator.comparing(DirectDiscount::getId).reversed());
        for (DirectDiscount discount : all) {
            if (key != null && !discount.getName().contains(key) && !discount.getSkuId().contains(key)
                    && !discount.getProductId().contains(key)) {
                continue;
            }
            String current = Labels.discountPhase(discount, now);
            if (phase != null && !phase.isBlank() && !phase.equals(current)) {
                continue;
            }
            Product product = productMap.get(discount.getProductId());
            Sku sku = skuMap.get(discount.getSkuId());
            rows.add(new DiscountRow(
                    discount.getId(),
                    discount.getName(),
                    discount.getProductId(),
                    product == null ? "" : product.getName(),
                    discount.getSkuId(),
                    sku == null ? "" : sku.getSpec(),
                    sku == null ? null : sku.getPrice(),
                    discount.getDiscountPrice(),
                    discount.getStartTime(),
                    discount.getEndTime(),
                    current,
                    Labels.discountPhaseText(current)
            ));
        }
        return PageData.slice(rows, page, size);
    }

    @Transactional
    public DiscountRow createDiscount(DiscountSaveRequest request) {
        Sku sku = skus.findBySkuId(request.skuId()).filter(item -> !item.isClosed())
                .orElseThrow(() -> new BizException("规格不存在"));
        String start = Times.normalize(request.startTime());
        String end = Times.normalize(request.endTime());
        if (end.compareTo(start) <= 0) {
            throw new BizException("结束时间必须晚于开始时间");
        }
        BigDecimal price = Money.scale(request.discountPrice());
        if (price.compareTo(sku.getPrice()) >= 0) {
            throw new BizException("直降价必须低于规格原价");
        }
        for (DirectDiscount current : discounts.findBySkuIdAndStatus(sku.getSkuId(), 1)) {
            boolean overlap = start.compareTo(current.getEndTime()) < 0 && end.compareTo(current.getStartTime()) > 0;
            if (overlap) {
                throw new BizException("同一规格在该时间段已有直降");
            }
        }
        DirectDiscount discount = new DirectDiscount();
        discount.setName(request.name().trim());
        discount.setProductId(sku.getProductId());
        discount.setSkuId(sku.getSkuId());
        discount.setDiscountPrice(price);
        discount.setStartTime(start);
        discount.setEndTime(end);
        discount.setStatus(1);
        discounts.save(discount);
        return discounts(discount.getSkuId(), null, 1, 1).getList().stream()
                .filter(row -> row.id().equals(discount.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public void disableDiscount(Long id) {
        DirectDiscount discount = discounts.findById(id).orElseThrow(() -> new BizException("活动不存在"));
        discount.setStatus(0);
    }

    public PageData<LimitRow> limits(String keyword, int page, int size) {
        String key = blank(keyword);
        Map<String, Product> productMap = productMap();
        Map<String, Sku> skuMap = skuMap();
        List<LimitRow> rows = limits.findAll().stream()
                .sorted(Comparator.comparing(PurchaseLimitRule::getId).reversed())
                .filter(rule -> {
                    if (key == null) {
                        return true;
                    }
                    Product product = productMap.get(rule.getProductId());
                    return rule.getSkuId().contains(key) || (product != null && product.getName().contains(key));
                })
                .map(rule -> {
                    Product product = productMap.get(rule.getProductId());
                    Sku sku = skuMap.get(rule.getSkuId());
                    return new LimitRow(
                            rule.getId(),
                            rule.getProductId(),
                            product == null ? "" : product.getName(),
                            rule.getSkuId(),
                            sku == null ? "" : sku.getSpec(),
                            rule.getLimitQty(),
                            rule.getStatus(),
                            "ENABLED".equals(rule.getStatus()) ? "生效中" : "已失效"
                    );
                })
                .toList();
        return PageData.slice(rows, page, size);
    }

    @Transactional
    public LimitRow createLimit(String skuId, int limitQty) {
        Sku sku = skus.findBySkuId(skuId).filter(item -> !item.isClosed())
                .orElseThrow(() -> new BizException("规格不存在"));
        if (limits.existsBySkuIdAndStatus(skuId, "ENABLED")) {
            throw new BizException("该规格已有生效中的限购，请先停用");
        }
        PurchaseLimitRule rule = new PurchaseLimitRule();
        rule.setProductId(sku.getProductId());
        rule.setSkuId(skuId);
        rule.setLimitQty(limitQty);
        rule.setStatus("ENABLED");
        limits.save(rule);
        return limits(skuId, 1, 1).getList().stream().filter(row -> row.id().equals(rule.getId())).findFirst().orElseThrow();
    }

    @Transactional
    public void updateLimit(Long id, int limitQty) {
        PurchaseLimitRule rule = limits.findById(id).orElseThrow(() -> new BizException("限购规则不存在"));
        if (!"ENABLED".equals(rule.getStatus())) {
            throw new BizException("已失效的规则不能修改，请新建");
        }
        rule.setLimitQty(limitQty);
    }

    @Transactional
    public void disableLimit(Long id) {
        PurchaseLimitRule rule = limits.findById(id).orElseThrow(() -> new BizException("限购规则不存在"));
        rule.setStatus("DISABLED");
    }

    public PageData<SaleRow> timedSales(String keyword, String phase, int page, int size) {
        String key = blank(keyword);
        Map<Long, String> categoryNames = categories.findAll().stream()
                .collect(Collectors.toMap(com.yks.shop.product.Category::getId, com.yks.shop.product.Category::getName, (a, b) -> a));
        List<SaleRow> rows = new ArrayList<>();
        for (Product product : products.findByClosedFalseOrderBySortNoDescIdDesc()) {
            if (key != null && !product.getName().contains(key) && !product.getProductId().contains(key)) {
                continue;
            }
            String current = Times.salePhase(product.getSaleStartTime(), product.getStatus());
            if (phase != null && !phase.isBlank() && !phase.equals(current)) {
                continue;
            }
            rows.add(new SaleRow(
                    product.getProductId(),
                    product.getName(),
                    product.getStatus(),
                    Labels.productStatus(product.getStatus()),
                    product.getSaleStartTime(),
                    current,
                    Labels.salePhase(current),
                    categoryNames.getOrDefault(product.getCategoryId(), "")
            ));
        }
        return PageData.slice(rows, page, size);
    }

    @Transactional
    public SaleRow saveSaleTime(String productId, String saleStartTime) {
        Product product = products.findByProductId(productId).filter(item -> !item.isClosed())
                .orElseThrow(() -> new BizException("商品不存在"));
        if (saleStartTime == null || saleStartTime.isBlank()) {
            product.setSaleStartTime(null);
        } else {
            String normalized = Times.normalize(saleStartTime);
            boolean same = normalized.equals(product.getSaleStartTime());
            if (!same && normalized.compareTo(Times.now()) <= 0) {
                throw new BizException("开售时间必须晚于当前时间");
            }
            product.setSaleStartTime(normalized);
        }
        return timedSales(productId, null, 1, 20).getList().stream()
                .filter(row -> row.productId().equals(productId))
                .findFirst()
                .orElseThrow();
    }

    private CouponRow toCoupon(CouponTemplate template, String now) {
        String phase = Labels.couponPhase(template.getStatus(), template.getStartTime(), template.getEndTime(), now);
        return new CouponRow(
                template.getId(),
                template.getName(),
                template.getCouponType(),
                template.getThresholdAmount(),
                template.getDiscountAmount(),
                template.getDiscountRate(),
                template.getScopeType(),
                template.getScopeProductIds(),
                coupons.describe(template),
                template.getStartTime(),
                template.getEndTime(),
                template.getTotalStock(),
                template.getIssuedCount(),
                template.getPerUserLimit(),
                template.getStatus(),
                phase,
                Labels.discountPhaseText(phase),
                template.promotionTypeValue(),
                Labels.promotion(template.promotionTypeValue())
        );
    }

    private Map<String, Product> productMap() {
        return products.findByClosedFalseOrderBySortNoDescIdDesc().stream()
                .collect(Collectors.toMap(Product::getProductId, Function.identity(), (a, b) -> a));
    }

    private Map<String, Sku> skuMap() {
        return skus.findAll().stream().collect(Collectors.toMap(Sku::getSkuId, Function.identity(), (a, b) -> a));
    }

    private String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record CouponSaveRequest(
            @NotBlank(message = "请填写优惠券名称") String name,
            @NotBlank String couponType,
            @NotNull @DecimalMin(value = "0", message = "门槛不能为负") BigDecimal thresholdAmount,
            BigDecimal discountAmount,
            @Min(1) @Max(99) Integer discountRate,
            @NotBlank String scopeType,
            List<String> scopeProductIds,
            @NotBlank String startTime,
            @NotBlank String endTime,
            @NotNull @Min(value = 1, message = "发放数量至少 1") Integer totalStock,
            @NotNull @Min(value = 1, message = "每人限领至少 1") Integer perUserLimit,
            @NotBlank(message = "请选择推广方式") String promotionType
    ) {
    }

    public record CouponRow(
            Long id,
            String name,
            String couponType,
            BigDecimal thresholdAmount,
            BigDecimal discountAmount,
            Integer discountRate,
            String scopeType,
            String scopeProductIds,
            String description,
            String startTime,
            String endTime,
            int totalStock,
            int issuedCount,
            int perUserLimit,
            String status,
            String phase,
            String phaseText,
            String promotionType,
            String promotionText
    ) {
    }

    public record DiscountSaveRequest(
            @NotBlank(message = "请填写活动名称") String name,
            @NotBlank(message = "请选择规格") String skuId,
            @NotNull @DecimalMin(value = "0.01", message = "直降价需大于 0") BigDecimal discountPrice,
            @NotBlank String startTime,
            @NotBlank String endTime
    ) {
    }

    public record DiscountRow(
            Long id,
            String name,
            String productId,
            String productName,
            String skuId,
            String spec,
            BigDecimal originPrice,
            BigDecimal discountPrice,
            String startTime,
            String endTime,
            String phase,
            String phaseText
    ) {
    }

    public record LimitRow(
            Long id,
            String productId,
            String productName,
            String skuId,
            String spec,
            int limitQty,
            String status,
            String statusText
    ) {
    }

    public record SaleRow(
            String productId,
            String name,
            int status,
            String statusText,
            String saleStartTime,
            String phase,
            String phaseText,
            String categoryName
    ) {
    }

    public record Buyer(Long id, String username, String nickname) {
    }
}
