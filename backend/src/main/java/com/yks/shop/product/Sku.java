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
@Table(name = "pd_sku")
public class Sku extends BaseEntity {

    @Column(nullable = false, unique = true, length = 32)
    private String skuId;

    @Column(nullable = false, length = 32)
    private String productId;

    @Column(nullable = false, length = 80)
    private String spec;

    /** 销售属性组合，JSON：[{attributeId, attributeName, value}] */
    @Column(length = 1000)
    private String specJson;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    private int stock;

    private boolean closed;
}
