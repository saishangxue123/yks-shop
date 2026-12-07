package com.yks.shop.mall;

import com.yks.shop.auth.AuthContext;
import com.yks.shop.auth.RequireLogin;
import com.yks.shop.common.api.ApiResult;
import com.yks.shop.common.api.PageData;
import com.yks.shop.order.CartService;
import com.yks.shop.order.OrderService;
import com.yks.shop.pricing.Quote;
import com.yks.shop.pricing.SkuQty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class MallController {

    private final MallCatalogService catalog;
    private final MallCouponService couponViews;
    private final com.yks.shop.marketing.CouponService coupons;
    private final CartService carts;
    private final OrderService orders;

    public MallController(MallCatalogService catalog,
                          MallCouponService couponViews,
                          com.yks.shop.marketing.CouponService coupons,
                          CartService carts,
                          OrderService orders) {
        this.catalog = catalog;
        this.couponViews = couponViews;
        this.coupons = coupons;
        this.carts = carts;
        this.orders = orders;
    }

    @GetMapping("/api/mall/home")
    public ApiResult<MallCatalogService.Home> home(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword) {
        return ApiResult.ok(catalog.home(AuthContext.userId(), categoryId, keyword));
    }

    @GetMapping("/api/mall/products/{productId}")
    public ApiResult<MallCatalogService.Detail> detail(@PathVariable String productId) {
        return ApiResult.ok(catalog.detail(AuthContext.userId(), productId));
    }

    @GetMapping("/api/mall/cart")
    @RequireLogin
    public ApiResult<CartService.CartView> cart() {
        return ApiResult.ok(carts.list(AuthContext.userId()));
    }

    @PostMapping("/api/mall/cart")
    @RequireLogin
    public ApiResult<CartService.CartView> addCart(@Valid @RequestBody CartAdd request) {
        return ApiResult.ok(carts.add(AuthContext.userId(), request.skuId(), request.quantity()));
    }

    @PutMapping("/api/mall/cart/{id}")
    @RequireLogin
    public ApiResult<CartService.CartView> updateCart(@PathVariable Long id, @RequestBody CartUpdate request) {
        return ApiResult.ok(carts.update(AuthContext.userId(), id, request.quantity(), request.selected()));
    }

    @DeleteMapping("/api/mall/cart/{id}")
    @RequireLogin
    public ApiResult<CartService.CartView> deleteCart(@PathVariable Long id) {
        return ApiResult.ok(carts.remove(AuthContext.userId(), id));
    }

    @PostMapping("/api/mall/checkout/preview")
    @RequireLogin
    public ApiResult<Quote> preview(@RequestBody CheckoutRequest request) {
        return ApiResult.ok(orders.preview(AuthContext.userId(), request.fromCart(), request.items(), request.couponInstanceId(), request.address()));
    }

    @PostMapping("/api/mall/orders")
    @RequireLogin
    public ApiResult<OrderService.OrderView> create(@Valid @RequestBody CreateOrderRequest request) {
        return ApiResult.ok(orders.create(
                AuthContext.userId(),
                request.submitToken(),
                request.fromCart(),
                request.items(),
                request.couponInstanceId(),
                request.receiverName(),
                request.receiverPhone(),
                request.address(),
                request.remark()
        ));
    }

    @GetMapping("/api/mall/orders")
    @RequireLogin
    public ApiResult<PageData<OrderService.OrderView>> myOrders(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(orders.myOrders(AuthContext.userId(), page, size));
    }

    @GetMapping("/api/mall/orders/{orderNo}")
    @RequireLogin
    public ApiResult<OrderService.OrderView> order(@PathVariable String orderNo) {
        return ApiResult.ok(orders.detail(AuthContext.userId(), orderNo, false));
    }

    @PostMapping("/api/mall/orders/{orderNo}/pay")
    @RequireLogin
    public ApiResult<OrderService.OrderView> pay(@PathVariable String orderNo) {
        return ApiResult.ok(orders.pay(AuthContext.userId(), orderNo));
    }

    @PostMapping("/api/mall/orders/{orderNo}/cancel")
    @RequireLogin
    public ApiResult<OrderService.OrderView> cancel(@PathVariable String orderNo) {
        return ApiResult.ok(orders.cancel(AuthContext.userId(), orderNo));
    }

    @PostMapping("/api/mall/orders/{orderNo}/confirm")
    @RequireLogin
    public ApiResult<OrderService.OrderView> confirm(@PathVariable String orderNo) {
        return ApiResult.ok(orders.confirm(AuthContext.userId(), orderNo));
    }

    @GetMapping("/api/mall/coupons")
    @RequireLogin
    public ApiResult<List<MallCouponService.Mine>> coupons() {
        return ApiResult.ok(couponViews.mine(AuthContext.userId()));
    }

    @GetMapping("/api/mall/coupons/claimable")
    @RequireLogin
    public ApiResult<List<MallCouponService.Claimable>> claimable() {
        return ApiResult.ok(couponViews.claimable(AuthContext.userId()));
    }

    @PostMapping("/api/mall/coupons/{templateId}/claim")
    @RequireLogin
    public ApiResult<Void> claim(@PathVariable Long templateId) {
        coupons.claim(AuthContext.userId(), templateId);
        return ApiResult.ok(null);
    }

    public record CartAdd(@NotBlank String skuId, @NotNull @Min(1) Integer quantity) {
    }

    public record CartUpdate(Integer quantity, Boolean selected) {
    }

    public record CheckoutRequest(boolean fromCart, List<SkuQty> items, Long couponInstanceId, String address) {
    }

    public record CreateOrderRequest(
            boolean fromCart,
            List<SkuQty> items,
            Long couponInstanceId,
            @NotBlank(message = "请填写收货人") String receiverName,
            @NotBlank(message = "请填写手机号") String receiverPhone,
            @NotBlank(message = "请填写地址") String address,
            String remark,
            @NotBlank(message = "请先确认订单") String submitToken
    ) {
    }
}
