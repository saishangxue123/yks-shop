package com.yks.shop.admin;

import com.yks.shop.common.Labels;
import com.yks.shop.common.Money;
import com.yks.shop.common.Times;
import com.yks.shop.marketing.DirectDiscount;
import com.yks.shop.marketing.DirectDiscountRepository;
import com.yks.shop.order.OrderRepository;
import com.yks.shop.order.ShopOrder;
import com.yks.shop.product.ProductRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class DashboardService {

    private final ProductRepository products;
    private final OrderRepository orders;
    private final DirectDiscountRepository discounts;

    public DashboardService(ProductRepository products, OrderRepository orders, DirectDiscountRepository discounts) {
        this.products = products;
        this.orders = orders;
        this.discounts = discounts;
    }

    public Dashboard load() {
        long onSale = products.findByClosedFalseOrderBySortNoDescIdDesc().stream().filter(item -> item.getStatus() == 1).count();
        String now = Times.now();
        long running = discounts.findAll().stream()
                .filter(item -> "RUNNING".equals(Labels.discountPhase(item, now)))
                .count();
        LocalDate today = LocalDate.now(Times.ZONE);
        List<ShopOrder> todayOrders = orders.findByCreatedAtGreaterThanEqual(today.atStartOfDay());
        BigDecimal payAmount = todayOrders.stream()
                .filter(order -> !"PENDING_PAY".equals(order.getStatus()) && !"CANCELLED".equals(order.getStatus()))
                .map(ShopOrder::getPayAmount)
                .reduce(Money.ZERO, BigDecimal::add);
        return new Dashboard(
                onSale,
                orders.countByStatus("PENDING_PAY"),
                orders.countByStatus("PAID"),
                running,
                todayOrders.size(),
                Money.scale(payAmount)
        );
    }

    public record Dashboard(
            long onSaleProducts,
            long pendingPay,
            long waitShip,
            long runningDiscounts,
            long todayOrders,
            BigDecimal todayPayAmount
    ) {
    }
}
