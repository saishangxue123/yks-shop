package com.yks.shop.product;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** 类目属性。attributeType：1 关键属性，2 销售属性，3 其他属性。 */
@Getter
@Setter
@Entity
@Table(name = "pd_category_attribute")
public class CategoryAttribute extends BaseEntity {

    private Long categoryId;

    @Column(nullable = false, length = 32)
    private String name;

    private int attributeType;

    /** 1 单选，2 多选，3 文本 */
    private int inputType;

    private boolean required;

    @Column(length = 500)
    private String allowedValues;

    private int sortNo;

    private boolean closed;
}
