package com.yks.shop.mall;

import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.common.Labels;
import com.yks.shop.common.Times;
import com.yks.shop.marketing.CouponInstance;
import com.yks.shop.marketing.CouponInstanceRepository;
import com.yks.shop.marketing.CouponService;
import com.yks.shop.marketing.CouponTemplate;
import com.yks.shop.marketing.CouponTemplateRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class MallCouponService {

    private final CouponTemplateRepository templates;
    private final CouponInstanceRepository instances;
    private final CouponService coupons;
    private final ShopUserRepository users;

    public MallCouponService(CouponTemplateRepository templates,
                             CouponInstanceRepository instances,
                             CouponService coupons,
                             ShopUserRepository users) {
        this.templates = templates;
        this.instances = instances;
        this.coupons = coupons;
        this.users = users;
    }

    public List<Mine> mine(Long userId) {
        List<Mine> result = new ArrayList<>();
        for (CouponInstance instance : instances.findByUserIdOrderByIdDesc(userId)) {
            CouponTemplate template = templates.findById(instance.getTemplateId()).orElse(null);
            result.add(new Mine(
                    instance.getId(),
                    template == null ? "优惠券" : template.getName(),
                    template == null ? "" : coupons.describe(template),
                    instance.getStatus(),
                    statusText(instance.getStatus()),
                    template == null ? null : template.getEndTime()
            ));
        }
        return result;
    }

    public List<Claimable> claimable(Long userId) {
        String now = Times.now();
        ShopUser user = users.findById(userId).orElse(null);
        boolean newUser = coupons.isNewUser(user);
        boolean ownedNewUser = coupons.hasNewUserCoupon(userId);
        List<Claimable> result = new ArrayList<>();
        for (CouponTemplate template : templates.findByStatus("ENABLED")) {
            String promotion = template.promotionTypeValue();
            if ("CROWD".equals(promotion)) {
                continue;
            }
            if ("NEW_USER".equals(promotion) && (!newUser || ownedNewUser)) {
                continue;
            }
            if (!"RUNNING".equals(Labels.couponPhase(template.getStatus(), template.getStartTime(), template.getEndTime(), now))) {
                continue;
            }
            if (template.getIssuedCount() >= template.getTotalStock()) {
                continue;
            }
            long owned = instances.countByTemplateIdAndUserId(template.getId(), userId);
            if (owned >= template.getPerUserLimit()) {
                continue;
            }
            result.add(new Claimable(
                    template.getId(),
                    template.getName(),
                    coupons.describe(template),
                    template.getEndTime(),
                    template.getTotalStock() - template.getIssuedCount(),
                    promotion,
                    Labels.promotion(promotion)
            ));
        }
        return result;
    }

    private String statusText(String status) {
        return switch (status) {
            case "UNUSED" -> "未使用";
            case "USED" -> "已使用";
            case "EXPIRED" -> "已过期";
            default -> status;
        };
    }

    public record Mine(Long instanceId, String name, String description, String status, String statusText, String endTime) {
    }

    public record Claimable(Long templateId, String name, String description, String endTime, int remain,
                            String promotionType, String promotionText) {
    }
}
