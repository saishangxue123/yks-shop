package com.yks.shop.marketing;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "mkt_coupon_instance")
public class CouponInstance extends BaseEntity {

    private Long templateId;

    private Long userId;

    /** UNUSED / USED / EXPIRED */
    @Column(nullable = false, length = 16)
    private String status;

    @Column(length = 32)
    private String orderNo;

    private java.time.LocalDateTime usedAt;
}
