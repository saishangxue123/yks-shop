package com.yks.shop.product;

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
@Table(name = "freight_template")
public class FreightTemplate extends BaseEntity {

    @Column(nullable = false, length = 64)
    private String name;

    @Column(length = 32)
    private String province;

    @Column(length = 32)
    private String city;

    @Column(length = 32)
    private String district;

    /** 0 自定义运费，1 包邮 */
    private int bearFreight;

    @Column(precision = 10, scale = 2)
    private BigDecimal defaultFreightFee;

    private boolean deleted;
}
