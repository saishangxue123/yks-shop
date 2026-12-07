package com.yks.shop.pricing;

import java.math.BigDecimal;

public record CouponChoice(
        Long instanceId,
        String title,
        String description,
        boolean usable,
        String reason,
        BigDecimal discountAmount,
        boolean recommended
) {
}
