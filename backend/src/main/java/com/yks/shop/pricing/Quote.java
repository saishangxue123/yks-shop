package com.yks.shop.pricing;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class Quote {
    private List<QuoteLine> lines = new ArrayList<>();
    private BigDecimal goodsAmount;
    private BigDecimal couponDiscount;
    private BigDecimal freightAmount;
    private BigDecimal payAmount;
    private Long couponInstanceId;
    private String couponTitle;
    private boolean canSubmit;
    private String blockReason;
    private List<CouponChoice> coupons = new ArrayList<>();
}
