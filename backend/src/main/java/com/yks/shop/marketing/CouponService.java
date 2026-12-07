package com.yks.shop.marketing;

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

    private final CouponTemplateRepository templates;
    private final CouponInstanceRepository instances;

    public CouponService(CouponTemplateRepository templates, CouponInstanceRepository instances) {
        this.templates = templates;
        this.instances = instances;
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
        issue(templateId, userId);
    }

    @Transactional
    public void issue(Long templateId, Long userId) {
        CouponTemplate template = templates.lockById(templateId)
                .orElseThrow(() -> new BizException("优惠券不存在"));
        String now = Times.now();
        if (!"RUNNING".equals(Labels.couponPhase(template.getStatus(), template.getStartTime(), template.getEndTime(), now))) {
            throw new BizException("优惠券不在发放时间");
        }
        if (template.getIssuedCount() >= template.getTotalStock()) {
            throw new BizException("优惠券已领完");
        }
        long owned = instances.countByTemplateIdAndUserId(templateId, userId);
        if (owned >= template.getPerUserLimit()) {
            throw new BizException("已达到每人限领数量");
        }
        template.setIssuedCount(template.getIssuedCount() + 1);
        CouponInstance instance = new CouponInstance();
        instance.setTemplateId(templateId);
        instance.setUserId(userId);
        instance.setStatus("UNUSED");
        instances.save(instance);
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
