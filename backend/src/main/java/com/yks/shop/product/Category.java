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
@Table(name = "pd_category")
public class Category extends BaseEntity {

    private Long parentId;

    /** 1 一级，2 二级，3 三级。历史数据可能是 null，按 0 处理。 */
    @Column(name = "category_level")
    private Integer categoryLevel;

    public int levelValue() {
        return categoryLevel == null ? 0 : categoryLevel;
    }

    @Column(nullable = false, length = 32)
    private String name;

    private int sortNo;

    private boolean closed;
}
