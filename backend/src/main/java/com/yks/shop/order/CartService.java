package com.yks.shop.order;

import com.yks.shop.common.Labels;
import com.yks.shop.common.Money;
import com.yks.shop.common.api.BizException;
import com.yks.shop.pricing.PricingService;
import com.yks.shop.pricing.QuoteLine;
import com.yks.shop.pricing.SkuQty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class CartService {

    private final CartRepository carts;
    private final PricingService pricing;

    public CartService(CartRepository carts, PricingService pricing) {
        this.carts = carts;
        this.pricing = pricing;
    }

    @Transactional
    public CartView list(Long userId) {
        List<CartItem> items = carts.findByUserIdOrderByIdDesc(userId);
        if (items.isEmpty()) {
            return new CartView(List.of(), 0, Money.ZERO);
        }
        List<SkuQty> qty = items.stream().map(item -> new SkuQty(item.getSkuId(), item.getQuantity())).toList();
        List<QuoteLine> lines = pricing.inspect(userId, qty);
        List<CartRow> rows = new ArrayList<>();
        BigDecimal selectedAmount = Money.ZERO;
        int selectedCount = 0;
        for (int i = 0; i < items.size(); i++) {
            CartItem item = items.get(i);
            QuoteLine line = lines.get(i);
            boolean canSelect = line.getBlock() == null;
            if (item.isSelected() && !canSelect) {
                item.setSelected(false);
            }
            if (item.isSelected()) {
                selectedCount += item.getQuantity();
                selectedAmount = selectedAmount.add(line.getLineAmount());
            }
            rows.add(new CartRow(
                    item.getId(),
                    item.isSelected() && canSelect,
                    canSelect,
                    line
            ));
        }
        return new CartView(rows, selectedCount, Money.scale(selectedAmount));
    }

    @Transactional
    public CartView add(Long userId, String skuId, int quantity) {
        if (quantity < 1) {
            throw new BizException("购买数量不正确");
        }
        CartItem existing = carts.findByUserIdAndSkuId(userId, skuId).orElse(null);
        int next = (existing == null ? 0 : existing.getQuantity()) + quantity;
        QuoteLine line = pricing.inspect(userId, List.of(new SkuQty(skuId, next))).get(0);
        if (line.getBlock() != null && !Labels.NOT_ON_SALE.equals(line.getBlock())) {
            throw new BizException(line.getBlock());
        }
        if (existing == null) {
            CartItem created = new CartItem();
            created.setUserId(userId);
            created.setSkuId(skuId);
            created.setQuantity(next);
            created.setSelected(!line.isPendingSale());
            carts.save(created);
        } else {
            existing.setQuantity(next);
            if (line.isPendingSale()) {
                existing.setSelected(false);
            }
        }
        return list(userId);
    }

    @Transactional
    public CartView update(Long userId, Long id, Integer quantity, Boolean selected) {
        CartItem item = carts.findByIdAndUserId(id, userId).orElseThrow(() -> new BizException("购物车商品不存在"));
        if (quantity != null) {
            if (quantity < 1) {
                carts.delete(item);
                return list(userId);
            }
            QuoteLine line = pricing.inspect(userId, List.of(new SkuQty(item.getSkuId(), quantity))).get(0);
            if (line.getBlock() != null && !Labels.NOT_ON_SALE.equals(line.getBlock())) {
                throw new BizException(line.getBlock());
            }
            item.setQuantity(quantity);
            if (line.isPendingSale()) {
                item.setSelected(false);
            }
        }
        if (selected != null && Boolean.TRUE.equals(selected)) {
            QuoteLine line = pricing.inspect(userId, List.of(new SkuQty(item.getSkuId(), item.getQuantity()))).get(0);
            if (line.getBlock() != null) {
                throw new BizException(line.getBlock());
            }
            item.setSelected(true);
        } else if (selected != null) {
            item.setSelected(false);
        }
        return list(userId);
    }

    @Transactional
    public CartView remove(Long userId, Long id) {
        CartItem item = carts.findByIdAndUserId(id, userId).orElseThrow(() -> new BizException("购物车商品不存在"));
        carts.delete(item);
        return list(userId);
    }

    public record CartRow(Long id, boolean selected, boolean canSelect, QuoteLine line) {
    }

    public record CartView(List<CartRow> items, int selectedCount, BigDecimal selectedAmount) {
    }
}
