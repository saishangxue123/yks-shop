package com.yks.shop.seed;

import com.yks.shop.common.Money;
import com.yks.shop.common.Times;
import com.yks.shop.marketing.CouponTemplate;
import com.yks.shop.marketing.CouponTemplateRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** 旧券补上全网公开推广，并补一张新人券、一张人群灌券。 */
@Component
@Order(40)
public class CouponPromotionUpgrade implements ApplicationRunner {

    private final CouponTemplateRepository templates;

    public CouponPromotionUpgrade(CouponTemplateRepository templates) {
        this.templates = templates;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (templates.count() == 0) {
            return;
        }
        boolean hasNewUser = false;
        boolean hasCrowd = false;
        for (CouponTemplate template : templates.findAll()) {
            if (template.getPromotionType() == null || template.getPromotionType().isBlank()) {
                template.setPromotionType("PUBLIC");
            }
            if ("NEW_USER".equals(template.getPromotionType())) {
                hasNewUser = true;
            }
            if ("CROWD".equals(template.getPromotionType())) {
                hasCrowd = true;
            }
        }
        if (!hasNewUser) {
            save("新人见面券", "AMOUNT", "50", "10", null, "NEW_USER");
        }
        if (!hasCrowd) {
            save("定向关怀券", "AMOUNT", "100", "15", null, "CROWD");
        }
    }

    private void save(String name, String type, String threshold, String amount, Integer rate, String promotion) {
        CouponTemplate template = new CouponTemplate();
        template.setName(name);
        template.setCouponType(type);
        template.setThresholdAmount(Money.scale(new BigDecimal(threshold)));
        template.setDiscountAmount(amount == null ? Money.ZERO : Money.scale(new BigDecimal(amount)));
        template.setDiscountRate(rate);
        template.setScopeType("ALL");
        template.setScopeProductIds("");
        template.setStartTime(Times.plusDays(-1));
        template.setEndTime(Times.plusDays(30));
        template.setTotalStock(100);
        template.setIssuedCount(0);
        template.setPerUserLimit(1);
        template.setStatus("ENABLED");
        template.setPromotionType(promotion);
        templates.save(template);
    }
}
