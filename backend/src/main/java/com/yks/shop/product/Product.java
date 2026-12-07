package com.yks.shop.product;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 商品。status：0 草稿，1 售卖中，2 已下架。
 * saleStartTime 为空表示上架即可售；有值时到点前可浏览、可加购，不能下单。
 */
@Getter
@Setter
@Entity
@Table(name = "pd_product")
public class Product extends BaseEntity {

    @Column(nullable = false, unique = true, length = 32)
    private String productId;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(length = 512)
    private String description;

    @Column(length = 2000)
    private String detail;

    private Long categoryId;

    /** 简化版固定为 3，对应参考项目里的运营精选商品。 */
    private int productType;

    private int status;

    /** 1 预售，2 现货 */
    private int shippingMode;

    /** 1 统一运费，2 运费模板。旧数据可能是 null。 */
    private Integer freightSetting;

    public int freightSettingValue() {
        return freightSetting == null ? 0 : freightSetting;
    }

    @Column(precision = 10, scale = 2)
    private BigDecimal freightFee;

    private Long freightTemplateId;

    @Column(length = 16)
    private String coverTone;

    @Column(length = 4)
    private String coverLabel;

    private int sortNo;

    @Column(length = 19)
    private String saleStartTime;

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    private boolean closed;
}
