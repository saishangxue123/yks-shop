package com.yks.shop.order;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Entity
@Table(name = "trade_order_line")
public class OrderLine extends BaseEntity {

    @Column(nullable = false, length = 32)
    private String orderNo;

    @Column(length = 32)
    private String productId;

    @Column(length = 80)
    private String productName;

    @Column(length = 32)
    private String skuId;

    @Column(length = 64)
    private String spec;

    private int quantity;

    @Column(precision = 10, scale = 2)
    private BigDecimal originPrice;

    @Column(precision = 10, scale = 2)
    private BigDecimal dealPrice;

    @Column(precision = 10, scale = 2)
    private BigDecimal lineAmount;

    @Column(precision = 10, scale = 2)
    private BigDecimal couponShare;

    @Column(length = 64)
    private String directName;

    private Long limitRuleId;
}
