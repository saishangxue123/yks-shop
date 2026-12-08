package com.yks.shop.product;

import com.yks.shop.common.Labels;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.common.api.PageData;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class StockLogService {

    public static final String DEDUCT = "DEDUCT";
    public static final String RELEASE = "RELEASE";
    public static final String ADJUST = "ADJUST";

    private final StockLogRepository logs;

    public StockLogService(StockLogRepository logs) {
        this.logs = logs;
    }

    public void change(Sku sku, int delta, String action, String bizNo, String remark) {
        int before = sku.getStock();
        int after = before + delta;
        if (after < 0) {
            throw new BizException("库存不足");
        }
        sku.setStock(after);
        write(sku, delta, before, after, action, bizNo, remark, null);
    }

    public void setStock(Sku sku, int target, String bizNo, String remark) {
        int before = sku.getStock();
        if (before == target) {
            return;
        }
        sku.setStock(target);
        write(sku, target - before, before, target, ADJUST, bizNo, remark, null);
    }

    private void write(Sku sku, int delta, int before, int after, String action, String bizNo, String remark, LocalDateTime createdAt) {
        StockLog log = new StockLog();
        log.setSkuId(sku.getSkuId());
        log.setProductId(sku.getProductId());
        log.setChangeQty(delta);
        log.setStockBefore(before);
        log.setStockAfter(after);
        log.setOrderAction(action);
        log.setBizNo(bizNo);
        log.setRemark(remark);
        if (createdAt != null) {
            log.setCreatedAt(createdAt);
        }
        logs.save(log);
    }

    public PageData<StockLogView> page(String skuId, String bizNo, int page, int size) {
        Page<StockLog> result = logs.search(blank(skuId), blank(bizNo), PageRequest.of(
                Math.max(page, 1) - 1,
                Math.min(Math.max(size, 1), 50),
                Sort.by(Sort.Direction.DESC, "id")));
        return PageData.of(result, result.getContent().stream().map(this::toView).toList());
    }

    private StockLogView toView(StockLog log) {
        return new StockLogView(
                log.getId(),
                log.getSkuId(),
                log.getProductId(),
                log.getChangeQty(),
                log.getStockBefore(),
                log.getStockAfter(),
                log.getOrderAction(),
                Labels.stockAction(log.getOrderAction()),
                log.getBizNo(),
                log.getRemark(),
                Times.format(log.getCreatedAt())
        );
    }

    private String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record StockLogView(
            Long id,
            String skuId,
            String productId,
            int changeQty,
            int stockBefore,
            int stockAfter,
            String orderAction,
            String orderActionText,
            String bizNo,
            String remark,
            String createdAt
    ) {
    }
}
