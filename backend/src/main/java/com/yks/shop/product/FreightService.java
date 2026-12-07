package com.yks.shop.product;

import com.yks.shop.common.Money;
import com.yks.shop.common.api.BizException;
import com.yks.shop.pricing.QuoteLine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class FreightService {

    private final FreightTemplateRepository templates;
    private final FreightRuleRepository rules;
    private final ProductRepository products;

    public FreightService(FreightTemplateRepository templates,
                          FreightRuleRepository rules,
                          ProductRepository products) {
        this.templates = templates;
        this.rules = rules;
        this.products = products;
    }

    public List<TemplateView> list() {
        List<TemplateView> result = new ArrayList<>();
        for (FreightTemplate template : templates.findByDeletedFalseOrderByIdDesc()) {
            result.add(toView(template, rules.findByTemplateIdAndDeletedFalseOrderByGroupIndexAscIdAsc(template.getId())));
        }
        return result;
    }

    @Transactional
    public TemplateView save(TemplateSave request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new BizException("请填写模板名称");
        }
        if (request.bearFreight() != 0 && request.bearFreight() != 1) {
            throw new BizException("计费方式不正确");
        }
        FreightTemplate template = request.id() == null ? new FreightTemplate()
                : templates.findById(request.id()).filter(item -> !item.isDeleted())
                .orElseThrow(() -> new BizException("运费模板不存在"));
        template.setName(request.name().trim());
        template.setProvince(empty(request.province()));
        template.setCity(empty(request.city()));
        template.setDistrict(empty(request.district()));
        template.setBearFreight(request.bearFreight());
        template.setDefaultFreightFee(request.bearFreight() == 1 ? Money.ZERO : Money.scale(request.defaultFreightFee()));
        template.setDeleted(false);
        templates.save(template);
        rules.deleteByTemplateId(template.getId());
        int index = 0;
        if (request.rules() != null && request.bearFreight() == 0) {
            for (RuleSave rule : request.rules()) {
                if (rule.destinationName() == null || rule.destinationName().isBlank()) {
                    continue;
                }
                FreightRule saved = new FreightRule();
                saved.setTemplateId(template.getId());
                saved.setDestinationName(rule.destinationName().trim());
                saved.setFreightFee(Money.scale(rule.freightFee()));
                saved.setGroupIndex(index++);
                saved.setDeleted(false);
                rules.save(saved);
            }
        }
        return toView(template, rules.findByTemplateIdAndDeletedFalseOrderByGroupIndexAscIdAsc(template.getId()));
    }

    @Transactional
    public void delete(Long id) {
        FreightTemplate template = templates.findById(id).filter(item -> !item.isDeleted())
                .orElseThrow(() -> new BizException("运费模板不存在"));
        boolean used = products.findByClosedFalseOrderBySortNoDescIdDesc().stream()
                .anyMatch(product -> id.equals(product.getFreightTemplateId()));
        if (used) {
            throw new BizException("已有商品使用该模板，不能删除");
        }
        template.setDeleted(true);
    }

    public BigDecimal forLines(List<QuoteLine> lines, String address) {
        if (lines == null || lines.isEmpty()) {
            return Money.ZERO;
        }
        Set<String> productIds = new LinkedHashSet<>();
        for (QuoteLine line : lines) {
            if (line.getProductId() != null) {
                productIds.add(line.getProductId());
            }
        }
        BigDecimal total = Money.ZERO;
        for (Product product : products.findByProductIdIn(productIds)) {
            total = total.add(feeOf(product, address));
        }
        return Money.scale(total);
    }

    public String describe(Product product) {
        if (product.freightSettingValue() == 2 && product.getFreightTemplateId() != null) {
            FreightTemplate template = templates.findById(product.getFreightTemplateId()).orElse(null);
            if (template == null || template.isDeleted()) {
                return "运费模板不可用";
            }
            if (template.getBearFreight() == 1) {
                return template.getName() + " · 包邮";
            }
            return template.getName() + " · 默认运费 ¥" + Money.scale(template.getDefaultFreightFee());
        }
        BigDecimal fee = Money.scale(product.getFreightFee());
        return fee.signum() == 0 ? "统一运费 · 包邮" : "统一运费 ¥" + fee;
    }

    public BigDecimal feeOf(Product product, String address) {
        if (product.freightSettingValue() == 2 && product.getFreightTemplateId() != null) {
            FreightTemplate template = templates.findById(product.getFreightTemplateId()).orElse(null);
            if (template == null || template.isDeleted() || template.getBearFreight() == 1) {
                return Money.ZERO;
            }
            if (address != null) {
                for (FreightRule rule : rules.findByTemplateIdAndDeletedFalseOrderByGroupIndexAscIdAsc(template.getId())) {
                    for (String name : rule.getDestinationName().split("[、,，]")) {
                        if (!name.isBlank() && address.contains(name.trim())) {
                            return Money.scale(rule.getFreightFee());
                        }
                    }
                }
            }
            return Money.scale(template.getDefaultFreightFee());
        }
        if (product.freightSettingValue() == 1) {
            return Money.scale(product.getFreightFee());
        }
        return Money.ZERO;
    }

    private TemplateView toView(FreightTemplate template, List<FreightRule> ruleList) {
        List<RuleView> views = ruleList.stream()
                .map(rule -> new RuleView(rule.getDestinationName(), rule.getFreightFee()))
                .toList();
        return new TemplateView(
                template.getId(),
                template.getName(),
                template.getProvince(),
                template.getCity(),
                template.getDistrict(),
                template.getBearFreight(),
                template.getBearFreight() == 1 ? "包邮" : "自定义运费",
                template.getDefaultFreightFee(),
                views
        );
    }

    private String empty(String value) {
        return value == null ? "" : value.trim();
    }

    public record RuleSave(String destinationName, BigDecimal freightFee) {
    }

    public record RuleView(String destinationName, BigDecimal freightFee) {
    }

    public record TemplateSave(
            Long id,
            String name,
            String province,
            String city,
            String district,
            int bearFreight,
            BigDecimal defaultFreightFee,
            List<RuleSave> rules
    ) {
    }

    public record TemplateView(
            Long id,
            String name,
            String province,
            String city,
            String district,
            int bearFreight,
            String bearFreightText,
            BigDecimal defaultFreightFee,
            List<RuleView> rules
    ) {
    }
}
