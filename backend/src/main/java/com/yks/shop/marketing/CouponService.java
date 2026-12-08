package com.yks.shop.marketing;

import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.common.Labels;
import com.yks.shop.common.Money;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.pricing.CouponChoice;
import com.yks.shop.pricing.QuoteLine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class CouponService {

    public static final int NEW_USER_DAYS = 30;

    private final CouponTemplateRepository templates;
    private final CouponInstanceRepository instances;
    private final ShopUserRepository users;

    public CouponService(CouponTemplateRepository templates, CouponInstanceRepository instances, ShopUserRepository users) {
        this.templates = templates;
        this.instances = instances;
        this.users = users;
    }

    public List<CouponChoice> evaluate(Long userId, List<QuoteLine> lines) {
        if (userId == null) {
            return List.of();
        }
        List<CouponInstance> owned = instances.findByUserIdAndStatus(userId, "UNUSED");
        if (owned.isEmpty()) {
            return List.of();
        }
        String now = Times.now();
        List<CouponChoice> choices = new ArrayList<>();
        BigDecimal best = BigDecimal.ZERO;
        for (CouponInstance instance : owned) {
            CouponTemplate template = templates.findById(instance.getTemplateId()).orElse(null);
            ChoiceDraft draft = judge(template, lines, now);
            choices.add(new CouponChoice(
                    instance.getId(),
                    template == null ? "优惠券" : template.getName(),
                    template == null ? "" : describe(template),
                    draft.usable,
                    draft.reason,
                    draft.discount,
                    false
            ));
            if (draft.usable && draft.discount.compareTo(best) > 0) {
                best = draft.discount;
            }
        }
        List<CouponChoice> marked = new ArrayList<>();
        for (CouponChoice choice : choices) {
            boolean recommended = choice.usable() && choice.discountAmount().compareTo(best) == 0 && best.signum() > 0;
            marked.add(new CouponChoice(
                    choice.instanceId(), choice.title(), choice.description(),
                    choice.usable(), choice.reason(), choice.discountAmount(), recommended
            ));
        }
        marked.sort(Comparator.comparing(CouponChoice::usable).reversed()
                .thenComparing(CouponChoice::discountAmount, Comparator.reverseOrder()));
        return marked;
    }

    public BigDecimal discountOf(CouponTemplate template, List<QuoteLine> lines) {
        return judge(template, lines, Times.now()).discount;
    }

    public void allocate(List<QuoteLine> lines, CouponTemplate template, BigDecimal discount) {
        List<QuoteLine> eligible = lines.stream().filter(line -> matches(template, line.getProductId())).toList();
        BigDecimal base = eligible.stream().map(QuoteLine::getLineAmount).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal remain = discount;
        for (int i = 0; i < eligible.size(); i++) {
            QuoteLine line = eligible.get(i);
            BigDecimal share;
            if (i == eligible.size() - 1) {
                share = remain;
            } else if (base.signum() == 0) {
                share = Money.ZERO;
            } else {
                share = discount.multiply(line.getLineAmount()).divide(base, 2, RoundingMode.HALF_UP);
            }
            remain = remain.subtract(share);
            line.setCouponShare(share);
        }
    }

    @Transactional
    public void claim(Long userId, Long templateId) {
        GrantResult result = tryGrant(templateId, userId, true);
        if (!result.ok()) {
            throw new BizException(result.reason());
        }
    }

    @Transactional
    public void issue(Long templateId, Long userId) {
        GrantResult result = tryGrant(templateId, userId, false);
        if (!result.ok()) {
            throw new BizException(result.reason());
        }
    }

    /**
     * 发放一张券。成功时写入实例并扣库存；失败只返回原因，不改数据。
     * selfClaim 为 true 时是商城领取，人群灌券会被拒绝。
     */
    @Transactional
    public GrantResult tryGrant(Long templateId, Long userId, boolean selfClaim) {
        CouponTemplate template = templates.lockById(templateId).orElse(null);
        if (template == null) {
            return GrantResult.fail("优惠券不存在");
        }
        String promotion = template.promotionTypeValue();
        if (selfClaim && "CROWD".equals(promotion)) {
            return GrantResult.fail("该券由发券管理定向发放");
        }
        if (!selfClaim && !"CROWD".equals(promotion)) {
            return GrantResult.fail("只有人群灌券可以通过发券管理发放");
        }
        String now = Times.now();
        if (!"RUNNING".equals(Labels.couponPhase(template.getStatus(), template.getStartTime(), template.getEndTime(), now))) {
            return GrantResult.fail("优惠券不在发放时间");
        }
        ShopUser user = users.findById(userId).filter(item -> "USER".equals(item.getRole())).orElse(null);
        if (user == null) {
            return GrantResult.fail("买家不存在");
        }
        if ("NEW_USER".equals(promotion)) {
            if (!isNewUser(user)) {
                return GrantResult.fail("注册超过 " + NEW_USER_DAYS + " 天，不能领取新人券");
            }
            if (hasNewUserCoupon(userId)) {
                return GrantResult.fail("已经领取过新人券");
            }
        }
        long owned = instances.countByTemplateIdAndUserId(templateId, userId);
        if (owned >= template.getPerUserLimit()) {
            return GrantResult.fail("已达到每人限领数量");
        }
        if (template.getIssuedCount() >= template.getTotalStock()) {
            return GrantResult.fail("优惠券已领完");
        }
        template.setIssuedCount(template.getIssuedCount() + 1);
        CouponInstance instance = new CouponInstance();
        instance.setTemplateId(templateId);
        instance.setUserId(userId);
        instance.setStatus("UNUSED");
        instances.save(instance);
        return new GrantResult(true, null, instance.getId());
    }

    public boolean isNewUser(ShopUser user) {
        if (user == null || user.getCreatedAt() == null) {
            return false;
        }
        return !user.getCreatedAt().plusDays(NEW_USER_DAYS).isBefore(Times.nowDateTime());
    }

    public boolean hasNewUserCoupon(Long userId) {
        for (CouponInstance instance : instances.findByUserIdOrderByIdDesc(userId)) {
            CouponTemplate template = templates.findById(instance.getTemplateId()).orElse(null);
            if (template != null && "NEW_USER".equals(template.promotionTypeValue())) {
                return true;
            }
        }
        return false;
    }

    public record GrantResult(boolean ok, String reason, Long instanceId) {
        static GrantResult fail(String reason) {
            return new GrantResult(false, reason, null);
        }
    }

    @Transactional
    public void consume(Long instanceId, Long userId, String orderNo) {
        CouponInstance instance = instances.lockById(instanceId)
                .orElseThrow(() -> new BizException("优惠券不存在"));
        if (!userId.equals(instance.getUserId()) || !"UNUSED".equals(instance.getStatus())) {
            throw new BizException("优惠券不可用");
        }
        instance.setStatus("USED");
        instance.setOrderNo(orderNo);
        instance.setUsedAt(Times.nowDateTime());
    }

    @Transactional
    public void restore(Long instanceId, String orderNo) {
        if (instanceId == null) {
            return;
        }
        CouponInstance instance = instances.lockById(instanceId).orElse(null);
        if (instance == null || !"USED".equals(instance.getStatus()) || !orderNo.equals(instance.getOrderNo())) {
            return;
        }
        CouponTemplate template = templates.findById(instance.getTemplateId()).orElse(null);
        String now = Times.now();
        boolean alive = template != null && "RUNNING".equals(
                Labels.couponPhase(template.getStatus(), template.getStartTime(), template.getEndTime(), now));
        instance.setStatus(alive ? "UNUSED" : "EXPIRED");
        instance.setOrderNo(null);
        instance.setUsedAt(null);
    }

    public String describe(CouponTemplate template) {
        String scope = "ALL".equals(template.getScopeType()) ? "全场" : "指定商品";
        String benefit = "AMOUNT".equals(template.getCouponType())
                ? "减" + Money.scale(template.getDiscountAmount()).stripTrailingZeros().toPlainString()
                : rateText(template.getDiscountRate() == null ? 100 : template.getDiscountRate());
        if (template.getThresholdAmount().signum() > 0) {
            return scope + "满" + template.getThresholdAmount().stripTrailingZeros().toPlainString() + benefit;
        }
        return scope + benefit;
    }

    public String shortTag(CouponTemplate template) {
        if ("AMOUNT".equals(template.getCouponType())) {
            return "满" + template.getThresholdAmount().stripTrailingZeros().toPlainString()
                    + "减" + template.getDiscountAmount().stripTrailingZeros().toPlainString();
        }
        return rateText(template.getDiscountRate() == null ? 100 : template.getDiscountRate()) + "券";
    }

    public static String rateText(int rate) {
        BigDecimal zhe = BigDecimal.valueOf(rate).divide(BigDecimal.TEN, 1, RoundingMode.HALF_UP).stripTrailingZeros();
        return zhe.toPlainString() + "折";
    }

    public boolean matches(CouponTemplate template, String productId) {
        if (template == null) {
            return false;
        }
        if ("ALL".equals(template.getScopeType())) {
            return true;
        }
        if (template.getScopeProductIds() == null || productId == null) {
            return false;
        }
        for (String id : template.getScopeProductIds().split(",")) {
            if (productId.equals(id.trim())) {
                return true;
            }
        }
        return false;
    }

    private ChoiceDraft judge(CouponTemplate template, List<QuoteLine> lines, String now) {
        if (template == null) {
            return ChoiceDraft.no("优惠券已失效");
        }
        String phase = Labels.couponPhase(template.getStatus(), template.getStartTime(), template.getEndTime(), now);
        if (!"RUNNING".equals(phase)) {
            return ChoiceDraft.no("不在使用时间");
        }
        BigDecimal eligible = lines.stream()
                .filter(line -> line.getBlock() == null)
                .filter(line -> matches(template, line.getProductId()))
                .map(QuoteLine::getLineAmount)
                .reduce(Money.ZERO, BigDecimal::add);
        if (eligible.signum() <= 0) {
            return ChoiceDraft.no("订单中没有可用商品");
        }
        if (eligible.compareTo(template.getThresholdAmount()) < 0) {
            return ChoiceDraft.no("未满使用门槛");
        }
        BigDecimal discount;
        if ("AMOUNT".equals(template.getCouponType())) {
            discount = Money.min(Money.scale(template.getDiscountAmount()), eligible);
        } else {
            int rate = template.getDiscountRate() == null ? 100 : template.getDiscountRate();
            discount = eligible.multiply(BigDecimal.valueOf(100L - rate))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }
        if (discount.signum() <= 0) {
            return ChoiceDraft.no("优惠金额为 0");
        }
        return new ChoiceDraft(true, null, discount);
    }

    private record ChoiceDraft(boolean usable, String reason, BigDecimal discount) {
        static ChoiceDraft no(String reason) {
            return new ChoiceDraft(false, reason, Money.ZERO);
        }
    }
}
