package com.yks.shop.order;

import com.yks.shop.common.Ids;
import com.yks.shop.common.Labels;
import com.yks.shop.common.Money;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.common.api.PageData;
import com.yks.shop.marketing.CouponService;
import com.yks.shop.marketing.PurchaseLimitService;
import com.yks.shop.pricing.PricingService;
import com.yks.shop.pricing.Quote;
import com.yks.shop.pricing.QuoteLine;
import com.yks.shop.pricing.SkuQty;
import com.yks.shop.product.FreightService;
import com.yks.shop.product.Sku;
import com.yks.shop.product.SkuRepository;
import com.yks.shop.product.StockLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orders;
    private final OrderLineRepository lines;
    private final CartRepository carts;
    private final SkuRepository skus;
    private final PricingService pricing;
    private final PurchaseLimitService limits;
    private final CouponService coupons;
    private final FreightService freight;
    private final SubmitTokenRepository submitTokens;
    private final StockLogService stockLogs;

    public OrderService(OrderRepository orders,
                        OrderLineRepository lines,
                        CartRepository carts,
                        SkuRepository skus,
                        PricingService pricing,
                        PurchaseLimitService limits,
                        CouponService coupons,
                        FreightService freight,
                        SubmitTokenRepository submitTokens,
                        StockLogService stockLogs) {
        this.orders = orders;
        this.lines = lines;
        this.carts = carts;
        this.skus = skus;
        this.pricing = pricing;
        this.limits = limits;
        this.coupons = coupons;
        this.freight = freight;
        this.submitTokens = submitTokens;
        this.stockLogs = stockLogs;
    }

    public Quote preview(Long userId, boolean fromCart, List<SkuQty> items, Long couponInstanceId, String address) {
        Quote quote = pricing.quote(userId, resolve(userId, fromCart, items), couponInstanceId, false);
        applyFreight(quote, address);
        SubmitToken token = new SubmitToken();
        token.setToken(UUID.randomUUID().toString().replace("-", ""));
        token.setUserId(userId);
        submitTokens.save(token);
        quote.setSubmitToken(token.getToken());
        return quote;
    }

    @Transactional
    public OrderView create(Long userId, String submitToken, boolean fromCart, List<SkuQty> items, Long couponInstanceId,
                            String receiverName, String receiverPhone, String address, String remark) {
        SubmitToken held = holdSubmitToken(userId, submitToken);
        if (held.getOrderNo() != null) {
            return detail(userId, held.getOrderNo(), false);
        }
        List<SkuQty> resolved = resolve(userId, fromCart, items);
        Quote quote = pricing.quote(userId, resolved, couponInstanceId, true);
        applyFreight(quote, address);
        String orderNo = Ids.orderNo();
        List<SkuQty> sorted = resolved.stream().sorted(Comparator.comparing(SkuQty::skuId)).toList();
        for (SkuQty item : sorted) {
            Sku sku = skus.lockBySkuId(item.skuId()).orElseThrow(() -> new BizException("规格已失效"));
            if (sku.isClosed() || sku.getStock() < item.quantity()) {
                throw new BizException("库存不足");
            }
            stockLogs.change(sku, -item.quantity(), StockLogService.DEDUCT, orderNo, "提交订单扣减");
        }
        quote.getLines().stream()
                .filter(line -> line.getLimit() != null && line.getLimit().ruleId() != null)
                .sorted(Comparator.comparing(line -> line.getLimit().ruleId()))
                .forEach(line -> limits.occupy(userId, line.getLimit().ruleId(), line.getSkuId(), line.getQuantity()));
        if (quote.getCouponInstanceId() != null) {
            coupons.consume(quote.getCouponInstanceId(), userId, orderNo);
        }
        ShopOrder order = new ShopOrder();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setStatus("PENDING_PAY");
        order.setGoodsAmount(quote.getGoodsAmount());
        order.setCouponDiscount(quote.getCouponDiscount());
        order.setFreightAmount(quote.getFreightAmount());
        order.setPayAmount(quote.getPayAmount());
        order.setCouponInstanceId(quote.getCouponInstanceId());
        order.setCouponTitle(quote.getCouponTitle());
        order.setReceiverName(receiverName.trim());
        order.setReceiverPhone(receiverPhone.trim());
        order.setAddress(address.trim());
        order.setRemark(remark == null ? null : remark.trim());
        orders.save(order);
        for (QuoteLine line : quote.getLines()) {
            OrderLine saved = new OrderLine();
            saved.setOrderNo(orderNo);
            saved.setProductId(line.getProductId());
            saved.setProductName(line.getProductName());
            saved.setSkuId(line.getSkuId());
            saved.setSpec(line.getSpec());
            saved.setQuantity(line.getQuantity());
            saved.setOriginPrice(line.getOriginPrice());
            saved.setDealPrice(line.getDealPrice());
            saved.setLineAmount(line.getLineAmount());
            saved.setCouponShare(line.getCouponShare() == null ? Money.ZERO : line.getCouponShare());
            saved.setDirectName(line.getDirectName());
            saved.setLimitRuleId(line.getLimit() == null ? null : line.getLimit().ruleId());
            lines.save(saved);
        }
        if (fromCart) {
            carts.deleteByUserIdAndSkuIdIn(userId, resolved.stream().map(SkuQty::skuId).toList());
        }
        held.setOrderNo(orderNo);
        return detail(userId, orderNo, false);
    }

    private SubmitToken holdSubmitToken(Long userId, String submitToken) {
        if (submitToken == null || submitToken.isBlank()) {
            throw new BizException("请先确认订单");
        }
        SubmitToken held = submitTokens.lockByToken(submitToken.trim())
                .orElseThrow(() -> new BizException("结算已失效，请重新确认订单"));
        if (!userId.equals(held.getUserId())) {
            throw new BizException("结算已失效，请重新确认订单");
        }
        return held;
    }

    @Transactional
    public OrderView pay(Long userId, String orderNo) {
        ShopOrder order = locked(orderNo);
        ensureOwner(order, userId);
        if (!"PENDING_PAY".equals(order.getStatus())) {
            throw new BizException("订单状态不可支付");
        }
        lines.findByOrderNoOrderByIdAsc(orderNo).stream()
                .filter(line -> line.getLimitRuleId() != null)
                .sorted(Comparator.comparing(OrderLine::getLimitRuleId))
                .forEach(line -> limits.consume(userId, line.getLimitRuleId(), line.getQuantity()));
        order.setStatus("PAID");
        order.setPaidAt(Times.nowDateTime());
        return toView(order, lines.findByOrderNoOrderByIdAsc(orderNo));
    }

    @Transactional
    public OrderView cancel(Long userId, String orderNo) {
        ShopOrder order = locked(orderNo);
        ensureOwner(order, userId);
        if (!"PENDING_PAY".equals(order.getStatus())) {
            throw new BizException("只有待支付订单可以取消");
        }
        List<OrderLine> orderLines = lines.findByOrderNoOrderByIdAsc(orderNo);
        orderLines.stream()
                .sorted(Comparator.comparing(OrderLine::getSkuId))
                .forEach(line -> {
                    Sku sku = skus.lockBySkuId(line.getSkuId()).orElse(null);
                    if (sku != null) {
                        stockLogs.change(sku, line.getQuantity(), StockLogService.RELEASE, orderNo, "取消订单归还");
                    }
                });
        orderLines.stream()
                .filter(line -> line.getLimitRuleId() != null)
                .sorted(Comparator.comparing(OrderLine::getLimitRuleId))
                .forEach(line -> limits.release(userId, line.getLimitRuleId(), line.getQuantity()));
        coupons.restore(order.getCouponInstanceId(), orderNo);
        order.setStatus("CANCELLED");
        order.setCancelledAt(Times.nowDateTime());
        return toView(order, lines.findByOrderNoOrderByIdAsc(orderNo));
    }

    @Transactional
    public OrderView confirm(Long userId, String orderNo) {
        ShopOrder order = locked(orderNo);
        ensureOwner(order, userId);
        if (!"SHIPPED".equals(order.getStatus())) {
            throw new BizException("发货后才能确认收货");
        }
        order.setStatus("COMPLETED");
        order.setCompletedAt(Times.nowDateTime());
        return toView(order, lines.findByOrderNoOrderByIdAsc(orderNo));
    }

    @Transactional
    public OrderView ship(String orderNo) {
        ShopOrder order = locked(orderNo);
        if (!"PAID".equals(order.getStatus())) {
            throw new BizException("只有待发货订单可以发货");
        }
        order.setStatus("SHIPPED");
        order.setShippedAt(Times.nowDateTime());
        return toView(order, lines.findByOrderNoOrderByIdAsc(orderNo));
    }

    @Transactional
    public OrderView complete(String orderNo) {
        ShopOrder order = locked(orderNo);
        if (!"SHIPPED".equals(order.getStatus())) {
            throw new BizException("只有已发货订单可以完成");
        }
        order.setStatus("COMPLETED");
        order.setCompletedAt(Times.nowDateTime());
        return toView(order, lines.findByOrderNoOrderByIdAsc(orderNo));
    }

    public PageData<OrderView> myOrders(Long userId, int page, int size) {
        Page<ShopOrder> result = orders.findByUserId(userId, pageOf(page, size));
        return PageData.of(result, result.getContent().stream().map(order -> toView(order, List.of())).toList());
    }

    public PageData<OrderView> adminOrders(String status, String orderNo, int page, int size) {
        Page<ShopOrder> result = orders.search(blank(status), blank(orderNo), pageOf(page, size));
        return PageData.of(result, result.getContent().stream().map(order -> toView(order, List.of())).toList());
    }

    public java.util.Map<String, Long> counts() {
        java.util.Map<String, Long> counts = new java.util.LinkedHashMap<>();
        counts.put("all", orders.count());
        counts.put("PENDING_PAY", orders.countByStatus("PENDING_PAY"));
        counts.put("PAID", orders.countByStatus("PAID"));
        counts.put("SHIPPED", orders.countByStatus("SHIPPED"));
        counts.put("COMPLETED", orders.countByStatus("COMPLETED"));
        counts.put("CANCELLED", orders.countByStatus("CANCELLED"));
        return counts;
    }

    public OrderView detail(Long userId, String orderNo, boolean admin) {
        ShopOrder order = orders.findByOrderNo(orderNo).orElseThrow(() -> new BizException("订单不存在"));
        if (!admin) {
            ensureOwner(order, userId);
        }
        return toView(order, lines.findByOrderNoOrderByIdAsc(orderNo));
    }

    private List<SkuQty> resolve(Long userId, boolean fromCart, List<SkuQty> items) {
        if (!fromCart) {
            if (items == null || items.isEmpty()) {
                throw new BizException("请选择商品");
            }
            return items;
        }
        List<CartItem> selected = carts.findByUserIdOrderByIdDesc(userId).stream().filter(CartItem::isSelected).toList();
        if (selected.isEmpty()) {
            throw new BizException("请选择要结算的商品");
        }
        List<SkuQty> qty = new ArrayList<>();
        for (CartItem item : selected) {
            qty.add(new SkuQty(item.getSkuId(), item.getQuantity()));
        }
        return qty;
    }

    private void applyFreight(Quote quote, String address) {
        BigDecimal freightAmount = freight.forLines(quote.getLines(), address);
        quote.setFreightAmount(freightAmount);
        BigDecimal pay = quote.getPayAmount() == null ? quote.getGoodsAmount() : quote.getPayAmount();
        quote.setPayAmount(pay.add(freightAmount));
    }

    private ShopOrder locked(String orderNo) {
        return orders.lockByOrderNo(orderNo).orElseThrow(() -> new BizException("订单不存在"));
    }

    private void ensureOwner(ShopOrder order, Long userId) {
        if (!order.getUserId().equals(userId)) {
            throw new BizException("订单不存在");
        }
    }

    private PageRequest pageOf(int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        return PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id"));
    }

    private String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private OrderView toView(ShopOrder order, List<OrderLine> orderLines) {
        List<LineView> views = orderLines.stream().map(line -> new LineView(
                line.getProductId(),
                line.getProductName(),
                line.getSkuId(),
                line.getSpec(),
                line.getQuantity(),
                line.getOriginPrice(),
                line.getDealPrice(),
                line.getLineAmount(),
                line.getCouponShare(),
                line.getDirectName()
        )).toList();
        return new OrderView(
                order.getOrderNo(),
                order.getUserId(),
                order.getStatus(),
                Labels.orderStatus(order.getStatus()),
                order.getGoodsAmount(),
                order.getCouponDiscount(),
                order.getFreightAmount() == null ? com.yks.shop.common.Money.ZERO : order.getFreightAmount(),
                order.getPayAmount(),
                order.getCouponTitle(),
                order.getReceiverName(),
                order.getReceiverPhone(),
                order.getAddress(),
                order.getRemark(),
                Times.format(order.getCreatedAt()),
                Times.format(order.getPaidAt()),
                Times.format(order.getShippedAt()),
                Times.format(order.getCompletedAt()),
                views
        );
    }

    public record LineView(
            String productId,
            String productName,
            String skuId,
            String spec,
            int quantity,
            BigDecimal originPrice,
            BigDecimal dealPrice,
            BigDecimal lineAmount,
            BigDecimal couponShare,
            String directName
    ) {
    }

    public record OrderView(
            String orderNo,
            Long userId,
            String status,
            String statusText,
            BigDecimal goodsAmount,
            BigDecimal couponDiscount,
            BigDecimal freightAmount,
            BigDecimal payAmount,
            String couponTitle,
            String receiverName,
            String receiverPhone,
            String address,
            String remark,
            String createdAt,
            String paidAt,
            String shippedAt,
            String completedAt,
            List<LineView> lines
    ) {
    }
}
