package com.yks.shop.pricing;

import java.math.BigDecimal;

public record LimitSnapshot(
        boolean limited,
        int limitQty,
        int occupied,
        int consumed,
        int remain,
        Long ruleId
) {
    public static LimitSnapshot none() {
        return new LimitSnapshot(false, 0, 0, 0, 0, null);
    }
}
