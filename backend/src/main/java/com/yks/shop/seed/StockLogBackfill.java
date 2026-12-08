package com.yks.shop.seed;

import com.yks.shop.order.OrderLine;
import com.yks.shop.order.OrderLineRepository;
import com.yks.shop.order.OrderRepository;
import com.yks.shop.order.ShopOrder;
import com.yks.shop.product.Sku;
import com.yks.shop.product.SkuRepository;
import com.yks.shop.product.StockLog;
import com.yks.shop.product.StockLogRepository;
import com.yks.shop.product.StockLogService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 给已有订单补库存明细。当前库存减去这些变更，得到变更前的数量。
 */
@Component
@Order(30)
public class StockLogBackfill implements ApplicationRunner {

    private final StockLogRepository logs;
    private final OrderRepository orders;
    private final OrderLineRepository lines;
    private final SkuRepository skus;

    public StockLogBackfill(StockLogRepository logs, OrderRepository orders, OrderLineRepository lines, SkuRepository skus) {
        this.logs = logs;
        this.orders = orders;
        this.lines = lines;
        this.skus = skus;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (logs.count() > 0) {
            return;
        }
        List<ShopOrder> history = orders.findAll(Sort.by(Sort.Direction.ASC, "id"));
        if (history.isEmpty()) {
            return;
        }
        Map<String, List<OrderLine>> byOrder = new HashMap<>();
        for (OrderLine line : lines.findAll()) {
            byOrder.computeIfAbsent(line.getOrderNo(), key -> new ArrayList<>()).add(line);
        }
        List<Move> moves = new ArrayList<>();
        for (ShopOrder order : history) {
            List<OrderLine> orderLines = byOrder.getOrDefault(order.getOrderNo(), List.of());
            for (OrderLine line : orderLines) {
                moves.add(new Move(order.getCreatedAt(), order.getId(), 0, line, -line.getQuantity(),
                        StockLogService.DEDUCT, "提交订单扣减"));
                if ("CANCELLED".equals(order.getStatus())) {
                    LocalDateTime when = order.getCancelledAt() == null ? order.getCreatedAt() : order.getCancelledAt();
                    moves.add(new Move(when, order.getId(), 1, line, line.getQuantity(),
                            StockLogService.RELEASE, "取消订单归还"));
                }
            }
        }
        moves.sort(Comparator.comparing(Move::time, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingLong(Move::orderId)
                .thenComparingInt(Move::phase));
        Map<String, Integer> net = new HashMap<>();
        for (Move move : moves) {
            net.merge(move.line().getSkuId(), move.delta(), Integer::sum);
        }
        Map<String, Integer> cursor = new HashMap<>();
        for (Sku sku : skus.findAll()) {
            cursor.put(sku.getSkuId(), sku.getStock() - net.getOrDefault(sku.getSkuId(), 0));
        }
        Map<String, String> productOf = new HashMap<>();
        for (Sku sku : skus.findAll()) {
            productOf.put(sku.getSkuId(), sku.getProductId());
        }
        for (Move move : moves) {
            String skuId = move.line().getSkuId();
            int before = cursor.getOrDefault(skuId, 0);
            int after = before + move.delta();
            cursor.put(skuId, after);
            StockLog log = new StockLog();
            log.setSkuId(skuId);
            log.setProductId(productOf.getOrDefault(skuId, move.line().getProductId()));
            log.setChangeQty(move.delta());
            log.setStockBefore(before);
            log.setStockAfter(after);
            log.setOrderAction(move.action());
            log.setBizNo(move.line().getOrderNo());
            log.setRemark(move.remark());
            log.setCreatedAt(move.time());
            logs.save(log);
        }
    }

    private record Move(LocalDateTime time, long orderId, int phase, OrderLine line, int delta, String action, String remark) {
    }
}
