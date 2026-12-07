package com.yks.shop.product;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "pd_product_attribute")
public class ProductAttribute extends BaseEntity {

    @Column(nullable = false, length = 32)
    private String productId;

    private Long attributeId;

    @Column(length = 32)
    private String attributeName;

    private int attributeType;

    @Column(length = 200)
    private String attributeValue;
}
