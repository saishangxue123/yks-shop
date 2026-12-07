package com.yks.shop.seed;

import com.yks.shop.common.Money;
import com.yks.shop.product.Category;
import com.yks.shop.product.CategoryAttribute;
import com.yks.shop.product.CategoryAttributeRepository;
import com.yks.shop.product.CategoryRepository;
import com.yks.shop.product.FreightRule;
import com.yks.shop.product.FreightTemplate;
import com.yks.shop.product.FreightTemplateRepository;
import com.yks.shop.product.FreightRuleRepository;
import com.yks.shop.product.Product;
import com.yks.shop.product.ProductAttribute;
import com.yks.shop.product.ProductAttributeRepository;
import com.yks.shop.product.ProductRepository;
import com.yks.shop.product.Sku;
import com.yks.shop.product.SkuRepository;
import com.yks.shop.product.SpecCodec;
import com.yks.shop.product.SpecValue;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CatalogInstaller {

    private final CategoryRepository categories;
    private final CategoryAttributeRepository attributes;
    private final FreightTemplateRepository templates;
    private final FreightRuleRepository rules;
    private final ProductRepository products;
    private final ProductAttributeRepository productAttributes;
    private final SkuRepository skus;
    private final SpecCodec specs;

    public CatalogInstaller(CategoryRepository categories,
                            CategoryAttributeRepository attributes,
                            FreightTemplateRepository templates,
                            FreightRuleRepository rules,
                            ProductRepository products,
                            ProductAttributeRepository productAttributes,
                            SkuRepository skus,
                            SpecCodec specs) {
        this.categories = categories;
        this.attributes = attributes;
        this.templates = templates;
        this.rules = rules;
        this.products = products;
        this.productAttributes = productAttributes;
        this.skus = skus;
        this.specs = specs;
    }

    public boolean hasThirdLevel() {
        return categories.findByClosedFalseOrderBySortNoAscIdAsc().stream().anyMatch(item -> item.levelValue() == 3);
    }

    @Transactional
    public Layout install() {
        Map<String, Long> leaves = new LinkedHashMap<>();
        long home = node("家居生活", null, 1, 1);
        long cups = node("杯盏", home, 2, 1);
        long scent = node("香氛", home, 2, 2);
        leaves.put("马克杯", leaf("马克杯", cups, 1, List.of(
                attr(0, "材质", 1, 1, true, "陶瓷,骨瓷", 1),
                attr(0, "容量", 1, 1, true, "350ml,450ml", 2),
                attr(0, "颜色", 2, 2, true, "雾白,墨蓝,原色", 3),
                attr(0, "适用场景", 3, 3, false, "", 4)
        )));
        leaves.put("杯垫", leaf("杯垫", cups, 2, List.of(
                attr(0, "材质", 1, 1, true, "软木,硅胶", 1),
                attr(0, "形状", 2, 2, true, "圆形,方形", 2)
        )));
        leaves.put("蜡烛", leaf("蜡烛", scent, 1, List.of(
                attr(0, "燃烧时长", 1, 3, false, "", 1),
                attr(0, "香型", 2, 2, true, "雪松,柑橘,无花果", 2)
        )));
        leaves.put("手工皂", leaf("手工皂", scent, 2, List.of(
                attr(0, "香型", 2, 2, true, "冷杉,薰衣草", 1)
        )));
        long wear = node("穿搭配饰", null, 1, 2);
        long bags = node("包袋", wear, 2, 1);
        leaves.put("托特包", leaf("托特包", bags, 1, List.of(
                attr(0, "材质", 1, 1, true, "亚麻,帆布", 1),
                attr(0, "颜色", 2, 2, true, "原色,黑色", 2)
        )));
        long culture = node("文创摆件", null, 1, 3);
        long ornaments = node("摆件", culture, 2, 1);
        leaves.put("石膏摆件", leaf("石膏摆件", ornaments, 1, List.of(
                attr(0, "工艺", 1, 1, true, "石膏", 1),
                attr(0, "尺寸", 2, 2, true, "小号,中号", 2)
        )));
        leaves.put("徽章", leaf("徽章", ornaments, 2, List.of(
                attr(0, "材质", 2, 2, true, "黄铜,镀银", 1),
                attr(0, "主题", 3, 3, false, "", 2)
        )));

        FreightTemplate free = template("江浙沪包邮", "浙江省", "杭州市", "西湖区", 1, "0");
        FreightTemplate paid = template("全国运费", "浙江省", "杭州市", "西湖区", 0, "12");
        rule(paid.getId(), "浙江、江苏、上海", "6", 0);
        rule(paid.getId(), "新疆、西藏、青海", "22", 1);
        return new Layout(leaves, free.getId(), paid.getId());
    }

    @Transactional
    public void bind(String productId, Long categoryId, Long templateId, Map<String, String> values, Map<String, String> skuValues) {
        Product product = products.findByProductId(productId).orElse(null);
        if (product == null) {
            return;
        }
        product.setCategoryId(categoryId);
        product.setFreightSetting(2);
        product.setFreightTemplateId(templateId);
        product.setFreightFee(Money.ZERO);
        List<CategoryAttribute> defined = attributes.findByCategoryIdAndClosedFalseOrderBySortNoAscIdAsc(categoryId);
        productAttributes.deleteByProductId(productId);
        for (CategoryAttribute attribute : defined) {
            if (attribute.getAttributeType() == 2) {
                continue;
            }
            String value = values.get(attribute.getName());
            if (value == null || value.isBlank()) {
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
        CategoryAttribute sales = defined.stream().filter(item -> item.getAttributeType() == 2).findFirst().orElse(null);
        if (sales == null) {
            return;
        }
        for (Sku sku : skus.findByProductIdOrderByIdAsc(productId)) {
            String value = skuValues.get(sku.getSkuId());
            if (value == null) {
                continue;
            }
            sku.setSpec(value);
            sku.setSpecJson(specs.write(List.of(new SpecValue(sales.getId(), sales.getName(), value))));
        }
    }

    public void closeFlatCategories() {
        for (Category category : categories.findByClosedFalseOrderBySortNoAscIdAsc()) {
            if (category.levelValue() == 0) {
                category.setClosed(true);
            }
        }
    }

    private long node(String name, Long parentId, int level, int sortNo) {
        Category category = new Category();
        category.setName(name);
        category.setParentId(parentId);
        category.setCategoryLevel(level);
        category.setSortNo(sortNo);
        category.setClosed(false);
        return categories.save(category).getId();
    }

    private long leaf(String name, Long parentId, int sortNo, List<CategoryAttribute> drafts) {
        long id = node(name, parentId, 3, sortNo);
        for (CategoryAttribute draft : drafts) {
            draft.setCategoryId(id);
            attributes.save(draft);
        }
        return id;
    }

    private CategoryAttribute attr(long categoryId, String name, int type, int input, boolean required, String allowed, int sortNo) {
        CategoryAttribute attribute = new CategoryAttribute();
        attribute.setCategoryId(categoryId);
        attribute.setName(name);
        attribute.setAttributeType(type);
        attribute.setInputType(input);
        attribute.setRequired(required);
        attribute.setAllowedValues(allowed);
        attribute.setSortNo(sortNo);
        attribute.setClosed(false);
        return attribute;
    }

    private FreightTemplate template(String name, String province, String city, String district, int bear, String fee) {
        FreightTemplate template = new FreightTemplate();
        template.setName(name);
        template.setProvince(province);
        template.setCity(city);
        template.setDistrict(district);
        template.setBearFreight(bear);
        template.setDefaultFreightFee(new BigDecimal(fee));
        template.setDeleted(false);
        return templates.save(template);
    }

    private void rule(Long templateId, String destination, String fee, int index) {
        FreightRule rule = new FreightRule();
        rule.setTemplateId(templateId);
        rule.setDestinationName(destination);
        rule.setFreightFee(new BigDecimal(fee));
        rule.setGroupIndex(index);
        rule.setDeleted(false);
        rules.save(rule);
    }

    public record Layout(Map<String, Long> leaves, Long freeTemplateId, Long paidTemplateId) {
    }
}
