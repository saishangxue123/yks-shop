package com.yks.shop.pricing;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class QuoteLine {
    private String skuId;
    private String productId;
    private String productName;
    private String spec;
    private String coverTone;
    private String coverLabel;
    private int quantity;
    private int stock;
    private BigDecimal originPrice;
    private BigDecimal dealPrice;
    private BigDecimal lineAmount;
    private BigDecimal couponShare;
    private String directName;
    private boolean pendingSale;
    private String saleStartTime;
    private Long saleStartEpoch;
    private String block;
    private LimitSnapshot limit;
}
