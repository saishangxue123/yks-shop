package com.yks.shop.order;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "trade_order")
public class ShopOrder extends BaseEntity {

    @Column(nullable = false, unique = true, length = 32)
    private String orderNo;

    private Long userId;

    /** PENDING_PAY / PAID / SHIPPED / COMPLETED / CANCELLED */
    @Column(nullable = false, length = 16)
    private String status;

    @Column(precision = 10, scale = 2)
    private BigDecimal goodsAmount;

    @Column(precision = 10, scale = 2)
    private BigDecimal couponDiscount;

    @Column(precision = 10, scale = 2)
    private BigDecimal freightAmount;

    @Column(precision = 10, scale = 2)
    private BigDecimal payAmount;

    private Long couponInstanceId;

    @Column(length = 64)
    private String couponTitle;

    @Column(length = 32)
    private String receiverName;

    @Column(length = 20)
    private String receiverPhone;

    @Column(length = 200)
    private String address;

    @Column(length = 200)
    private String remark;

    private LocalDateTime paidAt;
    private LocalDateTime shippedAt;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
}
