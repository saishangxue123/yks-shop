package com.yks.shop.product;

import com.yks.shop.auth.RequireAdmin;
import com.yks.shop.common.api.ApiResult;
import com.yks.shop.common.api.PageData;
import jakarta.validation.Valid;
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
@RequireAdmin
public class ProductAdminController {

    private final CategoryService categories;
    private final ProductAdminService products;
    private final FreightService freight;
    private final StockLogService stockLogs;

    public ProductAdminController(CategoryService categories, ProductAdminService products, FreightService freight, StockLogService stockLogs) {
        this.categories = categories;
        this.products = products;
        this.freight = freight;
        this.stockLogs = stockLogs;
    }

    @GetMapping("/api/admin/categories")
    public ApiResult<List<CategoryService.CategoryNode>> categories() {
        return ApiResult.ok(categories.tree());
    }

    @GetMapping("/api/admin/categories/{id}/attributes")
    public ApiResult<List<CategoryService.AttributeView>> attributes(
            @PathVariable Long id,
            @RequestParam(required = false) Integer type) {
        return ApiResult.ok(categories.attributesOf(id, type));
    }

    @PostMapping("/api/admin/categories")
    public ApiResult<Category> createCategory(@Valid @RequestBody CategoryRequest request) {
        return ApiResult.ok(categories.create(request.name(), request.parentId(), request.sortNo() == null ? 0 : request.sortNo()));
    }

    @PutMapping("/api/admin/categories/{id}")
    public ApiResult<Category> updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return ApiResult.ok(categories.update(id, request.name(), request.sortNo() == null ? 0 : request.sortNo()));
    }

    @DeleteMapping("/api/admin/categories/{id}")
    public ApiResult<Void> deleteCategory(@PathVariable Long id) {
        categories.delete(id);
        return ApiResult.ok(null);
    }

    @PostMapping("/api/admin/category-attributes")
    public ApiResult<CategoryService.AttributeView> saveAttribute(@RequestBody CategoryService.AttributeSave request) {
        return ApiResult.ok(categories.saveAttribute(request));
    }

    @DeleteMapping("/api/admin/category-attributes/{id}")
    public ApiResult<Void> deleteAttribute(@PathVariable Long id) {
        categories.deleteAttribute(id);
        return ApiResult.ok(null);
    }

    @GetMapping("/api/admin/product-counts")
    public ApiResult<java.util.Map<String, Long>> productCounts() {
        return ApiResult.ok(products.counts());
    }

    @GetMapping("/api/admin/products")
    public ApiResult<PageData<ProductAdminService.ProductRow>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(products.page(keyword, status, page, size));
    }

    @GetMapping("/api/admin/products/{productId}")
    public ApiResult<ProductAdminService.ProductRow> product(@PathVariable String productId) {
        return ApiResult.ok(products.detail(productId));
    }

    @PostMapping("/api/admin/products")
    public ApiResult<ProductAdminService.ProductRow> createProduct(
            @Valid @RequestBody ProductAdminService.ProductSaveRequest request) {
        return ApiResult.ok(products.create(request));
    }

    @PutMapping("/api/admin/products/{productId}")
    public ApiResult<ProductAdminService.ProductRow> updateProduct(
            @PathVariable String productId,
            @Valid @RequestBody ProductAdminService.ProductSaveRequest request) {
        return ApiResult.ok(products.update(productId, request));
    }

    @PostMapping("/api/admin/products/{productId}/status")
    public ApiResult<ProductAdminService.ProductRow> status(
            @PathVariable String productId,
            @Valid @RequestBody StatusRequest request) {
        return ApiResult.ok(products.changeStatus(productId, request.status()));
    }

    @GetMapping("/api/admin/stock-logs")
    public ApiResult<PageData<StockLogService.StockLogView>> stockLogs(
            @RequestParam(required = false) String skuId,
            @RequestParam(required = false) String bizNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(stockLogs.page(skuId, bizNo, page, size));
    }

    @GetMapping("/api/admin/skus")
    public ApiResult<List<ProductAdminService.SkuOption>> skus(@RequestParam(required = false) String keyword) {
        return ApiResult.ok(products.skuOptions(keyword));
    }

    @GetMapping("/api/admin/freight-templates")
    public ApiResult<List<FreightService.TemplateView>> freightTemplates() {
        return ApiResult.ok(freight.list());
    }

    @PostMapping("/api/admin/freight-templates")
    public ApiResult<FreightService.TemplateView> saveFreight(@RequestBody FreightService.TemplateSave request) {
        return ApiResult.ok(freight.save(request));
    }

    @DeleteMapping("/api/admin/freight-templates/{id}")
    public ApiResult<Void> deleteFreight(@PathVariable Long id) {
        freight.delete(id);
        return ApiResult.ok(null);
    }

    public record CategoryRequest(@NotBlank(message = "请填写类目名称") String name, Long parentId, Integer sortNo) {
    }

    public record StatusRequest(@NotNull Integer status) {
    }
}
