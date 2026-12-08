package com.yks.shop.marketing;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 优惠券模板。couponType：AMOUNT 满减，PERCENT 折扣。
 * scopeType：ALL 全场，PRODUCT 指定商品。
 */
@Getter
@Setter
@Entity
@Table(name = "mkt_coupon_template")
public class CouponTemplate extends BaseEntity {

    @Column(nullable = false, length = 64)
    private String name;

    @Column(nullable = false, length = 16)
    private String couponType;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal thresholdAmount;

    @Column(precision = 10, scale = 2)
    private BigDecimal discountAmount;

    /** 折扣力度，90 表示 9 折。 */
    private Integer discountRate;

    @Column(nullable = false, length = 16)
    private String scopeType;

    @Column(length = 500)
    private String scopeProductIds;

    @Column(nullable = false, length = 19)
    private String startTime;

    @Column(nullable = false, length = 19)
    private String endTime;

    private int totalStock;

    private int issuedCount;

    private int perUserLimit;

    /** ENABLED / DISABLED */
    @Column(nullable = false, length = 16)
    private String status;

    /**
     * 推广方式。PUBLIC 全网公开推广，NEW_USER 新人券，CROWD 人群灌券。
     * 旧数据为空时按全网公开推广处理。
     */
    @Column(length = 16)
    private String promotionType;

    public String promotionTypeValue() {
        return promotionType == null || promotionType.isBlank() ? "PUBLIC" : promotionType;
    }
}
