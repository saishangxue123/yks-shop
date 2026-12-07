package com.yks.shop.order;

import com.yks.shop.auth.RequireAdmin;
import com.yks.shop.common.api.ApiResult;
import com.yks.shop.common.api.PageData;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequireAdmin
public class OrderAdminController {

    private final OrderService orders;

    public OrderAdminController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/api/admin/order-counts")
    public ApiResult<java.util.Map<String, Long>> counts() {
        return ApiResult.ok(orders.counts());
    }

    @GetMapping("/api/admin/orders")
    public ApiResult<PageData<OrderService.OrderView>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String orderNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(orders.adminOrders(status, orderNo, page, size));
    }

    @GetMapping("/api/admin/orders/{orderNo}")
    public ApiResult<OrderService.OrderView> detail(@PathVariable String orderNo) {
        return ApiResult.ok(orders.detail(null, orderNo, true));
    }

    @PostMapping("/api/admin/orders/{orderNo}/ship")
    public ApiResult<OrderService.OrderView> ship(@PathVariable String orderNo) {
        return ApiResult.ok(orders.ship(orderNo));
    }

    @PostMapping("/api/admin/orders/{orderNo}/complete")
    public ApiResult<OrderService.OrderView> complete(@PathVariable String orderNo) {
        return ApiResult.ok(orders.complete(orderNo));
    }
}
