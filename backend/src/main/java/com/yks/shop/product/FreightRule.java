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
@Table(name = "freight_template_rule")
public class FreightRule extends BaseEntity {

    private Long templateId;

    /** 配送区域，多个省份用顿号分隔。 */
    @Column(length = 200)
    private String destinationName;

    @Column(precision = 10, scale = 2)
    private BigDecimal freightFee;

    private int groupIndex;

    private boolean deleted;
}
