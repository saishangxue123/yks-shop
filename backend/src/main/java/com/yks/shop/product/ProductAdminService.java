package com.yks.shop.product;

import com.yks.shop.common.Ids;
import com.yks.shop.common.Labels;
import com.yks.shop.common.Money;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.common.api.PageData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProductAdminService {

    private final ProductRepository products;
    private final SkuRepository skus;
    private final CategoryService categoryService;
    private final ProductAttributeRepository productAttributes;
    private final FreightTemplateRepository freightTemplates;
    private final SpecCodec specs;
    private final StockLogService stockLogs;

    public ProductAdminService(ProductRepository products,
                               SkuRepository skus,
                               CategoryService categoryService,
                               ProductAttributeRepository productAttributes,
                               FreightTemplateRepository freightTemplates,
                               SpecCodec specs,
                               StockLogService stockLogs) {
        this.products = products;
        this.skus = skus;
        this.categoryService = categoryService;
        this.productAttributes = productAttributes;
        this.freightTemplates = freightTemplates;
        this.specs = specs;
        this.stockLogs = stockLogs;
    }

    public PageData<ProductRow> page(String keyword, Integer status, int page, int size) {
        Page<Product> result = products.search(status, blank(keyword), pageOf(page, size));
        List<ProductRow> rows = result.getContent().stream()
                .map(product -> toRow(product, skus.findByProductIdOrderByIdAsc(product.getProductId())))
                .toList();
        return PageData.of(result, rows);
    }

    public java.util.Map<String, Long> counts() {
        java.util.Map<String, Long> counts = new java.util.LinkedHashMap<>();
        counts.put("all", products.countByClosedFalse());
        counts.put("0", products.countByClosedFalseAndStatus(0));
        counts.put("1", products.countByClosedFalseAndStatus(1));
        counts.put("2", products.countByClosedFalseAndStatus(2));
        return counts;
    }

    public ProductRow detail(String productId) {
        Product product = require(productId);
        return toRow(product, skus.findByProductIdOrderByIdAsc(productId));
    }

    @Transactional
    public ProductRow create(ProductSaveRequest request) {
        categoryService.requireLeaf(request.categoryId());
        Product product = new Product();
        product.setProductId(Ids.next("P"));
        product.setProductType(3);
        product.setClosed(false);
        fill(product, request);
        products.save(product);
        saveAttributes(product.getProductId(), request);
        saveSkus(product.getProductId(), request.skus(), List.of());
        refreshPrice(product);
        return detail(product.getProductId());
    }

    @Transactional
    public ProductRow update(String productId, ProductSaveRequest request) {
        Product product = require(productId);
        categoryService.requireLeaf(request.categoryId());
        fill(product, request);
        saveAttributes(productId, request);
        saveSkus(productId, request.skus(), skus.findByProductIdOrderByIdAsc(productId));
        refreshPrice(product);
        return detail(productId);
    }

    @Transactional
    public ProductRow changeStatus(String productId, int status) {
        if (status != 0 && status != 1 && status != 2) {
            throw new BizException("商品状态不正确");
        }
        Product product = require(productId);
        if (status == 1) {
            boolean hasSku = skus.findByProductIdOrderByIdAsc(productId).stream().anyMatch(sku -> !sku.isClosed());
            if (!hasSku) {
                throw new BizException("上架前请至少保留一个规格");
            }
        }
        product.setStatus(status);
        return detail(productId);
    }

    public List<SkuOption> skuOptions(String keyword) {
        String key = blank(keyword);
        Map<String, Product> productMap = products.findByClosedFalseOrderBySortNoDescIdDesc().stream()
                .collect(Collectors.toMap(Product::getProductId, Function.identity()));
        List<SkuOption> options = new ArrayList<>();
        for (Sku sku : skus.findByClosedFalseOrderByIdDesc()) {
            Product product = productMap.get(sku.getProductId());
            if (product == null) {
                continue;
            }
            if (key != null && !sku.getSkuId().contains(key) && !sku.getSpec().contains(key) && !product.getName().contains(key)
                    && !product.getProductId().contains(key)) {
                continue;
            }
            options.add(new SkuOption(sku.getSkuId(), sku.getSpec(), sku.getPrice(), sku.getStock(),
                    product.getProductId(), product.getName(), product.getStatus()));
            if (options.size() >= 50) {
                break;
            }
        }
        return options;
    }

    private void fill(Product product, ProductSaveRequest request) {
        if (request.status() != 0 && request.status() != 1 && request.status() != 2) {
            throw new BizException("商品状态不正确");
        }
        if (request.shippingMode() != 1 && request.shippingMode() != 2) {
            throw new BizException("发货模式不正确");
        }
        product.setName(request.name().trim());
        product.setCategoryId(request.categoryId());
        product.setStatus(request.status());
        product.setShippingMode(request.shippingMode());
        fillFreight(product, request);
        product.setDescription(empty(request.description()));
        product.setDetail(empty(request.detail()));
        product.setCoverTone(request.coverTone() == null || request.coverTone().isBlank() ? "#e7dfd4" : request.coverTone());
        product.setCoverLabel(request.coverLabel() == null || request.coverLabel().isBlank() ? "品" : request.coverLabel().trim());
        product.setSortNo(request.sortNo() == null ? 0 : request.sortNo());
    }

    private void fillFreight(Product product, ProductSaveRequest request) {
        int setting = request.freightSetting() == null ? 1 : request.freightSetting();
        if (setting != 1 && setting != 2) {
            throw new BizException("运费设置不正确");
        }
        product.setFreightSetting(setting);
        if (setting == 1) {
            product.setFreightFee(Money.scale(request.freightFee()));
            product.setFreightTemplateId(null);
            return;
        }
        if (request.freightTemplateId() == null || freightTemplates.findById(request.freightTemplateId())
                .filter(item -> !item.isDeleted()).isEmpty()) {
            throw new BizException("请选择运费模板");
        }
        product.setFreightTemplateId(request.freightTemplateId());
        product.setFreightFee(Money.ZERO);
    }

    private void saveAttributes(String productId, ProductSaveRequest request) {
        List<CategoryAttribute> defined = categoryService.inheritedAttributes(request.categoryId()).stream()
                .filter(item -> item.getAttributeType() != 2)
                .toList();
        Map<Long, String> incoming = new java.util.HashMap<>();
        if (request.attributes() != null) {
            for (AttributeValueInput input : request.attributes()) {
                if (input.attributeId() != null && input.value() != null && !input.value().isBlank()) {
                    incoming.put(input.attributeId(), input.value().trim());
                }
            }
        }
        for (CategoryAttribute attribute : defined) {
            if (attribute.isRequired() && !incoming.containsKey(attribute.getId())) {
                throw new BizException("请填写" + attribute.getName());
            }
        }
        productAttributes.deleteByProductId(productId);
        for (CategoryAttribute attribute : defined) {
            String value = incoming.get(attribute.getId());
            if (value == null) {
                continue;
            }
            ProductAttribute saved = new ProductAttribute();
            saved.setProductId(productId);
            saved.setAttributeId(attribute.getId());
            saved.setAttributeName(attribute.getName());
            saved.setAttributeType(attribute.getAttributeType());
            saved.setAttributeValue(value);
            productAttributes.save(saved);
        }
    }

    private void saveSkus(String productId, List<SkuInput> inputs, List<Sku> existing) {
        Map<String, Sku> byId = existing.stream().collect(Collectors.toMap(Sku::getSkuId, Function.identity()));
        Set<String> kept = new HashSet<>();
        Set<String> seen = new HashSet<>();
        for (SkuInput input : inputs) {
            String display = specs.display(input.specValues(), input.spec());
            if (!seen.add(display)) {
                throw new BizException("规格重复：" + display);
            }
            if (input.skuId() != null && byId.containsKey(input.skuId())) {
                Sku sku = byId.get(input.skuId());
                if (!sku.getSpec().equals(display)) {
                    sku.setClosed(true);
                    createSku(productId, input, display);
                } else {
                    sku.setClosed(false);
                    sku.setPrice(Money.scale(input.price()));
                    stockLogs.setStock(sku, input.stock(), productId, "运营修改库存");
                    sku.setSpecJson(specs.write(input.specValues()));
                    kept.add(sku.getSkuId());
                }
            } else {
                createSku(productId, input, display);
            }
        }
        for (Sku sku : existing) {
            if (!kept.contains(sku.getSkuId())) {
                sku.setClosed(true);
            }
        }
    }

    private void createSku(String productId, SkuInput input, String display) {
        Sku sku = new Sku();
        sku.setSkuId(Ids.next("S"));
        sku.setProductId(productId);
        sku.setSpec(display);
        sku.setSpecJson(specs.write(input.specValues()));
        sku.setPrice(Money.scale(input.price()));
        sku.setStock(input.stock());
        sku.setClosed(false);
        skus.save(sku);
    }

    private void refreshPrice(Product product) {
        BigDecimal min = null;
        for (Sku sku : skus.findByProductIdOrderByIdAsc(product.getProductId())) {
            if (sku.isClosed()) {
                continue;
            }
            if (min == null || sku.getPrice().compareTo(min) < 0) {
                min = sku.getPrice();
            }
        }
        product.setPrice(min == null ? Money.ZERO : Money.scale(min));
    }

    private Product require(String productId) {
        return products.findByProductId(productId).filter(item -> !item.isClosed())
                .orElseThrow(() -> new BizException("商品不存在"));
    }

    private ProductRow toRow(Product product, List<Sku> skuList) {
        String phase = Times.salePhase(product.getSaleStartTime(), product.getStatus());
        List<SkuView> views = skuList.stream()
                .filter(sku -> !sku.isClosed())
                .map(sku -> new SkuView(sku.getSkuId(), sku.getSpec(), sku.getPrice(), sku.getStock(), specs.read(sku.getSpecJson())))
                .toList();
        List<AttributeValueView> attributeViews = productAttributes.findByProductIdOrderByIdAsc(product.getProductId()).stream()
                .map(item -> new AttributeValueView(item.getAttributeId(), item.getAttributeName(), item.getAttributeType(), item.getAttributeValue()))
                .toList();
        return new ProductRow(
                product.getProductId(),
                product.getName(),
                product.getDescription(),
                product.getDetail(),
                product.getCategoryId(),
                categoryService.path(product.getCategoryId()),
                product.getProductType(),
                product.getStatus(),
                Labels.productStatus(product.getStatus()),
                product.getShippingMode(),
                Labels.shipping(product.getShippingMode()),
                product.freightSettingValue() == 0 ? 1 : product.freightSettingValue(),
                product.getFreightFee(),
                product.getFreightTemplateId(),
                product.getCoverTone(),
                product.getCoverLabel(),
                product.getSortNo(),
                product.getPrice(),
                product.getSaleStartTime(),
                phase,
                Labels.salePhase(phase),
                attributeViews,
                views
        );
    }

    private PageRequest pageOf(int page, int size) {
        return PageRequest.of(Math.max(page, 1) - 1, Math.min(Math.max(size, 1), 50), Sort.by(Sort.Direction.DESC, "id"));
    }

    private String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String empty(String value) {
        return value == null ? "" : value.trim();
    }

    public record SkuInput(
            String skuId,
            @NotBlank(message = "请填写规格") String spec,
            @NotNull(message = "请填写价格") @DecimalMin(value = "0.01", message = "价格需大于 0") BigDecimal price,
            @NotNull(message = "请填写库存") @Min(value = 0, message = "库存不能为负") Integer stock,
            List<SpecValue> specValues
    ) {
    }

    public record AttributeValueInput(Long attributeId, String value) {
    }

    public record ProductSaveRequest(
            @NotBlank(message = "请填写商品名称") String name,
            @NotNull(message = "请选择类目") Long categoryId,
            @NotNull(message = "请选择状态") Integer status,
            @NotNull(message = "请选择发货模式") Integer shippingMode,
            Integer freightSetting,
            BigDecimal freightFee,
            Long freightTemplateId,
            String description,
            String detail,
            String coverTone,
            String coverLabel,
            Integer sortNo,
            List<AttributeValueInput> attributes,
            @Valid @NotEmpty(message = "请先生成规格明细") List<SkuInput> skus
    ) {
    }

    public record SkuView(String skuId, String spec, BigDecimal price, int stock, List<SpecValue> specValues) {
    }

    public record AttributeValueView(Long attributeId, String name, int attributeType, String value) {
    }

    public record ProductRow(
            String productId,
            String name,
            String description,
            String detail,
            Long categoryId,
            String categoryName,
            int productType,
            int status,
            String statusText,
            int shippingMode,
            String shippingText,
            int freightSetting,
            BigDecimal freightFee,
            Long freightTemplateId,
            String coverTone,
            String coverLabel,
            int sortNo,
            BigDecimal price,
            String saleStartTime,
            String salePhase,
            String salePhaseText,
            List<AttributeValueView> attributes,
            List<SkuView> skus
    ) {
    }

    public record SkuOption(
            String skuId,
            String spec,
            BigDecimal price,
            int stock,
            String productId,
            String productName,
            int productStatus
    ) {
    }
}
