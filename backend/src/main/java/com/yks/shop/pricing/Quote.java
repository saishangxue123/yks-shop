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
    /** 本次结算的提交号。创建订单时带回，重复提交返回同一张订单。 */
    private String submitToken;
    private boolean canSubmit;
    private String blockReason;
    private List<CouponChoice> coupons = new ArrayList<>();
}
