package com.yks.shop.marketing;

import com.yks.shop.admin.DashboardService;
import com.yks.shop.auth.RequireAdmin;
import com.yks.shop.common.api.ApiResult;
import com.yks.shop.common.api.PageData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequireAdmin
public class MarketingAdminController {

    private final MarketingAdminService marketing;
    private final DashboardService dashboard;
    private final CouponIssueTaskService issueTasks;

    public MarketingAdminController(MarketingAdminService marketing, DashboardService dashboard, CouponIssueTaskService issueTasks) {
        this.marketing = marketing;
        this.dashboard = dashboard;
        this.issueTasks = issueTasks;
    }

    @GetMapping("/api/admin/dashboard")
    public ApiResult<DashboardService.Dashboard> dashboard() {
        return ApiResult.ok(dashboard.load());
    }

    @GetMapping("/api/admin/coupons")
    public ApiResult<PageData<MarketingAdminService.CouponRow>> coupons(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(marketing.coupons(keyword, page, size));
    }

    @PostMapping("/api/admin/coupons")
    public ApiResult<MarketingAdminService.CouponRow> createCoupon(
            @Valid @RequestBody MarketingAdminService.CouponSaveRequest request) {
        return ApiResult.ok(marketing.createCoupon(request));
    }

    @PostMapping("/api/admin/coupons/{id}/status")
    public ApiResult<MarketingAdminService.CouponRow> couponStatus(
            @PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        return ApiResult.ok(marketing.changeCouponStatus(id, request.status()));
    }

    @PostMapping("/api/admin/coupons/{id}/issue")
    public ApiResult<Void> issue(@PathVariable Long id, @Valid @RequestBody IssueRequest request) {
        marketing.issueCoupon(id, request.userId());
        return ApiResult.ok(null);
    }

    @GetMapping("/api/admin/users")
    public ApiResult<List<MarketingAdminService.Buyer>> users() {
        return ApiResult.ok(marketing.buyers());
    }

    @GetMapping("/api/admin/coupon-issue-tasks")
    public ApiResult<PageData<CouponIssueTaskService.TaskRow>> issueTasks(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(issueTasks.page(page, size));
    }

    @GetMapping("/api/admin/coupon-issue-tasks/{id}")
    public ApiResult<CouponIssueTaskService.TaskDetail> issueTask(@PathVariable Long id) {
        return ApiResult.ok(issueTasks.detail(id));
    }

    @PostMapping("/api/admin/coupon-issue-tasks")
    public ApiResult<CouponIssueTaskService.TaskDetail> createIssueTask(
            @Valid @RequestBody CouponIssueTaskService.TaskRequest request) {
        return ApiResult.ok(issueTasks.create(request));
    }

    @PostMapping("/api/admin/coupon-issue-tasks/{id}/retry")
    public ApiResult<CouponIssueTaskService.TaskDetail> retryIssueTask(@PathVariable Long id) {
        return ApiResult.ok(issueTasks.retry(id));
    }

    @GetMapping("/api/admin/discounts")
    public ApiResult<PageData<MarketingAdminService.DiscountRow>> discounts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String phase,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(marketing.discounts(keyword, phase, page, size));
    }

    @PostMapping("/api/admin/discounts")
    public ApiResult<MarketingAdminService.DiscountRow> createDiscount(
            @Valid @RequestBody MarketingAdminService.DiscountSaveRequest request) {
        return ApiResult.ok(marketing.createDiscount(request));
    }

    @PostMapping("/api/admin/discounts/{id}/disable")
    public ApiResult<Void> disableDiscount(@PathVariable Long id) {
        marketing.disableDiscount(id);
        return ApiResult.ok(null);
    }

    @GetMapping("/api/admin/purchase-limits")
    public ApiResult<PageData<MarketingAdminService.LimitRow>> limits(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(marketing.limits(keyword, page, size));
    }

    @PostMapping("/api/admin/purchase-limits")
    public ApiResult<MarketingAdminService.LimitRow> createLimit(@Valid @RequestBody LimitRequest request) {
        return ApiResult.ok(marketing.createLimit(request.skuId(), request.limitQty()));
    }

    @PutMapping("/api/admin/purchase-limits/{id}")
    public ApiResult<Void> updateLimit(@PathVariable Long id, @Valid @RequestBody LimitQtyRequest request) {
        marketing.updateLimit(id, request.limitQty());
        return ApiResult.ok(null);
    }

    @PostMapping("/api/admin/purchase-limits/{id}/disable")
    public ApiResult<Void> disableLimit(@PathVariable Long id) {
        marketing.disableLimit(id);
        return ApiResult.ok(null);
    }

    @GetMapping("/api/admin/timed-sales")
    public ApiResult<PageData<MarketingAdminService.SaleRow>> sales(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String phase,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(marketing.timedSales(keyword, phase, page, size));
    }

    @PutMapping("/api/admin/timed-sales/{productId}")
    public ApiResult<MarketingAdminService.SaleRow> saveSale(
            @PathVariable String productId, @RequestBody SaleTimeRequest request) {
        return ApiResult.ok(marketing.saveSaleTime(productId, request.saleStartTime()));
    }

    public record StatusRequest(@NotBlank String status) {
    }

    public record IssueRequest(@NotNull Long userId) {
    }

    public record LimitRequest(@NotBlank String skuId, @NotNull @Min(1) Integer limitQty) {
    }

    public record LimitQtyRequest(@NotNull @Min(1) Integer limitQty) {
    }

    public record SaleTimeRequest(String saleStartTime) {
    }
}
