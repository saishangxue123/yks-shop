package com.yks.shop.marketing;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** 单品直降，简化为参考项目里的促销价：活动期内该 SKU 按 discountPrice 售卖。 */
@Getter
@Setter
@Entity
@Table(name = "mkt_direct_discount")
public class DirectDiscount extends BaseEntity {

    @Column(nullable = false, length = 64)
    private String name;

    @Column(nullable = false, length = 32)
    private String productId;

    @Column(nullable = false, length = 32)
    private String skuId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal discountPrice;

    @Column(nullable = false, length = 19)
    private String startTime;

    @Column(nullable = false, length = 19)
    private String endTime;

    /** 1 启用，0 停用。未开始、进行中、已结束按时间计算。 */
    private int status;
}
